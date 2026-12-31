/**
 * WebRTC DataChannel Receiver Pipeline for LazyVault Web Client
 * 100% Serverless via Cloud Firestore Signaling (with REST fallback)
 * Connects to mobile node, reassembles streamed binary chunks, computes SHA-256
 * progressively using streaming hash, and triggers automatic browser download.
 */

import { db } from './firebase.js';
import { doc, collection, addDoc, setDoc, onSnapshot, Unsubscribe } from 'firebase/firestore';
import { TransferProgress } from './types.js';
import { StreamingSha256 } from './utils/crypto.js';

export { type TransferProgress };

function formatEta(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds <= 0) return '';
  const rounded = Math.ceil(seconds);
  if (rounded < 60) return `~${rounded}s left`;
  const mins = Math.floor(rounded / 60);
  const secs = rounded % 60;
  return secs > 0 ? `~${mins}m ${secs}s left` : `~${mins}m left`;
}

export class WebRTCReceiver {
  private pc: RTCPeerConnection | null = null;
  private dataChannel: RTCDataChannel | null = null;
  private requestId: string;
  private backendUrl: string;
  private vaultId?: string;
  private expectedSha256: string;
  private filename: string;
  private totalSize: number;
  private currentBatch: ArrayBuffer[] = [];
  private blobParts: Blob[] = [];
  private currentBatchBytes = 0;
  private readonly BATCH_SIZE_BYTES = 32 * 1024 * 1024; // 32MB native Blob batching to prevent V8 heap pressure
  private bytesReceived = 0;
  private startTime = 0;
  private sseSource: EventSource | null = null;
  private firestoreUnsubs: Unsubscribe[] = [];
  private isDestroyed = false;
  private isCompleted = false;
  private hasErrored = false;
  private isRemoteDescriptionSet = false;
  private isSettingRemoteDescription = false;
  private queuedCandidates: RTCIceCandidateInit[] = [];
  private seenCandidates = new Set<string>();
  private lastProgressUpdate = 0;
  private lastSpeedSampleTime = 0;
  private lastSpeedSampleBytes = 0;
  private smoothedSpeedMBps = 0;
  private completionTimeout: ReturnType<typeof setTimeout> | null = null;
  private closeGraceTimeout: ReturnType<typeof setTimeout> | null = null;
  private disconnectTimeout: ReturnType<typeof setTimeout> | null = null;
  private iceGatheringTimeout: ReturnType<typeof setTimeout> | null = null;
  private messageChain: Promise<void> | null = null;
  private abortController: AbortController | null = null;
  private streamingHasher = new StreamingSha256();
  private hasExplicitEof = false;

  private readonly DISCONNECT_GRACE_MS = 5000;
  private readonly CLOSE_GRACE_MS = 250;
  private readonly AUTO_EOF_DEBOUNCE_MS = 300;
  private readonly SPEED_EMA_ALPHA = 0.3;
  private readonly OBJECT_URL_REVOKE_MS = 60_000;
  private readonly ICE_GATHERING_TIMEOUT_MS = 10_000;

  private onProgressCb?: (progress: TransferProgress) => void;
  private onCompleteCb?: (blob: Blob, sha256: string) => void;
  private onErrorCb?: (error: Error) => void;

  constructor(params: {
    requestId: string;
    backendUrl: string;
    vaultId?: string;
    expectedSha256: string;
    filename: string;
    totalSize: number;
    onProgress?: (progress: TransferProgress) => void;
    onComplete?: (blob: Blob, sha256: string) => void;
    onError?: (error: Error) => void;
  }) {
    this.requestId = params.requestId;
    this.backendUrl = params.backendUrl ? params.backendUrl.replace(/\/$/, '') : '';
    this.vaultId = params.vaultId;
    this.expectedSha256 = (params.expectedSha256 || '').toLowerCase().trim();
    this.filename = params.filename || 'download';
    this.totalSize = Number.isFinite(params.totalSize) && params.totalSize > 0 ? params.totalSize : 0;
    this.onProgressCb = params.onProgress;
    this.onCompleteCb = params.onComplete;
    this.onErrorCb = params.onError;
  }

  public async start(): Promise<void> {
    if (this.isDestroyed || this.hasErrored || this.isCompleted) return;
    this.abortController = new AbortController();

    try {
      this.updateProgress(0, 'Initializing WebRTC peer connection...');

      const config: RTCConfiguration = {
        iceServers: [
          { urls: 'stun:stun.l.google.com:19302' },
          { urls: 'stun:stun.cloudflare.com:3478' },
        ],
      };

      const pc = new RTCPeerConnection(config);
      this.pc = pc;

      // Safety timer in case ICE gathering stalls on restrictive networks
      this.iceGatheringTimeout = setTimeout(() => {
        this.iceGatheringTimeout = null;
        if (!this.isDestroyed && !this.isCompleted && !this.hasErrored && this.pc) {
          if (this.pc.iceGatheringState === 'gathering') {
            console.warn('[WebRTC] ICE gathering still in progress after 10s; continuing with gathered candidates.');
          }
        }
      }, this.ICE_GATHERING_TIMEOUT_MS);

      pc.onicegatheringstatechange = () => {
        if (!this.pc || this.isDestroyed) return;
        if (this.pc.iceGatheringState === 'complete' && this.iceGatheringTimeout) {
          clearTimeout(this.iceGatheringTimeout);
          this.iceGatheringTimeout = null;
        }
      };

      // Listen for ICE candidates and send to phone via Firestore (and optional REST broker)
      pc.onicecandidate = async (event) => {
        if (!event.candidate || this.isDestroyed || this.hasErrored) return;
        const cand = event.candidate;
        if (!cand.candidate) return;

        const candInit: RTCIceCandidateInit = {
          candidate: cand.candidate,
          sdpMid: cand.sdpMid,
          sdpMLineIndex: cand.sdpMLineIndex,
        };

        if (this.vaultId && db) {
          try {
            await addDoc(collection(db, 'vaults', this.vaultId, 'requests', this.requestId, 'callerCandidates'), {
              candidate: cand.candidate,
              sdpMid: cand.sdpMid,
              sdpMLineIndex: cand.sdpMLineIndex,
              createdAt: Date.now(),
            });
          } catch (e) {
            if (!this.isDestroyed) {
              console.warn('[WebRTC] Failed to save caller candidate to Firestore:', e);
            }
          }
        }
        if (this.backendUrl && !this.isDestroyed) {
          this.sendSignalingMessage('candidate', candInit).catch(() => {});
        }
      };

      pc.oniceconnectionstatechange = () => {
        if (!this.pc || this.isDestroyed || this.isCompleted || this.hasErrored) return;
        const state = this.pc.iceConnectionState;
        console.log(`[WebRTC] ICE connection state: ${state}`);
        if (state === 'connected' || state === 'completed') {
          this.clearDisconnectTimer();
        } else if (state === 'disconnected') {
          this.scheduleDisconnectFailure('WebRTC ICE connection disconnected and did not recover.');
        } else if (state === 'failed') {
          this.clearDisconnectTimer();
          this.emitError(new Error('WebRTC ICE negotiation failed. Check device network.'));
        }
      };

      pc.onconnectionstatechange = async () => {
        if (!this.pc || this.isDestroyed || this.isCompleted || this.hasErrored) return;
        const state = this.pc.connectionState;
        console.log(`[WebRTC] Connection state: ${state}`);

        if (state === 'connected') {
          this.clearDisconnectTimer();
          let connectionType = 'Direct P2P';
          try {
            const stats = await this.pc.getStats();
            if (this.isDestroyed || this.isCompleted || this.hasErrored) return;
            stats.forEach((report) => {
              if (report.type === 'candidate-pair' && report.state === 'succeeded' && (report.selected || report.nominated)) {
                const localCand = stats.get(report.localCandidateId);
                const remoteCand = stats.get(report.remoteCandidateId);
                const localType = localCand?.candidateType || 'unknown';
                const remoteType = remoteCand?.candidateType || 'unknown';
                console.log(
                  `[WebRTC] Active ICE Pair: Local=${localType} (${localCand?.ip || localCand?.address}:${localCand?.port}) <--> Remote=${remoteType} (${remoteCand?.ip || remoteCand?.address}:${remoteCand?.port})`
                );
                if (localType === 'host' && remoteType === 'host') {
                  connectionType = 'Ultra-Fast Direct LAN';
                } else if (localType === 'srflx' || remoteType === 'srflx') {
                  connectionType = 'Router NAT Hairpin';
                }
              }
            });
          } catch (e) {
            console.warn('[WebRTC] Stats inspection error:', e);
          }

          // Never jump progress backward if streaming has already begun
          if (this.bytesReceived === 0 && !this.isCompleted && !this.isDestroyed && !this.hasErrored) {
            this.updateProgress(25, `${connectionType} connection established!`);
          }
        } else if (state === 'disconnected') {
          this.scheduleDisconnectFailure('WebRTC direct P2P connection dropped.');
        } else if (state === 'failed') {
          this.clearDisconnectTimer();
          this.emitError(new Error('WebRTC direct P2P connection failed. Check device network.'));
        }
      };

      // Set up DataChannel
      this.dataChannel = pc.createDataChannel('lazyvault-transfer', {
        ordered: true,
      });
      this.setupDataChannel(this.dataChannel);

      // Create & apply Offer
      const offer = await pc.createOffer();
      if (this.isDestroyed || this.hasErrored) return;
      await pc.setLocalDescription(offer);
      if (this.isDestroyed || this.hasErrored) return;

      // Serverless Signaling via Firestore
      if (this.vaultId && db) {
        await setDoc(
          doc(db, 'vaults', this.vaultId, 'requests', this.requestId),
          {
            offer: {
              sdp: offer.sdp,
              type: offer.type,
            },
            supportedTransports: ['webrtc', 'relay'],
            updatedAt: Date.now(),
          },
          { merge: true }
        );

        if (this.isDestroyed || this.hasErrored) return;
        this.updateProgress(0, 'Offer created. Awaiting mobile peer authorization...');

        // Listen for phone's WebRTC Answer
        const reqDocUnsub = onSnapshot(
          doc(db, 'vaults', this.vaultId, 'requests', this.requestId),
          async (snap) => {
            if (this.isDestroyed || this.hasErrored || !this.pc) return;
            if (!snap.exists()) return;
            const data = snap.data();
            if (data.answer && !this.isRemoteDescriptionSet && !this.isSettingRemoteDescription) {
              console.log('[WebRTC] Received remote answer from Android via Firestore');
              await this.applyRemoteAnswer(data.answer, 'Establishing P2P hole punch...');
            }
          },
          (err) => {
            if (!this.isDestroyed) {
              console.warn('[WebRTC] Firestore answer listener error:', err);
            }
          }
        );
        this.firestoreUnsubs.push(reqDocUnsub);

        // Listen for phone's ICE Candidates (calleeCandidates)
        const calleeCandidatesUnsub = onSnapshot(
          collection(db, 'vaults', this.vaultId, 'requests', this.requestId, 'calleeCandidates'),
          async (snapshot) => {
            if (this.isDestroyed || this.hasErrored || !this.pc) return;
            for (const change of snapshot.docChanges()) {
              if (change.type === 'added') {
                const candData = change.doc.data();
                if (candData?.candidate) {
                  await this.enqueueOrAddCandidate({
                    candidate: candData.candidate,
                    sdpMid: candData.sdpMid,
                    sdpMLineIndex: candData.sdpMLineIndex,
                  });
                }
              }
            }
          },
          (err) => {
            if (!this.isDestroyed) {
              console.warn('[WebRTC] Firestore calleeCandidates listener error:', err);
            }
          }
        );
        this.firestoreUnsubs.push(calleeCandidatesUnsub);
      }

      // REST broker fallback if configured
      if (this.backendUrl && !this.isDestroyed && !this.hasErrored) {
        this.sendSignalingMessage('offer', {
          sdp: offer.sdp,
          type: offer.type,
        }).catch(() => {});
        this.listenToSignalingSSE();
      }
    } catch (err: any) {
      if (this.isDestroyed) return;
      console.error('[WebRTC] Start error:', err);
      this.emitError(err instanceof Error ? err : new Error(String(err)));
    }
  }

  private async applyRemoteAnswer(answer: RTCSessionDescriptionInit, statusMessage: string): Promise<void> {
    if (
      this.isDestroyed ||
      this.hasErrored ||
      !this.pc ||
      this.isRemoteDescriptionSet ||
      this.isSettingRemoteDescription
    ) {
      return;
    }
    if (!answer?.sdp || !answer?.type) {
      console.warn('[WebRTC] Ignoring malformed remote answer:', answer);
      return;
    }

    this.isSettingRemoteDescription = true;
    try {
      const remoteDesc = new RTCSessionDescription(answer);
      await this.pc.setRemoteDescription(remoteDesc);
      if (this.isDestroyed || this.hasErrored || !this.pc) return;
      this.isRemoteDescriptionSet = true;
      if (this.bytesReceived === 0) {
        this.updateProgress(15, `Remote answer received. ${statusMessage}`);
      }

      // Drain queued ICE candidates safely in order
      while (this.queuedCandidates.length > 0 && !this.isDestroyed && !this.hasErrored && this.pc) {
        const nextCand = this.queuedCandidates.shift();
        if (nextCand) {
          await this.addIceCandidateSafe(nextCand);
        }
      }
    } catch (e) {
      if (!this.isDestroyed) {
        console.error('[WebRTC] Failed setting remote description:', e);
      }
    } finally {
      this.isSettingRemoteDescription = false;
    }
  }

  private async enqueueOrAddCandidate(candInit: RTCIceCandidateInit): Promise<void> {
    if (this.isDestroyed || this.hasErrored || !this.pc) return;
    if (!candInit || typeof candInit.candidate !== 'string' || candInit.candidate.length === 0) return;

    const dedupeKey = `${candInit.sdpMid ?? ''}|${candInit.sdpMLineIndex ?? ''}|${candInit.candidate}`;
    if (this.seenCandidates.has(dedupeKey)) return;
    this.seenCandidates.add(dedupeKey);

    if (this.isRemoteDescriptionSet && !this.isSettingRemoteDescription) {
      await this.addIceCandidateSafe(candInit);
    } else {
      this.queuedCandidates.push(candInit);
    }
  }

  private async addIceCandidateSafe(candInit: RTCIceCandidateInit): Promise<void> {
    if (this.isDestroyed || this.hasErrored || !this.pc) return;
    if (this.pc.signalingState === 'closed' || !this.pc.remoteDescription) return;
    try {
      await this.pc.addIceCandidate(new RTCIceCandidate(candInit));
    } catch (e) {
      if (!this.isDestroyed) {
        console.warn('[WebRTC] Failed to add ICE candidate:', e);
      }
    }
  }

  private scheduleDisconnectFailure(message: string): void {
    if (this.disconnectTimeout || this.isDestroyed || this.isCompleted || this.hasErrored) return;
    this.disconnectTimeout = setTimeout(() => {
      this.disconnectTimeout = null;
      if (this.isDestroyed || this.isCompleted || this.hasErrored || !this.pc) return;
      const iceState = this.pc.iceConnectionState;
      const connState = this.pc.connectionState;
      if (iceState === 'disconnected' || iceState === 'failed' || connState === 'disconnected' || connState === 'failed') {
        this.emitError(new Error(message));
      }
    }, this.DISCONNECT_GRACE_MS);
  }

  private clearDisconnectTimer(): void {
    if (this.disconnectTimeout) {
      clearTimeout(this.disconnectTimeout);
      this.disconnectTimeout = null;
    }
  }

  private setupDataChannel(channel: RTCDataChannel): void {
    channel.binaryType = 'arraybuffer';

    channel.onopen = () => {
      if (this.isDestroyed || this.hasErrored) {
        try {
          channel.close();
        } catch {}
        return;
      }
      console.log('[WebRTC] DataChannel OPENED!');
      this.clearDisconnectTimer();
      this.startTime = Date.now();
      this.lastSpeedSampleTime = this.startTime;
      this.lastSpeedSampleBytes = 0;
      this.smoothedSpeedMBps = 0;
      this.updateProgress(0, 'Direct P2P DataChannel open. Streaming chunks...');
    };

    channel.onmessage = (event) => {
      if (this.isDestroyed || this.isCompleted || this.hasErrored) return;
      const rawData = event.data;

      // Preserve strict FIFO ordering if a browser ever delivers a Blob asynchronously
      if (this.messageChain || rawData instanceof Blob) {
        const base = this.messageChain ?? Promise.resolve();
        const next = base
          .then(async () => {
            if (this.isDestroyed || this.isCompleted || this.hasErrored) return;
            const resolved = rawData instanceof Blob ? await rawData.arrayBuffer() : rawData;
            await this.processMessage(resolved);
          })
          .catch((err) => {
            if (!this.isDestroyed && !this.isCompleted && !this.hasErrored) {
              console.warn('[WebRTC] Message processing error:', err);
            }
          });
        this.messageChain = next.finally(() => {
          if (this.messageChain === next) {
            this.messageChain = null;
          }
        });
        return;
      }

      void this.processMessage(rawData);
    };

    channel.onerror = (err: any) => {
      if (this.isDestroyed || this.isCompleted || this.hasErrored) return;
      console.warn('[WebRTC] DataChannel warning/error event:', err);
      if (channel.readyState === 'closed' || channel.readyState === 'closing') {
        let detail = 'DataChannel closed unexpectedly';
        try {
          if (err && typeof err.message === 'string') {
            detail = err.message;
          } else if (err && err.error && typeof err.error.message === 'string') {
            detail = err.error.message;
          }
        } catch {
          // Firefox Restricted XPCOM RTCError object
        }
        this.emitError(new Error(`DataChannel closed: ${detail}`));
      }
    };

    channel.onclose = () => {
      console.log('[WebRTC] DataChannel closed');
      if (this.isDestroyed || this.isCompleted || this.hasErrored) return;
      if (this.closeGraceTimeout) return;

      // Allow brief grace window for any queued Blob/EOF/completion processing to land
      this.closeGraceTimeout = setTimeout(async () => {
        this.closeGraceTimeout = null;
        if (this.messageChain) {
          await this.messageChain;
        }
        if (this.isDestroyed || this.isCompleted || this.hasErrored) return;
        if (this.hasExplicitEof || (this.totalSize > 0 && this.bytesReceived >= this.totalSize)) {
          void this.handleTransferCompletion(undefined, false);
          return;
        }
        const detail =
          this.bytesReceived > 0
            ? `DataChannel disconnected mid-transfer (${(this.bytesReceived / (1024 * 1024)).toFixed(2)} MB received).`
            : 'DataChannel closed before transfer started.';
        this.emitError(new Error(detail));
      }, this.CLOSE_GRACE_MS);
    };
  }

  private async processMessage(data: unknown): Promise<void> {
    if (this.isDestroyed || this.isCompleted || this.hasErrored) return;

    // Check if message is a JSON control signal (e.g. EOF or ERROR)
    if (typeof data === 'string') {
      try {
        const control = JSON.parse(data);
        if (control && control.type === 'EOF') {
          this.hasExplicitEof = true;
          if (this.completionTimeout) {
            clearTimeout(this.completionTimeout);
            this.completionTimeout = null;
          }
          if (typeof control.totalBytes === 'number' && Number.isFinite(control.totalBytes) && control.totalBytes >= 0) {
            if (!this.totalSize || this.totalSize === 0) {
              this.totalSize = control.totalBytes;
            }
          }
          await this.handleTransferCompletion(
            typeof control.sha256 === 'string' ? control.sha256 : undefined,
            true
          );
          return;
        } else if (control && control.type === 'ERROR') {
          console.error('[WebRTC] Received remote error:', control.error);
          this.emitError(new Error(control.error || 'Transfer failed on device'));
          return;
        }
      } catch {
        // Ignore non-JSON string payload
      }
      return;
    }

    if (data instanceof ArrayBuffer) {
      const now = Date.now();
      if (this.startTime === 0) {
        this.startTime = now;
        this.lastSpeedSampleTime = now;
        this.lastSpeedSampleBytes = 0;
      }

      // Feed into streaming SHA-256 hasher on-the-fly
      this.streamingHasher.update(data);

      this.currentBatch.push(data);
      this.currentBatchBytes += data.byteLength;
      this.bytesReceived += data.byteLength;

      // Merge every 32MB into a native Blob to keep JS heap footprint near zero
      if (this.currentBatchBytes >= this.BATCH_SIZE_BYTES) {
        this.blobParts.push(new Blob(this.currentBatch));
        this.currentBatch = [];
        this.currentBatchBytes = 0;
      }

      const isAtTarget = this.totalSize > 0 && this.bytesReceived >= this.totalSize;
      if (now - this.lastProgressUpdate >= 150 || isAtTarget) {
        this.lastProgressUpdate = now;

        // Smooth windowed EMA speed (avoids wild spikes on byte 1 or NaN/Infinity)
        const sampleElapsedSec = (now - this.lastSpeedSampleTime) / 1000;
        if (sampleElapsedSec >= 0.1) {
          const deltaBytes = this.bytesReceived - this.lastSpeedSampleBytes;
          const instantMBps = deltaBytes / (1024 * 1024) / sampleElapsedSec;
          if (Number.isFinite(instantMBps) && instantMBps >= 0) {
            this.smoothedSpeedMBps =
              this.smoothedSpeedMBps === 0
                ? instantMBps
                : this.SPEED_EMA_ALPHA * instantMBps + (1 - this.SPEED_EMA_ALPHA) * this.smoothedSpeedMBps;
          }
          this.lastSpeedSampleTime = now;
          this.lastSpeedSampleBytes = this.bytesReceived;
        }

        const totalElapsedSec = Math.max(0.25, (now - this.startTime) / 1000);
        const avgMBps = this.bytesReceived / (1024 * 1024) / totalElapsedSec;
        const speedMBps =
          this.smoothedSpeedMBps > 0
            ? this.smoothedSpeedMBps
            : Number.isFinite(avgMBps) && avgMBps >= 0
            ? avgMBps
            : 0;

        // Cap streaming percentage at 99 until EOF + SHA-256 verification completes
        const percent =
          this.totalSize > 0 ? Math.min(99, Math.round((this.bytesReceived / this.totalSize) * 100)) : 50;

        const remainingBytes = this.totalSize > this.bytesReceived ? this.totalSize - this.bytesReceived : 0;
        const etaStr =
          remainingBytes > 0 && speedMBps > 0.01
            ? formatEta(remainingBytes / (1024 * 1024) / speedMBps)
            : '';

        const statusDetail = etaStr
          ? `Streaming P2P: ${(this.bytesReceived / (1024 * 1024)).toFixed(2)} MB (${speedMBps.toFixed(2)} MB/s • ${etaStr})`
          : `Streaming P2P: ${(this.bytesReceived / (1024 * 1024)).toFixed(2)} MB (${speedMBps.toFixed(2)} MB/s)`;

        this.updateProgress(percent, statusDetail, speedMBps);
      }

      // Auto EOF fallback if sender omits explicit EOF after sending exact totalSize
      if (isAtTarget && !this.completionTimeout) {
        this.completionTimeout = setTimeout(() => {
          this.completionTimeout = null;
          if (!this.isCompleted && !this.isDestroyed && !this.hasErrored) {
            if (this.blobParts.length > 0 || this.currentBatch.length > 0) {
              void this.handleTransferCompletion(undefined, false);
            }
          }
        }, this.AUTO_EOF_DEBOUNCE_MS);
      }
    }
  }

  private async handleTransferCompletion(reportedSha?: string, explicitEof = false): Promise<void> {
    if (this.isCompleted || this.isDestroyed || this.hasErrored) return;

    const isZeroByteExpected = explicitEof && this.totalSize === 0 && this.bytesReceived === 0;
    const hasData = this.blobParts.length > 0 || this.currentBatch.length > 0;
    if (!hasData && !isZeroByteExpected) return;

    // Detect truncated stream before hashing
    if (this.totalSize > 0 && this.bytesReceived !== this.totalSize) {
      this.emitError(
        new Error(`Incomplete transfer: received ${this.bytesReceived} of ${this.totalSize} bytes before EOF.`)
      );
      return;
    }

    this.isCompleted = true;
    this.clearTimers();

    this.updateProgress(100, 'Verifying cryptographic SHA-256 integrity...');

    // Flush any remaining chunks into blobParts
    if (this.currentBatch.length > 0) {
      this.blobParts.push(new Blob(this.currentBatch));
      this.currentBatch = [];
      this.currentBatchBytes = 0;
    }

    const blob = new Blob(this.blobParts, { type: 'application/octet-stream' });
    this.blobParts = []; // Free memory reference early

    // Finalize computed SHA-256 from the progressive streaming hasher
    const computedSha256 = this.streamingHasher.digest().toLowerCase();
    const normalizedReported = (reportedSha || '').toLowerCase().trim();

    console.log(`[WebRTC] Computed SHA-256: ${computedSha256}`);
    if (this.expectedSha256) {
      console.log(`[WebRTC] Expected SHA-256: ${this.expectedSha256}`);
    }
    if (normalizedReported) {
      console.log(`[WebRTC] Reported SHA-256: ${normalizedReported}`);
    }

    // Cryptographic verification against catalog expected hash AND device reported hash
    if (this.expectedSha256 && computedSha256 !== this.expectedSha256) {
      this.emitError(
        new Error(`Integrity check failed! Expected ${this.expectedSha256}, got ${computedSha256}`),
        true
      );
      return;
    }
    if (normalizedReported && computedSha256 !== normalizedReported) {
      this.emitError(
        new Error(`Integrity check failed! Device reported ${normalizedReported}, got ${computedSha256}`),
        true
      );
      return;
    }

    // Trigger automatic browser download only after integrity passes
    this.triggerDownload(blob, this.filename);

    // Notify UI immediately once verified download begins
    if (!this.isDestroyed) {
      this.onCompleteCb?.(blob, computedSha256);
    }

    // Best-effort Firestore status sync
    if (this.vaultId && db) {
      try {
        await setDoc(
          doc(db, 'vaults', this.vaultId, 'requests', this.requestId),
          {
            status: 'COMPLETED',
            completedAt: Date.now(),
          },
          { merge: true }
        );
      } catch (e) {
        console.warn('Failed to update status to COMPLETED in Firestore', e);
      }
    }

    this.close();
  }

  private emitError(error: Error, allowAfterCompletionFlag = false): void {
    if (this.isDestroyed || this.hasErrored) return;
    if (this.isCompleted && !allowAfterCompletionFlag) return;
    this.hasErrored = true;
    const cb = this.onErrorCb;
    this.close();
    cb?.(error);
  }

  private triggerDownload(blob: Blob, filename: string): void {
    try {
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = filename || 'download';
      document.body.appendChild(a);
      a.click();
      setTimeout(() => {
        try {
          if (document.body.contains(a)) {
            document.body.removeChild(a);
          }
        } catch {}
      }, 1000);
      setTimeout(() => {
        try {
          URL.revokeObjectURL(url);
        } catch {}
      }, this.OBJECT_URL_REVOKE_MS);
    } catch (e) {
      console.error('[WebRTC] Download trigger error:', e);
    }
  }

  private async sendSignalingMessage(type: string, payload: unknown): Promise<void> {
    if (!this.backendUrl || this.isDestroyed) return;
    try {
      const res = await fetch(`${this.backendUrl}/api/v1/signaling/${this.requestId}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        signal: this.abortController?.signal,
        body: JSON.stringify({
          sender: 'client',
          type,
          payload,
        }),
      });
      if (!res.ok) {
        console.warn(`[WebRTC] Signaling POST (${type}) returned HTTP ${res.status}`);
      }
    } catch (e: any) {
      if (e?.name !== 'AbortError' && !this.isDestroyed) {
        console.warn('[WebRTC] Signaling send error:', e);
      }
    }
  }

  private listenToSignalingSSE(): void {
    if (!this.backendUrl || this.isDestroyed) return;
    const sseUrl = `${this.backendUrl}/api/v1/signaling/${this.requestId}/events?peer=client`;
    const sse = new EventSource(sseUrl);
    this.sseSource = sse;

    sse.onmessage = async (event) => {
      if (this.isDestroyed || this.hasErrored || !this.pc) return;

      try {
        const msg = JSON.parse(event.data);
        if (!msg || typeof msg !== 'object' || msg.sender !== 'device') return;

        if (msg.type === 'answer' && !this.isRemoteDescriptionSet && !this.isSettingRemoteDescription) {
          console.log('[WebRTC] Received remote answer from device via SSE');
          await this.applyRemoteAnswer(msg.payload, 'Establishing P2P hole punch...');
        } else if (msg.type === 'candidate' && msg.payload) {
          await this.enqueueOrAddCandidate(msg.payload);
        }
      } catch (err) {
        if (!this.isDestroyed) {
          console.error('[WebRTC] Error processing signaling message:', err);
        }
      }
    };

    sse.onerror = () => {
      if (this.isDestroyed && this.sseSource === sse) {
        try {
          sse.close();
        } catch {}
        this.sseSource = null;
      }
    };
  }

  private updateProgress(percent: number, statusText: string, speedMBps = 0): void {
    if (this.isDestroyed) return;
    const safeSpeed = Number.isFinite(speedMBps) && speedMBps >= 0 ? speedMBps : 0;
    this.onProgressCb?.({
      bytesReceived: this.bytesReceived,
      totalBytes: this.totalSize,
      progressPercent: Math.max(0, Math.min(100, percent)),
      speedMBps: safeSpeed,
      speedMbps: safeSpeed * 8,
      statusText,
    });
  }

  private clearTimers(): void {
    if (this.completionTimeout) {
      clearTimeout(this.completionTimeout);
      this.completionTimeout = null;
    }
    if (this.closeGraceTimeout) {
      clearTimeout(this.closeGraceTimeout);
      this.closeGraceTimeout = null;
    }
    if (this.disconnectTimeout) {
      clearTimeout(this.disconnectTimeout);
      this.disconnectTimeout = null;
    }
    if (this.iceGatheringTimeout) {
      clearTimeout(this.iceGatheringTimeout);
      this.iceGatheringTimeout = null;
    }
  }

  public close(): void {
    this.isDestroyed = true;
    this.clearTimers();
    if (this.abortController) {
      this.abortController.abort();
      this.abortController = null;
    }
    for (const unsub of this.firestoreUnsubs) {
      try {
        unsub();
      } catch {}
    }
    this.firestoreUnsubs = [];
    if (this.sseSource) {
      this.sseSource.onmessage = null;
      this.sseSource.onerror = null;
      try {
        this.sseSource.close();
      } catch {}
      this.sseSource = null;
    }
    if (this.dataChannel) {
      this.dataChannel.onopen = null;
      this.dataChannel.onmessage = null;
      this.dataChannel.onerror = null;
      this.dataChannel.onclose = null;
      try {
        this.dataChannel.close();
      } catch {}
      this.dataChannel = null;
    }
    if (this.pc) {
      this.pc.onicecandidate = null;
      this.pc.oniceconnectionstatechange = null;
      this.pc.onicegatheringstatechange = null;
      this.pc.onconnectionstatechange = null;
      try {
        this.pc.close();
      } catch {}
      this.pc = null;
    }
    this.blobParts = [];
    this.currentBatch = [];
    this.currentBatchBytes = 0;
    this.queuedCandidates = [];
    this.seenCandidates.clear();
    this.messageChain = null;
    this.onProgressCb = undefined;
    this.onCompleteCb = undefined;
    this.onErrorCb = undefined;
  }
}

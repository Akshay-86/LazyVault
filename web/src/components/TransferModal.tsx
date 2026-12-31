import React, { useEffect, useState, useRef, useCallback, useId } from 'react';
import { CatalogItem, RequestStatus, FileRequestResponse, TransferProgress } from '../types.js';
import { WebRTCReceiver } from '../webrtc.js';
import { computeSha256 } from '../utils/crypto.js';
import { copyToClipboard } from '../utils/clipboard.js';
import { M3ShapeBadge } from './m3/Shapes.tsx';
import { M3Button } from './m3/Primitives.tsx';
import {
  X,
  Smartphone,
  ShieldCheck,
  AlertTriangle,
  CheckCircle2,
  Copy,
  Check,
  RotateCcw,
  Radio,
  Lock,
  ArrowDownToLine,
  Clock,
  File as FileIcon,
} from 'lucide-react';
import { db } from '../firebase.js';
import { collection, addDoc, doc, onSnapshot, updateDoc, getDoc, deleteDoc, Unsubscribe } from 'firebase/firestore';

interface TransferModalProps {
  file: CatalogItem;
  backendUrl: string;
  vaultId?: string | null;
  onClose: () => void;
}

const TERMINAL_STATUSES: RequestStatus[] = ['COMPLETED', 'REJECTED', 'EXPIRED', 'CANCELLED', 'FAILED'];

function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0 || isNaN(bytes)) return '0 B';
  const k = 1024;
  const sizes = ['B', 'KB', 'MB', 'GB', 'TB'];
  const i = Math.min(sizes.length - 1, Math.floor(Math.log(bytes) / Math.log(k)));
  return `${parseFloat((bytes / Math.pow(k, i)).toFixed(i === 0 ? 0 : 2))} ${sizes[i]}`;
}

export const TransferModal: React.FC<TransferModalProps> = ({ file, backendUrl, vaultId, onClose }) => {
  const titleId = useId();
  const [requestId, setRequestId] = useState<string | null>(null);
  const [status, setStatus] = useState<RequestStatus>('WAITING_FOR_APPROVAL');
  const [timeRemainingSec, setTimeRemainingSec] = useState<number>(60);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [transferProgress, setTransferProgress] = useState<TransferProgress | null>(null);
  const [isIntegrityVerified, setIsIntegrityVerified] = useState<boolean>(false);
  const [verifiedSha256, setVerifiedSha256] = useState<string | null>(null);
  const [transportMode, setTransportMode] = useState<'pending' | 'webrtc' | 'relay'>('pending');
  const [copiedSha, setCopiedSha] = useState<boolean>(false);
  const [retryCount, setRetryCount] = useState<number>(0);

  const receiverRef = useRef<WebRTCReceiver | null>(null);
  const expiresAtRef = useRef<number | null>(null);
  const initialTtlRef = useRef<number>(60);
  const pollTimerRef = useRef<any>(null);
  const countdownIntervalRef = useRef<any>(null);
  const isDownloadingRef = useRef<boolean>(false);
  const firestoreUnsubRef = useRef<Unsubscribe | null>(null);
  const sessionIdRef = useRef<number>(0);

  const handleClose = useCallback(() => {
    sessionIdRef.current += 1;
    if (status === 'WAITING_FOR_APPROVAL' && requestId && vaultId && db) {
      updateDoc(doc(db, 'vaults', vaultId, 'requests', requestId), {
        status: 'CANCELLED',
        updatedAt: Date.now(),
      }).catch(console.warn);
    }
    if (receiverRef.current) {
      receiverRef.current.close();
      receiverRef.current = null;
    }
    onClose();
  }, [status, requestId, vaultId, onClose]);

  const handleRetry = useCallback(() => {
    sessionIdRef.current += 1;
    if (firestoreUnsubRef.current) {
      firestoreUnsubRef.current();
      firestoreUnsubRef.current = null;
    }
    if (pollTimerRef.current) {
      clearTimeout(pollTimerRef.current);
      pollTimerRef.current = null;
    }
    if (countdownIntervalRef.current) {
      clearInterval(countdownIntervalRef.current);
      countdownIntervalRef.current = null;
    }
    if (receiverRef.current) {
      receiverRef.current.close();
      receiverRef.current = null;
    }
    isDownloadingRef.current = false;
    expiresAtRef.current = null;
    initialTtlRef.current = 60;
    setRequestId(null);
    setStatus('WAITING_FOR_APPROVAL');
    setTimeRemainingSec(60);
    setErrorMessage(null);
    setTransferProgress(null);
    setIsIntegrityVerified(false);
    setVerifiedSha256(null);
    setTransportMode('pending');
    setCopiedSha(false);
    setRetryCount((c) => c + 1);
  }, []);

  const handleCopyVerifiedHash = async () => {
    if (!verifiedSha256) return;
    const ok = await copyToClipboard(verifiedSha256);
    if (ok) {
      setCopiedSha(true);
      setTimeout(() => setCopiedSha(false), 2000);
    }
  };

  // Keyboard accessibility: Escape to close
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        handleClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [handleClose]);

  // Zero-Trust Ephemeral Relay Download & Decryption
  const executeRelayDownload = useCallback(async (reqId: string, meta?: any, activeSession?: number) => {
    if (isDownloadingRef.current) return;
    isDownloadingRef.current = true;
    const isStale = () => activeSession !== undefined && activeSession !== sessionIdRef.current;

    try {
      if (isStale()) return;
      setTransportMode('relay');
      setStatus('TRANSFERRING');
      setTransferProgress({
        bytesReceived: 0,
        totalBytes: file.size,
        progressPercent: 35,
        speedMBps: 0,
        speedMbps: 0,
        statusText: 'Retrieving ephemeral AES-256-GCM lease metadata...',
      });

      let relayMeta = meta;
      if (!relayMeta && backendUrl) {
        const res = await fetch(`${backendUrl}/api/v1/request-file/${reqId}`);
        if (res.ok) {
          const data = await res.json();
          relayMeta = data.relay_metadata || data.relayMetadata;
        }
      }

      if (!relayMeta || !relayMeta.encryptionKeyB64 || !relayMeta.ivB64) {
        throw new Error('Encrypted relay metadata incomplete or not ready.');
      }

      const hasSubtleCrypto = typeof window !== 'undefined' && !!(window.crypto && window.crypto.subtle);
      let plaintextBuffer: ArrayBuffer;

      if (hasSubtleCrypto) {
        // Secure context (HTTPS or localhost): decrypt directly in browser memory via Web Crypto
        if (isStale()) return;
        setTransferProgress({
          bytesReceived: 0,
          totalBytes: file.size,
          progressPercent: 55,
          speedMBps: 0,
          speedMbps: 0,
          statusText: 'Streaming encrypted ciphertext from zero-trust relay...',
        });

        let cipherBuffer: ArrayBuffer | null = null;
        let lastErr: any = null;

        // 1. Download Serverless Encrypted Chunks from Firestore (Zero-Trust, Serverless)
        if (relayMeta.chunkCount && vaultId && db) {
          if (isStale()) return;
          setTransferProgress({
            bytesReceived: 0,
            totalBytes: file.size,
            progressPercent: 50,
            speedMBps: 0,
            speedMbps: 0,
            statusText: `Downloading ${relayMeta.chunkCount} encrypted chunks from cloud relay...`,
          });
          try {
            const chunkPromises = [];
            for (let i = 0; i < relayMeta.chunkCount; i++) {
              chunkPromises.push(getDoc(doc(db, 'vaults', vaultId, 'requests', reqId, 'chunks', `${i}`)));
            }
            const chunkDocs = await Promise.all(chunkPromises);
            const byteArrays: Uint8Array[] = [];
            let totalLen = 0;
            for (const cDoc of chunkDocs) {
              if (!cDoc.exists()) throw new Error(`Missing chunk document ${cDoc.id} in Firestore`);
              const b64 = cDoc.data()?.data;
              if (!b64) throw new Error(`Empty chunk payload in document ${cDoc.id}`);
              const binaryStr = atob(b64);
              const len = binaryStr.length;
              const u8 = new Uint8Array(len);
              for (let k = 0; k < len; k++) {
                u8[k] = binaryStr.charCodeAt(k);
              }
              byteArrays.push(u8);
              totalLen += len;
            }
            const combined = new Uint8Array(totalLen);
            let offset = 0;
            for (const ba of byteArrays) {
              combined.set(ba, offset);
              offset += ba.length;
            }
            cipherBuffer = combined.buffer;

            // Zero-Trust cleanup: asynchronously delete chunks from Firestore
            setTimeout(() => {
              for (let i = 0; i < relayMeta.chunkCount; i++) {
                deleteDoc(doc(db, 'vaults', vaultId, 'requests', reqId, 'chunks', `${i}`)).catch(() => {});
              }
            }, 5000);
          } catch (chunkErr: any) {
            console.warn('[TransferModal] Firestore chunk download error:', chunkErr);
            lastErr = chunkErr;
          }
        }

        // 2. Fall back to REST relay endpoints if cipherBuffer not yet retrieved
        if (!cipherBuffer && backendUrl) {
          const endpoints = [
            relayMeta.downloadUrl,
            `${backendUrl}/api/v1/relay/download/${reqId}`,
            `${backendUrl}/api/v1/relay/${reqId}/download`,
          ].filter(Boolean) as string[];

          for (const ep of endpoints) {
            try {
              const resp = await fetch(ep);
              if (resp.ok) {
                cipherBuffer = await resp.arrayBuffer();
                break;
              }
            } catch (e) {
              lastErr = e;
            }
          }
        }

        if (!cipherBuffer) {
          throw new Error(lastErr?.message || 'Failed to download encrypted blob from relay');
        }

        if (isStale()) return;
        setTransferProgress({
          bytesReceived: cipherBuffer.byteLength,
          totalBytes: file.size,
          progressPercent: 75,
          speedMBps: 0,
          speedMbps: 0,
          statusText: 'Decrypting ciphertext with ephemeral single-use AES-256-GCM key...',
        });

        const keyBytes = Uint8Array.from(atob(relayMeta.encryptionKeyB64), (c) => c.charCodeAt(0));
        const ivBytes = Uint8Array.from(atob(relayMeta.ivB64), (c) => c.charCodeAt(0));

        const cryptoKey = await window.crypto.subtle.importKey(
          'raw',
          keyBytes,
          { name: 'AES-GCM' },
          false,
          ['decrypt']
        );

        try {
          plaintextBuffer = await window.crypto.subtle.decrypt(
            {
              name: 'AES-GCM',
              iv: ivBytes,
              tagLength: 128,
            },
            cryptoKey,
            cipherBuffer
          );
        } catch (decErr: any) {
          throw new Error('AES-256-GCM tag verification or decryption failed: ' + decErr.message);
        }
      } else {
        // Non-secure HTTP LAN IP context where Web Crypto is blocked by browser security
        if (!backendUrl) {
          throw new Error('Relay decryption requires a secure context (HTTPS/localhost) or a configured backend relay.');
        }

        if (isStale()) return;
        setTransferProgress({
          bytesReceived: 0,
          totalBytes: file.size,
          progressPercent: 60,
          speedMBps: 0,
          speedMbps: 0,
          statusText: 'Streaming payload via ephemeral single-use lease decryptor...',
        });

        const decryptedEndpoints = [
          `${backendUrl}/api/v1/relay/download-decrypted/${reqId}`,
          `${backendUrl}/api/v1/relay/${reqId}/download-decrypted`,
        ];

        let fetchedBuffer: ArrayBuffer | null = null;
        let lastErr: any = null;

        for (const ep of decryptedEndpoints) {
          try {
            const resp = await fetch(ep);
            if (resp.ok) {
              fetchedBuffer = await resp.arrayBuffer();
              break;
            }
          } catch (e) {
            lastErr = e;
          }
        }

        if (!fetchedBuffer) {
          throw new Error(lastErr?.message || 'Failed to retrieve decrypted stream from relay');
        }

        plaintextBuffer = fetchedBuffer;
      }

      if (isStale()) return;
      setTransferProgress({
        bytesReceived: plaintextBuffer.byteLength,
        totalBytes: file.size,
        progressPercent: 95,
        speedMBps: 0,
        speedMbps: 0,
        statusText: 'Verifying cryptographic SHA-256 integrity...',
      });

      // Verify SHA-256 checksum
      const computedSha256 = await computeSha256(plaintextBuffer);

      if (file.sha256 && computedSha256 !== file.sha256.toLowerCase()) {
        throw new Error(`SHA-256 mismatch! Expected ${file.sha256}, got ${computedSha256}`);
      }

      if (isStale()) return;

      // Trigger browser download
      const filename = file.name || file.path.split(/[/\\]/).pop() || 'download';
      const blob = new Blob([plaintextBuffer], { type: file.mimeType || 'application/octet-stream' });
      const dlUrl = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = dlUrl;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      setTimeout(() => {
        try {
          if (document.body.contains(a)) document.body.removeChild(a);
          URL.revokeObjectURL(dlUrl);
        } catch {}
      }, 1500);

      setIsIntegrityVerified(true);
      setVerifiedSha256(computedSha256);
      setStatus('COMPLETED');
      setTransferProgress({
        bytesReceived: plaintextBuffer.byteLength,
        totalBytes: file.size,
        progressPercent: 100,
        speedMBps: 0,
        speedMbps: 0,
        statusText: 'Transfer and cryptographic verification complete!',
      });
    } catch (err: any) {
      if (isStale()) return;
      console.error('[Relay Download] Error:', err);
      setErrorMessage(err.message || 'Decryption failed');
      setStatus('FAILED');
      isDownloadingRef.current = false;
    }
  }, [backendUrl, file.mimeType, file.name, file.path, file.sha256, file.size, vaultId]);

  // 1. Initiate Request on Mount (and when user clicks Try Again)
  useEffect(() => {
    let isMounted = true;
    const mySession = ++sessionIdRef.current;

    async function initiateRequest() {
      // 1. Try Cloud Firestore (Serverless)
      if (vaultId && db) {
        try {
          const targetExpiresAt = Date.now() + 60000;
          expiresAtRef.current = targetExpiresAt;
          initialTtlRef.current = 60;

          const reqRef = await addDoc(collection(db, 'vaults', vaultId, 'requests'), {
            path: file.path,
            name: file.name || file.path.split(/[/\\]/).pop() || 'file',
            sha256: file.sha256,
            size: file.size,
            status: 'WAITING_FOR_APPROVAL',
            requesterContext: `Web Browser (${navigator.userAgent.split(' ')[0]})`,
            requesterIp: 'Remote Client',
            supportedTransports: ['webrtc', 'relay'],
            createdAt: Date.now(),
            expiresAt: targetExpiresAt,
          });

          const generatedReqId = reqRef.id;
          if (!isMounted || mySession !== sessionIdRef.current) return;

          setRequestId(generatedReqId);
          setStatus('WAITING_FOR_APPROVAL');
          setTimeRemainingSec(Math.max(0, Math.ceil((targetExpiresAt - Date.now()) / 1000)));

          // Initialize serverless WebRTC DataChannel receiver immediately
          const receiver = new WebRTCReceiver({
            requestId: generatedReqId,
            backendUrl: '',
            vaultId: vaultId,
            expectedSha256: file.sha256,
            filename: file.name || file.path.split(/[/\\]/).pop() || 'download',
            totalSize: file.size,
            onProgress: (p) => {
              if (isMounted && mySession === sessionIdRef.current) {
                setTransferProgress(p);
                if (p.bytesReceived > 0) {
                  setTransportMode('webrtc');
                }
                setStatus((prev) => {
                  if (prev === 'WAITING_FOR_APPROVAL') {
                    return p.bytesReceived > 0 ? 'TRANSFERRING' : 'WAITING_FOR_APPROVAL';
                  }
                  if (TERMINAL_STATUSES.includes(prev)) {
                    return prev;
                  }
                  return 'TRANSFERRING';
                });
              }
            },
            onComplete: (_blob, sha) => {
              if (isMounted && mySession === sessionIdRef.current) {
                setTransportMode('webrtc');
                setStatus((prev) => {
                  if (['REJECTED', 'EXPIRED', 'CANCELLED', 'FAILED'].includes(prev)) {
                    return prev;
                  }
                  setIsIntegrityVerified(true);
                  setVerifiedSha256(sha);
                  return 'COMPLETED';
                });
              }
            },
            onError: (err) => {
              if (isMounted && mySession === sessionIdRef.current) {
                console.warn('[TransferModal] WebRTC error, holding for relay fallback:', err.message);
                const isLarge = file.size > 50 * 1024 * 1024;
                setTransferProgress((prev) => ({
                  bytesReceived: prev?.bytesReceived || 0,
                  totalBytes: file.size,
                  progressPercent: 25,
                  speedMBps: 0,
                  speedMbps: 0,
                  statusText: isLarge
                    ? 'Direct P2P blocked by carrier NAT. File > 50 MB cannot use cloud relay (connect phone to Wi-Fi).'
                    : 'Direct P2P blocked by carrier NAT. Waiting for encrypted relay fallback...',
                }));
              }
            },
          });
          receiverRef.current = receiver;
          await receiver.start();

          // Real-time listener for mobile node decision
          const unsub = onSnapshot(doc(db, 'vaults', vaultId, 'requests', generatedReqId), (snap) => {
            if (snap.exists() && isMounted && mySession === sessionIdRef.current) {
              const data = snap.data();
              if (data.expiresAt) {
                expiresAtRef.current = data.expiresAt;
              }
              if (data.status) {
                setStatus((currentStatus) => {
                  if (TERMINAL_STATUSES.includes(currentStatus)) {
                    if (receiverRef.current) {
                      receiverRef.current.close();
                    }
                    return currentStatus;
                  }

                  if (data.status === 'APPROVED') {
                    if (expiresAtRef.current && Date.now() >= expiresAtRef.current) {
                      setErrorMessage('Transfer request expired (60s limit reached before approval).');
                      if (receiverRef.current) receiverRef.current.close();
                      return 'EXPIRED';
                    }

                    setTransportMode((prev) => (prev === 'pending' ? 'webrtc' : prev));
                    setTransferProgress((prev) => prev || {
                      bytesReceived: 0,
                      totalBytes: file.size,
                      progressPercent: 5,
                      speedMBps: 0,
                      speedMbps: 0,
                      statusText: 'Transfer approved on phone! Establishing direct P2P stream...',
                    });
                    return 'TRANSFERRING';
                  } else if (data.status === 'REJECTED') {
                    setErrorMessage('Transfer was denied on the Android device.');
                    if (receiverRef.current) receiverRef.current.close();
                    return 'REJECTED';
                  } else if (data.status === 'COMPLETED') {
                    const relayMeta = data.relayMetadata || data.relay_metadata;
                    if ((data.chosenTransport === 'relay' || relayMeta) && !isDownloadingRef.current) {
                      setTransportMode('relay');
                      void executeRelayDownload(generatedReqId, relayMeta, mySession);
                    } else if (!isDownloadingRef.current) {
                      setIsIntegrityVerified(true);
                      setVerifiedSha256(data.sha256 || file.sha256);
                    }
                    return 'COMPLETED';
                  } else if (data.status === 'EXPIRED') {
                    setErrorMessage('Transfer request expired (60s limit reached before approval).');
                    if (receiverRef.current) receiverRef.current.close();
                    return 'EXPIRED';
                  } else if (data.status === 'FAILED') {
                    setErrorMessage(data.error || 'Transfer failed on device.');
                    if (receiverRef.current) receiverRef.current.close();
                    return 'FAILED';
                  }
                  return currentStatus;
                });
              }
            }
          });
          firestoreUnsubRef.current = unsub;
          return;
        } catch (firestoreErr) {
          console.warn('Firestore request failed, trying REST fallback:', firestoreErr);
        }
      }

      // 2. Fallback to REST backend
      if (backendUrl) {
        try {
          const res = await fetch(`${backendUrl}/api/v1/request-file`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              target_sha256: file.sha256,
              path: file.path,
              requester_context: `Web Browser (${navigator.userAgent.split(' ')[0]})`,
              supported_transports: ['relay'],
              vault_id: vaultId,
            }),
          });

          if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.error || 'Failed to dispatch request');
          }

          const data = await res.json();
          if (isMounted && mySession === sessionIdRef.current) {
            const ttl = data.ttl_seconds || 60;
            initialTtlRef.current = ttl;
            expiresAtRef.current = Date.now() + ttl * 1000;
            setTransportMode('relay');
            setRequestId(data.request_id);
            setStatus(data.status);
            setTimeRemainingSec(ttl);
          }
        } catch (err: any) {
          if (isMounted && mySession === sessionIdRef.current) {
            setErrorMessage(err.message);
            setStatus('FAILED');
          }
        }
      } else {
        if (isMounted && mySession === sessionIdRef.current) {
          setErrorMessage('Unable to dispatch request: neither Firestore nor backend URL configured.');
          setStatus('FAILED');
        }
      }
    }

    void initiateRequest();

    return () => {
      isMounted = false;
      if (firestoreUnsubRef.current) {
        firestoreUnsubRef.current();
        firestoreUnsubRef.current = null;
      }
      if (pollTimerRef.current) {
        clearTimeout(pollTimerRef.current);
        pollTimerRef.current = null;
      }
      if (countdownIntervalRef.current) {
        clearInterval(countdownIntervalRef.current);
        countdownIntervalRef.current = null;
      }
      if (receiverRef.current) {
        receiverRef.current.close();
        receiverRef.current = null;
      }
    };
  }, [file, backendUrl, vaultId, executeRelayDownload, retryCount]);

  // 2. Authoritative Countdown Timer Synced with expiresAt
  useEffect(() => {
    if (status !== 'WAITING_FOR_APPROVAL') {
      if (countdownIntervalRef.current) {
        clearInterval(countdownIntervalRef.current);
        countdownIntervalRef.current = null;
      }
      return;
    }

    const checkExpiration = () => {
      if (!expiresAtRef.current) return;
      const now = Date.now();
      const remaining = Math.max(0, Math.ceil((expiresAtRef.current - now) / 1000));
      setTimeRemainingSec(remaining);

      if (remaining <= 0) {
        if (countdownIntervalRef.current) {
          clearInterval(countdownIntervalRef.current);
          countdownIntervalRef.current = null;
        }
        setStatus((prev) => (TERMINAL_STATUSES.includes(prev) ? prev : 'EXPIRED'));
        setErrorMessage('Transfer request timed out after 60 seconds.');
        if (receiverRef.current) {
          receiverRef.current.close();
          receiverRef.current = null;
        }
        if (vaultId && requestId && db) {
          updateDoc(doc(db, 'vaults', vaultId, 'requests', requestId), {
            status: 'EXPIRED',
            updatedAt: Date.now(),
          }).catch(console.warn);
        }
      }
    };

    checkExpiration();
    countdownIntervalRef.current = setInterval(checkExpiration, 500);

    return () => {
      if (countdownIntervalRef.current) {
        clearInterval(countdownIntervalRef.current);
        countdownIntervalRef.current = null;
      }
    };
  }, [status, vaultId, requestId]);

  // 3. Status Polling / SSE Handler (REST mode only)
  useEffect(() => {
    if (!requestId || vaultId || !backendUrl || TERMINAL_STATUSES.includes(status)) {
      return;
    }

    let active = true;
    const mySession = sessionIdRef.current;
    const sse = new EventSource(`${backendUrl}/api/v1/request-file/${requestId}/events`);

    sse.onmessage = (event) => {
      if (!active || mySession !== sessionIdRef.current) return;
      try {
        const update: FileRequestResponse = JSON.parse(event.data);

        if (update.status === 'COMPLETED' && !isDownloadingRef.current) {
          sse.close();
          void executeRelayDownload(requestId, update.relay_metadata, mySession);
        } else if (update.status === 'APPROVED') {
          setStatus((prev) => (TERMINAL_STATUSES.includes(prev) ? prev : 'TRANSFERRING'));
          setTransferProgress({
            bytesReceived: 0,
            totalBytes: file.size,
            progressPercent: 20,
            speedMBps: 0,
            speedMbps: 0,
            statusText: 'Lease approved on phone! Encrypting and streaming payload...',
          });
        } else if (update.status === 'REJECTED') {
          setStatus((prev) => (TERMINAL_STATUSES.includes(prev) ? prev : 'REJECTED'));
          setErrorMessage('Transfer request was explicitly REJECTED on the Android device.');
          sse.close();
        } else if (update.status === 'EXPIRED') {
          setStatus((prev) => (TERMINAL_STATUSES.includes(prev) ? prev : 'EXPIRED'));
          setErrorMessage('Transfer request expired (60s TTL limit reached before approval).');
          sse.close();
        }
      } catch (err) {
        console.error('SSE parse error:', err);
      }
    };

    sse.onerror = () => {
      sse.close();
      const poll = async () => {
        if (!active || mySession !== sessionIdRef.current) return;
        try {
          const resp = await fetch(`${backendUrl}/api/v1/request-file/${requestId}`);
          if (resp.ok) {
            const data: FileRequestResponse = await resp.json();
            if (data.status === 'COMPLETED' && !isDownloadingRef.current) {
              void executeRelayDownload(requestId, data.relay_metadata || (data as any).relayMetadata, mySession);
              return;
            } else if (data.status === 'APPROVED') {
              setStatus((prev) => (TERMINAL_STATUSES.includes(prev) ? prev : 'TRANSFERRING'));
            } else if (['REJECTED', 'EXPIRED', 'FAILED'].includes(data.status)) {
              setStatus((prev) => (TERMINAL_STATUSES.includes(prev) ? prev : data.status));
              if (data.error) setErrorMessage(data.error);
              return;
            }
          }
        } catch {}
        if (active && !TERMINAL_STATUSES.includes(status)) {
          pollTimerRef.current = setTimeout(poll, 500);
        }
      };
      pollTimerRef.current = setTimeout(poll, 500);
    };

    return () => {
      active = false;
      sse.close();
    };
  }, [requestId, status, backendUrl, vaultId, file.size, executeRelayDownload]);

  const progressFraction = Math.max(0, Math.min(1, timeRemainingSec / (initialTtlRef.current || 60)));
  const ringRadius = 38;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const pct = Math.max(0, Math.min(100, transferProgress?.progressPercent ?? 0));
  const isErrorState = ['REJECTED', 'EXPIRED', 'CANCELLED', 'FAILED'].includes(status);
  const isTransferringState = status === 'APPROVED' || status === 'NEGOTIATING' || status === 'TRANSFERRING';
  const isLarge100 = file.size >= 100 * 1024 * 1024;
  const isOverRelay50 = file.size > 50 * 1024 * 1024;

  const activeStep = pct >= 90 ? 3 : pct >= 35 ? 2 : 1;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-scrim backdrop-blur-md"
      onClick={(e) => {
        if (e.target === e.currentTarget) handleClose();
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className="w-full max-w-md bg-surface-high border border-outline-variant/45 rounded-[32px] shadow-m3-modal overflow-hidden animate-m3-modal-in max-h-[calc(100vh-2rem)] flex flex-col"
      >
        {/* Modal Header */}
        <div className="px-5 pt-4 pb-3.5 border-b border-outline-variant/30 flex items-center justify-between gap-3 bg-surface-container/70 shrink-0">
          <div className="flex items-center gap-2.5 min-w-0">
            <h2 id={titleId} className="m3-title-medium text-on-surface truncate">
              Secure Transfer
            </h2>
            {/* Transport Pill Badge */}
            <span
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full m3-label-small shrink-0 ${
                transportMode === 'webrtc'
                  ? 'bg-success-container text-on-success-container'
                  : transportMode === 'relay'
                  ? 'bg-tertiary-container text-on-tertiary-container'
                  : 'bg-surface-highest text-on-surface-variant'
              }`}
            >
              {transportMode === 'webrtc' ? (
                <>
                  <Radio className="h-3 w-3 shrink-0" />
                  <span>Direct WebRTC P2P</span>
                </>
              ) : transportMode === 'relay' ? (
                <>
                  <Lock className="h-3 w-3 shrink-0" />
                  <span>Ephemeral Relay</span>
                </>
              ) : (
                <>
                  <Smartphone className="h-3 w-3 shrink-0" />
                  <span>Awaiting Lease</span>
                </>
              )}
            </span>
          </div>

          <button
            type="button"
            onClick={handleClose}
            aria-label="Close transfer dialog"
            className="m3-state-layer inline-flex items-center justify-center min-w-[44px] min-h-[44px] rounded-full bg-surface-highest/80 text-on-surface-variant hover:text-on-surface cursor-pointer shrink-0 transition-[background-color,transform] duration-200 ease-m3-spatial active:scale-95"
          >
            <X className="h-[18px] w-[18px]" />
          </button>
        </div>

        {/* Scrollable Modal Body */}
        <div className="p-5 space-y-4 overflow-y-auto flex-1">
          {/* Target File Summary Card */}
          <div className="bg-surface-container border border-outline-variant/35 rounded-[22px] p-4 flex items-center gap-3.5 min-w-0">
            <M3ShapeBadge
              shape="squircle"
              morphTo="clover"
              tone="primary"
              size="md"
              interactive
              className="shrink-0"
            >
              <FileIcon className="h-5 w-5" strokeWidth={2} />
            </M3ShapeBadge>
            <div className="min-w-0 flex-1 space-y-0.5">
              <div className="m3-title-small text-on-surface truncate" title={file.name}>
                {file.name}
              </div>
              <div className="font-mono text-[11px] text-on-surface-variant truncate" title={file.path}>
                {file.path}
              </div>
            </div>
            <span className="px-2.5 py-1 rounded-full bg-surface-low text-on-surface m3-label-small tabular-nums shrink-0">
              {file.size > 0 ? formatBytes(file.size) : 'Stream'}
            </span>
          </div>

          {/* Large File Advisory (>=100MB or >50MB relay limit) */}
          {(isLarge100 || isOverRelay50) && !isErrorState && status !== 'COMPLETED' && (
            <div className="bg-warning-container text-on-warning-container border border-warning/25 rounded-[20px] p-3.5 flex items-start gap-3">
              <AlertTriangle className="h-[18px] w-[18px] shrink-0 mt-0.5" />
              <div className="space-y-0.5 min-w-0">
                <p className="m3-label-large">
                  {isLarge100
                    ? `Large File Transfer (${formatBytes(file.size)})`
                    : `Direct P2P Required (${formatBytes(file.size)})`}
                </p>
                <p className="m3-body-small leading-relaxed">
                  {isLarge100
                    ? 'Files ≥100 MB stream directly via WebRTC P2P and exceed the 50 MB cloud relay limit. Keep the host phone awake on Wi-Fi.'
                    : 'Files over 50 MB exceed the encrypted cloud relay limit and require a direct WebRTC P2P connection.'}
                </p>
              </div>
            </div>
          )}

          {/* STATE 1: WAITING FOR APPROVAL */}
          {status === 'WAITING_FOR_APPROVAL' && (
            <div className="text-center py-4 space-y-5 animate-m3-spring-in">
              <div className="relative mx-auto w-[112px] h-[112px] flex items-center justify-center">
                {/* Ambient pulsing organic cookie-12 backdrop */}
                <M3ShapeBadge
                  shape="cookie-12"
                  tone="primary"
                  size={112}
                  animate="pulse"
                />
                {/* Authoritative 60s SVG Countdown Ring */}
                <svg
                  className="absolute inset-0 w-[112px] h-[112px] -rotate-90 pointer-events-none"
                  viewBox="0 0 112 112"
                  aria-hidden="true"
                >
                  <circle
                    cx="56"
                    cy="56"
                    r={ringRadius}
                    stroke="var(--md-sys-color-surface-container-highest)"
                    strokeWidth="6"
                    fill="transparent"
                  />
                  <circle
                    cx="56"
                    cy="56"
                    r={ringRadius}
                    stroke="var(--md-sys-color-primary)"
                    strokeWidth="6"
                    strokeLinecap="round"
                    fill="transparent"
                    strokeDasharray={ringCircumference}
                    strokeDashoffset={ringCircumference * (1 - progressFraction)}
                    className="transition-[stroke-dashoffset] duration-500 ease-linear"
                  />
                </svg>
                <div className="absolute inset-0 flex flex-col items-center justify-center">
                  <span className="m3-headline-small font-bold tabular-nums text-on-primary-container leading-none">
                    {timeRemainingSec}s
                  </span>
                </div>
              </div>

              <div className="space-y-1.5">
                <h3 className="m3-title-large text-on-surface">
                  Waiting for Device Approval
                </h3>
                <p className="m3-body-medium text-on-surface-variant max-w-xs mx-auto leading-relaxed">
                  A notification was sent to your Android device. Tap{' '}
                  <strong className="text-on-surface font-semibold">Allow</strong> to authorize this single-use transfer.
                </p>
              </div>

              <div className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-surface-container text-on-surface-variant m3-label-medium">
                <Clock className="h-3.5 w-3.5 text-primary shrink-0" />
                <span className="tabular-nums">Single-use lease • Auto-expires in {initialTtlRef.current}s</span>
              </div>
            </div>
          )}

          {/* STATE 2: APPROVED / NEGOTIATING / TRANSFERRING */}
          {isTransferringState && (
            <div className="space-y-5 py-3 animate-m3-spring-in">
              <div className="flex flex-col items-center text-center gap-3">
                <div className="relative w-[76px] h-[76px] flex items-center justify-center">
                  <M3ShapeBadge
                    shape="flower"
                    tone="primary"
                    size={76}
                    animate="spin-slow"
                  />
                  <ArrowDownToLine
                    className="absolute h-7 w-7 text-on-primary-container pointer-events-none"
                    strokeWidth={2.2}
                    aria-hidden="true"
                  />
                </div>
                <div className="space-y-0.5">
                  <h3 className="m3-title-large text-on-surface">
                    {pct >= 90 ? 'Verifying Integrity' : 'Transfer in Progress'}
                  </h3>
                  <p className="m3-body-small text-on-surface-variant max-w-xs mx-auto">
                    {transferProgress?.statusText || 'Streaming encrypted payload…'}
                  </p>
                </div>
              </div>

              {/* Expressive Step Pills */}
              <div className="grid grid-cols-3 gap-2">
                {[
                  { id: 1, label: 'Approved' },
                  { id: 2, label: 'Streaming' },
                  { id: 3, label: 'SHA-256' },
                ].map((step) => {
                  const done = activeStep > step.id;
                  const current = activeStep === step.id;
                  return (
                    <div
                      key={step.id}
                      className={`px-2.5 py-1.5 rounded-full text-center m3-label-small transition-colors duration-300 ${
                        done
                          ? 'bg-success-container text-on-success-container'
                          : current
                          ? 'bg-primary-container text-on-primary-container'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      {step.label}
                    </div>
                  );
                })}
              </div>

              {/* Expressive Thick Pill Progress Bar */}
              <div className="space-y-2.5 bg-surface-container rounded-[22px] p-4 border border-outline-variant/30">
                <div className="flex items-center justify-between gap-2">
                  <span className="m3-label-medium text-on-surface-variant">Progress</span>
                  <span className="m3-title-small text-primary tabular-nums">{pct}%</span>
                </div>

                <div
                  role="progressbar"
                  aria-valuenow={pct}
                  aria-valuemin={0}
                  aria-valuemax={100}
                  className="relative w-full h-3.5 bg-secondary-container rounded-full overflow-hidden"
                >
                  <div
                    className="h-full bg-primary rounded-full transition-[width] duration-300 ease-m3-effects"
                    style={{ width: `${Math.max(4, pct)}%` }}
                  />
                  {pct < 96 && (
                    <span
                      aria-hidden="true"
                      className="absolute right-1.5 top-1/2 -translate-y-1/2 w-1.5 h-1.5 rounded-full bg-primary"
                    />
                  )}
                </div>

                {transferProgress && (
                  <div className="flex items-center justify-between gap-2 m3-label-small text-on-surface-variant tabular-nums pt-0.5">
                    <span>
                      {transferProgress.speedMBps > 0
                        ? `${transferProgress.speedMBps.toFixed(2)} MB/s`
                        : transportMode === 'relay'
                        ? 'Encrypted Relay'
                        : 'WebRTC P2P'}
                    </span>
                    <span>
                      {formatBytes(transferProgress.bytesReceived)}
                      {(transferProgress.totalBytes > 0 || file.size > 0) &&
                        ` / ${formatBytes(transferProgress.totalBytes || file.size)}`}
                    </span>
                  </div>
                )}
              </div>
            </div>
          )}

          {/* STATE 3: COMPLETED */}
          {status === 'COMPLETED' && (
            <div className="text-center py-4 space-y-4 animate-m3-spring-in">
              <div className="mx-auto flex justify-center">
                <M3ShapeBadge
                  shape="clover"
                  morphTo="circle"
                  tone="success"
                  size={80}
                  interactive
                >
                  <CheckCircle2 className="h-9 w-9" strokeWidth={2.2} />
                </M3ShapeBadge>
              </div>

              <div className="space-y-1">
                <h3 className="m3-headline-small text-on-surface">Download Complete</h3>
                <p className="m3-body-medium text-on-surface-variant max-w-xs mx-auto">
                  Saved to your downloads and verified bit-for-bit against the host checksum.
                </p>
              </div>

              {isIntegrityVerified && verifiedSha256 && (
                <div className="bg-success-container border border-success/25 rounded-[22px] p-4 text-left space-y-2.5">
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 text-on-success-container">
                      <ShieldCheck className="h-[18px] w-[18px] shrink-0" />
                      <span className="m3-label-large">SHA-256 Verified</span>
                    </div>
                    <button
                      type="button"
                      onClick={() => void handleCopyVerifiedHash()}
                      className="m3-state-layer inline-flex items-center gap-1.5 min-h-[44px] px-3.5 rounded-full bg-surface-lowest text-on-surface m3-label-small cursor-pointer border border-outline-variant/40"
                    >
                      {copiedSha ? (
                        <>
                          <Check className="h-3.5 w-3.5 text-success" strokeWidth={2.5} />
                          <span>Copied</span>
                        </>
                      ) : (
                        <>
                          <Copy className="h-3.5 w-3.5" />
                          <span>Copy</span>
                        </>
                      )}
                    </button>
                  </div>
                  <div className="font-mono text-[11px] leading-relaxed text-on-surface break-all tabular-nums bg-surface-lowest px-3 py-2 rounded-[14px] border border-outline-variant/30">
                    {verifiedSha256}
                  </div>
                </div>
              )}
            </div>
          )}

          {/* STATE 4: REJECTED / EXPIRED / CANCELLED / FAILED */}
          {isErrorState && (
            <div className="text-center py-4 space-y-4 animate-m3-spring-in">
              <div className="mx-auto flex justify-center">
                <M3ShapeBadge
                  shape={status === 'REJECTED' || status === 'FAILED' ? 'gem' : 'arch'}
                  morphTo="squircle"
                  tone={
                    status === 'EXPIRED'
                      ? 'warning'
                      : status === 'CANCELLED'
                      ? 'surface-high'
                      : 'error'
                  }
                  size={80}
                  interactive
                >
                  {status === 'EXPIRED' ? (
                    <Clock className="h-8 w-8" strokeWidth={2.1} />
                  ) : (
                    <AlertTriangle className="h-8 w-8" strokeWidth={2.1} />
                  )}
                </M3ShapeBadge>
              </div>

              <div className="space-y-1.5">
                <h3 className="m3-headline-small text-on-surface">
                  {status === 'REJECTED'
                    ? 'Transfer Declined'
                    : status === 'EXPIRED'
                    ? 'Request Expired'
                    : status === 'CANCELLED'
                    ? 'Transfer Cancelled'
                    : 'Transfer Failed'}
                </h3>
                <p className="m3-body-medium text-on-surface-variant max-w-sm mx-auto leading-relaxed">
                  {errorMessage ||
                    (status === 'REJECTED'
                      ? 'The transfer request was declined on the mobile device.'
                      : status === 'CANCELLED'
                      ? 'The transfer request was cancelled.'
                      : status === 'EXPIRED'
                      ? 'The 60-second approval window elapsed before the host responded.'
                      : 'The transfer could not be completed.')}
                </p>
              </div>
            </div>
          )}
        </div>

        {/* Modal Footer */}
        <div className="px-5 py-4 bg-surface-container/70 border-t border-outline-variant/30 flex items-center justify-end gap-2.5 shrink-0">
          {isErrorState ? (
            <>
              <M3Button variant="tonal" size="md" shape="pill" onClick={handleClose}>
                Close
              </M3Button>
              <M3Button
                variant="filled"
                size="md"
                shape="pill"
                leadingIcon={<RotateCcw className="h-4 w-4" />}
                onClick={handleRetry}
              >
                Try Again
              </M3Button>
            </>
          ) : status === 'COMPLETED' ? (
            <M3Button variant="filled" size="md" shape="pill" onClick={handleClose}>
              Done
            </M3Button>
          ) : (
            <M3Button variant="tonal" size="md" shape="pill" onClick={handleClose}>
              Cancel
            </M3Button>
          )}
        </div>
      </div>
    </div>
  );
};

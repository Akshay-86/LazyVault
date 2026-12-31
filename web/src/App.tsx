import React, { useState, useEffect, useCallback } from 'react';
import { CatalogResponse, CatalogItem } from './types.js';
import { Header } from './components/Header.js';
import { CatalogTable } from './components/CatalogTable.js';
import { TransferModal } from './components/TransferModal.js';
import { ManualRequestForm } from './components/ManualRequestForm.js';
import { PasswordGate } from './components/PasswordGate.js';
import { ErrorBoundary } from './components/ErrorBoundary.js';
import { M3AmbientShape, M3ShapeBadge, M3ShapeName, M3ShapeTone } from './components/m3/Shapes.js';
import { LazyVaultLogo } from './components/m3/LazyVaultLogo.js';
import {
  M3Button,
  M3Carousel,
  M3CarouselItem,
  M3ConnectedButtonGroup,
  M3SplitButton,
  M3TextField,
  M3ThemePicker,
} from './components/m3/Primitives.js';
import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  ClipboardPaste,
  Clock,
  Fingerprint,
  FolderOpen,
  FolderSearch,
  FolderX,
  HardDrive,
  HelpCircle,
  KeyRound,
  LayoutGrid,
  Link2,
  Loader2,
  Lock,
  RefreshCw,
  Send,
  Shield,
  ShieldCheck,
  Smartphone,
  X,
  Zap,
} from 'lucide-react';
import { db } from './firebase.js';
import { doc, getDoc, onSnapshot, setDoc, updateDoc, deleteDoc } from 'firebase/firestore';

type WorkspaceView = 'all' | 'files' | 'manual';

interface CarouselSlide {
  step: string;
  title: string;
  summary: string;
  tag: string;
  shape: M3ShapeName;
  morphTo: M3ShapeName;
  tone: M3ShapeTone;
  icon: React.ReactNode;
}

const WORKFLOW_SLIDES: CarouselSlide[] = [
  {
    step: '01',
    title: 'Index a Local Folder',
    summary:
      'Pick any directory on your Android phone. LazyVault computes SHA-256 checksums and syncs only metadata — never file bytes.',
    tag: 'Zero Upload',
    shape: 'arch',
    morphTo: 'squircle',
    tone: 'primary',
    icon: <FolderOpen className="h-5 w-5" aria-hidden="true" />,
  },
  {
    step: '02',
    title: 'Share a Time-Limited Link',
    summary:
      'Generate a scoped Vault ID with automatic expiration and optional passcode protection. Revoke access instantly from your device.',
    tag: 'Leased Access',
    shape: 'cookie-7',
    morphTo: 'circle',
    tone: 'secondary',
    icon: <Clock className="h-5 w-5" aria-hidden="true" />,
  },
  {
    step: '03',
    title: 'On-Demand User Approval',
    summary:
      'Your phone stays idle until a browser requests a specific file. Nothing moves until you explicitly tap Allow on the prompt.',
    tag: 'Human-in-Loop',
    shape: 'flower',
    morphTo: 'cookie-9',
    tone: 'tertiary',
    icon: <Smartphone className="h-5 w-5" aria-hidden="true" />,
  },
  {
    step: '04',
    title: 'Direct Encrypted WebRTC',
    summary:
      'Approved files stream straight from device to browser over DTLS-encrypted WebRTC DataChannels, with ephemeral AES-256-GCM relay fallback.',
    tag: 'P2P Stream',
    shape: 'cookie-12',
    morphTo: 'clover',
    tone: 'info',
    icon: <Zap className="h-5 w-5" aria-hidden="true" />,
  },
  {
    step: '05',
    title: 'Streaming SHA-256 Proof',
    summary:
      'Every incoming chunk is hashed progressively in the browser before download finishes, guaranteeing bit-for-bit integrity.',
    tag: 'Verified',
    shape: 'gem',
    morphTo: 'cookie-9',
    tone: 'success',
    icon: <ShieldCheck className="h-5 w-5" aria-hidden="true" />,
  },
];

function parseVaultIdFromLocation(): string | null {
  const path = window.location.pathname;
  if (path.startsWith('/v/')) {
    const id = path.replace('/v/', '').split('/')[0];
    if (id) return id;
  }
  const params = new URLSearchParams(window.location.search);
  return params.get('v') || null;
}

function extractAndValidateVaultId(input: string): { vaultId: string | null; error: string | null } {
  const trimmed = input.trim();
  if (!trimmed) {
    return { vaultId: null, error: 'Please enter a Vault ID or paste a share link.' };
  }

  let id = trimmed;
  if (trimmed.includes('/v/')) {
    id = trimmed.split('/v/')[1].split('/')[0].split('?')[0];
  } else if (trimmed.includes('v=')) {
    const match = trimmed.match(/[?&]v=([^&]+)/);
    if (match) id = match[1];
  }

  // Allow standard Vault ID formats: 'vlt_<alphanumeric>' or generic min 6-char IDs
  const isValidFormat = /^vlt_[a-zA-Z0-9_-]{4,32}$/.test(id) || /^[a-zA-Z0-9_-]{6,32}$/.test(id);
  if (!isValidFormat) {
    return {
      vaultId: null,
      error: 'Invalid Vault ID format. It should look like "vlt_51f0ba6084" or a full share link.',
    };
  }

  return { vaultId: id, error: null };
}

function getClientDeviceName(): string {
  const ua = navigator.userAgent;
  let browser = 'Browser';
  if (ua.includes('Firefox')) browser = 'Firefox';
  else if (ua.includes('Chrome') && !ua.includes('Edge')) browser = 'Chrome';
  else if (ua.includes('Safari') && !ua.includes('Chrome')) browser = 'Safari';
  else if (ua.includes('Edge')) browser = 'Edge';

  let os = 'Device';
  if (ua.includes('Windows')) os = 'Windows';
  else if (ua.includes('Mac OS')) os = 'macOS';
  else if (ua.includes('Linux') && !ua.includes('Android')) os = 'Linux';
  else if (ua.includes('Android')) os = 'Android';
  else if (ua.includes('iPhone') || ua.includes('iPad')) os = 'iOS';

  return `${browser} on ${os}`;
}

function formatBytesCompact(bytes: number): string {
  if (!bytes || bytes <= 0 || isNaN(bytes)) return '0 B';
  const k = 1024;
  const sizes = ['B', 'KB', 'MB', 'GB', 'TB'];
  const i = Math.floor(Math.log(bytes) / Math.log(k));
  return `${parseFloat((bytes / Math.pow(k, i)).toFixed(2))} ${sizes[i]}`;
}

export const App: React.FC = () => {
  const [catalog, setCatalog] = useState<CatalogResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [activeTransferFile, setActiveTransferFile] = useState<CatalogItem | null>(null);
  const [vaultId, setVaultId] = useState<string | null>(() => parseVaultIdFromLocation());
  const [isCheckingVault, setIsCheckingVault] = useState<boolean>(() => !!parseVaultIdFromLocation());
  const [vaultNotFound, setVaultNotFound] = useState<boolean>(false);
  const [isLocked, setIsLocked] = useState<boolean>(false);
  const [hasPassword, setHasPassword] = useState<boolean>(false);
  const [isExpired, setIsExpired] = useState<boolean>(false);
  const [expiresAt, setExpiresAt] = useState<number | null>(null);
  const [inputVaultInput, setInputVaultInput] = useState<string>('');
  const [connectError, setConnectError] = useState<string | null>(null);
  const [isConnecting, setIsConnecting] = useState<boolean>(false);
  const [hasAutoOpenedFile, setHasAutoOpenedFile] = useState(false);
  const [showVaultHelp, setShowVaultHelp] = useState(false);
  const [workspaceView, setWorkspaceView] = useState<WorkspaceView>('all');
  const [retryNonce, setRetryNonce] = useState(0);

  const backendUrl = import.meta.env.VITE_BACKEND_URL || '';

  // 1. Sync Vault ID on location changes and browser back/forward buttons
  useEffect(() => {
    const handleLocationChange = () => {
      const id = parseVaultIdFromLocation();
      setVaultId(id);
      setIsCheckingVault(!!id);
      setVaultNotFound(false);
      setIsExpired(false);
      if (!id) {
        setCatalog(null);
        setIsLocked(false);
        setHasPassword(false);
      }
    };

    window.addEventListener('popstate', handleLocationChange);
    return () => window.removeEventListener('popstate', handleLocationChange);
  }, []);

  // 2. Query Vault security & expiry info directly from Cloud Firestore
  useEffect(() => {
    if (!vaultId) {
      setIsCheckingVault(false);
      setIsLocked(false);
      setVaultNotFound(false);
      setIsLoading(false);
      return;
    }

    setIsCheckingVault(true);
    setVaultNotFound(false);
    setIsExpired(false);

    // Direct real-time listener from Cloud Firestore
    const unsubscribe = onSnapshot(
      doc(db, 'vaults', vaultId),
      (docSnap) => {
        setIsCheckingVault(false);
        if (docSnap.exists()) {
          const data = docSnap.data();
          const now = Date.now();
          const expAt = data.expiresAt || null;

          if (expAt && expAt > 0 && now > expAt) {
            setIsExpired(true);
            setIsLocked(false);
            setVaultNotFound(false);
            setIsLoading(false);
            return;
          }

          if (expAt) {
            setExpiresAt(expAt);
          }

          setVaultNotFound(false);

          if (data.requiresPassword) {
            setHasPassword(true);
            // Check if already unlocked in this session to prevent re-lock on doc updates
            const isSessionUnlocked = sessionStorage.getItem(`vault_auth_${vaultId}`) === 'unlocked';
            setIsLocked(!isSessionUnlocked);
          } else {
            setHasPassword(false);
            setIsLocked(false);
          }

          if (data.files && Array.isArray(data.files)) {
            const fileList: CatalogItem[] = data.files.map((f: any) => ({
              path: f.path || '',
              name: f.name || (f.path ? f.path.split(/[/\\]/).pop() : 'file'),
              size: f.size || 0,
              sha256: f.sha256 || '',
              mtime: f.mtime || Date.now(),
              mimeType: f.mimeType,
            }));
            setCatalog({
              status: 'success',
              root_hash: data.merkleRoot || '',
              updated_at: data.updatedAt || Date.now(),
              total_size_bytes: fileList.reduce((acc, f) => acc + (f.size || 0), 0),
              item_count: fileList.length,
              device_id: data.deviceId || 'Android Storage Node',
              files: fileList,
            });
            setIsLoading(false);
          }
        } else {
          // Document does not exist in Firestore
          if (!backendUrl) {
            setVaultNotFound(true);
            setIsLocked(false);
            setIsLoading(false);
          } else {
            // Fallback to local REST backend if available
            fetch(`${backendUrl}/api/v1/vault/${vaultId}/security`)
              .then((res) => (res.ok ? res.json() : null))
              .then((data) => {
                if (!data) {
                  setVaultNotFound(true);
                  setIsLocked(false);
                  return;
                }
                setVaultNotFound(false);
                if (data.requiresPassword) {
                  setHasPassword(true);
                  const isSessionUnlocked =
                    sessionStorage.getItem(`vault_auth_${vaultId}`) === 'unlocked';
                  setIsLocked(!isSessionUnlocked);
                } else {
                  setHasPassword(false);
                  setIsLocked(false);
                }
              })
              .catch(() => {
                setVaultNotFound(true);
                setIsLocked(false);
              })
              .finally(() => setIsLoading(false));
          }
        }
      },
      (error) => {
        console.warn('Firestore subscription error (vault missing or permission denied):', error);
        setIsCheckingVault(false);
        setIsLoading(false);
        setVaultNotFound(true);
        setIsLocked(false);
      }
    );

    return () => unsubscribe();
  }, [vaultId, backendUrl, retryNonce]);

  // 3. Active Expiration Monitor
  useEffect(() => {
    if (!expiresAt || expiresAt <= 0) return;

    const checkExpiration = () => {
      if (Date.now() >= expiresAt) {
        setIsExpired(true);
        setIsLoading(false);
      }
    };

    checkExpiration();
    const timer = setInterval(checkExpiration, 2000);
    return () => clearInterval(timer);
  }, [expiresAt]);

  // 4. Register client presence in Cloud Firestore for real-time Connected Devices
  useEffect(() => {
    if (!vaultId || vaultNotFound || isExpired) return;

    const clientId = 'client_' + Math.random().toString(36).slice(2, 9);
    const clientRef = doc(db, 'vaults', vaultId, 'clients', clientId);
    const deviceName = getClientDeviceName();

    setDoc(clientRef, {
      clientId,
      deviceName,
      ip: 'Web Browser',
      connectedAt: Date.now(),
      lastSeen: Date.now(),
    }).catch(console.warn);

    const heartbeatTimer = setInterval(() => {
      updateDoc(clientRef, {
        lastSeen: Date.now(),
      }).catch(console.warn);
    }, 15000);

    const handleUnload = () => {
      deleteDoc(clientRef).catch(() => {});
    };
    window.addEventListener('beforeunload', handleUnload);
    window.addEventListener('pagehide', handleUnload);

    return () => {
      clearInterval(heartbeatTimer);
      window.removeEventListener('beforeunload', handleUnload);
      window.removeEventListener('pagehide', handleUnload);
      deleteDoc(clientRef).catch(() => {});
    };
  }, [vaultId, vaultNotFound, isExpired]);

  // 5. Fetch / Refresh Catalog Function
  const fetchCatalog = useCallback(async () => {
    setIsLoading(true);
    try {
      if (vaultId && db) {
        const docSnap = await getDoc(doc(db, 'vaults', vaultId));
        if (docSnap.exists()) {
          const data = docSnap.data();
          if (data.files && Array.isArray(data.files)) {
            const fileList: CatalogItem[] = data.files.map((f: any) => ({
              path: f.path || '',
              name: f.name || (f.path ? f.path.split(/[/\\]/).pop() : 'file'),
              size: f.size || 0,
              sha256: f.sha256 || '',
              mtime: f.mtime || Date.now(),
              mimeType: f.mimeType,
            }));
            setCatalog({
              status: 'success',
              root_hash: data.merkleRoot || '',
              updated_at: data.updatedAt || Date.now(),
              total_size_bytes: fileList.reduce((acc, f) => acc + (f.size || 0), 0),
              item_count: fileList.length,
              device_id: data.deviceId || 'Android Storage Node',
              files: fileList,
            });
          }
        }
        return;
      }

      if (backendUrl) {
        const res = await fetch(`${backendUrl}/api/v1/catalog`);
        if (!res.ok) throw new Error(`HTTP error! status: ${res.status}`);
        const data: CatalogResponse = await res.json();
        setCatalog(data);
      }
    } catch (err: any) {
      console.error('Failed to fetch catalog:', err);
    } finally {
      setIsLoading(false);
    }
  }, [vaultId, backendUrl]);

  useEffect(() => {
    if (!vaultId && backendUrl) {
      fetchCatalog();
    }
  }, [fetchCatalog, vaultId, backendUrl]);

  // 6. Auto-open file transfer modal if ?file= query parameter is present in URL
  useEffect(() => {
    if (!catalog?.files || hasAutoOpenedFile || isLocked) return;
    const params = new URLSearchParams(window.location.search);
    const targetFileParam = params.get('file');
    if (!targetFileParam) return;

    const matched = catalog.files.find(
      (f) =>
        f.name === targetFileParam ||
        f.path === targetFileParam ||
        f.sha256 === targetFileParam ||
        f.name.toLowerCase() === targetFileParam.toLowerCase()
    );

    if (matched) {
      setActiveTransferFile(matched);
      setHasAutoOpenedFile(true);
    }
  }, [catalog, isLocked, hasAutoOpenedFile]);

  const handleResetToConnect = () => {
    window.history.pushState({}, '', '/');
    if (vaultId) {
      sessionStorage.removeItem(`vault_auth_${vaultId}`);
    }
    setVaultId(null);
    setVaultNotFound(false);
    setIsExpired(false);
    setIsLocked(false);
    setHasPassword(false);
    setIsCheckingVault(false);
    setInputVaultInput('');
    setConnectError(null);
    setCatalog(null);
    setHasAutoOpenedFile(false);
    setWorkspaceView('all');
  };

  const attemptConnect = async (rawValue: string) => {
    setConnectError(null);

    const { vaultId: targetId, error } = extractAndValidateVaultId(rawValue);
    if (error || !targetId) {
      setConnectError(error || 'Invalid Vault ID.');
      return;
    }

    setIsConnecting(true);
    try {
      // Pre-check if vault exists in Cloud Firestore before redirecting
      const docSnap = await getDoc(doc(db, 'vaults', targetId)).catch((err) => {
        console.warn('Firestore pre-check error:', err);
        return null;
      });

      if (!docSnap || !docSnap.exists()) {
        if (backendUrl) {
          const res = await fetch(`${backendUrl}/api/v1/vault/${targetId}/security`).catch(
            () => null
          );
          if (!res || !res.ok) {
            setConnectError(
              `No active vault found with ID "${targetId}". Check the ID or ensure your LazyVault Android app is running.`
            );
            setIsConnecting(false);
            return;
          }
        } else {
          setConnectError(
            `No active vault found with ID "${targetId}". Check the ID or ensure your LazyVault Android app is running.`
          );
          setIsConnecting(false);
          return;
        }
      } else {
        const data = docSnap.data();
        const now = Date.now();
        if (data.expiresAt && data.expiresAt > 0 && now > data.expiresAt) {
          setConnectError(
            'This vault link has expired. Request a new share link from the Android app.'
          );
          setIsConnecting(false);
          return;
        }
      }

      window.history.pushState({}, '', `/v/${targetId}`);
      setVaultId(targetId);
      setVaultNotFound(false);
      setIsCheckingVault(true);
    } catch (err: any) {
      setConnectError(`Unable to verify vault: ${err.message || 'Network error'}`);
    } finally {
      setIsConnecting(false);
    }
  };

  const handleConnectVault = async (e: React.FormEvent) => {
    e.preventDefault();
    await attemptConnect(inputVaultInput);
  };

  const handlePasteFromClipboard = async () => {
    try {
      if (!navigator.clipboard || !navigator.clipboard.readText) {
        setConnectError('Clipboard access is unavailable in this browser context. Paste manually with Ctrl/Cmd+V.');
        return;
      }
      const text = await navigator.clipboard.readText();
      if (!text.trim()) {
        setConnectError('Your clipboard is empty. Copy a Vault ID or share link first.');
        return;
      }
      setInputVaultInput(text.trim());
      setConnectError(null);
    } catch {
      setConnectError('Clipboard permission was denied. Paste manually using Ctrl/Cmd+V.');
    }
  };

  // Render Loading State when verifying Vault
  if (isCheckingVault && vaultId) {
    return (
      <ErrorBoundary>
        <div className="relative min-h-screen bg-surface text-on-surface flex items-center justify-center p-4 sm:p-6 overflow-hidden m3-surface-ambient">
          <M3AmbientShape
            shape="flower"
            tone="primary"
            size={300}
            opacity={0.22}
            animate="drift"
            className="absolute -top-24 -right-24"
          />
          <M3AmbientShape
            shape="clover"
            tone="secondary"
            size={240}
            opacity={0.18}
            animate="spin-slow"
            className="absolute -bottom-24 -left-20"
          />

          <div className="relative z-10 w-full max-w-sm rounded-[32px] bg-surface-container border border-outline-variant/50 shadow-m3-modal p-8 text-center space-y-5 animate-m3-spring-in">
            <div className="flex justify-center">
              <M3ShapeBadge shape="flower" tone="primary" size="xl" animate="spin-slow">
                <Loader2 className="h-7 w-7 animate-spin" aria-hidden="true" />
              </M3ShapeBadge>
            </div>
            <div className="space-y-2">
              <h1 className="m3-headline-small text-on-surface">Connecting to Vault</h1>
              <span className="inline-flex px-3 py-1 rounded-full bg-surface-high text-on-surface font-mono text-xs tabular-nums">
                {vaultId}
              </span>
              <p className="m3-body-medium text-on-surface-variant pt-1">
                Verifying device availability and syncing catalog metadata...
              </p>
            </div>
          </div>
        </div>
      </ErrorBoundary>
    );
  }

  // Render Vault Not Found Screen
  if (vaultNotFound && vaultId) {
    return (
      <ErrorBoundary>
        <div className="relative min-h-screen bg-surface text-on-surface flex flex-col overflow-hidden m3-surface-ambient">
          <M3AmbientShape
            shape="cookie-7"
            tone="tertiary"
            size={290}
            opacity={0.2}
            animate="drift"
            className="absolute -top-24 -right-20"
          />
          <M3AmbientShape
            shape="arch"
            tone="primary"
            size={260}
            opacity={0.16}
            animate="spin-slow"
            className="absolute -bottom-28 -left-20"
          />

          <header className="relative z-20 px-4 sm:px-6 pt-4">
            <div className="max-w-5xl mx-auto flex items-center justify-between gap-3">
              <div className="inline-flex items-center gap-2.5 pl-2 pr-4 py-1.5 rounded-full bg-surface-high/90 backdrop-blur-xl border border-outline-variant/45 shadow-m3-pill">
                <M3ShapeBadge shape="clover" morphTo="cookie-9" size={34} tone="primary" variant="solid" interactive>
                  <LazyVaultLogo size={16} className="h-4 w-4" />
                </M3ShapeBadge>
                <span className="font-display font-bold text-on-surface tracking-tight">LazyVault</span>
              </div>
              <M3ThemePicker align="right" />
            </div>
          </header>

          <main className="relative z-10 flex-1 flex items-center justify-center p-4 sm:p-6">
            <div className="w-full max-w-md rounded-[32px] bg-surface-container border border-outline-variant/50 shadow-m3-modal p-8 text-center space-y-6 animate-m3-spring-in">
              <div className="flex justify-center">
                <M3ShapeBadge shape="cookie-7" morphTo="arch" tone="error" size="xl" interactive>
                  <FolderX className="h-8 w-8" aria-hidden="true" />
                </M3ShapeBadge>
              </div>
              <div className="space-y-2.5">
                <h1 className="m3-headline-small text-on-surface">Vault Not Found</h1>
                <span className="inline-flex px-3 py-1 rounded-full bg-error-container text-on-error-container font-mono text-xs tabular-nums break-all">
                  {vaultId}
                </span>
                <p className="m3-body-medium text-on-surface-variant leading-relaxed pt-1">
                  No active vault was found with this ID. It may have expired, been revoked on the host device, or been mistyped.
                </p>
              </div>
              <div className="flex flex-col sm:flex-row gap-3">
                <M3Button
                  variant="filled"
                  size="md"
                  onClick={handleResetToConnect}
                  className="flex-1"
                >
                  Enter Another Vault ID
                </M3Button>
                <M3Button
                  variant="tonal"
                  size="md"
                  leadingIcon={<RefreshCw className="h-4 w-4" aria-hidden="true" />}
                  onClick={() => setRetryNonce((n) => n + 1)}
                >
                  Retry
                </M3Button>
              </div>
            </div>
          </main>
        </div>
      </ErrorBoundary>
    );
  }

  // Render Expired Screen
  if (isExpired) {
    return (
      <ErrorBoundary>
        <div className="relative min-h-screen bg-surface text-on-surface flex flex-col overflow-hidden m3-surface-ambient">
          <M3AmbientShape
            shape="arch"
            tone="secondary"
            size={300}
            opacity={0.22}
            animate="drift"
            className="absolute -top-24 -left-24"
          />
          <M3AmbientShape
            shape="flower"
            tone="tertiary"
            size={240}
            opacity={0.18}
            animate="spin-slow"
            className="absolute -bottom-24 -right-16"
          />

          <header className="relative z-20 px-4 sm:px-6 pt-4">
            <div className="max-w-5xl mx-auto flex items-center justify-between gap-3">
              <div className="inline-flex items-center gap-2.5 pl-2 pr-4 py-1.5 rounded-full bg-surface-high/90 backdrop-blur-xl border border-outline-variant/45 shadow-m3-pill">
                <M3ShapeBadge shape="clover" morphTo="cookie-9" size={34} tone="primary" variant="solid" interactive>
                  <LazyVaultLogo size={16} className="h-4 w-4" />
                </M3ShapeBadge>
                <span className="font-display font-bold text-on-surface tracking-tight">LazyVault</span>
              </div>
              <M3ThemePicker align="right" />
            </div>
          </header>

          <main className="relative z-10 flex-1 flex items-center justify-center p-4 sm:p-6">
            <div className="w-full max-w-md rounded-[32px] bg-surface-container border border-outline-variant/50 shadow-m3-modal p-8 text-center space-y-6 animate-m3-spring-in">
              <div className="flex justify-center">
                <M3ShapeBadge shape="arch" morphTo="cookie-9" tone="warning" size="xl" interactive>
                  <Clock className="h-8 w-8" aria-hidden="true" />
                </M3ShapeBadge>
              </div>
              <div className="space-y-2.5">
                <span className="inline-flex items-center px-3 py-1 rounded-full bg-warning-container text-on-warning-container m3-label-medium">
                  Lease Ended
                </span>
                <h1 className="m3-headline-small text-on-surface">Vault Link Expired</h1>
                <p className="m3-body-medium text-on-surface-variant leading-relaxed">
                  This share link has reached its expiration time and is no longer active. Request a fresh link from the LazyVault Android app.
                </p>
              </div>
              <M3Button
                variant="filled"
                size="lg"
                fullWidth
                leadingIcon={<ArrowRight className="h-4 w-4" aria-hidden="true" />}
                onClick={handleResetToConnect}
              >
                Connect to Another Vault
              </M3Button>
            </div>
          </main>
        </div>
      </ErrorBoundary>
    );
  }

  // Render Connect Screen if no Vault ID
  if (!vaultId) {
    return (
      <ErrorBoundary>
        <div className="relative min-h-screen bg-surface text-on-surface flex flex-col overflow-x-clip m3-surface-ambient">
          {/* Subtle living ambient organic shapes */}
          <div className="pointer-events-none fixed inset-0 overflow-hidden z-0" aria-hidden="true">
            <M3AmbientShape
              shape="flower"
              tone="primary"
              size={380}
              opacity={0.2}
              animate="drift"
              className="absolute -top-32 -right-24"
            />
            <M3AmbientShape
              shape="clover"
              tone="secondary"
              size={320}
              opacity={0.18}
              animate="spin-slow"
              className="absolute top-[28%] -left-32"
            />
            <M3AmbientShape
              shape="cookie-9"
              tone="tertiary"
              size={260}
              opacity={0.15}
              animate="drift"
              style={{ animationDelay: '-8s' }}
              className="hidden md:block absolute -bottom-24 right-[18%]"
            />
          </div>

          {/* Floating pill top bar */}
          <header className="sticky top-0 z-30 px-3 sm:px-6 pt-3 sm:pt-4 pb-2 pointer-events-none">
            <div className="max-w-6xl mx-auto pointer-events-auto flex items-center justify-between gap-3 rounded-full bg-surface-high/90 backdrop-blur-xl border border-outline-variant/45 shadow-m3-pill px-3 sm:px-4 py-2">
              <div className="flex items-center gap-3 min-w-0">
                <M3ShapeBadge
                  shape="clover"
                  morphTo="cookie-9"
                  size={40}
                  tone="primary"
                  variant="solid"
                  interactive
                >
                  <LazyVaultLogo size={20} className="h-5 w-5" />
                </M3ShapeBadge>
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="font-display font-bold text-base sm:text-lg text-on-surface tracking-tight">
                      LazyVault
                    </span>
                    <span className="hidden sm:inline-flex px-2.5 py-0.5 rounded-full bg-primary-container text-on-primary-container m3-label-small">
                      Zero-Trust P2P
                    </span>
                  </div>
                </div>
              </div>

              <div className="flex items-center gap-2 shrink-0">
                <a
                  href="#how-it-works"
                  className="hidden sm:inline-flex items-center min-h-[44px] px-4 rounded-full text-on-surface-variant hover:text-on-surface hover:bg-surface-container m3-label-large transition-colors"
                >
                  How it works
                </a>
                <M3ThemePicker align="right" />
              </div>
            </div>
          </header>

          {/* Main Asymmetric Bento Hero */}
          <main className="relative z-10 flex-1 max-w-6xl w-full mx-auto px-4 sm:px-6 pt-8 sm:pt-12 pb-16 space-y-12 sm:space-y-16">
            <section className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-10 items-center">
              {/* Left: Expressive Display Headline */}
              <div className="lg:col-span-7 space-y-6 animate-m3-spring-in">
                <div className="inline-flex items-center gap-2 pl-2 pr-3.5 py-1.5 rounded-full bg-secondary-container text-on-secondary-container m3-label-medium">
                  <M3ShapeBadge shape="gem" size="xs" tone="secondary" variant="solid">
                    <Lock className="h-3.5 w-3.5" aria-hidden="true" />
                  </M3ShapeBadge>
                  <span>Direct device-to-browser transfer protocol</span>
                </div>

                <h1
                  className="font-display font-extrabold text-on-surface leading-[1.03] tracking-[-0.025em]"
                  style={{
                    fontSize: 'clamp(2.45rem, 5.2vw, 4.35rem)',
                    fontVariationSettings: "'opsz' 96, 'ROND' var(--md-ref-font-roundness)",
                  }}
                >
                  Your files stay home.{' '}
                  <span className="text-primary">Stream them only when needed.</span>
                </h1>

                <p className="text-[16px] leading-[1.55] text-on-surface-variant max-w-xl">
                  Connect to an active LazyVault on your phone to browse metadata, request individual files with on-device approval, and receive them over encrypted peer-to-peer WebRTC with streaming SHA-256 verification.
                </p>

                {/* Crisp trust badges */}
                <div className="flex flex-wrap items-center gap-2.5 pt-1">
                  <span className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-surface-container text-on-surface m3-label-medium border border-outline-variant/40">
                    <CheckCircle2 className="h-4 w-4 text-success shrink-0" aria-hidden="true" />
                    No cloud storage
                  </span>
                  <span className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-surface-container text-on-surface m3-label-medium border border-outline-variant/40">
                    <CheckCircle2 className="h-4 w-4 text-success shrink-0" aria-hidden="true" />
                    Time-limited links
                  </span>
                  <span className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-surface-container text-on-surface m3-label-medium border border-outline-variant/40">
                    <CheckCircle2 className="h-4 w-4 text-success shrink-0" aria-hidden="true" />
                    Bit-for-bit SHA-256
                  </span>
                </div>
              </div>

              {/* Right: Prominent M3 Squircle Connect Card */}
              <div className="lg:col-span-5 animate-m3-spring-in" style={{ animationDelay: '70ms' }}>
                <div className="rounded-[32px] bg-surface-container border border-outline-variant/50 shadow-m3-popover p-6 sm:p-8 space-y-5">
                  <div className="flex items-start justify-between gap-4">
                    <div className="space-y-1">
                      <h2 className="m3-headline-small text-on-surface">Connect to a Vault</h2>
                      <p className="m3-body-medium text-on-surface-variant">
                        Enter a Vault ID or paste a shareable link to begin.
                      </p>
                    </div>
                    <M3ShapeBadge
                      shape="cookie-9"
                      morphTo="flower"
                      size="lg"
                      tone="primary"
                      interactive
                    >
                      <KeyRound className="h-5 w-5" aria-hidden="true" />
                    </M3ShapeBadge>
                  </div>

                  <form onSubmit={handleConnectVault} className="space-y-4">
                    <M3TextField
                      label="Vault ID or Share Link"
                      placeholder="e.g. vlt_51f0ba6084"
                      value={inputVaultInput}
                      onChange={(e) => {
                        setInputVaultInput(e.target.value);
                        if (connectError) setConnectError(null);
                      }}
                      variant="outlined"
                      shape="squircle"
                      tabularNums
                      autoFocus
                      leadingIcon={<Link2 className="h-4 w-4" aria-hidden="true" />}
                      trailingSlot={
                        inputVaultInput ? (
                          <button
                            type="button"
                            onClick={() => {
                              setInputVaultInput('');
                              setConnectError(null);
                            }}
                            aria-label="Clear Vault ID input"
                            className="inline-flex items-center justify-center w-11 h-11 -mr-2 rounded-full text-on-surface-variant hover:text-on-surface hover:bg-surface-high cursor-pointer transition-colors"
                          >
                            <X className="h-4 w-4" aria-hidden="true" />
                          </button>
                        ) : undefined
                      }
                    />

                    {connectError && (
                      <div
                        role="alert"
                        className="flex items-start gap-2.5 p-3.5 rounded-[20px] bg-error-container text-on-error-container m3-body-small"
                      >
                        <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
                        <span>{connectError}</span>
                      </div>
                    )}

                    <M3SplitButton
                      label={isConnecting ? 'Verifying Vault...' : 'Connect to Vault'}
                      onClick={() => {
                        void attemptConnect(inputVaultInput);
                      }}
                      loading={isConnecting}
                      primaryDisabled={!inputVaultInput.trim()}
                      leadingIcon={<ArrowRight className="h-4 w-4" aria-hidden="true" />}
                      variant="filled"
                      size="lg"
                      fullWidth
                      align="right"
                      menuAriaLabel="Additional connection options"
                      items={[
                        {
                          id: 'paste',
                          label: 'Paste from clipboard',
                          description: 'Fill a Vault ID or share link',
                          icon: <ClipboardPaste className="h-4 w-4" aria-hidden="true" />,
                          onSelect: () => {
                            void handlePasteFromClipboard();
                          },
                        },
                        {
                          id: 'help',
                          label: 'How to find Vault ID',
                          description: showVaultHelp ? 'Hide quick guide' : 'Show step-by-step tip',
                          icon: <HelpCircle className="h-4 w-4" aria-hidden="true" />,
                          onSelect: () => setShowVaultHelp((prev) => !prev),
                        },
                      ]}
                    />
                  </form>

                  {/* Contextual helper drawer */}
                  {showVaultHelp ? (
                    <div className="p-4 rounded-[20px] bg-primary-container/60 text-on-primary-container m3-body-small space-y-1.5 animate-m3-spring-in">
                      <div className="flex items-center justify-between gap-2">
                        <span className="m3-label-large">Finding your Vault ID</span>
                        <button
                          type="button"
                          onClick={() => setShowVaultHelp(false)}
                          aria-label="Close help"
                          className="inline-flex items-center justify-center w-11 h-11 -mr-2 rounded-full hover:bg-primary/15 cursor-pointer"
                        >
                          <X className="h-4 w-4" aria-hidden="true" />
                        </button>
                      </div>
                      <p className="leading-relaxed">
                        Open the LazyVault app on your Android phone, select a folder to share, configure expiry or passcode options, and tap <strong>Share Link</strong>. Paste the copied link or <code className="font-mono">vlt_…</code> ID above.
                      </p>
                    </div>
                  ) : (
                    <div className="flex items-center justify-between gap-3 pt-2 border-t border-outline-variant/40">
                      <span className="m3-body-small text-on-surface-variant">
                        Need a Vault ID? Open LazyVault on Android and tap Share Link.
                      </span>
                      <button
                        type="button"
                        onClick={() => setShowVaultHelp(true)}
                        className="shrink-0 m3-label-medium text-primary hover:underline min-h-[44px] px-2 cursor-pointer"
                      >
                        Guide
                      </button>
                    </div>
                  )}
                </div>
              </div>
            </section>

            {/* Bento Highlight Cards */}
            <section className="grid grid-cols-1 md:grid-cols-3 gap-4 sm:gap-5">
              <article className="rounded-[28px] bg-surface-low border border-outline-variant/40 p-6 flex flex-col gap-4 transition-[background-color,transform] duration-[380ms] ease-m3-spatial hover:bg-surface-container">
                <div className="flex items-center justify-between">
                  <M3ShapeBadge
                    shape="cookie-9"
                    morphTo="circle"
                    size="lg"
                    tone="primary"
                    interactive
                  >
                    <Clock className="h-6 w-6" aria-hidden="true" />
                  </M3ShapeBadge>
                  <span className="px-2.5 py-1 rounded-full bg-surface-high text-on-surface-variant m3-label-small">
                    Zero-Trust
                  </span>
                </div>
                <div className="space-y-1.5">
                  <h3 className="m3-title-large text-on-surface">Zero-Trust Lease</h3>
                  <p className="m3-body-medium text-on-surface-variant">
                    Every vault link carries an automatic expiration timer, optional passcode gate, and instant manual revocation from your phone.
                  </p>
                </div>
              </article>

              <article className="rounded-[28px] bg-surface-container border border-outline-variant/40 p-6 flex flex-col gap-4 transition-[background-color,transform] duration-[380ms] ease-m3-spatial hover:bg-surface-high">
                <div className="flex items-center justify-between">
                  <M3ShapeBadge
                    shape="clover"
                    morphTo="flower"
                    size="lg"
                    tone="secondary"
                    interactive
                  >
                    <Zap className="h-6 w-6" aria-hidden="true" />
                  </M3ShapeBadge>
                  <span className="px-2.5 py-1 rounded-full bg-surface-highest text-on-surface-variant m3-label-small">
                    Encrypted
                  </span>
                </div>
                <div className="space-y-1.5">
                  <h3 className="m3-title-large text-on-surface">Direct WebRTC P2P</h3>
                  <p className="m3-body-medium text-on-surface-variant">
                    Approved bytes stream directly between phone and browser with zero resting cloud copies and ephemeral relay fallback.
                  </p>
                </div>
              </article>

              <article className="rounded-[28px] bg-surface-high border border-outline-variant/40 p-6 flex flex-col gap-4 transition-[background-color,transform] duration-[380ms] ease-m3-spatial hover:bg-surface-highest">
                <div className="flex items-center justify-between">
                  <M3ShapeBadge
                    shape="gem"
                    morphTo="cookie-7"
                    size="lg"
                    tone="tertiary"
                    interactive
                  >
                    <Fingerprint className="h-6 w-6" aria-hidden="true" />
                  </M3ShapeBadge>
                  <span className="px-2.5 py-1 rounded-full bg-surface-low text-on-surface-variant m3-label-small">
                    RFC 6234
                  </span>
                </div>
                <div className="space-y-1.5">
                  <h3 className="m3-title-large text-on-surface">Streaming SHA-256</h3>
                  <p className="m3-body-medium text-on-surface-variant">
                    Incoming chunks are hashed progressively in memory to verify bit-for-bit integrity before saving to your device.
                  </p>
                </div>
              </article>
            </section>

            {/* Horizontal Multi-Browse Carousel */}
            <section id="how-it-works" className="space-y-5 scroll-mt-24">
              <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
                <div className="space-y-1">
                  <span className="m3-label-large text-primary">How LazyVault Works</span>
                  <h2 className="m3-headline-medium text-on-surface">
                    Private transfer, step by step
                  </h2>
                </div>
                <p className="m3-body-medium text-on-surface-variant">
                  Swipe or use arrow keys to explore each security guarantee.
                </p>
              </div>

              <M3Carousel ariaLabel="LazyVault workflow and security guarantees">
                {WORKFLOW_SLIDES.map((slide) => (
                  <M3CarouselItem key={slide.step}>
                    <div className="h-full rounded-[28px] bg-surface-container border border-outline-variant/45 p-6 flex flex-col justify-between gap-5 transition-[background-color,border-color] duration-200 hover:bg-surface-high hover:border-outline-variant">
                      <div className="space-y-4">
                        <div className="flex items-center justify-between gap-3">
                          <M3ShapeBadge
                            shape={slide.shape}
                            morphTo={slide.morphTo}
                            size="md"
                            tone={slide.tone}
                            interactive
                          >
                            {slide.icon}
                          </M3ShapeBadge>
                          <div className="flex items-center gap-2">
                            <span className="px-2.5 py-1 rounded-full bg-surface-high text-on-surface-variant m3-label-small">
                              {slide.tag}
                            </span>
                            <span className="font-mono text-xs font-semibold text-on-surface-variant tabular-nums">
                              {slide.step}
                            </span>
                          </div>
                        </div>

                        <div className="space-y-2">
                          <h3 className="m3-title-large text-on-surface">{slide.title}</h3>
                          <p className="m3-body-medium text-on-surface-variant leading-relaxed">
                            {slide.summary}
                          </p>
                        </div>
                      </div>
                    </div>
                  </M3CarouselItem>
                ))}
              </M3Carousel>
            </section>
          </main>

          <footer className="relative z-10 border-t border-outline-variant/40 bg-surface-low/80 backdrop-blur-md py-5 px-4 sm:px-6">
            <div className="max-w-6xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-2 text-center sm:text-left m3-body-small text-on-surface-variant">
              <span>LazyVault • Private Peer-to-Peer File Transfer Protocol</span>
              <span>Zero cloud copies • On-device approval</span>
            </div>
          </footer>
        </div>
      </ErrorBoundary>
    );
  }

  // Render Password Gate if locked
  if (isLocked && vaultId) {
    return (
      <ErrorBoundary>
        <PasswordGate
          vaultId={vaultId}
          backendUrl={backendUrl}
          onUnlocked={() => {
            sessionStorage.setItem(`vault_auth_${vaultId}`, 'unlocked');
            setIsLocked(false);
            fetchCatalog();
          }}
          onBack={handleResetToConnect}
        />
      </ErrorBoundary>
    );
  }

  const rootHashPreview = catalog?.root_hash
    ? `${catalog.root_hash.slice(0, 10)}…${catalog.root_hash.slice(-6)}`
    : null;

  return (
    <ErrorBoundary>
      <div className="relative min-h-screen bg-surface text-on-surface flex flex-col font-sans overflow-x-clip">
        {/* Fixed living ambient M3E backdrop matching Connect/Home screen (calmer opacity for crisp readability) */}
        <div
          className="pointer-events-none fixed inset-0 overflow-hidden z-0 m3-surface-ambient-workspace"
          aria-hidden="true"
        >
          <M3AmbientShape
            shape="flower"
            tone="primary"
            size={380}
            opacity={0.14}
            animate="drift"
            className="absolute -top-28 -right-24"
          />
          <M3AmbientShape
            shape="clover"
            tone="secondary"
            size={310}
            opacity={0.12}
            animate="spin-slow"
            className="absolute top-[32%] -left-28"
          />
          <M3AmbientShape
            shape="cookie-9"
            tone="tertiary"
            size={260}
            opacity={0.1}
            animate="drift"
            style={{ animationDelay: '-9s' }}
            className="hidden md:block absolute -bottom-24 right-[14%]"
          />
          <div className="absolute -top-24 left-[18%] h-72 w-72 rounded-full bg-primary-container/20 blur-3xl animate-m3-ambient-breathe" />
        </div>

        {/* Top Floating Pill Navigation */}
        <Header
          vaultId={vaultId}
          deviceId={catalog?.device_id}
          itemCount={catalog?.item_count || 0}
          totalSizeBytes={catalog?.total_size_bytes || 0}
          rootHash={catalog?.root_hash}
          lastUpdated={catalog?.updated_at}
          expiresAt={expiresAt}
          hasPassword={hasPassword}
          isLoading={isLoading}
          onRefresh={fetchCatalog}
          onLock={() => {
            if (vaultId) {
              sessionStorage.removeItem(`vault_auth_${vaultId}`);
            }
            setIsLocked(true);
          }}
          onDisconnect={handleResetToConnect}
        />

        {/* Main Content Area */}
        <main className="relative z-10 flex-1 max-w-7xl w-full mx-auto px-3 sm:px-6 py-4 sm:py-6 space-y-5 sm:space-y-6">
          {/* Expressive Bento Workspace Header */}
          <section className="relative z-10 rounded-[28px] bg-surface-low/85 backdrop-blur-md border border-outline-variant/45 p-5 sm:p-6 space-y-5 animate-m3-workspace-enter">
            <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
              <div className="flex items-start sm:items-center gap-3.5 min-w-0">
                <M3ShapeBadge
                  shape="arch"
                  morphTo="cookie-9"
                  size="lg"
                  tone="primary"
                  interactive
                >
                  <Smartphone className="h-6 w-6" aria-hidden="true" />
                </M3ShapeBadge>
                <div className="min-w-0 space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <h1 className="m3-headline-small text-on-surface truncate">
                      {catalog?.device_id || 'Android Storage Node'}
                    </h1>
                    <span className="px-2.5 py-0.5 rounded-full bg-surface-high/90 text-on-surface-variant font-mono text-xs tabular-nums">
                      {vaultId}
                    </span>
                  </div>
                  <div className="flex flex-wrap items-center gap-2 m3-body-small text-on-surface-variant">
                    <span>Direct encrypted WebRTC catalog</span>
                    {rootHashPreview && (
                      <>
                        <span className="text-outline">•</span>
                        <span className="inline-flex items-center gap-1 font-mono text-xs tabular-nums">
                          <ShieldCheck className="h-3.5 w-3.5 text-success" aria-hidden="true" />
                          Root {rootHashPreview}
                        </span>
                      </>
                    )}
                  </div>
                </div>
              </div>

              {/* Connected Button Group Workspace Switcher */}
              <div className="w-full lg:w-auto overflow-x-auto">
                <M3ConnectedButtonGroup<WorkspaceView>
                  ariaLabel="Workspace view"
                  size="sm"
                  value={workspaceView}
                  onChange={setWorkspaceView}
                  options={[
                    {
                      value: 'all',
                      label: 'All',
                      icon: <LayoutGrid className="h-4 w-4" aria-hidden="true" />,
                    },
                    {
                      value: 'files',
                      label: 'Files',
                      icon: <FolderSearch className="h-4 w-4" aria-hidden="true" />,
                    },
                    {
                      value: 'manual',
                      label: 'Manual Request',
                      icon: <Send className="h-4 w-4" aria-hidden="true" />,
                    },
                  ]}
                />
              </div>
            </div>

            {/* Bento Quick Stats Row */}
            <div className="grid grid-cols-2 lg:grid-cols-4 gap-2.5 sm:gap-3">
              <div
                className="group rounded-[20px] bg-surface-container/80 hover:bg-surface-high/90 border border-outline-variant/30 hover:border-outline-variant/55 p-3 sm:p-4 flex flex-col items-start gap-2 sm:flex-row sm:items-center sm:gap-3 transition-[background-color,border-color] duration-200 ease-m3-effects animate-m3-item-enter"
                style={{ animationDelay: '40ms' }}
              >
                <span className="inline-flex shrink-0 transition-transform duration-[320ms] ease-m3-spatial group-hover:scale-105">
                  <M3ShapeBadge shape="clover" morphTo="cookie-9" size="sm" tone="primary" interactive>
                    <HardDrive className="h-4 w-4" aria-hidden="true" />
                  </M3ShapeBadge>
                </span>
                <div className="w-full min-w-0">
                  <div className="m3-label-small text-on-surface-variant">Indexed Files</div>
                  <div className="m3-title-medium text-on-surface tabular-nums leading-tight">
                    {catalog?.item_count || 0}
                  </div>
                </div>
              </div>

              <div
                className="group rounded-[20px] bg-surface-container/80 hover:bg-surface-high/90 border border-outline-variant/30 hover:border-outline-variant/55 p-3 sm:p-4 flex flex-col items-start gap-2 sm:flex-row sm:items-center sm:gap-3 transition-[background-color,border-color] duration-200 ease-m3-effects animate-m3-item-enter"
                style={{ animationDelay: '85ms' }}
              >
                <span className="inline-flex shrink-0 transition-transform duration-[320ms] ease-m3-spatial group-hover:scale-105">
                  <M3ShapeBadge shape="cookie-7" morphTo="flower" size="sm" tone="secondary" interactive>
                    <Zap className="h-4 w-4" aria-hidden="true" />
                  </M3ShapeBadge>
                </span>
                <div className="w-full min-w-0">
                  <div className="m3-label-small text-on-surface-variant">Total Volume</div>
                  <div className="m3-title-medium text-on-surface tabular-nums leading-tight whitespace-nowrap">
                    {formatBytesCompact(catalog?.total_size_bytes || 0)}
                  </div>
                </div>
              </div>

              <div
                className="group rounded-[20px] bg-surface-container/80 hover:bg-surface-high/90 border border-outline-variant/30 hover:border-outline-variant/55 p-3 sm:p-4 flex flex-col items-start gap-2 sm:flex-row sm:items-center sm:gap-3 transition-[background-color,border-color] duration-200 ease-m3-effects animate-m3-item-enter"
                style={{ animationDelay: '130ms' }}
              >
                <span className="inline-flex shrink-0 transition-transform duration-[320ms] ease-m3-spatial group-hover:scale-105">
                  <M3ShapeBadge shape="gem" morphTo="cookie-7" size="sm" tone="tertiary" interactive>
                    <Shield className="h-4 w-4" aria-hidden="true" />
                  </M3ShapeBadge>
                </span>
                <div className="w-full min-w-0">
                  <div className="m3-label-small text-on-surface-variant">Storage Policy</div>
                  <div className="m3-title-medium text-on-surface leading-tight whitespace-nowrap">
                    Zero Cloud
                  </div>
                </div>
              </div>

              <div
                className="group rounded-[20px] bg-surface-container/80 hover:bg-surface-high/90 border border-outline-variant/30 hover:border-outline-variant/55 p-3 sm:p-4 flex flex-col items-start gap-2 sm:flex-row sm:items-center sm:gap-3 transition-[background-color,border-color] duration-200 ease-m3-effects animate-m3-item-enter"
                style={{ animationDelay: '175ms' }}
              >
                <span className="inline-flex shrink-0 transition-transform duration-[320ms] ease-m3-spatial group-hover:scale-105">
                  <M3ShapeBadge shape="cookie-12" morphTo="circle" size="sm" tone="success" interactive>
                    <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
                  </M3ShapeBadge>
                </span>
                <div className="w-full min-w-0">
                  <div className="m3-label-small text-on-surface-variant">Approval Mode</div>
                  <div className="m3-title-medium text-on-surface leading-tight whitespace-nowrap">
                    On-Demand
                  </div>
                </div>
              </div>
            </div>
          </section>

          {/* Files Section (z-20 ensures overflowing M3SplitButton menus paint above Manual Request & Footer) */}
          {(workspaceView === 'all' || workspaceView === 'files') && (
            <section
              key="workspace-files"
              className="relative z-20 space-y-3 animate-m3-view-swap"
              style={{ animationDelay: workspaceView === 'all' ? '90ms' : '0ms' }}
            >
              <CatalogTable
                files={catalog?.files || []}
                vaultId={vaultId}
                onRequestFile={(item) => setActiveTransferFile(item)}
              />
            </section>
          )}

          {/* Manual Request Section */}
          {(workspaceView === 'all' || workspaceView === 'manual') && (
            <section
              key="workspace-manual"
              className="relative z-10 space-y-3 animate-m3-view-swap"
              style={{ animationDelay: workspaceView === 'all' ? '140ms' : '0ms' }}
            >
              <ManualRequestForm onSubmit={(item) => setActiveTransferFile(item)} />
            </section>
          )}
        </main>

        {/* Transfer Modal */}
        {activeTransferFile && (
          <TransferModal
            file={activeTransferFile}
            backendUrl={backendUrl}
            vaultId={vaultId}
            onClose={() => setActiveTransferFile(null)}
          />
        )}

        {/* Footer */}
        <footer className="relative z-10 border-t border-outline-variant/40 bg-surface-low/80 backdrop-blur-md py-4 px-4 sm:px-6 text-center m3-body-small text-on-surface-variant">
          LazyVault • Private Peer-to-Peer File Transfer Protocol
        </footer>
      </div>
    </ErrorBoundary>
  );
};

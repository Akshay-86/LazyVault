import React, { useState, useEffect } from 'react';
import { copyToClipboard } from '../utils/clipboard.js';
import {
  Check,
  Clock,
  Copy,
  HardDrive,
  Home,
  Link2,
  Lock,
  RefreshCw,
} from 'lucide-react';
import { M3ShapeBadge } from './m3/Shapes.js';
import { M3SplitButton, M3ThemePicker } from './m3/Primitives.js';
import { LazyVaultLogo } from './m3/LazyVaultLogo.js';

interface HeaderProps {
  vaultId?: string | null;
  deviceId?: string;
  itemCount: number;
  totalSizeBytes: number;
  rootHash?: string;
  lastUpdated?: number;
  expiresAt?: number | null;
  hasPassword?: boolean;
  isLoading: boolean;
  onRefresh: () => void;
  onLock?: () => void;
  onDisconnect?: () => void;
}

export const Header: React.FC<HeaderProps> = ({
  vaultId,
  deviceId,
  itemCount,
  totalSizeBytes,
  expiresAt,
  hasPassword,
  isLoading,
  onRefresh,
  onLock,
  onDisconnect,
}) => {
  const [copiedState, setCopiedState] = useState<'none' | 'link' | 'id'>('none');
  const [, setTick] = useState(0);

  // Re-calculate relative expiry time dynamically every 10 seconds
  useEffect(() => {
    if (!expiresAt) return;
    const interval = setInterval(() => {
      setTick((t) => t + 1);
    }, 10000);
    return () => clearInterval(interval);
  }, [expiresAt]);

  const formatBytes = (bytes: number) => {
    if (!bytes || bytes <= 0 || isNaN(bytes)) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB', 'TB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
  };

  const formatExpiry = (target: number) => {
    const diff = target - Date.now();
    if (diff <= 0) return 'Expired';
    const hours = Math.floor(diff / (1000 * 60 * 60));
    const mins = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60));
    if (hours > 24) {
      const days = Math.floor(hours / 24);
      return `${days}d left`;
    }
    if (hours > 0) {
      return `${hours}h ${mins}m left`;
    }
    const secs = Math.max(0, Math.floor((diff % (1000 * 60)) / 1000));
    return `${mins}m ${secs}s left`;
  };

  const isExpiringSoon = Boolean(expiresAt && expiresAt - Date.now() < 10 * 60 * 1000);

  const handleCopyShareLink = async () => {
    if (!vaultId) return;
    const shareUrl = `${window.location.origin}/v/${vaultId}`;
    const success = await copyToClipboard(shareUrl);
    if (success) {
      setCopiedState('link');
      setTimeout(() => setCopiedState('none'), 2000);
    }
  };

  const handleCopyVaultId = async () => {
    if (!vaultId) return;
    const success = await copyToClipboard(vaultId);
    if (success) {
      setCopiedState('id');
      setTimeout(() => setCopiedState('none'), 2000);
    }
  };

  const shareMenuItems = [
    ...(vaultId
      ? [
          {
            id: 'copy-link',
            label: 'Copy share link',
            description: 'Direct browser URL for this vault',
            icon: <Link2 className="h-4 w-4" aria-hidden="true" />,
            onSelect: handleCopyShareLink,
          },
          {
            id: 'copy-id',
            label: 'Copy Vault ID',
            description: vaultId,
            icon: <Copy className="h-4 w-4" aria-hidden="true" />,
            onSelect: handleCopyVaultId,
          },
        ]
      : []),
    {
      id: 'refresh-sync',
      label: 'Refresh sync',
      description: 'Re-fetch the latest file catalog',
      icon: (
        <RefreshCw
          className={`h-4 w-4 ${isLoading ? 'animate-spin' : ''}`}
          aria-hidden="true"
        />
      ),
      onSelect: onRefresh,
      disabled: isLoading,
    },
  ];

  const sharePrimaryLabel =
    copiedState === 'link'
      ? 'Link Copied'
      : copiedState === 'id'
      ? 'ID Copied'
      : 'Share Link';

  const sharePrimaryIcon =
    copiedState !== 'none' ? (
      <Check className="h-4 w-4" aria-hidden="true" />
    ) : (
      <Link2 className="h-4 w-4" aria-hidden="true" />
    );

  return (
    <header className="sticky top-0 z-40 px-3 sm:px-6 pt-3 sm:pt-4 pb-2 pointer-events-none">
      <div className="max-w-7xl mx-auto pointer-events-auto rounded-[28px] xl:rounded-full bg-surface-high/90 backdrop-blur-xl border border-outline-variant/45 shadow-m3-pill px-3.5 sm:px-5 py-2.5">
        <div className="flex flex-col xl:flex-row xl:items-center xl:justify-between gap-3">
          {/* Top Row: Brand + Live status on compact, inline on xl */}
          <div className="flex items-center justify-between gap-3 min-w-0">
            <div className="flex items-center gap-3 min-w-0">
              {onDisconnect ? (
                <button
                  type="button"
                  onClick={onDisconnect}
                  title="Disconnect and return to Connect"
                  aria-label="LazyVault home"
                  className="inline-flex items-center gap-2.5 rounded-full pr-2 min-h-[44px] cursor-pointer focus-visible:outline-primary shrink-0"
                >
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
                  <div className="text-left min-w-0">
                    <div className="flex items-center gap-2">
                      <span className="font-display font-bold text-base text-on-surface tracking-tight">
                        LazyVault
                      </span>
                      <span className="hidden sm:inline-flex px-2 py-0.5 rounded-full bg-primary-container text-on-primary-container m3-label-small">
                        P2P
                      </span>
                    </div>
                  </div>
                </button>
              ) : (
                <div className="inline-flex items-center gap-2.5 min-h-[44px] shrink-0">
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
                  <div className="flex items-center gap-2">
                    <span className="font-display font-bold text-base text-on-surface tracking-tight">
                      LazyVault
                    </span>
                    <span className="hidden sm:inline-flex px-2 py-0.5 rounded-full bg-primary-container text-on-primary-container m3-label-small">
                      P2P
                    </span>
                  </div>
                </div>
              )}

              {/* Live Online Status Pill */}
              <div className="hidden sm:inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-success-container text-on-success-container m3-label-medium max-w-[190px]">
                <span className="relative flex h-2 w-2 shrink-0" aria-hidden="true">
                  <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-success opacity-65" />
                  <span className="relative inline-flex rounded-full h-2 w-2 bg-success" />
                </span>
                <span className="truncate">
                  {deviceId
                    ? deviceId.length > 18
                      ? `${deviceId.slice(0, 18)}…`
                      : deviceId
                    : 'Node Online'}
                </span>
              </div>
            </div>

            {/* Mobile right-side quick controls */}
            <div className="flex xl:hidden items-center gap-1.5 shrink-0">
              {hasPassword && onLock && (
                <button
                  type="button"
                  onClick={onLock}
                  title="Lock Vault"
                  aria-label="Lock Vault"
                  className="m3-state-layer inline-flex items-center justify-center w-11 h-11 rounded-full bg-surface-container text-on-surface-variant hover:text-on-surface cursor-pointer transition-colors"
                >
                  <Lock className="h-4 w-4" aria-hidden="true" />
                </button>
              )}
              {onDisconnect && (
                <button
                  type="button"
                  onClick={onDisconnect}
                  title="Disconnect / Home"
                  aria-label="Disconnect and go home"
                  className="m3-state-layer inline-flex items-center justify-center w-11 h-11 rounded-full bg-surface-container text-on-surface-variant hover:text-on-surface cursor-pointer transition-colors"
                >
                  <Home className="h-4 w-4" aria-hidden="true" />
                </button>
              )}
              <M3ThemePicker align="right" />
            </div>
          </div>

          {/* Second / Right Cluster: Stats Pills + Actions */}
          <div className="flex flex-wrap items-center gap-2">
            {/* Mobile online indicator */}
            <div className="sm:hidden inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-full bg-success-container text-on-success-container m3-label-small">
              <span className="relative flex h-2 w-2 shrink-0" aria-hidden="true">
                <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-success opacity-65" />
                <span className="relative inline-flex rounded-full h-2 w-2 bg-success" />
              </span>
              <span>Online</span>
            </div>

            {/* Files & Aggregate Size */}
            <div className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-surface-container text-on-surface m3-label-medium tabular-nums">
              <HardDrive className="h-3.5 w-3.5 text-on-surface-variant shrink-0" aria-hidden="true" />
              <span>{itemCount}</span>
              <span className="text-on-surface-variant">
                {itemCount === 1 ? 'file' : 'files'}
              </span>
              <span className="text-outline">•</span>
              <span className="text-on-surface-variant">{formatBytes(totalSizeBytes)}</span>
            </div>

            {/* Expiration Countdown Pill */}
            {expiresAt && (
              <div
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full m3-label-medium tabular-nums ${
                  isExpiringSoon
                    ? 'bg-warning-container text-on-warning-container'
                    : 'bg-surface-container text-on-surface'
                }`}
              >
                <Clock className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                <span>{formatExpiry(expiresAt)}</span>
              </div>
            )}

            {/* Passcode Protected Badge */}
            {hasPassword && (
              <div className="hidden md:inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-tertiary-container text-on-tertiary-container m3-label-medium">
                <Lock className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                <span>Protected</span>
              </div>
            )}

            {/* Share Split Button */}
            <M3SplitButton
              label={sharePrimaryLabel}
              onClick={vaultId ? handleCopyShareLink : onRefresh}
              leadingIcon={sharePrimaryIcon}
              variant="filled"
              size="sm"
              items={shareMenuItems}
              menuAriaLabel="Vault share and sync actions"
              align="right"
            />

            {/* Desktop Lock, Disconnect & Theme Picker */}
            <div className="hidden xl:flex items-center gap-1.5">
              {hasPassword && onLock && (
                <button
                  type="button"
                  onClick={onLock}
                  title="Lock Vault"
                  aria-label="Lock Vault"
                  className="m3-state-layer inline-flex items-center gap-1.5 min-h-[44px] px-3.5 rounded-full bg-surface-container text-on-surface-variant hover:text-on-surface m3-label-medium cursor-pointer transition-colors"
                >
                  <Lock className="h-4 w-4" aria-hidden="true" />
                  <span>Lock</span>
                </button>
              )}

              {onDisconnect && (
                <button
                  type="button"
                  onClick={onDisconnect}
                  title="Disconnect and return to Connect"
                  aria-label="Disconnect and return home"
                  className="m3-state-layer inline-flex items-center justify-center w-11 h-11 rounded-full bg-surface-container text-on-surface-variant hover:text-on-surface cursor-pointer transition-colors"
                >
                  <Home className="h-4 w-4" aria-hidden="true" />
                </button>
              )}

              <M3ThemePicker align="right" />
            </div>
          </div>
        </div>
      </div>
    </header>
  );
};

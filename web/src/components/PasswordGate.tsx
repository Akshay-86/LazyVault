import React, { useState } from 'react';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Eye,
  EyeOff,
  KeyRound,
  Lock,
} from 'lucide-react';
import { db } from '../firebase.js';
import { doc, getDoc } from 'firebase/firestore';
import { hashStringSha256 } from '../utils/crypto.js';
import { M3AmbientShape, M3ShapeBadge } from './m3/Shapes.js';
import { M3Button, M3TextField, M3ThemePicker } from './m3/Primitives.js';
import { LazyVaultLogo } from './m3/LazyVaultLogo.js';

interface PasswordGateProps {
  vaultId: string;
  backendUrl: string;
  onUnlocked: () => void;
  onBack?: () => void;
}

export const PasswordGate: React.FC<PasswordGateProps> = ({
  vaultId,
  backendUrl,
  onUnlocked,
  onBack,
}) => {
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [isFocused, setIsFocused] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!password) return;

    setIsLoading(true);
    setError(null);

    try {
      // 1. Try checking against Cloud Firestore (Serverless)
      if (db) {
        const docSnap = await getDoc(doc(db, 'vaults', vaultId));
        if (docSnap.exists()) {
          const vaultData = docSnap.data();
          if (vaultData.passwordHash) {
            const enteredHash = await hashStringSha256(password);

            if (enteredHash.toLowerCase() === vaultData.passwordHash.toLowerCase()) {
              onUnlocked();
              return;
            } else {
              throw new Error('Incorrect passcode. Please try again.');
            }
          } else {
            // No password required
            onUnlocked();
            return;
          }
        }
      }

      // 2. Fallback to REST endpoint if configured
      if (backendUrl) {
        const res = await fetch(`${backendUrl}/api/v1/vault/${vaultId}/verify-password`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ password }),
        });

        if (!res.ok) {
          const data = await res.json().catch(() => ({}));
          throw new Error(data.error || 'Incorrect passcode. Please try again.');
        }

        onUnlocked();
      } else {
        throw new Error('Vault not found. Please verify the URL.');
      }
    } catch (err: any) {
      setError(err.message || 'Verification failed');
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="relative min-h-screen bg-surface text-on-surface flex flex-col overflow-hidden m3-surface-ambient">
      {/* Ambient living organic backdrop */}
      <M3AmbientShape
        shape="flower"
        tone="primary"
        size={340}
        opacity={0.22}
        animate="drift"
        className="absolute -top-24 -left-24"
      />
      <M3AmbientShape
        shape="arch"
        tone="secondary"
        size={280}
        opacity={0.2}
        animate="spin-slow"
        className="absolute -bottom-24 -right-20"
      />
      <M3AmbientShape
        shape="cookie-9"
        tone="tertiary"
        size={180}
        opacity={0.16}
        animate="drift"
        style={{ animationDelay: '-6s' }}
        className="hidden sm:block absolute top-1/3 right-[12%]"
      />

      {/* Minimal floating pill top bar */}
      <header className="relative z-20 px-4 sm:px-6 pt-4">
        <div className="max-w-5xl mx-auto flex items-center justify-between gap-3">
          <div className="inline-flex items-center gap-2.5 pl-2 pr-4 py-1.5 rounded-full bg-surface-high/90 backdrop-blur-xl border border-outline-variant/45 shadow-m3-pill">
            <M3ShapeBadge
              shape="clover"
              morphTo="cookie-9"
              size={34}
              tone="primary"
              variant="solid"
              interactive
            >
              <LazyVaultLogo size={16} className="h-4 w-4" />
            </M3ShapeBadge>
            <span className="font-display font-bold text-on-surface tracking-tight">
              LazyVault
            </span>
          </div>

          <M3ThemePicker align="right" />
        </div>
      </header>

      {/* Centered M3E squircle sheet */}
      <main className="relative z-10 flex-1 flex items-center justify-center p-4 sm:p-6">
        <div className="w-full max-w-md rounded-[32px] bg-surface-container border border-outline-variant/50 shadow-m3-modal p-7 sm:p-9 space-y-6 animate-m3-spring-in">
          {/* Morphing organic lock badge & heading */}
          <div className="text-center space-y-3">
            <div className="flex justify-center">
              <M3ShapeBadge
                shape={error ? 'cookie-12' : 'gem'}
                morphTo={error ? 'cookie-7' : 'cookie-9'}
                size="xl"
                tone={error ? 'error' : isFocused ? 'primary' : 'secondary'}
                variant={error || isFocused ? 'solid' : 'container'}
                active={isFocused || Boolean(error)}
                interactive
                animate={error ? 'pulse' : 'none'}
              >
                <Lock className="h-7 w-7" aria-hidden="true" />
              </M3ShapeBadge>
            </div>

            <div className="space-y-1.5">
              <h1 className="m3-headline-small text-on-surface">Passcode Protected</h1>
              <p className="m3-body-medium text-on-surface-variant">
                Enter the passcode set on the host device to unlock and browse this vault.
              </p>
            </div>
          </div>

          {/* Form */}
          <form onSubmit={handleSubmit} className="space-y-4">
            <M3TextField
              label="Vault Passcode"
              type={showPassword ? 'text' : 'password'}
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                if (error) setError(null);
              }}
              onFocus={() => setIsFocused(true)}
              onBlur={() => setIsFocused(false)}
              autoFocus
              autoComplete="current-password"
              placeholder="Enter vault passcode"
              variant="outlined"
              shape="squircle"
              leadingIcon={<KeyRound className="h-4 w-4" aria-hidden="true" />}
              trailingSlot={
                <button
                  type="button"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide passcode' : 'Show passcode'}
                  aria-pressed={showPassword}
                  className="m3-state-layer inline-flex items-center justify-center w-11 h-11 -mr-2 rounded-full text-on-surface-variant hover:text-on-surface cursor-pointer transition-colors"
                >
                  {showPassword ? (
                    <EyeOff className="h-4 w-4" aria-hidden="true" />
                  ) : (
                    <Eye className="h-4 w-4" aria-hidden="true" />
                  )}
                </button>
              }
            />

            {error && (
              <div
                role="alert"
                className="flex items-start gap-2.5 p-3.5 rounded-[20px] bg-error-container text-on-error-container m3-body-small"
              >
                <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            <div className="space-y-2.5 pt-1">
              <M3Button
                type="submit"
                variant="filled"
                size="lg"
                fullWidth
                loading={isLoading}
                disabled={!password}
                trailingIcon={<ArrowRight className="h-4 w-4" aria-hidden="true" />}
              >
                {isLoading ? 'Verifying Passcode...' : 'Unlock Vault'}
              </M3Button>

              {onBack && (
                <M3Button
                  type="button"
                  variant="tonal"
                  size="md"
                  fullWidth
                  leadingIcon={<ArrowLeft className="h-4 w-4" aria-hidden="true" />}
                  onClick={onBack}
                >
                  Back to Connect
                </M3Button>
              )}
            </div>
          </form>

          {/* Vault ID badge */}
          <div className="pt-4 border-t border-outline-variant/45 flex items-center justify-between gap-3">
            <span className="m3-label-medium text-on-surface-variant">Target Vault</span>
            <span className="px-3 py-1 rounded-full bg-surface-high text-on-surface font-mono text-xs tabular-nums break-all">
              {vaultId}
            </span>
          </div>
        </div>
      </main>
    </div>
  );
};

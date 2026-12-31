import React, { useState } from 'react';
import { CatalogItem } from '../types.js';
import { M3ShapeBadge } from './m3/Shapes.tsx';
import { M3Button, M3TextField } from './m3/Primitives.tsx';
import {
  Search,
  Send,
  X,
  AlertCircle,
  FolderSearch,
  Hash,
  CheckCircle2,
} from 'lucide-react';

interface ManualRequestFormProps {
  onSubmit: (item: CatalogItem) => void;
}

const HEX_64_REGEX = /^[a-fA-F0-9]{64}$/;
const HEX_CHARS_REGEX = /^[a-fA-F0-9]*$/;

export const ManualRequestForm: React.FC<ManualRequestFormProps> = ({ onSubmit }) => {
  const [isOpen, setIsOpen] = useState(false);
  const [path, setPath] = useState('');
  const [sha256, setSha256] = useState('');
  const [validationError, setValidationError] = useState<string | null>(null);

  const trimmedPath = path.trim();
  const trimmedSha = sha256.trim().toLowerCase();
  const hexLength = trimmedSha.length;
  const hasInvalidHexChars = hexLength > 0 && !HEX_CHARS_REGEX.test(trimmedSha);
  const isShaValid = HEX_64_REGEX.test(trimmedSha);
  const isReady = trimmedPath.length > 0 && isShaValid;

  const handleClose = () => {
    setIsOpen(false);
    setValidationError(null);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setValidationError(null);

    if (!trimmedPath) {
      setValidationError('Storage path is required.');
      return;
    }

    if (!trimmedSha) {
      setValidationError('SHA-256 checksum is required.');
      return;
    }

    if (!HEX_64_REGEX.test(trimmedSha)) {
      setValidationError('Invalid SHA-256 checksum. Must be exactly 64 hexadecimal characters.');
      return;
    }

    const filename = trimmedPath.split(/[/\\]/).pop() || 'custom_file';
    onSubmit({
      path: trimmedPath,
      name: filename,
      size: 0,
      sha256: trimmedSha,
      mtime: Date.now(),
    });
    setIsOpen(false);
    setPath('');
    setSha256('');
    setValidationError(null);
  };

  if (!isOpen) {
    return (
      <M3Button
        variant="tonal"
        size="sm"
        shape="pill"
        leadingIcon={<Search className="h-4 w-4" />}
        onClick={() => setIsOpen(true)}
      >
        Request by Path
      </M3Button>
    );
  }

  return (
    <form
      onSubmit={handleSubmit}
      onKeyDown={(e) => {
        if (e.key === 'Escape') handleClose();
      }}
      className="w-full max-w-2xl p-5 sm:p-6 bg-surface-low border border-outline-variant/45 rounded-[28px] space-y-5 animate-m3-spring-in"
    >
      {/* Header */}
      <div className="flex items-start justify-between gap-4">
        <div className="flex items-start gap-3.5 min-w-0">
          <M3ShapeBadge
            shape="gem"
            morphTo="cookie-7"
            tone="tertiary"
            size="md"
            interactive
            className="shrink-0 mt-0.5"
          >
            <FolderSearch className="h-5 w-5" strokeWidth={2} />
          </M3ShapeBadge>
          <div className="min-w-0 space-y-0.5">
            <h4 className="m3-title-large text-on-surface">
              Request File by Path &amp; Hash
            </h4>
            <p className="m3-body-medium text-on-surface-variant">
              Specify the exact Android storage path and its 64-character SHA-256 digest to dispatch a verified transfer request.
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={handleClose}
          aria-label="Close manual request form"
          className="m3-state-layer inline-flex items-center justify-center min-w-[44px] min-h-[44px] rounded-full bg-surface-high text-on-surface-variant hover:text-on-surface cursor-pointer shrink-0 transition-[background-color,transform] duration-200 ease-m3-spatial active:scale-95"
        >
          <X className="h-[18px] w-[18px]" />
        </button>
      </div>

      {/* Form Fields */}
      <div className="grid grid-cols-1 gap-4">
        <M3TextField
          label="Storage Path"
          variant="outlined"
          shape="squircle"
          required
          value={path}
          onChange={(e) => {
            setPath(e.target.value);
            if (validationError) setValidationError(null);
          }}
          placeholder="/storage/emulated/0/Documents/report.pdf"
          helperText="Full path on your host Android device."
          leadingIcon={<FolderSearch className="h-[18px] w-[18px]" />}
          tabularNums
        />

        <M3TextField
          label="SHA-256 Checksum"
          variant="outlined"
          shape="squircle"
          required
          value={sha256}
          onChange={(e) => {
            setSha256(e.target.value);
            if (validationError) setValidationError(null);
          }}
          placeholder="64-character hexadecimal SHA-256 hash"
          leadingIcon={<Hash className="h-[18px] w-[18px]" />}
          tabularNums
          error={
            hasInvalidHexChars
              ? 'Contains non-hexadecimal characters (use 0–9, a–f only).'
              : undefined
          }
          helperText={
            !hasInvalidHexChars
              ? isShaValid
                ? 'Valid 64-character SHA-256 digest ready for verification.'
                : 'Required for zero-trust bit-for-bit verification.'
              : undefined
          }
          trailingSlot={
            <span
              aria-live="polite"
              className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full m3-label-small tabular-nums whitespace-nowrap transition-colors duration-200 ${
                isShaValid
                  ? 'bg-success-container text-on-success-container'
                  : hasInvalidHexChars || hexLength > 64
                  ? 'bg-error-container text-on-error-container'
                  : 'bg-surface-high text-on-surface-variant'
              }`}
            >
              {isShaValid && <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />}
              <span>{hexLength} / 64 hex</span>
            </span>
          }
        />
      </div>

      {/* Tonal Validation Banner */}
      {validationError && (
        <div
          role="alert"
          className="flex items-start gap-2.5 p-3.5 rounded-[18px] bg-error-container text-on-error-container m3-body-small"
        >
          <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
          <span className="font-medium leading-snug">{validationError}</span>
        </div>
      )}

      {/* Action Buttons */}
      <div className="flex flex-col-reverse sm:flex-row sm:items-center justify-between gap-3 pt-1">
        <div className="m3-body-small text-on-surface-variant flex items-center gap-2">
          <span
            className={`w-2 h-2 rounded-full transition-colors duration-200 ${
              isReady ? 'bg-success' : 'bg-outline-variant'
            }`}
            aria-hidden="true"
          />
          <span>
            {isReady ? 'Ready to send approval prompt' : 'Enter path and 64-hex hash to continue'}
          </span>
        </div>

        <div className="flex items-center justify-end gap-2.5">
          <M3Button variant="tonal" size="md" shape="pill" onClick={handleClose}>
            Cancel
          </M3Button>
          <M3Button
            type="submit"
            variant="filled"
            size="md"
            shape="pill"
            disabled={!trimmedPath || !trimmedSha}
            leadingIcon={<Send className="h-4 w-4" />}
          >
            Request File
          </M3Button>
        </div>
      </div>
    </form>
  );
};

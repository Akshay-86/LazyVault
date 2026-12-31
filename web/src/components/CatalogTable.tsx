import React, { useMemo, useState, useEffect, useRef } from 'react';
import { CatalogItem } from '../types.js';
import { copyToClipboard } from '../utils/clipboard.js';
import { M3ShapeBadge, M3ShapeName, M3ShapeTone } from './m3/Shapes.tsx';
import {
  M3Button,
  M3ConnectedButtonGroup,
  M3FilterChip,
  M3Slider,
  M3SplitButton,
  M3Switch,
  M3TextField,
} from './m3/Primitives.tsx';
import {
  Search,
  FileCode,
  FileArchive,
  FileText,
  FileImage,
  FileVideo,
  FileAudio,
  File,
  Copy,
  Check,
  Download,
  FolderOpen,
  Link2,
  X,
  LayoutGrid,
  List,
  AlertTriangle,
  RotateCcw,
  SlidersHorizontal,
  Hash,
} from 'lucide-react';

interface CatalogTableProps {
  files: CatalogItem[];
  vaultId?: string | null;
  onRequestFile: (item: CatalogItem) => void;
}

type CategoryFilter = 'all' | 'media' | 'docs' | 'archives' | 'code' | 'large';
type ViewMode = 'table' | 'grid';

const LARGE_FILE_THRESHOLD = 100 * 1024 * 1024; // 100 MB

const MEDIA_EXTS = ['png', 'jpg', 'jpeg', 'gif', 'svg', 'webp', 'heic', 'mp4', 'mov', 'avi', 'mkv', 'webm', 'mp3', 'wav', 'flac', 'aac', 'm4a'];
const IMAGE_EXTS = ['png', 'jpg', 'jpeg', 'gif', 'svg', 'webp', 'heic'];
const VIDEO_EXTS = ['mp4', 'mov', 'avi', 'mkv', 'webm'];
const AUDIO_EXTS = ['mp3', 'wav', 'flac', 'aac', 'm4a'];
const DOCS_EXTS = ['txt', 'md', 'pdf', 'doc', 'docx', 'xlsx', 'xls', 'pptx', 'ppt', 'csv', 'rtf'];
const ARCHIVE_EXTS = ['zip', 'tar', 'gz', 'bz2', '7z', 'rar', 'xz'];
const CODE_EXTS = ['json', 'yaml', 'yml', 'xml', 'sql', 'js', 'jsx', 'ts', 'tsx', 'kt', 'java', 'py', 'go', 'rs', 'c', 'cpp', 'h', 'sh', 'html', 'css', 'scss', 'toml'];

function getExtension(name: string): string {
  const parts = (name || '').split('.');
  return parts.length > 1 ? (parts.pop() || '').toLowerCase() : '';
}

function getFileCategory(file: CatalogItem): Exclude<CategoryFilter, 'all' | 'large'> | 'other' {
  const ext = getExtension(file.name);
  if (MEDIA_EXTS.includes(ext)) return 'media';
  if (DOCS_EXTS.includes(ext)) return 'docs';
  if (ARCHIVE_EXTS.includes(ext)) return 'archives';
  if (CODE_EXTS.includes(ext)) return 'code';
  return 'other';
}

function matchesCategory(file: CatalogItem, category: CategoryFilter): boolean {
  if (category === 'all') return true;
  if (category === 'large') return (file.size || 0) >= LARGE_FILE_THRESHOLD;
  return getFileCategory(file) === category;
}

function getFileVisualMeta(name: string): {
  shape: M3ShapeName;
  morphTo: M3ShapeName;
  tone: M3ShapeTone;
  icon: React.ReactNode;
  typeLabel: string;
} {
  const ext = getExtension(name);
  if (ARCHIVE_EXTS.includes(ext)) {
    return {
      shape: 'cookie-9',
      morphTo: 'circle',
      tone: 'warning',
      icon: <FileArchive className="h-[18px] w-[18px]" strokeWidth={2} />,
      typeLabel: ext.toUpperCase() || 'ARCHIVE',
    };
  }
  if (IMAGE_EXTS.includes(ext)) {
    return {
      shape: 'flower',
      morphTo: 'circle',
      tone: 'info',
      icon: <FileImage className="h-[18px] w-[18px]" strokeWidth={2} />,
      typeLabel: ext.toUpperCase() || 'IMAGE',
    };
  }
  if (VIDEO_EXTS.includes(ext)) {
    return {
      shape: 'flower',
      morphTo: 'squircle',
      tone: 'tertiary',
      icon: <FileVideo className="h-[18px] w-[18px]" strokeWidth={2} />,
      typeLabel: ext.toUpperCase() || 'VIDEO',
    };
  }
  if (AUDIO_EXTS.includes(ext)) {
    return {
      shape: 'flower',
      morphTo: 'circle',
      tone: 'success',
      icon: <FileAudio className="h-[18px] w-[18px]" strokeWidth={2} />,
      typeLabel: ext.toUpperCase() || 'AUDIO',
    };
  }
  if (CODE_EXTS.includes(ext)) {
    return {
      shape: 'gem',
      morphTo: 'squircle',
      tone: 'secondary',
      icon: <FileCode className="h-[18px] w-[18px]" strokeWidth={2} />,
      typeLabel: ext.toUpperCase() || 'CODE',
    };
  }
  if (DOCS_EXTS.includes(ext)) {
    return {
      shape: 'arch',
      morphTo: 'squircle',
      tone: 'primary',
      icon: <FileText className="h-[18px] w-[18px]" strokeWidth={2} />,
      typeLabel: ext.toUpperCase() || 'DOC',
    };
  }
  return {
    shape: 'clover',
    morphTo: 'circle',
    tone: 'surface-high',
    icon: <File className="h-[18px] w-[18px]" strokeWidth={2} />,
    typeLabel: ext ? ext.toUpperCase() : 'FILE',
  };
}

function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0 || isNaN(bytes)) return '0 B';
  const k = 1024;
  const sizes = ['B', 'KB', 'MB', 'GB', 'TB'];
  const i = Math.min(sizes.length - 1, Math.floor(Math.log(bytes) / Math.log(k)));
  return `${parseFloat((bytes / Math.pow(k, i)).toFixed(i === 0 ? 0 : 2))} ${sizes[i]}`;
}

function formatMtime(mtime?: number): string {
  if (!mtime || mtime <= 0 || isNaN(mtime)) return '—';
  const ms = mtime < 1e12 ? mtime * 1000 : mtime;
  const date = new Date(ms);
  if (isNaN(date.getTime())) return '—';
  return date.toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
    year: date.getFullYear() !== new Date().getFullYear() ? 'numeric' : undefined,
  });
}

function truncateHash(hash: string): string {
  if (!hash) return 'N/A';
  if (hash.length <= 16) return hash;
  return `${hash.slice(0, 8)}…${hash.slice(-6)}`;
}

export const CatalogTable: React.FC<CatalogTableProps> = ({ files, vaultId, onRequestFile }) => {
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState<CategoryFilter>('all');
  const [viewMode, setViewMode] = useState<ViewMode>('table');
  const [showHashes, setShowHashes] = useState(false);
  const [minSizeBytes, setMinSizeBytes] = useState(0);
  const [copiedHash, setCopiedHash] = useState<string | null>(null);
  const [copiedLink, setCopiedLink] = useState<string | null>(null);
  const [feedbackBanner, setFeedbackBanner] = useState<string | null>(null);
  const feedbackTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const showFeedback = (message: string) => {
    setFeedbackBanner(message);
    if (feedbackTimerRef.current) clearTimeout(feedbackTimerRef.current);
    feedbackTimerRef.current = setTimeout(() => setFeedbackBanner(null), 2400);
  };

  useEffect(() => {
    return () => {
      if (feedbackTimerRef.current) clearTimeout(feedbackTimerRef.current);
    };
  }, []);

  const maxFileSizeBytes = useMemo(() => {
    if (files.length === 0) return 0;
    return files.reduce((max, f) => Math.max(max, f.size || 0), 0);
  }, [files]);

  // Clamp minSizeBytes if catalog changes to smaller files
  useEffect(() => {
    if (minSizeBytes > maxFileSizeBytes) {
      setMinSizeBytes(0);
    }
  }, [maxFileSizeBytes, minSizeBytes]);

  const totalCatalogBytes = useMemo(
    () => files.reduce((acc, f) => acc + (f.size || 0), 0),
    [files]
  );

  const categoryCounts = useMemo(() => {
    const counts: Record<CategoryFilter, number> = {
      all: files.length,
      media: 0,
      docs: 0,
      archives: 0,
      code: 0,
      large: 0,
    };
    for (const f of files) {
      const cat = getFileCategory(f);
      if (cat === 'media' || cat === 'docs' || cat === 'archives' || cat === 'code') {
        counts[cat] += 1;
      }
      if ((f.size || 0) >= LARGE_FILE_THRESHOLD) {
        counts.large += 1;
      }
    }
    return counts;
  }, [files]);

  const sliderStep = useMemo(() => {
    if (maxFileSizeBytes <= 0) return 1;
    // Around ~100 clean steps
    const raw = maxFileSizeBytes / 100;
    if (raw >= 1024 * 1024) return 1024 * 1024;
    if (raw >= 64 * 1024) return 64 * 1024;
    if (raw >= 1024) return 1024;
    return 1;
  }, [maxFileSizeBytes]);

  const canShowSizeSlider = files.length > 0 && maxFileSizeBytes > 0;

  const filteredFiles = useMemo(() => {
    const term = search.trim().toLowerCase();
    return files.filter((f) => {
      if (!matchesCategory(f, category)) return false;
      if ((f.size || 0) < minSizeBytes) return false;
      if (!term) return true;
      const name = (f.name || '').toLowerCase();
      const path = (f.path || '').toLowerCase();
      const hash = (f.sha256 || '').toLowerCase();
      return name.includes(term) || path.includes(term) || hash.includes(term);
    });
  }, [files, search, category, minSizeBytes]);

  const filteredBytes = useMemo(
    () => filteredFiles.reduce((acc, f) => acc + (f.size || 0), 0),
    [filteredFiles]
  );

  const hasActiveFilters = search.trim().length > 0 || category !== 'all' || minSizeBytes > 0;

  const resetFilters = () => {
    setSearch('');
    setCategory('all');
    setMinSizeBytes(0);
  };

  const copyFileLink = async (file: CatalogItem) => {
    const origin = window.location.origin;
    const base = vaultId ? `${origin}/v/${vaultId}` : window.location.href.split('?')[0];
    const url = `${base}?file=${encodeURIComponent(file.name)}`;
    const success = await copyToClipboard(url);
    if (success) {
      setCopiedLink(file.sha256 || file.path || file.name);
      showFeedback(`Direct link copied for ${file.name}`);
      setTimeout(() => setCopiedLink(null), 2200);
    }
  };

  const handleCopyHash = async (file: CatalogItem) => {
    if (!file.sha256) return;
    const success = await copyToClipboard(file.sha256);
    if (success) {
      setCopiedHash(file.sha256);
      showFeedback(`SHA-256 copied for ${file.name}`);
      setTimeout(() => setCopiedHash(null), 2200);
    }
  };

  const chipItems: { key: CategoryFilter; label: string }[] = [
    { key: 'all', label: 'All' },
    { key: 'media', label: 'Media' },
    { key: 'docs', label: 'Docs' },
    { key: 'archives', label: 'Archives' },
    { key: 'code', label: 'Code' },
    { key: 'large', label: 'Large 100MB+' },
  ];

  const getSplitItems = (file: CatalogItem) => {
    const linkKey = file.sha256 || file.path || file.name;
    const isLinkCopied = copiedLink === linkKey;
    const isHashCopied = Boolean(file.sha256 && copiedHash === file.sha256);

    return [
      {
        id: 'copy-link',
        label: isLinkCopied ? 'Link Copied!' : 'Copy Direct Link',
        description: 'Shareable URL targeting this file',
        icon: isLinkCopied ? (
          <Check className="h-4 w-4 text-success" />
        ) : (
          <Link2 className="h-4 w-4 text-on-surface-variant" />
        ),
        onSelect: () => {
          void copyFileLink(file);
        },
      },
      {
        id: 'copy-hash',
        label: isHashCopied ? 'SHA-256 Copied!' : 'Copy SHA-256 Hash',
        description: file.sha256 ? truncateHash(file.sha256) : 'Hash unavailable',
        icon: isHashCopied ? (
          <Check className="h-4 w-4 text-success" />
        ) : (
          <Copy className="h-4 w-4 text-on-surface-variant" />
        ),
        disabled: !file.sha256,
        onSelect: () => {
          void handleCopyHash(file);
        },
      },
    ];
  };

  return (
    <section
      aria-label="Vault file catalog"
      className="bg-surface-low/85 backdrop-blur-md rounded-[28px] border border-outline-variant/45 transition-colors duration-200 ease-m3-effects"
    >
      {/* Top Header & Metadata Pills */}
      <div className="p-4 sm:p-5 bg-surface-container/65 rounded-t-[28px] border-b border-outline-variant/35 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2.5 min-w-0">
            <h2 className="m3-title-large text-on-surface">Vault Files</h2>
            <span className="inline-flex items-center px-3 py-1 rounded-full bg-secondary-container text-on-secondary-container m3-label-medium tabular-nums">
              {hasActiveFilters
                ? `${filteredFiles.length} / ${files.length} files`
                : `${files.length} ${files.length === 1 ? 'file' : 'files'}`}
            </span>
            <span className="inline-flex items-center px-3 py-1 rounded-full bg-surface-high text-on-surface-variant m3-label-medium tabular-nums">
              {hasActiveFilters
                ? `${formatBytes(filteredBytes)} of ${formatBytes(totalCatalogBytes)}`
                : formatBytes(totalCatalogBytes)}
            </span>
          </div>

          <div className="flex items-center gap-2 self-start sm:self-auto">
            {feedbackBanner && (
              <span
                role="status"
                aria-live="polite"
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-success-container text-on-success-container m3-label-medium animate-m3-spring-in"
              >
                <Check className="h-3.5 w-3.5 shrink-0" strokeWidth={2.5} />
                <span className="truncate max-w-[200px]">{feedbackBanner}</span>
              </span>
            )}
            <M3ConnectedButtonGroup<ViewMode>
              ariaLabel="Switch catalog layout"
              size="sm"
              value={viewMode}
              onChange={setViewMode}
              options={[
                {
                  value: 'table',
                  label: 'Table',
                  icon: <List className="h-4 w-4" />,
                  ariaLabel: 'Table view',
                },
                {
                  value: 'grid',
                  label: 'Bento',
                  icon: <LayoutGrid className="h-4 w-4" />,
                  ariaLabel: 'Bento grid view',
                },
              ]}
            />
          </div>
        </div>

        {/* Pill Search Bar */}
        <div className="flex flex-col lg:flex-row lg:items-center gap-3">
          <M3TextField
            variant="filled"
            shape="pill"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search files by name, path, or SHA-256 hash…"
            aria-label="Search vault files"
            containerClassName="flex-1 min-w-0"
            leadingIcon={<Search className="h-[18px] w-[18px]" />}
            trailingSlot={
              search.length > 0 ? (
                <button
                  type="button"
                  onClick={() => setSearch('')}
                  aria-label="Clear search"
                  className="m3-state-layer inline-flex items-center justify-center min-w-[44px] min-h-[44px] px-3 rounded-full bg-surface-highest text-on-surface-variant hover:text-on-surface m3-label-medium cursor-pointer transition-colors"
                >
                  <X className="h-3.5 w-3.5 mr-1" />
                  <span>Clear</span>
                </button>
              ) : undefined
            }
          />
        </div>

        {/* M3 Filter Chips Row */}
        <div
          role="group"
          aria-label="Filter files by category"
          className="flex items-center gap-2 overflow-x-auto pb-0.5 -mx-1 px-1 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden sm:flex-wrap sm:overflow-visible"
        >
          {chipItems.map((chip) => (
            <M3FilterChip
              key={chip.key}
              label={chip.label}
              count={categoryCounts[chip.key]}
              selected={category === chip.key}
              onToggle={() =>
                setCategory((prev) => (prev === chip.key && chip.key !== 'all' ? 'all' : chip.key))
              }
              className="shrink-0"
            />
          ))}
        </div>

        {/* Inline Controls Toolbar: SHA-256 Switch + Min File Size Slider */}
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pt-3 border-t border-outline-variant/30">
          <div className="flex flex-wrap items-center gap-3 shrink-0">
            <M3Switch
              checked={showHashes}
              onChange={setShowHashes}
              label="Show SHA-256"
              description="Inline checksum verification"
            />
          </div>

          {canShowSizeSlider && (
            <div className="flex flex-1 flex-col sm:flex-row sm:items-center gap-3 md:max-w-md min-w-0">
              <label
                htmlFor="catalog-min-size-slider"
                className="flex items-center gap-2 text-on-surface-variant shrink-0 cursor-pointer"
              >
                <SlidersHorizontal className="h-4 w-4 text-primary" aria-hidden="true" />
                <span className="m3-label-medium">Min size</span>
              </label>
              <div className="flex-1 min-w-[160px]">
                <M3Slider
                  id="catalog-min-size-slider"
                  min={0}
                  max={maxFileSizeBytes}
                  step={sliderStep}
                  value={minSizeBytes}
                  onChange={setMinSizeBytes}
                  formatValue={(val) => (val <= 0 ? 'Any (0 B)' : `≥ ${formatBytes(val)}`)}
                  showValueLabel
                />
              </div>
              {minSizeBytes > 0 && (
                <button
                  type="button"
                  onClick={() => setMinSizeBytes(0)}
                  className="m3-state-layer inline-flex items-center justify-center gap-1.5 min-h-[44px] px-3.5 rounded-full bg-secondary-container text-on-secondary-container m3-label-medium cursor-pointer shrink-0 transition-[transform,background-color] duration-[300ms] ease-m3-spatial active:scale-95"
                >
                  <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Reset</span>
                </button>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Content Area */}
      {filteredFiles.length === 0 ? (
        <div className="py-16 px-6 text-center flex flex-col items-center justify-center gap-4 animate-m3-view-swap">
          <M3ShapeBadge
            shape="cookie-12"
            tone="secondary"
            size="xl"
            animate="drift"
            morphTo="circle"
          >
            <FolderOpen className="h-7 w-7" strokeWidth={1.75} />
          </M3ShapeBadge>
          <div className="space-y-1.5 max-w-sm">
            <h3 className="m3-title-medium text-on-surface">
              {files.length === 0 ? 'No files indexed yet' : 'No matching files'}
            </h3>
            <p className="m3-body-medium text-on-surface-variant">
              {files.length === 0
                ? 'Tap "Sync Catalog" in your LazyVault Android app to publish files here.'
                : 'Try adjusting your search query, category chip, or minimum file size slider.'}
            </p>
          </div>
          {hasActiveFilters && (
            <M3Button
              variant="tonal"
              size="sm"
              leadingIcon={<RotateCcw className="h-4 w-4" />}
              onClick={resetFilters}
            >
              Reset all filters
            </M3Button>
          )}
        </div>
      ) : viewMode === 'grid' ? (
        /* ================= BENTO GRID VIEW ================= */
        <div
          key="catalog-grid"
          className="p-4 sm:p-5 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5 animate-m3-view-swap"
        >
          {filteredFiles.map((file, idx) => {
            const meta = getFileVisualMeta(file.name);
            const isLarge = (file.size || 0) >= LARGE_FILE_THRESHOLD;
            const rowKey = `${file.path || file.name}-${file.sha256 || idx}`;
            const isHashCopied = Boolean(file.sha256 && copiedHash === file.sha256);
            const stagger = idx < 10;

            return (
              <article
                key={rowKey}
                style={stagger ? { animationDelay: `${idx * 28}ms` } : undefined}
                className={`group relative focus-within:z-20 flex flex-col justify-between gap-4 p-4 rounded-[24px] bg-surface-container/75 hover:bg-surface-high/90 border border-outline-variant/35 hover:border-outline-variant/70 hover:shadow-m3-pill transition-[background-color,border-color,box-shadow] duration-200 ease-m3-effects min-w-0 ${
                  stagger ? 'animate-m3-item-enter' : ''
                }`}
              >
                <div className="space-y-3 min-w-0">
                  <div className="flex items-start justify-between gap-3">
                    <span className="inline-flex shrink-0 transition-transform duration-[320ms] ease-m3-spatial group-hover:scale-105 group-hover:-rotate-3">
                      <M3ShapeBadge
                        shape={meta.shape}
                        morphTo={meta.morphTo}
                        tone={meta.tone}
                        size="md"
                        interactive
                      >
                        {meta.icon}
                      </M3ShapeBadge>
                    </span>

                    <div className="flex flex-wrap items-center justify-end gap-1.5 min-w-0">
                      <span className="px-2.5 py-0.5 rounded-full bg-surface-highest/90 group-hover:bg-primary-container/70 group-hover:text-on-primary-container text-on-surface-variant m3-label-small tabular-nums transition-colors duration-200">
                        {meta.typeLabel}
                      </span>
                      {isLarge && (
                        <span
                          className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full bg-warning-container text-on-warning-container m3-label-small"
                          title="Large File (>=100MB): Streams directly via WebRTC P2P (Wi-Fi recommended)"
                        >
                          <AlertTriangle className="h-3 w-3 shrink-0" />
                          <span>Large P2P</span>
                        </span>
                      )}
                    </div>
                  </div>

                  <div className="min-w-0 space-y-1">
                    <h3
                      className="m3-title-small text-on-surface break-words line-clamp-2"
                      title={file.name}
                    >
                      {file.name}
                    </h3>
                    <p
                      className="font-mono text-xs text-on-surface-variant truncate"
                      title={file.path}
                    >
                      {file.path}
                    </p>
                  </div>

                  {/* Metadata pills */}
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="inline-flex items-center px-2.5 py-1 rounded-full bg-surface-low text-on-surface m3-label-medium tabular-nums">
                      {formatBytes(file.size)}
                    </span>
                    <span className="inline-flex items-center px-2.5 py-1 rounded-full bg-surface-low text-on-surface-variant m3-label-small tabular-nums">
                      {formatMtime(file.mtime)}
                    </span>
                  </div>

                  {/* Optional Inline SHA-256 Pill */}
                  {showHashes && (
                    <button
                      type="button"
                      disabled={!file.sha256}
                      onClick={() => void handleCopyHash(file)}
                      title={file.sha256 ? 'Click to copy full SHA-256 hash' : 'No hash available'}
                      className="m3-state-layer w-full flex items-center justify-between gap-2 min-h-[44px] px-3 py-2 rounded-[14px] bg-surface-low border border-outline-variant/40 text-left cursor-pointer disabled:cursor-default disabled:opacity-60"
                    >
                      <span className="flex items-center gap-2 min-w-0">
                        <Hash className="h-3.5 w-3.5 text-primary shrink-0" aria-hidden="true" />
                        <span className="font-mono text-[11px] text-on-surface-variant truncate tabular-nums">
                          {file.sha256 ? truncateHash(file.sha256) : 'Hash unavailable'}
                        </span>
                      </span>
                      {file.sha256 && (
                        <span className="shrink-0 text-on-surface-variant">
                          {isHashCopied ? (
                            <Check className="h-3.5 w-3.5 text-success" strokeWidth={2.5} />
                          ) : (
                            <Copy className="h-3.5 w-3.5" />
                          )}
                        </span>
                      )}
                    </button>
                  )}
                </div>

                {/* Primary Split Button Action */}
                <M3SplitButton
                  label="Download"
                  variant="filled"
                  size="sm"
                  fullWidth
                  leadingIcon={<Download className="h-4 w-4" />}
                  onClick={() => onRequestFile(file)}
                  items={getSplitItems(file)}
                  menuAriaLabel={`More actions for ${file.name}`}
                />
              </article>
            );
          })}
        </div>
      ) : (
        /* ================= TABLE VIEW (Desktop) + STACKED CARDS (Mobile 375px) ================= */
        <div key="catalog-table" className="animate-m3-view-swap">
          {/* Mobile Stacked Tonal Cards (< md) */}
          <div className="md:hidden p-3.5 space-y-3">
            {filteredFiles.map((file, idx) => {
              const meta = getFileVisualMeta(file.name);
              const isLarge = (file.size || 0) >= LARGE_FILE_THRESHOLD;
              const rowKey = `${file.path || file.name}-${file.sha256 || idx}-m`;
              const isHashCopied = Boolean(file.sha256 && copiedHash === file.sha256);
              const stagger = idx < 10;

              return (
                <article
                  key={rowKey}
                  style={stagger ? { animationDelay: `${idx * 28}ms` } : undefined}
                  className={`relative focus-within:z-20 p-4 rounded-[22px] bg-surface-container/75 border border-outline-variant/35 space-y-3 min-w-0 ${
                    stagger ? 'animate-m3-item-enter' : ''
                  }`}
                >
                  <div className="flex items-start gap-3 min-w-0">
                    <M3ShapeBadge
                      shape={meta.shape}
                      morphTo={meta.morphTo}
                      tone={meta.tone}
                      size="md"
                      interactive
                    >
                      {meta.icon}
                    </M3ShapeBadge>
                    <div className="min-w-0 flex-1 space-y-0.5">
                      <h3 className="m3-title-small text-on-surface break-words">
                        {file.name}
                      </h3>
                      <p className="font-mono text-[11px] text-on-surface-variant truncate">
                        {file.path}
                      </p>
                      <div className="flex flex-wrap items-center gap-1.5 pt-1">
                        <span className="px-2.5 py-0.5 rounded-full bg-surface-low text-on-surface m3-label-small tabular-nums">
                          {formatBytes(file.size)}
                        </span>
                        <span className="px-2.5 py-0.5 rounded-full bg-surface-low text-on-surface-variant m3-label-small tabular-nums">
                          {formatMtime(file.mtime)}
                        </span>
                        {isLarge && (
                          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full bg-warning-container text-on-warning-container m3-label-small">
                            <AlertTriangle className="h-3 w-3 shrink-0" />
                            <span>Large P2P</span>
                          </span>
                        )}
                      </div>
                    </div>
                  </div>

                  {showHashes && file.sha256 && (
                    <button
                      type="button"
                      onClick={() => void handleCopyHash(file)}
                      className="m3-state-layer w-full flex items-center justify-between gap-2 min-h-[44px] px-3 rounded-[14px] bg-surface-low border border-outline-variant/40 text-left cursor-pointer"
                    >
                      <span className="font-mono text-[11px] text-on-surface-variant truncate tabular-nums">
                        {truncateHash(file.sha256)}
                      </span>
                      {isHashCopied ? (
                        <Check className="h-4 w-4 text-success shrink-0" strokeWidth={2.5} />
                      ) : (
                        <Copy className="h-4 w-4 text-on-surface-variant shrink-0" />
                      )}
                    </button>
                  )}

                  <M3SplitButton
                    label="Download"
                    variant="filled"
                    size="sm"
                    fullWidth
                    leadingIcon={<Download className="h-4 w-4" />}
                    onClick={() => onRequestFile(file)}
                    items={getSplitItems(file)}
                    menuAriaLabel={`More actions for ${file.name}`}
                  />
                </article>
              );
            })}
          </div>

          {/* Desktop Tonal Table (md+) */}
          <div className="hidden md:block pb-2 overflow-visible">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-outline-variant/35 bg-surface-container/45 text-on-surface-variant m3-label-medium">
                  <th className="py-3.5 pl-5 pr-3">File</th>
                  <th className="py-3.5 px-3 hidden xl:table-cell">Path</th>
                  <th className="py-3.5 px-3 whitespace-nowrap">Size</th>
                  <th className="py-3.5 px-3 hidden lg:table-cell whitespace-nowrap">Modified</th>
                  {showHashes && (
                    <th className="py-3.5 px-3 whitespace-nowrap">SHA-256</th>
                  )}
                  <th className="py-3.5 pl-3 pr-5 text-right whitespace-nowrap">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-outline-variant/25">
                {filteredFiles.map((file, idx) => {
                  const meta = getFileVisualMeta(file.name);
                  const isLarge = (file.size || 0) >= LARGE_FILE_THRESHOLD;
                  const rowKey = `${file.path || file.name}-${file.sha256 || idx}`;
                  const isHashCopied = Boolean(file.sha256 && copiedHash === file.sha256);
                  const stagger = idx < 10;

                  return (
                    <tr
                      key={rowKey}
                      style={stagger ? { animationDelay: `${idx * 24}ms` } : undefined}
                      className={`group relative focus-within:z-20 hover:bg-surface-container/70 transition-colors duration-200 ease-m3-effects ${
                        stagger ? 'animate-m3-item-enter' : ''
                      }`}
                    >
                      {/* File Name + Organic Badge */}
                      <td className="py-3.5 pl-5 pr-3 max-w-[260px]">
                        <div className="flex items-center gap-3.5 min-w-0">
                          <span className="inline-flex shrink-0 transition-transform duration-[280ms] ease-m3-spatial group-hover:scale-105">
                            <M3ShapeBadge
                              shape={meta.shape}
                              morphTo={meta.morphTo}
                              tone={meta.tone}
                              size="md"
                              interactive
                              className="shrink-0"
                            >
                              {meta.icon}
                            </M3ShapeBadge>
                          </span>
                          <div className="min-w-0">
                            <div
                              className="m3-title-small text-on-surface truncate"
                              title={file.name}
                            >
                              {file.name}
                            </div>
                            <div
                              className="font-mono text-[11px] text-on-surface-variant truncate xl:hidden"
                              title={file.path}
                            >
                              {file.path}
                            </div>
                          </div>
                        </div>
                      </td>

                      {/* Path (xl+) */}
                      <td
                        className="py-3.5 px-3 hidden xl:table-cell font-mono text-xs text-on-surface-variant max-w-[240px] truncate"
                        title={file.path}
                      >
                        {file.path}
                      </td>

                      {/* Size + Large P2P Pill */}
                      <td className="py-3.5 px-3 whitespace-nowrap">
                        <div className="flex flex-wrap items-center gap-1.5">
                          <span className="m3-body-medium font-medium text-on-surface tabular-nums">
                            {formatBytes(file.size)}
                          </span>
                          {isLarge && (
                            <span
                              className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-warning-container text-on-warning-container m3-label-small"
                              title="Large File (>=100MB): Streams directly via WebRTC P2P (Wi-Fi recommended)"
                            >
                              <AlertTriangle className="h-3 w-3 shrink-0" />
                              <span>Large P2P</span>
                            </span>
                          )}
                        </div>
                      </td>

                      {/* Modified Date */}
                      <td className="py-3.5 px-3 hidden lg:table-cell whitespace-nowrap m3-body-small text-on-surface-variant tabular-nums">
                        {formatMtime(file.mtime)}
                      </td>

                      {/* Optional Inline SHA-256 Checksum */}
                      {showHashes && (
                        <td className="py-3.5 px-3 whitespace-nowrap">
                          {file.sha256 ? (
                            <button
                              type="button"
                              onClick={() => void handleCopyHash(file)}
                              title={`Copy full hash: ${file.sha256}`}
                              className="m3-state-layer inline-flex items-center gap-1.5 min-h-[44px] px-3 rounded-full bg-surface-high text-on-surface-variant hover:text-on-surface font-mono text-xs tabular-nums cursor-pointer transition-colors"
                            >
                              <span>{truncateHash(file.sha256)}</span>
                              {isHashCopied ? (
                                <Check className="h-3.5 w-3.5 text-success shrink-0" strokeWidth={2.5} />
                              ) : (
                                <Copy className="h-3.5 w-3.5 shrink-0" />
                              )}
                            </button>
                          ) : (
                            <span className="m3-body-small text-on-surface-variant">N/A</span>
                          )}
                        </td>
                      )}

                      {/* M3 Split Button Action */}
                      <td className="py-3.5 pl-3 pr-5 text-right whitespace-nowrap">
                        <div className="inline-flex justify-end">
                          <M3SplitButton
                            label="Download"
                            variant="filled"
                            size="sm"
                            leadingIcon={<Download className="h-4 w-4" />}
                            onClick={() => onRequestFile(file)}
                            items={getSplitItems(file)}
                            menuAriaLabel={`More actions for ${file.name}`}
                          />
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Subtle Bottom Tonal Footer Strip */}
      {filteredFiles.length > 0 && (
        <div className="px-5 py-3 rounded-b-[28px] bg-surface-container/45 border-t border-outline-variant/25 flex flex-wrap items-center justify-between gap-2 m3-body-small text-on-surface-variant">
          <span className="tabular-nums">
            Showing <strong className="text-on-surface font-semibold">{filteredFiles.length}</strong> of{' '}
            <strong className="text-on-surface font-semibold">{files.length}</strong> indexed items
          </span>
          {hasActiveFilters && (
            <button
              type="button"
              onClick={resetFilters}
              className="m3-state-layer inline-flex items-center gap-1.5 min-h-[44px] px-3 rounded-full text-primary m3-label-medium cursor-pointer"
            >
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Clear filters</span>
            </button>
          )}
        </div>
      )}
    </section>
  );
};

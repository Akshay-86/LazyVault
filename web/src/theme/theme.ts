import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';

export type ThemeMode = 'light' | 'dark' | 'system';

export interface ThemeSeedPreset {
  id: string;
  name: string;
  hex: string;
  shape: 'clover' | 'cookie-7' | 'cookie-9' | 'flower' | 'gem';
  description: string;
}

export interface ThemeSettings {
  mode: ThemeMode;
  seed: string;
  roundness: number; // 0..100 for Google Sans Flex ROND axis
  chroma: number; // 0.6..1.4 palette vibrancy multiplier
}

export type M3PaletteTokens = Record<string, string>;

export const THEME_STORAGE_KEY = 'lazyvault-m3-theme';

export const DEFAULT_THEME_SEED = '#5B4CE6';
export const DEFAULT_FONT_ROUNDNESS = 65;
export const DEFAULT_CHROMA = 1;

export const THEME_SEEDS: ThemeSeedPreset[] = [
  {
    id: 'iris',
    name: 'Iris Indigo',
    hex: '#5B4CE6',
    shape: 'clover',
    description: 'Expressive blue-violet default',
  },
  {
    id: 'ocean',
    name: 'Ocean Teal',
    hex: '#0E7C86',
    shape: 'cookie-9',
    description: 'Deep marine cyan-teal',
  },
  {
    id: 'terracotta',
    name: 'Terracotta',
    hex: '#C45138',
    shape: 'cookie-7',
    description: 'Warm sunlit clay',
  },
  {
    id: 'forest',
    name: 'Forest Sage',
    hex: '#2D7A4D',
    shape: 'flower',
    description: 'Botanical emerald sage',
  },
  {
    id: 'berry',
    name: 'Electric Berry',
    hex: '#B8297A',
    shape: 'gem',
    description: 'Vivid magenta-plum',
  },
];

// ---------------------------------------------------------------------------
// Color Math Helpers (Pure TypeScript, zero extra dependencies)
// ---------------------------------------------------------------------------

function normalizeHex(hex: string): string {
  const cleaned = hex.trim().replace(/^#/, '');
  if (/^[0-9a-fA-F]{3}$/.test(cleaned)) {
    const [r, g, b] = cleaned.split('');
    return `#${r}${r}${g}${g}${b}${b}`.toUpperCase();
  }
  if (/^[0-9a-fA-F]{6}$/.test(cleaned)) {
    return `#${cleaned}`.toUpperCase();
  }
  return DEFAULT_THEME_SEED;
}

export function isValidHexColor(hex: string): boolean {
  return /^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/.test(hex.trim());
}

function hexToRgb(hex: string): [number, number, number] {
  const normalized = normalizeHex(hex).slice(1);
  const num = parseInt(normalized, 16);
  return [(num >> 16) & 255, (num >> 8) & 255, num & 255];
}

function rgbToHex(r: number, g: number, b: number): string {
  return (
    '#' +
    [r, g, b]
      .map((channel) => Math.max(0, Math.min(255, Math.round(channel))).toString(16).padStart(2, '0'))
      .join('')
      .toUpperCase()
  );
}

function rgbToHsl(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const l = (max + min) / 2;
  let h = 0;
  let s = 0;

  if (max !== min) {
    const d = max - min;
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    switch (max) {
      case rn:
        h = (gn - bn) / d + (gn < bn ? 6 : 0);
        break;
      case gn:
        h = (bn - rn) / d + 2;
        break;
      default:
        h = (rn - gn) / d + 4;
        break;
    }
    h *= 60;
  }

  return [h, s, l];
}

function hslToHex(h: number, s: number, l: number): string {
  const hue = ((h % 360) + 360) % 360;
  const sat = Math.max(0, Math.min(1, s));
  const lig = Math.max(0, Math.min(1, l));
  const c = (1 - Math.abs(2 * lig - 1)) * sat;
  const x = c * (1 - Math.abs(((hue / 60) % 2) - 1));
  const m = lig - c / 2;

  let r = 0;
  let g = 0;
  let b = 0;
  if (hue < 60) [r, g, b] = [c, x, 0];
  else if (hue < 120) [r, g, b] = [x, c, 0];
  else if (hue < 180) [r, g, b] = [0, c, x];
  else if (hue < 240) [r, g, b] = [0, x, c];
  else if (hue < 300) [r, g, b] = [x, 0, c];
  else [r, g, b] = [c, 0, x];

  return rgbToHex((r + m) * 255, (g + m) * 255, (b + m) * 255);
}

export function relativeLuminance(hex: string): number {
  const [r, g, b] = hexToRgb(hex).map((v) => {
    const s = v / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

export function contrastRatio(foregroundHex: string, backgroundHex: string): number {
  const l1 = relativeLuminance(foregroundHex);
  const l2 = relativeLuminance(backgroundHex);
  const lighter = Math.max(l1, l2);
  const darker = Math.min(l1, l2);
  return (lighter + 0.05) / (darker + 0.05);
}

function ensureContrast(
  h: number,
  s: number,
  initialL: number,
  backgroundHex: string,
  minRatio: number
): string {
  let candidate = hslToHex(h, s, initialL);
  if (contrastRatio(candidate, backgroundHex) >= minRatio) {
    return candidate;
  }

  const bgLum = relativeLuminance(backgroundHex);
  const step = bgLum > 0.38 ? -0.015 : 0.015;
  let l = initialL;

  for (let i = 0; i < 66; i++) {
    l = Math.max(0.02, Math.min(0.985, l + step));
    candidate = hslToHex(h, s, l);
    if (contrastRatio(candidate, backgroundHex) >= minRatio) {
      return candidate;
    }
  }

  // Fallback: compare high-contrast endpoints and pick whichever beats minRatio (or is highest)
  const darkEndpoint = hslToHex(h, Math.min(s, 0.25), 0.05);
  const lightEndpoint = hslToHex(h, Math.min(s, 0.25), 0.98);
  const darkRatio = contrastRatio(darkEndpoint, backgroundHex);
  const lightRatio = contrastRatio(lightEndpoint, backgroundHex);
  if (bgLum > 0.38) {
    return darkRatio >= lightRatio ? darkEndpoint : lightEndpoint;
  }
  return lightRatio >= darkRatio ? lightEndpoint : darkEndpoint;
}

function clampChroma(baseSat: number, chromaScale: number): number {
  return Math.max(0.04, Math.min(0.96, baseSat * chromaScale));
}

function hexToRgba(hex: string, alpha: number): string {
  const [r, g, b] = hexToRgb(hex);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

// ---------------------------------------------------------------------------
// Dynamic M3E Tonal Palette Generator
// ---------------------------------------------------------------------------

/**
 * Generates a complete Material 3 Expressive CSS custom property palette from
 * any seed hex color with guaranteed WCAG AA contrast across every foreground/
 * container pair in both light and dark modes.
 */
export function generateM3Palette(
  seedHex: string,
  isDark: boolean,
  chromaScale = DEFAULT_CHROMA
): M3PaletteTokens {
  const safeHex = normalizeHex(seedHex);
  const [r, g, b] = hexToRgb(safeHex);
  const [rawHue, rawSat] = rgbToHsl(r, g, b);

  // Expressive tonal harmony: secondary slightly shifted, tertiary expressive triad
  const hp = rawHue;
  const hs = (rawHue + 20) % 360;
  const ht = (rawHue + 82) % 360;
  const hn = (rawHue + 4) % 360;
  const he = 4; // Harmonized coral-crimson error
  const hok = 152; // Emerald-sage success
  const hwarn = 34; // Amber-ochre warning
  const hinfo = 212; // Cerulean info

  const chroma = Math.max(0.6, Math.min(1.4, chromaScale));
  // Ensure low-saturation seeds don't wash out into flat neutral gray
  const primarySatBase = Math.max(0.45, Math.min(0.86, rawSat * 0.96 + 0.14));
  const neutralSatScale = Math.max(0.65, Math.min(1.25, chroma));

  if (!isDark) {
    const surface = hslToHex(hn, 0.45 * neutralSatScale, 0.985);
    const highest = hslToHex(hn, 0.27 * neutralSatScale, 0.885);

    const primary = ensureContrast(hp, clampChroma(primarySatBase, chroma), 0.44, surface, 5.8);
    const primaryContainer = hslToHex(hp, clampChroma(Math.min(0.92, primarySatBase + 0.12), chroma), 0.91);
    const onPrimaryContainer = ensureContrast(hp, clampChroma(primarySatBase, chroma), 0.18, primaryContainer, 8.5);

    const secondary = ensureContrast(hs, clampChroma(0.36, chroma), 0.40, surface, 6.0);
    const secondaryContainer = hslToHex(hs, clampChroma(0.48, chroma), 0.905);
    const onSecondaryContainer = ensureContrast(hs, clampChroma(0.48, chroma), 0.18, secondaryContainer, 8.5);

    const tertiary = ensureContrast(ht, clampChroma(0.62, chroma), 0.37, surface, 5.8);
    const tertiaryContainer = hslToHex(ht, clampChroma(0.70, chroma), 0.912);
    const onTertiaryContainer = ensureContrast(ht, clampChroma(0.66, chroma), 0.18, tertiaryContainer, 8.5);

    const error = ensureContrast(he, 0.72, 0.42, surface, 5.6);
    const errorContainer = hslToHex(he, 0.84, 0.92);
    const onErrorContainer = ensureContrast(he, 0.72, 0.20, errorContainer, 8.5);

    const success = ensureContrast(hok, 0.66, 0.27, surface, 6.0);
    const successContainer = hslToHex(hok, 0.56, 0.90);
    const onSuccessContainer = ensureContrast(hok, 0.68, 0.16, successContainer, 8.5);

    const warning = ensureContrast(hwarn, 0.86, 0.30, surface, 5.4);
    const warningContainer = hslToHex(hwarn, 0.88, 0.90);
    const onWarningContainer = ensureContrast(hwarn, 0.82, 0.18, warningContainer, 8.0);

    const info = ensureContrast(hinfo, 0.74, 0.34, surface, 5.8);
    const infoContainer = hslToHex(hinfo, 0.78, 0.91);
    const onInfoContainer = ensureContrast(hinfo, 0.72, 0.17, infoContainer, 8.5);

    const inverseSurface = hslToHex(hn, 0.18 * neutralSatScale, 0.18);
    const shadowBase = hslToHex(hn, 0.44 * neutralSatScale, 0.24);

    return {
      '--md-sys-color-surface': surface,
      '--md-sys-color-surface-dim': hslToHex(hn, 0.22 * neutralSatScale, 0.875),
      '--md-sys-color-surface-bright': surface,
      '--md-sys-color-surface-container-lowest': '#FFFFFF',
      '--md-sys-color-surface-container-low': hslToHex(hn, 0.36 * neutralSatScale, 0.962),
      '--md-sys-color-surface-container': hslToHex(hn, 0.32 * neutralSatScale, 0.938),
      '--md-sys-color-surface-container-high': hslToHex(hn, 0.29 * neutralSatScale, 0.912),
      '--md-sys-color-surface-container-highest': highest,
      '--md-sys-color-on-surface': ensureContrast(hn, 0.20 * neutralSatScale, 0.12, highest, 10.5),
      '--md-sys-color-on-surface-variant': ensureContrast(hn, 0.14 * neutralSatScale, 0.30, highest, 6.0),
      '--md-sys-color-outline': ensureContrast(hn, 0.10 * neutralSatScale, 0.44, surface, 4.6),
      '--md-sys-color-outline-variant': hslToHex(hn, 0.18 * neutralSatScale, 0.80),
      '--md-sys-color-inverse-surface': inverseSurface,
      '--md-sys-color-inverse-on-surface': ensureContrast(hn, 0.30 * neutralSatScale, 0.95, inverseSurface, 10.0),
      '--md-sys-color-inverse-primary': ensureContrast(hp, clampChroma(0.90, chroma), 0.80, inverseSurface, 5.2),

      '--md-sys-color-primary': primary,
      '--md-sys-color-on-primary': ensureContrast(hp, 0.1, 0.99, primary, 5.2),
      '--md-sys-color-primary-container': primaryContainer,
      '--md-sys-color-on-primary-container': onPrimaryContainer,

      '--md-sys-color-secondary': secondary,
      '--md-sys-color-on-secondary': ensureContrast(hs, 0.1, 0.99, secondary, 5.2),
      '--md-sys-color-secondary-container': secondaryContainer,
      '--md-sys-color-on-secondary-container': onSecondaryContainer,

      '--md-sys-color-tertiary': tertiary,
      '--md-sys-color-on-tertiary': ensureContrast(ht, 0.1, 0.99, tertiary, 5.2),
      '--md-sys-color-tertiary-container': tertiaryContainer,
      '--md-sys-color-on-tertiary-container': onTertiaryContainer,

      '--md-sys-color-error': error,
      '--md-sys-color-on-error': '#FFFFFF',
      '--md-sys-color-error-container': errorContainer,
      '--md-sys-color-on-error-container': onErrorContainer,

      '--md-sys-color-success': success,
      '--md-sys-color-on-success': '#FFFFFF',
      '--md-sys-color-success-container': successContainer,
      '--md-sys-color-on-success-container': onSuccessContainer,

      '--md-sys-color-warning': warning,
      '--md-sys-color-on-warning': '#FFFFFF',
      '--md-sys-color-warning-container': warningContainer,
      '--md-sys-color-on-warning-container': onWarningContainer,

      '--md-sys-color-info': info,
      '--md-sys-color-on-info': '#FFFFFF',
      '--md-sys-color-info-container': infoContainer,
      '--md-sys-color-on-info-container': onInfoContainer,

      '--md-sys-color-scrim': hexToRgba(hslToHex(hn, 0.22, 0.12), 0.36),
      '--md-sys-color-shadow': hexToRgba(shadowBase, 0.14),
      '--md-sys-elevation-pill': `0 4px 16px -4px ${hexToRgba(shadowBase, 0.12)}, 0 1px 3px ${hexToRgba(shadowBase, 0.06)}`,
      '--md-sys-elevation-popover': `0 12px 32px -8px ${hexToRgba(shadowBase, 0.18)}, 0 2px 8px -2px ${hexToRgba(shadowBase, 0.08)}`,
      '--md-sys-elevation-modal': `0 20px 48px -12px ${hexToRgba(shadowBase, 0.22)}, 0 4px 12px -4px ${hexToRgba(shadowBase, 0.08)}`,
    };
  }

  // Dark Mode — rich tinted obsidian surfaces, ZERO flat #000000
  const surface = hslToHex(hn, 0.20 * neutralSatScale, 0.085);
  const highest = hslToHex(hn, 0.16 * neutralSatScale, 0.22);

  // Guard extreme yellow/lime seeds at high chroma so dark containers never wash out text
  const darkContainer = (h: number, s: number, l: number): string => {
    let col = hslToHex(h, s, l);
    let nl = l;
    while (relativeLuminance(col) > 0.12 && nl > 0.08) {
      nl -= 0.02;
      col = hslToHex(h, s, nl);
    }
    return col;
  };

  const primary = ensureContrast(hp, clampChroma(Math.min(0.95, primarySatBase + 0.16), chroma), 0.80, highest, 6.0);
  const onPrimary = ensureContrast(hp, clampChroma(0.68, chroma), 0.15, primary, 8.0);
  const primaryContainer = darkContainer(hp, clampChroma(0.56, chroma), 0.28);
  const onPrimaryContainer = ensureContrast(hp, clampChroma(0.90, chroma), 0.92, primaryContainer, 8.0);

  const secondary = ensureContrast(hs, clampChroma(0.44, chroma), 0.80, highest, 5.8);
  const onSecondary = ensureContrast(hs, clampChroma(0.42, chroma), 0.16, secondary, 7.8);
  const secondaryContainer = darkContainer(hs, clampChroma(0.34, chroma), 0.28);
  const onSecondaryContainer = ensureContrast(hs, clampChroma(0.52, chroma), 0.91, secondaryContainer, 7.8);

  const tertiary = ensureContrast(ht, clampChroma(0.70, chroma), 0.82, highest, 5.8);
  const onTertiary = ensureContrast(ht, clampChroma(0.62, chroma), 0.16, tertiary, 7.8);
  const tertiaryContainer = darkContainer(ht, clampChroma(0.46, chroma), 0.27);
  const onTertiaryContainer = ensureContrast(ht, clampChroma(0.74, chroma), 0.92, tertiaryContainer, 7.8);

  const error = ensureContrast(he, 0.92, 0.82, highest, 5.8);
  const onError = ensureContrast(he, 0.70, 0.16, error, 7.8);
  const errorContainer = hslToHex(he, 0.56, 0.26);
  const onErrorContainer = ensureContrast(he, 0.88, 0.92, errorContainer, 8.0);

  const success = ensureContrast(hok, 0.62, 0.72, highest, 5.8);
  const onSuccess = ensureContrast(hok, 0.68, 0.12, success, 8.0);
  const successContainer = hslToHex(hok, 0.46, 0.21);
  const onSuccessContainer = ensureContrast(hok, 0.66, 0.89, successContainer, 8.0);

  const warning = ensureContrast(hwarn, 0.90, 0.76, highest, 5.8);
  const onWarning = ensureContrast(hwarn, 0.78, 0.14, warning, 7.8);
  const warningContainer = hslToHex(hwarn, 0.56, 0.23);
  const onWarningContainer = ensureContrast(hwarn, 0.90, 0.91, warningContainer, 8.0);

  const info = ensureContrast(hinfo, 0.84, 0.78, highest, 5.8);
  const onInfo = ensureContrast(hinfo, 0.68, 0.14, info, 7.8);
  const infoContainer = hslToHex(hinfo, 0.54, 0.24);
  const onInfoContainer = ensureContrast(hinfo, 0.86, 0.92, infoContainer, 8.0);

  const inverseSurface = hslToHex(hn, 0.28 * neutralSatScale, 0.92);
  const shadowBase = hslToHex(hn, 0.35 * neutralSatScale, 0.04);

  return {
    '--md-sys-color-surface': surface,
    '--md-sys-color-surface-dim': surface,
    '--md-sys-color-surface-bright': hslToHex(hn, 0.15 * neutralSatScale, 0.245),
    '--md-sys-color-surface-container-lowest': hslToHex(hn, 0.24 * neutralSatScale, 0.062),
    '--md-sys-color-surface-container-low': hslToHex(hn, 0.19 * neutralSatScale, 0.115),
    '--md-sys-color-surface-container': hslToHex(hn, 0.18 * neutralSatScale, 0.138),
    '--md-sys-color-surface-container-high': hslToHex(hn, 0.17 * neutralSatScale, 0.175),
    '--md-sys-color-surface-container-highest': highest,
    '--md-sys-color-on-surface': ensureContrast(hn, 0.24 * neutralSatScale, 0.92, highest, 8.5),
    '--md-sys-color-on-surface-variant': ensureContrast(hn, 0.18 * neutralSatScale, 0.79, highest, 5.6),
    '--md-sys-color-outline': ensureContrast(hn, 0.12 * neutralSatScale, 0.62, surface, 4.7),
    '--md-sys-color-outline-variant': hslToHex(hn, 0.14 * neutralSatScale, 0.30),
    '--md-sys-color-inverse-surface': inverseSurface,
    '--md-sys-color-inverse-on-surface': ensureContrast(hn, 0.20 * neutralSatScale, 0.16, inverseSurface, 10.0),
    '--md-sys-color-inverse-primary': ensureContrast(hp, clampChroma(0.70, chroma), 0.45, inverseSurface, 5.2),

    '--md-sys-color-primary': primary,
    '--md-sys-color-on-primary': onPrimary,
    '--md-sys-color-primary-container': primaryContainer,
    '--md-sys-color-on-primary-container': onPrimaryContainer,

    '--md-sys-color-secondary': secondary,
    '--md-sys-color-on-secondary': onSecondary,
    '--md-sys-color-secondary-container': secondaryContainer,
    '--md-sys-color-on-secondary-container': onSecondaryContainer,

    '--md-sys-color-tertiary': tertiary,
    '--md-sys-color-on-tertiary': onTertiary,
    '--md-sys-color-tertiary-container': tertiaryContainer,
    '--md-sys-color-on-tertiary-container': onTertiaryContainer,

    '--md-sys-color-error': error,
    '--md-sys-color-on-error': onError,
    '--md-sys-color-error-container': errorContainer,
    '--md-sys-color-on-error-container': onErrorContainer,

    '--md-sys-color-success': success,
    '--md-sys-color-on-success': onSuccess,
    '--md-sys-color-success-container': successContainer,
    '--md-sys-color-on-success-container': onSuccessContainer,

    '--md-sys-color-warning': warning,
    '--md-sys-color-on-warning': onWarning,
    '--md-sys-color-warning-container': warningContainer,
    '--md-sys-color-on-warning-container': onWarningContainer,

    '--md-sys-color-info': info,
    '--md-sys-color-on-info': onInfo,
    '--md-sys-color-info-container': infoContainer,
    '--md-sys-color-on-info-container': onInfoContainer,

    '--md-sys-color-scrim': hexToRgba(hslToHex(hn, 0.24, 0.06), 0.58),
    '--md-sys-color-shadow': hexToRgba(shadowBase, 0.36),
    '--md-sys-elevation-pill': `0 4px 18px -4px ${hexToRgba(shadowBase, 0.34)}, 0 0 0 1px rgba(231, 230, 239, 0.06)`,
    '--md-sys-elevation-popover': `0 14px 36px -8px ${hexToRgba(shadowBase, 0.44)}, 0 0 0 1px rgba(231, 230, 239, 0.08)`,
    '--md-sys-elevation-modal': `0 24px 56px -12px ${hexToRgba(shadowBase, 0.52)}, 0 0 0 1px rgba(231, 230, 239, 0.09)`,
  };
}

// ---------------------------------------------------------------------------
// DOM & Persistence Helpers
// ---------------------------------------------------------------------------

export function resolveIsDark(mode: ThemeMode): boolean {
  if (mode === 'dark') return true;
  if (mode === 'light') return false;
  if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
    return window.matchMedia('(prefers-color-scheme: dark)').matches;
  }
  return false;
}

export function loadSavedTheme(): ThemeSettings {
  const defaults: ThemeSettings = {
    mode: 'system',
    seed: DEFAULT_THEME_SEED,
    roundness: DEFAULT_FONT_ROUNDNESS,
    chroma: DEFAULT_CHROMA,
  };

  if (typeof window === 'undefined') return defaults;

  try {
    const raw = window.localStorage.getItem(THEME_STORAGE_KEY);
    if (!raw) return defaults;
    const parsed = JSON.parse(raw) as Partial<ThemeSettings>;
    return {
      mode:
        parsed.mode === 'light' || parsed.mode === 'dark' || parsed.mode === 'system'
          ? parsed.mode
          : defaults.mode,
      seed: typeof parsed.seed === 'string' && isValidHexColor(parsed.seed) ? normalizeHex(parsed.seed) : defaults.seed,
      roundness:
        typeof parsed.roundness === 'number' && Number.isFinite(parsed.roundness)
          ? Math.max(0, Math.min(100, Math.round(parsed.roundness)))
          : defaults.roundness,
      chroma:
        typeof parsed.chroma === 'number' && Number.isFinite(parsed.chroma)
          ? Math.max(0.6, Math.min(1.4, Number(parsed.chroma.toFixed(2))))
          : defaults.chroma,
    };
  } catch {
    return defaults;
  }
}

export function saveTheme(settings: ThemeSettings): void {
  if (typeof window === 'undefined') return;
  try {
    window.localStorage.setItem(THEME_STORAGE_KEY, JSON.stringify(settings));
  } catch {
    // Ignore storage quota or private-mode errors
  }
}

export function applyFontRoundness(roundness: number): void {
  if (typeof document === 'undefined') return;
  const clamped = Math.max(0, Math.min(100, Math.round(roundness)));
  document.documentElement.style.setProperty('--md-ref-font-roundness', String(clamped));
}

export function applyTheme(
  mode: ThemeMode,
  seedHex: string,
  options?: { roundness?: number; chroma?: number }
): boolean {
  const isDark = resolveIsDark(mode);
  if (typeof document === 'undefined') return isDark;

  const root = document.documentElement;
  const normalizedSeed = normalizeHex(seedHex);
  const chroma = options?.chroma ?? DEFAULT_CHROMA;

  root.setAttribute('data-theme', mode);
  root.setAttribute('data-theme-resolved', isDark ? 'dark' : 'light');
  root.classList.toggle('dark', isDark);
  root.style.setProperty('--md-ref-seed', normalizedSeed);
  root.style.setProperty('--md-ref-chroma', String(Math.max(0.6, Math.min(1.4, chroma))));

  if (typeof options?.roundness === 'number') {
    applyFontRoundness(options.roundness);
  }

  const palette = generateM3Palette(normalizedSeed, isDark, chroma);
  for (const [token, value] of Object.entries(palette)) {
    root.style.setProperty(token, value);
  }

  const meta = document.getElementById('meta-theme-color');
  if (meta) {
    meta.setAttribute('content', palette['--md-sys-color-surface']);
  }

  return isDark;
}

export function applyChroma(chroma: number, mode?: ThemeMode, seedHex?: string): void {
  const current = loadSavedTheme();
  applyTheme(mode ?? current.mode, seedHex ?? current.seed, {
    chroma,
    roundness: current.roundness,
  });
}

// ---------------------------------------------------------------------------
// React Context & Hook
// ---------------------------------------------------------------------------

export interface M3ThemeContextValue {
  mode: ThemeMode;
  resolvedTheme: 'light' | 'dark';
  isDark: boolean;
  seed: string;
  roundness: number;
  chroma: number;
  presets: ThemeSeedPreset[];
  setMode: (mode: ThemeMode) => void;
  setSeed: (seedHex: string) => void;
  setRoundness: (roundness: number) => void;
  setChroma: (chroma: number) => void;
  resetTheme: () => void;
}

const M3ThemeContext = createContext<M3ThemeContextValue | null>(null);

export const ThemeProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [settings, setSettings] = useState<ThemeSettings>(() => loadSavedTheme());
  const [isDark, setIsDark] = useState<boolean>(() => resolveIsDark(loadSavedTheme().mode));

  // Apply palette & persist whenever settings change
  useEffect(() => {
    const resolvedDark = applyTheme(settings.mode, settings.seed, {
      roundness: settings.roundness,
      chroma: settings.chroma,
    });
    setIsDark(resolvedDark);
    saveTheme(settings);
  }, [settings]);

  // Listen to OS color-scheme changes while in 'system' mode
  useEffect(() => {
    if (settings.mode !== 'system' || typeof window === 'undefined' || !window.matchMedia) {
      return;
    }
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const handleChange = () => {
      const resolvedDark = applyTheme('system', settings.seed, {
        roundness: settings.roundness,
        chroma: settings.chroma,
      });
      setIsDark(resolvedDark);
    };
    mq.addEventListener('change', handleChange);
    return () => mq.removeEventListener('change', handleChange);
  }, [settings.mode, settings.seed, settings.roundness, settings.chroma]);

  const setMode = useCallback((mode: ThemeMode) => {
    setSettings((prev) => ({ ...prev, mode }));
  }, []);

  const setSeed = useCallback((seedHex: string) => {
    if (!isValidHexColor(seedHex)) return;
    setSettings((prev) => ({ ...prev, seed: normalizeHex(seedHex) }));
  }, []);

  const setRoundness = useCallback((roundness: number) => {
    const clamped = Math.max(0, Math.min(100, Math.round(roundness)));
    setSettings((prev) => ({ ...prev, roundness: clamped }));
  }, []);

  const setChroma = useCallback((chroma: number) => {
    const clamped = Math.max(0.6, Math.min(1.4, Number(chroma.toFixed(2))));
    setSettings((prev) => ({ ...prev, chroma: clamped }));
  }, []);

  const resetTheme = useCallback(() => {
    setSettings({
      mode: 'system',
      seed: DEFAULT_THEME_SEED,
      roundness: DEFAULT_FONT_ROUNDNESS,
      chroma: DEFAULT_CHROMA,
    });
  }, []);

  const value = useMemo<M3ThemeContextValue>(
    () => ({
      mode: settings.mode,
      resolvedTheme: isDark ? 'dark' : 'light',
      isDark,
      seed: settings.seed,
      roundness: settings.roundness,
      chroma: settings.chroma,
      presets: THEME_SEEDS,
      setMode,
      setSeed,
      setRoundness,
      setChroma,
      resetTheme,
    }),
    [settings, isDark, setMode, setSeed, setRoundness, setChroma, resetTheme]
  );

  return React.createElement(M3ThemeContext.Provider, { value }, children);
};

export function useM3Theme(): M3ThemeContextValue {
  const ctx = useContext(M3ThemeContext);
  if (!ctx) {
    throw new Error('useM3Theme must be used within a <ThemeProvider>.');
  }
  return ctx;
}

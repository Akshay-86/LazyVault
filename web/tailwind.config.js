/** @type {import('tailwindcss').Config} */
const m3 = (token) => ({ opacityValue }) => {
  if (opacityValue === undefined) {
    return `var(${token})`;
  }
  const num = Number(opacityValue);
  const pct = Number.isFinite(num)
    ? `${Math.round(num * 10000) / 100}%`
    : `calc(${opacityValue} * 100%)`;
  return `color-mix(in srgb, var(${token}) ${pct}, transparent)`;
};

export default {
  content: [
    './index.html',
    './src/**/*.{js,ts,jsx,tsx}',
  ],
  darkMode: ['class', '[data-theme-resolved="dark"]'],
  theme: {
    extend: {
      colors: {
        /* Material 3 Expressive semantic tokens with Tailwind v3 /opacity support */
        surface: {
          DEFAULT: m3('--md-sys-color-surface'),
          dim: m3('--md-sys-color-surface-dim'),
          bright: m3('--md-sys-color-surface-bright'),
          lowest: m3('--md-sys-color-surface-container-lowest'),
          low: m3('--md-sys-color-surface-container-low'),
          container: m3('--md-sys-color-surface-container'),
          high: m3('--md-sys-color-surface-container-high'),
          highest: m3('--md-sys-color-surface-container-highest'),
        },
        'on-surface': {
          DEFAULT: m3('--md-sys-color-on-surface'),
          variant: m3('--md-sys-color-on-surface-variant'),
        },
        primary: {
          DEFAULT: m3('--md-sys-color-primary'),
          container: m3('--md-sys-color-primary-container'),
        },
        'on-primary': {
          DEFAULT: m3('--md-sys-color-on-primary'),
          container: m3('--md-sys-color-on-primary-container'),
        },
        secondary: {
          DEFAULT: m3('--md-sys-color-secondary'),
          container: m3('--md-sys-color-secondary-container'),
        },
        'on-secondary': {
          DEFAULT: m3('--md-sys-color-on-secondary'),
          container: m3('--md-sys-color-on-secondary-container'),
        },
        tertiary: {
          DEFAULT: m3('--md-sys-color-tertiary'),
          container: m3('--md-sys-color-tertiary-container'),
        },
        'on-tertiary': {
          DEFAULT: m3('--md-sys-color-on-tertiary'),
          container: m3('--md-sys-color-on-tertiary-container'),
        },
        error: {
          DEFAULT: m3('--md-sys-color-error'),
          container: m3('--md-sys-color-error-container'),
        },
        'on-error': {
          DEFAULT: m3('--md-sys-color-on-error'),
          container: m3('--md-sys-color-on-error-container'),
        },
        success: {
          DEFAULT: m3('--md-sys-color-success'),
          container: m3('--md-sys-color-success-container'),
        },
        'on-success': {
          DEFAULT: m3('--md-sys-color-on-success'),
          container: m3('--md-sys-color-on-success-container'),
        },
        warning: {
          DEFAULT: m3('--md-sys-color-warning'),
          container: m3('--md-sys-color-warning-container'),
        },
        'on-warning': {
          DEFAULT: m3('--md-sys-color-on-warning'),
          container: m3('--md-sys-color-on-warning-container'),
        },
        info: {
          DEFAULT: m3('--md-sys-color-info'),
          container: m3('--md-sys-color-info-container'),
        },
        'on-info': {
          DEFAULT: m3('--md-sys-color-on-info'),
          container: m3('--md-sys-color-on-info-container'),
        },
        outline: {
          DEFAULT: m3('--md-sys-color-outline'),
          variant: m3('--md-sys-color-outline-variant'),
        },
        inverse: {
          surface: m3('--md-sys-color-inverse-surface'),
          'on-surface': m3('--md-sys-color-inverse-on-surface'),
          primary: m3('--md-sys-color-inverse-primary'),
        },
        scrim: m3('--md-sys-color-scrim'),
        /* Legacy vault.* alias mapped softly to M3 tokens for incremental safety */
        vault: {
          900: m3('--md-sys-color-surface'),
          800: m3('--md-sys-color-surface-container'),
          700: m3('--md-sys-color-surface-container-high'),
          600: m3('--md-sys-color-outline-variant'),
          accent: m3('--md-sys-color-primary'),
          success: m3('--md-sys-color-success'),
          warning: m3('--md-sys-color-warning'),
          danger: m3('--md-sys-color-error'),
        },
      },
      fontFamily: {
        display: ['var(--md-sys-typescale-font-display)'],
        sans: ['var(--md-sys-typescale-font-plain)'],
        mono: ['var(--md-sys-typescale-font-mono)'],
      },
      borderRadius: {
        'm3-xs': 'var(--md-sys-shape-corner-xs)',
        'm3-sm': 'var(--md-sys-shape-corner-sm)',
        'm3-md': 'var(--md-sys-shape-corner-md)',
        'm3-lg': 'var(--md-sys-shape-corner-lg)',
        'm3-xl': 'var(--md-sys-shape-corner-xl)',
        'm3-2xl': 'var(--md-sys-shape-corner-2xl)',
        'm3-3xl': 'var(--md-sys-shape-corner-3xl)',
        'm3-pill': 'var(--md-sys-shape-corner-full)',
        'm3-connected': 'var(--md-sys-shape-connected-inner)',
      },
      boxShadow: {
        'm3-pill': 'var(--md-sys-elevation-pill)',
        'm3-popover': 'var(--md-sys-elevation-popover)',
        'm3-modal': 'var(--md-sys-elevation-modal)',
      },
      transitionTimingFunction: {
        'm3-spatial': 'var(--md-sys-motion-easing-spatial)',
        'm3-spatial-gentle': 'var(--md-sys-motion-easing-spatial-gentle)',
        'm3-effects': 'var(--md-sys-motion-easing-effects)',
        'm3-decelerate': 'var(--md-sys-motion-easing-decelerate)',
        'm3-accelerate': 'var(--md-sys-motion-easing-accelerate)',
      },
      transitionDuration: {
        'm3-effects': '220ms',
        'm3-spatial': '420ms',
        'm3-spatial-short': '350ms',
        'm3-spatial-long': '500ms',
      },
      keyframes: {
        'm3-drift': {
          '0%, 100%': { transform: 'translate3d(0, 0, 0) rotate(0deg) scale(1)' },
          '33%': { transform: 'translate3d(12px, -14px, 0) rotate(8deg) scale(1.03)' },
          '66%': { transform: 'translate3d(-10px, 10px, 0) rotate(-6deg) scale(0.98)' },
        },
        'm3-spring-in': {
          '0%': { opacity: '0', transform: 'translateY(10px) scale(0.96)' },
          '100%': { opacity: '1', transform: 'translateY(0) scale(1)' },
        },
        'm3-popover-in': {
          '0%': { opacity: '0', transform: 'translateY(-6px) scale(0.94)' },
          '100%': { opacity: '1', transform: 'translateY(0) scale(1)' },
        },
        'm3-modal-in': {
          '0%': { opacity: '0', transform: 'translateY(18px) scale(0.94)' },
          '100%': { opacity: '1', transform: 'translateY(0) scale(1)' },
        },
      },
      animation: {
        'm3-drift': 'm3-drift 18s ease-in-out infinite',
        'm3-spin-slow': 'm3-spin-slow 24s linear infinite',
        'm3-gentle-pulse': 'm3-gentle-pulse 3.2s ease-in-out infinite',
        'm3-spring-in': 'm3-spring-in 420ms var(--md-sys-motion-easing-spatial) both',
        'm3-popover-in': 'm3-popover-in 280ms var(--md-sys-motion-easing-spatial) both',
        'm3-modal-in': 'm3-modal-in 380ms var(--md-sys-motion-easing-spatial) both',
      },
    },
  },
  plugins: [],
};

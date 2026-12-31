import React, { useState } from 'react';
import { clsx } from 'clsx';
import { twMerge } from 'tailwind-merge';

function cn(...inputs: (string | undefined | null | false)[]): string {
  return twMerge(clsx(inputs));
}

export type M3ShapeName =
  | 'clover'
  | 'cookie-7'
  | 'cookie-9'
  | 'cookie-12'
  | 'flower'
  | 'arch'
  | 'gem'
  | 'squircle'
  | 'pill'
  | 'circle';

export type M3ShapeTone =
  | 'primary'
  | 'secondary'
  | 'tertiary'
  | 'error'
  | 'success'
  | 'warning'
  | 'info'
  | 'surface'
  | 'surface-high';

export type M3ShapeAnimation = 'none' | 'drift' | 'spin-slow' | 'pulse';

/**
 * Normalized SVG path definitions in [0, 1] x [0, 1] space for objectBoundingBox clipPaths.
 * All scalloped/organic curves generated via closed Catmull-Rom -> cubic Bezier smoothing.
 */
const SHAPE_PATHS: Record<Exclude<M3ShapeName, 'circle' | 'pill'>, string> = {
  clover:
    'M 0.8702 0.5 C 0.8702 0.5402, 0.9312 0.574, 0.9504 0.6207 C 0.9695 0.6673, 0.9897 0.7298, 0.985 0.78 C 0.9803 0.8303, 0.9564 0.888, 0.9222 0.9222 C 0.888 0.9564, 0.8303 0.9803, 0.78 0.985 C 0.7298 0.9897, 0.6673 0.9695, 0.6207 0.9504 C 0.574 0.9312, 0.5402 0.8702, 0.5 0.8702 C 0.4598 0.8702, 0.426 0.9312, 0.3793 0.9504 C 0.3327 0.9695, 0.2702 0.9897, 0.22 0.985 C 0.1697 0.9803, 0.112 0.9564, 0.0778 0.9222 C 0.0436 0.888, 0.0197 0.8303, 0.015 0.78 C 0.0103 0.7298, 0.0305 0.6673, 0.0496 0.6207 C 0.0688 0.574, 0.1298 0.5402, 0.1298 0.5 C 0.1298 0.4598, 0.0688 0.426, 0.0496 0.3793 C 0.0305 0.3327, 0.0103 0.2702, 0.015 0.22 C 0.0197 0.1697, 0.0436 0.112, 0.0778 0.0778 C 0.112 0.0436, 0.1697 0.0197, 0.22 0.015 C 0.2702 0.0103, 0.3327 0.0305, 0.3793 0.0496 C 0.426 0.0688, 0.4598 0.1298, 0.5 0.1298 C 0.5402 0.1298, 0.574 0.0688, 0.6207 0.0496 C 0.6673 0.0305, 0.7298 0.0103, 0.78 0.015 C 0.8303 0.0197, 0.888 0.0436, 0.9222 0.0778 C 0.9564 0.112, 0.9803 0.1697, 0.985 0.22 C 0.9897 0.2702, 0.9695 0.3327, 0.9504 0.3793 C 0.9312 0.426, 0.8702 0.4598, 0.8702 0.5 Z',
  'cookie-7':
    'M 0.5 0.0272 C 0.534 0.0272, 0.5728 0.0557, 0.6019 0.0781 C 0.6311 0.1005, 0.6442 0.1468, 0.6748 0.1616 C 0.7054 0.1763, 0.7499 0.1577, 0.7856 0.1666 C 0.8212 0.1754, 0.8678 0.1879, 0.8889 0.2145 C 0.9101 0.241, 0.912 0.2892, 0.9126 0.3259 C 0.9133 0.3627, 0.8853 0.4018, 0.8929 0.435 C 0.9004 0.4681, 0.9426 0.4912, 0.958 0.5246 C 0.9734 0.558, 0.9926 0.6022, 0.985 0.6353 C 0.9774 0.6685, 0.941 0.6999, 0.9126 0.7234 C 0.8843 0.7468, 0.8362 0.7493, 0.815 0.7759 C 0.7939 0.8024, 0.8021 0.8499, 0.7856 0.8827 C 0.769 0.9155, 0.7465 0.9581, 0.7158 0.9728 C 0.6852 0.9876, 0.6379 0.9787, 0.6019 0.9711 C 0.5659 0.9636, 0.534 0.9276, 0.5 0.9276 C 0.466 0.9276, 0.4341 0.9636, 0.3981 0.9711 C 0.3621 0.9787, 0.3148 0.9876, 0.2842 0.9728 C 0.2535 0.9581, 0.231 0.9155, 0.2144 0.8827 C 0.1979 0.8499, 0.2061 0.8024, 0.185 0.7759 C 0.1638 0.7493, 0.1157 0.7468, 0.0874 0.7234 C 0.059 0.6999, 0.0226 0.6685, 0.015 0.6353 C 0.0074 0.6022, 0.0266 0.558, 0.042 0.5246 C 0.0574 0.4912, 0.0996 0.4681, 0.1071 0.435 C 0.1147 0.4018, 0.0867 0.3627, 0.0874 0.3259 C 0.088 0.2892, 0.0899 0.241, 0.1111 0.2145 C 0.1322 0.1879, 0.1788 0.1754, 0.2144 0.1666 C 0.2501 0.1577, 0.2946 0.1763, 0.3252 0.1616 C 0.3558 0.1468, 0.3689 0.1005, 0.3981 0.0781 C 0.4272 0.0557, 0.466 0.0272, 0.5 0.0272 Z',
  'cookie-9':
    'M 0.5 0.0224 C 0.5267 0.0224, 0.5564 0.044, 0.58 0.0613 C 0.6036 0.0786, 0.6164 0.117, 0.6415 0.1261 C 0.6665 0.1352, 0.7011 0.1141, 0.7303 0.116 C 0.7594 0.1179, 0.7961 0.1205, 0.8166 0.1376 C 0.837 0.1547, 0.8458 0.1904, 0.8528 0.2188 C 0.8597 0.2472, 0.8449 0.2849, 0.8583 0.308 C 0.8716 0.3311, 0.9116 0.3371, 0.9328 0.3573 C 0.9539 0.3776, 0.9804 0.4031, 0.985 0.4293 C 0.9896 0.4556, 0.9735 0.4886, 0.9605 0.5149 C 0.9476 0.5411, 0.912 0.5604, 0.9074 0.5867 C 0.9028 0.6129, 0.9296 0.6433, 0.9328 0.6724 C 0.9359 0.7014, 0.9398 0.738, 0.9265 0.7611 C 0.9132 0.7842, 0.8796 0.7991, 0.8528 0.8109 C 0.826 0.8227, 0.7863 0.8146, 0.7659 0.8318 C 0.7455 0.8489, 0.7465 0.8894, 0.7303 0.9137 C 0.714 0.938, 0.6935 0.9685, 0.6684 0.9776 C 0.6434 0.9867, 0.608 0.9766, 0.58 0.9684 C 0.5519 0.9602, 0.5267 0.9285, 0.5 0.9285 C 0.4733 0.9285, 0.4481 0.9602, 0.42 0.9684 C 0.392 0.9766, 0.3566 0.9867, 0.3316 0.9776 C 0.3065 0.9685, 0.286 0.938, 0.2697 0.9137 C 0.2535 0.8894, 0.2545 0.8489, 0.2341 0.8318 C 0.2137 0.8146, 0.174 0.8227, 0.1472 0.8109 C 0.1204 0.7991, 0.0868 0.7842, 0.0735 0.7611 C 0.0602 0.738, 0.0641 0.7014, 0.0672 0.6724 C 0.0704 0.6433, 0.0972 0.6129, 0.0926 0.5867 C 0.088 0.5604, 0.0524 0.5411, 0.0395 0.5149 C 0.0265 0.4886, 0.0104 0.4556, 0.015 0.4293 C 0.0196 0.4031, 0.0461 0.3776, 0.0672 0.3573 C 0.0884 0.3371, 0.1284 0.3311, 0.1417 0.308 C 0.1551 0.2849, 0.1403 0.2472, 0.1472 0.2188 C 0.1542 0.1904, 0.163 0.1547, 0.1834 0.1376 C 0.2039 0.1205, 0.2406 0.1179, 0.2697 0.116 C 0.2989 0.1141, 0.3335 0.1352, 0.3585 0.1261 C 0.3836 0.117, 0.3964 0.0786, 0.42 0.0613 C 0.4436 0.044, 0.4733 0.0224, 0.5 0.0224 Z',
  'cookie-12':
    'M 0.5 0.015 C 0.5257 0.015, 0.5517 0.052, 0.577 0.0634 C 0.6023 0.0748, 0.624 0.0806, 0.6516 0.0834 C 0.6792 0.0862, 0.7203 0.0671, 0.7425 0.08 C 0.7647 0.0928, 0.7688 0.1379, 0.785 0.1604 C 0.8012 0.1829, 0.8171 0.1988, 0.8396 0.215 C 0.8621 0.2312, 0.9072 0.2353, 0.92 0.2575 C 0.9329 0.2797, 0.9138 0.3208, 0.9166 0.3484 C 0.9194 0.376, 0.9252 0.3977, 0.9366 0.423 C 0.948 0.4483, 0.985 0.4743, 0.985 0.5 C 0.985 0.5257, 0.948 0.5517, 0.9366 0.577 C 0.9252 0.6023, 0.9194 0.624, 0.9166 0.6516 C 0.9138 0.6792, 0.9329 0.7203, 0.92 0.7425 C 0.9072 0.7647, 0.8621 0.7688, 0.8396 0.785 C 0.8171 0.8012, 0.8012 0.8171, 0.785 0.8396 C 0.7688 0.8621, 0.7647 0.9072, 0.7425 0.92 C 0.7203 0.9329, 0.6792 0.9138, 0.6516 0.9166 C 0.624 0.9194, 0.6023 0.9252, 0.577 0.9366 C 0.5517 0.948, 0.5257 0.985, 0.5 0.985 C 0.4743 0.985, 0.4483 0.948, 0.423 0.9366 C 0.3977 0.9252, 0.376 0.9194, 0.3484 0.9166 C 0.3208 0.9138, 0.2797 0.9329, 0.2575 0.92 C 0.2353 0.9072, 0.2312 0.8621, 0.215 0.8396 C 0.1988 0.8171, 0.1829 0.8012, 0.1604 0.785 C 0.1379 0.7688, 0.0928 0.7647, 0.08 0.7425 C 0.0671 0.7203, 0.0862 0.6792, 0.0834 0.6516 C 0.0806 0.624, 0.0748 0.6023, 0.0634 0.577 C 0.052 0.5517, 0.015 0.5257, 0.015 0.5 C 0.015 0.4743, 0.052 0.4483, 0.0634 0.423 C 0.0748 0.3977, 0.0806 0.376, 0.0834 0.3484 C 0.0862 0.3208, 0.0671 0.2797, 0.08 0.2575 C 0.0928 0.2353, 0.1379 0.2312, 0.1604 0.215 C 0.1829 0.1988, 0.1988 0.1829, 0.215 0.1604 C 0.2312 0.1379, 0.2353 0.0928, 0.2575 0.08 C 0.2797 0.0671, 0.3208 0.0862, 0.3484 0.0834 C 0.376 0.0806, 0.3977 0.0748, 0.423 0.0634 C 0.4483 0.052, 0.4743 0.015, 0.5 0.015 Z',
  flower:
    'M 0.5 0.015 C 0.5281 0.015, 0.5627 0.0475, 0.5843 0.0761 C 0.606 0.1046, 0.604 0.1756, 0.6299 0.1863 C 0.6559 0.1971, 0.7046 0.1455, 0.7401 0.1406 C 0.7756 0.1357, 0.8231 0.1372, 0.8429 0.1571 C 0.8628 0.1769, 0.8643 0.2244, 0.8594 0.2599 C 0.8545 0.2954, 0.8029 0.3441, 0.8137 0.3701 C 0.8244 0.396, 0.8954 0.394, 0.9239 0.4157 C 0.9525 0.4373, 0.985 0.4719, 0.985 0.5 C 0.985 0.5281, 0.9525 0.5627, 0.9239 0.5843 C 0.8954 0.606, 0.8244 0.604, 0.8137 0.6299 C 0.8029 0.6559, 0.8545 0.7046, 0.8594 0.7401 C 0.8643 0.7756, 0.8628 0.8231, 0.8429 0.8429 C 0.8231 0.8628, 0.7756 0.8643, 0.7401 0.8594 C 0.7046 0.8545, 0.6559 0.8029, 0.6299 0.8137 C 0.604 0.8244, 0.606 0.8954, 0.5843 0.9239 C 0.5627 0.9525, 0.5281 0.985, 0.5 0.985 C 0.4719 0.985, 0.4373 0.9525, 0.4157 0.9239 C 0.394 0.8954, 0.396 0.8244, 0.3701 0.8137 C 0.3441 0.8029, 0.2954 0.8545, 0.2599 0.8594 C 0.2244 0.8643, 0.1769 0.8628, 0.1571 0.8429 C 0.1372 0.8231, 0.1357 0.7756, 0.1406 0.7401 C 0.1455 0.7046, 0.1971 0.6559, 0.1863 0.6299 C 0.1756 0.604, 0.1046 0.606, 0.0761 0.5843 C 0.0475 0.5627, 0.015 0.5281, 0.015 0.5 C 0.015 0.4719, 0.0475 0.4373, 0.0761 0.4157 C 0.1046 0.394, 0.1756 0.396, 0.1863 0.3701 C 0.1971 0.3441, 0.1455 0.2954, 0.1406 0.2599 C 0.1357 0.2244, 0.1372 0.1769, 0.1571 0.1571 C 0.1769 0.1372, 0.2244 0.1357, 0.2599 0.1406 C 0.2954 0.1455, 0.3441 0.1971, 0.3701 0.1863 C 0.396 0.1756, 0.394 0.1046, 0.4157 0.0761 C 0.4373 0.0475, 0.4719 0.015, 0.5 0.015 Z',
  arch:
    'M 0.5 0.02 C 0.76 0.02, 0.96 0.22, 0.96 0.48 L 0.96 0.80 C 0.96 0.90, 0.88 0.98, 0.78 0.98 L 0.22 0.98 C 0.12 0.98, 0.04 0.90, 0.04 0.80 L 0.04 0.48 C 0.04 0.22, 0.24 0.02, 0.5 0.02 Z',
  gem:
    'M 0.5 0.015 C 0.5892 0.015, 0.6867 0.1517, 0.7675 0.2325 C 0.8483 0.3133, 0.985 0.4108, 0.985 0.5 C 0.985 0.5892, 0.8483 0.6867, 0.7675 0.7675 C 0.6867 0.8483, 0.5892 0.985, 0.5 0.985 C 0.4108 0.985, 0.3133 0.8483, 0.2325 0.7675 C 0.1517 0.6867, 0.015 0.5892, 0.015 0.5 C 0.015 0.4108, 0.1517 0.3133, 0.2325 0.2325 C 0.3133 0.1517, 0.4108 0.015, 0.5 0.015 Z',
  squircle:
    'M 0.99 0.5 C 0.99 0.5858, 0.9874 0.6987, 0.982 0.7574 C 0.9766 0.8161, 0.9686 0.8259, 0.9576 0.8522 C 0.9465 0.8786, 0.933 0.8979, 0.9155 0.9155 C 0.8979 0.933, 0.8786 0.9465, 0.8522 0.9576 C 0.8259 0.9686, 0.8161 0.9766, 0.7574 0.982 C 0.6987 0.9874, 0.5858 0.99, 0.5 0.99 C 0.4142 0.99, 0.3013 0.9874, 0.2426 0.982 C 0.1839 0.9766, 0.1741 0.9686, 0.1478 0.9576 C 0.1214 0.9465, 0.1021 0.933, 0.0845 0.9155 C 0.067 0.8979, 0.0535 0.8786, 0.0424 0.8522 C 0.0314 0.8259, 0.0234 0.8161, 0.018 0.7574 C 0.0126 0.6987, 0.01 0.5858, 0.01 0.5 C 0.01 0.4142, 0.0126 0.3013, 0.018 0.2426 C 0.0234 0.1839, 0.0314 0.1741, 0.0424 0.1478 C 0.0535 0.1214, 0.067 0.1021, 0.0845 0.0845 C 0.1021 0.067, 0.1214 0.0535, 0.1478 0.0424 C 0.1741 0.0314, 0.1839 0.0234, 0.2426 0.018 C 0.3013 0.0126, 0.4142 0.01, 0.5 0.01 C 0.5858 0.01, 0.6987 0.0126, 0.7574 0.018 C 0.8161 0.0234, 0.8259 0.0314, 0.8522 0.0424 C 0.8786 0.0535, 0.8979 0.067, 0.9155 0.0845 C 0.933 0.1021, 0.9465 0.1214, 0.9576 0.1478 C 0.9686 0.1741, 0.9766 0.1839, 0.982 0.2426 C 0.9874 0.3013, 0.99 0.4142, 0.99 0.5 Z',
};

export const SHAPE_CLIP_PATH: Record<M3ShapeName, string> = {
  clover: 'url(#m3-shape-clover)',
  'cookie-7': 'url(#m3-shape-cookie-7)',
  'cookie-9': 'url(#m3-shape-cookie-9)',
  'cookie-12': 'url(#m3-shape-cookie-12)',
  flower: 'url(#m3-shape-flower)',
  arch: 'url(#m3-shape-arch)',
  gem: 'url(#m3-shape-gem)',
  squircle: 'url(#m3-shape-squircle)',
  pill: 'inset(0% round 9999px)',
  circle: 'circle(50% at 50% 50%)',
};

/**
 * Mount ONCE near the root of the app (<App /> or main.tsx) to register all
 * reusable objectBoundingBox SVG clipPaths for M3E organic shapes.
 */
export const M3ShapeDefs: React.FC = () => (
  <svg
    aria-hidden="true"
    focusable="false"
    width="0"
    height="0"
    style={{
      position: 'fixed',
      width: 0,
      height: 0,
      overflow: 'hidden',
      pointerEvents: 'none',
    }}
  >
    <defs>
      {(Object.entries(SHAPE_PATHS) as [Exclude<M3ShapeName, 'circle' | 'pill'>, string][]).map(
        ([name, d]) => (
          <clipPath key={name} id={`m3-shape-${name}`} clipPathUnits="objectBoundingBox">
            <path d={d} />
          </clipPath>
        )
      )}
    </defs>
  </svg>
);

const TONE_CLASSES: Record<M3ShapeTone, { container: string; solid: string }> = {
  primary: {
    container: 'bg-primary-container text-on-primary-container',
    solid: 'bg-primary text-on-primary',
  },
  secondary: {
    container: 'bg-secondary-container text-on-secondary-container',
    solid: 'bg-secondary text-on-secondary',
  },
  tertiary: {
    container: 'bg-tertiary-container text-on-tertiary-container',
    solid: 'bg-tertiary text-on-tertiary',
  },
  error: {
    container: 'bg-error-container text-on-error-container',
    solid: 'bg-error text-on-error',
  },
  success: {
    container: 'bg-success-container text-on-success-container',
    solid: 'bg-success text-on-success',
  },
  warning: {
    container: 'bg-warning-container text-on-warning-container',
    solid: 'bg-warning text-on-warning',
  },
  info: {
    container: 'bg-info-container text-on-info-container',
    solid: 'bg-info text-on-info',
  },
  surface: {
    container: 'bg-surface-container text-on-surface',
    solid: 'bg-inverse-surface text-inverse-on-surface',
  },
  'surface-high': {
    container: 'bg-surface-container-high text-on-surface',
    solid: 'bg-surface-container-highest text-on-surface',
  },
};

const SIZE_MAP: Record<'xs' | 'sm' | 'md' | 'lg' | 'xl', number> = {
  xs: 28,
  sm: 36,
  md: 44,
  lg: 56,
  xl: 72,
};

const ANIMATION_CLASS: Record<M3ShapeAnimation, string> = {
  none: '',
  drift: 'animate-m3-drift',
  'spin-slow': 'animate-m3-spin-slow',
  pulse: 'animate-m3-gentle-pulse',
};

export interface M3ShapeBadgeProps {
  shape: M3ShapeName;
  morphTo?: M3ShapeName;
  size?: 'xs' | 'sm' | 'md' | 'lg' | 'xl' | number;
  tone?: M3ShapeTone;
  variant?: 'container' | 'solid';
  active?: boolean;
  interactive?: boolean;
  animate?: M3ShapeAnimation;
  className?: string;
  children?: React.ReactNode;
  style?: React.CSSProperties;
}

/**
 * Expressive M3E organic shape badge with smooth spring morphing between two
 * shapes on hover, press, or active state using dual layered clip-paths.
 */
export const M3ShapeBadge: React.FC<M3ShapeBadgeProps> = ({
  shape,
  morphTo,
  size = 'md',
  tone = 'primary',
  variant = 'container',
  active = false,
  interactive = false,
  animate = 'none',
  className,
  children,
  style,
}) => {
  const [hovered, setHovered] = useState(false);
  const px = typeof size === 'number' ? size : SIZE_MAP[size];
  const colorClasses = TONE_CLASSES[tone][variant];
  const showMorphed = Boolean(morphTo && (active || (interactive && hovered)));
  const canHover = Boolean(morphTo && interactive);

  const layerBgClass = colorClasses.split(' ')[0];
  const layerTextClass = colorClasses.split(' ')[1];

  return (
    <span
      onMouseEnter={canHover ? () => setHovered(true) : undefined}
      onMouseLeave={canHover ? () => setHovered(false) : undefined}
      className={cn(
        'relative inline-flex shrink-0 items-center justify-center select-none',
        layerTextClass,
        interactive && 'cursor-pointer',
        className
      )}
      style={{
        width: px,
        height: px,
        ...style,
      }}
    >
      {/* Primary organic layer */}
      <span
        aria-hidden="true"
        className={cn(
          'absolute inset-0 transition-[opacity,transform] duration-[420ms] ease-m3-spatial',
          layerBgClass,
          ANIMATION_CLASS[animate],
          showMorphed ? 'opacity-0 scale-90 rotate-12' : 'opacity-100 scale-100 rotate-0'
        )}
        style={{
          clipPath: SHAPE_CLIP_PATH[shape],
          WebkitClipPath: SHAPE_CLIP_PATH[shape],
        }}
      />

      {/* Morphed organic target layer */}
      {morphTo && (
        <span
          aria-hidden="true"
          className={cn(
            'absolute inset-0 transition-[opacity,transform] duration-[420ms] ease-m3-spatial',
            layerBgClass,
            showMorphed ? 'opacity-100 scale-100 rotate-0' : 'opacity-0 scale-110 -rotate-12'
          )}
          style={{
            clipPath: SHAPE_CLIP_PATH[morphTo],
            WebkitClipPath: SHAPE_CLIP_PATH[morphTo],
          }}
        />
      )}

      {/* Foreground icon / glyph */}
      <span
        className={cn(
          'relative z-10 inline-flex items-center justify-center transition-transform duration-[380ms] ease-m3-spatial',
          showMorphed && 'scale-105'
        )}
      >
        {children}
      </span>
    </span>
  );
};

export interface M3AmbientShapeProps {
  shape: M3ShapeName;
  tone?: 'primary' | 'secondary' | 'tertiary' | 'surface-high';
  size?: number;
  opacity?: number;
  animate?: M3ShapeAnimation;
  className?: string;
  style?: React.CSSProperties;
}

/**
 * Subtle living organic background shape for hero & gate screens.
 * Automatically disabled under prefers-reduced-motion.
 */
export const M3AmbientShape: React.FC<M3AmbientShapeProps> = ({
  shape,
  tone = 'primary',
  size = 220,
  opacity = 0.24,
  animate = 'drift',
  className,
  style,
}) => {
  const bgMap: Record<NonNullable<M3AmbientShapeProps['tone']>, string> = {
    primary: 'var(--md-sys-color-primary-container)',
    secondary: 'var(--md-sys-color-secondary-container)',
    tertiary: 'var(--md-sys-color-tertiary-container)',
    'surface-high': 'var(--md-sys-color-surface-container-highest)',
  };

  return (
    <div
      aria-hidden="true"
      className={cn(
        'pointer-events-none select-none will-change-transform',
        ANIMATION_CLASS[animate],
        className
      )}
      style={{
        width: size,
        height: size,
        backgroundColor: bgMap[tone],
        opacity,
        clipPath: SHAPE_CLIP_PATH[shape],
        WebkitClipPath: SHAPE_CLIP_PATH[shape],
        ...style,
      }}
    />
  );
};

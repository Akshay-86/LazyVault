import React from 'react';

export interface LazyVaultLogoProps {
  size?: number;
  className?: string;
  title?: string;
}

const CANONICAL_PATH =
  'M2.00 4.33 L5.80 8.13 V16.40 A1.80 1.80 0 0 0 7.60 18.20 H15.87 L19.67 22.00 H7.40 C4.42 22.00 2.00 19.58 2.00 16.60 Z M22.00 19.67 L18.20 15.87 V7.60 A1.80 1.80 0 0 0 16.40 5.80 H8.13 L4.33 2.00 H16.60 C19.58 2.00 22.00 4.42 22.00 7.40 Z M12.00 9.00 A3.00 3.00 0 1 0 12.00 15.00 A3.00 3.00 0 1 0 12.00 9.00 Z';

/**
 * Canonical LazyVault "Split-Vault Bridge" brand mark (viewBox 24x24).
 * Uses `currentColor` so it adapts to all M3E seed themes and Light/Dark modes.
 */
export const LazyVaultLogo: React.FC<LazyVaultLogoProps> = ({
  size = 24,
  className,
  title,
}) => (
  <svg
    xmlns="http://www.w3.org/2000/svg"
    viewBox="0 0 24 24"
    width={size}
    height={size}
    fill="none"
    className={className ? `shrink-0 ${className}` : 'shrink-0'}
    role={title ? 'img' : undefined}
    aria-label={title}
    aria-hidden={title ? undefined : true}
  >
    {title ? <title>{title}</title> : null}
    <path fill="currentColor" d={CANONICAL_PATH} />
  </svg>
);

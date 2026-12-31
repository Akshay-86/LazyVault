import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { clsx } from 'clsx';
import { twMerge } from 'tailwind-merge';
import {
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Loader2,
  Monitor,
  Moon,
  Palette,
  RotateCcw,
  Sun,
  X,
} from 'lucide-react';
import { isValidHexColor, relativeLuminance, ThemeMode, useM3Theme } from '../../theme/theme.ts';
import { M3ShapeBadge, M3ShapeName, SHAPE_CLIP_PATH } from './Shapes.tsx';

function cn(...inputs: (string | undefined | null | false)[]): string {
  return twMerge(clsx(inputs));
}

// ===========================================================================
// M3Button
// ===========================================================================

export type M3ButtonVariant = 'filled' | 'tonal' | 'outlined' | 'text' | 'elevated';
export type M3ButtonSize = 'sm' | 'md' | 'lg';
export type M3ButtonShape = 'pill' | 'squircle' | 'square';

export interface M3ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: M3ButtonVariant;
  size?: M3ButtonSize;
  shape?: M3ButtonShape;
  leadingIcon?: React.ReactNode;
  trailingIcon?: React.ReactNode;
  loading?: boolean;
  fullWidth?: boolean;
}

const BUTTON_VARIANT_STYLES: Record<M3ButtonVariant, string> = {
  filled:
    'bg-primary text-on-primary shadow-none hover:shadow-m3-pill active:shadow-none',
  tonal:
    'bg-secondary-container text-on-secondary-container hover:shadow-none',
  outlined:
    'bg-transparent text-primary border border-outline hover:bg-primary-container/30',
  text:
    'bg-transparent text-primary hover:bg-primary-container/25',
  elevated:
    'bg-surface-low text-primary shadow-m3-pill hover:bg-surface-container',
};

const BUTTON_SIZE_STYLES: Record<M3ButtonSize, string> = {
  sm: 'min-h-[44px] px-4 text-[0.875rem] gap-1.5',
  md: 'min-h-[44px] px-5 text-[0.875rem] gap-2',
  lg: 'min-h-[52px] px-7 text-[0.9375rem] gap-2.5',
};

const BUTTON_SHAPE_STYLES: Record<M3ButtonShape, string> = {
  pill: 'rounded-full hover:rounded-[18px] active:rounded-[12px]',
  squircle: 'rounded-[18px] hover:rounded-full active:rounded-[12px]',
  square: 'rounded-[14px] hover:rounded-[20px] active:rounded-[10px]',
};

export const M3Button = React.forwardRef<HTMLButtonElement, M3ButtonProps>(
  (
    {
      variant = 'filled',
      size = 'md',
      shape = 'pill',
      leadingIcon,
      trailingIcon,
      loading = false,
      fullWidth = false,
      disabled,
      className,
      children,
      type = 'button',
      ...rest
    },
    ref
  ) => {
    const isDisabled = disabled || loading;

    return (
      <button
        ref={ref}
        type={type}
        disabled={isDisabled}
        className={cn(
          'm3-state-layer inline-flex items-center justify-center font-semibold tracking-[0.006em] select-none cursor-pointer whitespace-nowrap',
          'transition-[border-radius,transform,background-color,color,box-shadow,opacity] duration-[380ms] ease-m3-spatial',
          'active:scale-[0.97]',
          'disabled:opacity-45 disabled:cursor-not-allowed disabled:pointer-events-none',
          BUTTON_VARIANT_STYLES[variant],
          BUTTON_SIZE_STYLES[size],
          BUTTON_SHAPE_STYLES[shape],
          fullWidth && 'w-full',
          className
        )}
        {...rest}
      >
        {loading ? (
          <Loader2 className="w-4 h-4 animate-spin shrink-0" aria-hidden="true" />
        ) : (
          leadingIcon && <span className="inline-flex shrink-0 items-center">{leadingIcon}</span>
        )}
        {children && <span className="relative z-10">{children}</span>}
        {trailingIcon && !loading && (
          <span className="inline-flex shrink-0 items-center">{trailingIcon}</span>
        )}
      </button>
    );
  }
);
M3Button.displayName = 'M3Button';

// ===========================================================================
// M3SplitButton
// ===========================================================================

export interface M3SplitButtonItem {
  id: string;
  label: string;
  description?: string;
  icon?: React.ReactNode;
  onSelect: () => void;
  disabled?: boolean;
  tone?: 'default' | 'danger';
}

export interface M3SplitButtonProps {
  label: string;
  onClick: () => void;
  items: M3SplitButtonItem[];
  variant?: 'filled' | 'tonal' | 'outlined';
  size?: M3ButtonSize;
  leadingIcon?: React.ReactNode;
  disabled?: boolean;
  /** Disables only the primary action segment, keeping the dropdown menu reachable. */
  primaryDisabled?: boolean;
  loading?: boolean;
  menuAriaLabel?: string;
  align?: 'left' | 'right';
  fullWidth?: boolean;
  className?: string;
}

const SPLIT_VARIANT_STYLES: Record<'filled' | 'tonal' | 'outlined', string> = {
  filled: 'bg-primary text-on-primary',
  tonal: 'bg-secondary-container text-on-secondary-container',
  outlined: 'bg-transparent text-primary border border-outline',
};

const SPLIT_HEIGHT_STYLES: Record<M3ButtonSize, string> = {
  sm: 'min-h-[44px]',
  md: 'min-h-[44px]',
  lg: 'min-h-[52px]',
};

export const M3SplitButton: React.FC<M3SplitButtonProps> = ({
  label,
  onClick,
  items,
  variant = 'filled',
  size = 'md',
  leadingIcon,
  disabled = false,
  primaryDisabled = false,
  loading = false,
  menuAriaLabel = 'More actions',
  align = 'right',
  fullWidth = false,
  className,
}) => {
  const [open, setOpen] = useState(false);
  const rootRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const menuItemsRef = useRef<(HTMLButtonElement | null)[]>([]);
  const menuId = useId();

  useEffect(() => {
    if (!open) return;
    const handlePointerDown = (e: MouseEvent) => {
      if (rootRef.current && !rootRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false);
        triggerRef.current?.focus();
      }
    };
    document.addEventListener('mousedown', handlePointerDown);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handlePointerDown);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [open]);

  const handleMenuKeyDown = (e: React.KeyboardEvent, idx: number) => {
    const enabledIndices = items
      .map((item, i) => (item.disabled ? -1 : i))
      .filter((i) => i >= 0);
    if (enabledIndices.length === 0) return;

    const currentPos = enabledIndices.indexOf(idx);
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      const next = enabledIndices[(currentPos + 1) % enabledIndices.length];
      menuItemsRef.current[next]?.focus();
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      const prev =
        enabledIndices[(currentPos - 1 + enabledIndices.length) % enabledIndices.length];
      menuItemsRef.current[prev]?.focus();
    }
  };

  const isPrimaryDisabled = disabled || primaryDisabled || loading;

  return (
    <div
      ref={rootRef}
      className={cn('relative inline-flex items-stretch gap-[2px]', fullWidth && 'w-full', className)}
    >
      {/* Primary segment: outer pill left, connected inner 7px right */}
      <button
        type="button"
        disabled={isPrimaryDisabled}
        onClick={onClick}
        className={cn(
          'm3-state-layer inline-flex items-center justify-center gap-2 font-semibold text-[0.875rem] select-none cursor-pointer whitespace-nowrap',
          'rounded-l-full rounded-r-[7px] hover:rounded-r-[12px] active:scale-[0.98]',
          'transition-[border-radius,transform,background-color,opacity] duration-[380ms] ease-m3-spatial',
          'disabled:opacity-45 disabled:cursor-not-allowed disabled:pointer-events-none',
          size === 'lg' ? 'pl-6 pr-5 text-[0.9375rem]' : 'pl-4 pr-3.5',
          SPLIT_HEIGHT_STYLES[size],
          SPLIT_VARIANT_STYLES[variant],
          fullWidth && 'flex-1'
        )}
      >
        {loading ? (
          <Loader2 className="w-4 h-4 animate-spin shrink-0" aria-hidden="true" />
        ) : (
          leadingIcon && <span className="inline-flex shrink-0 items-center">{leadingIcon}</span>
        )}
        <span className="relative z-10">{label}</span>
      </button>

      {/* Trailing dropdown trigger: connected 7px left -> morphs to full pill when open */}
      <button
        ref={triggerRef}
        type="button"
        disabled={disabled}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls={open ? menuId : undefined}
        aria-label={menuAriaLabel}
        onClick={() => setOpen((prev) => !prev)}
        className={cn(
          'm3-state-layer inline-flex items-center justify-center shrink-0 cursor-pointer select-none',
          'min-w-[44px] active:scale-[0.95]',
          open
            ? 'rounded-full'
            : 'rounded-l-[7px] rounded-r-full hover:rounded-l-[12px]',
          'transition-[border-radius,transform,background-color,opacity] duration-[380ms] ease-m3-spatial',
          'disabled:opacity-45 disabled:cursor-not-allowed disabled:pointer-events-none',
          SPLIT_HEIGHT_STYLES[size],
          SPLIT_VARIANT_STYLES[variant]
        )}
      >
        <ChevronDown
          className={cn(
            'w-4 h-4 relative z-10 transition-transform duration-[380ms] ease-m3-spatial',
            open && 'rotate-180'
          )}
          aria-hidden="true"
        />
      </button>

      {/* Animated Tonal Menu Popover */}
      {open && (
        <div
          id={menuId}
          role="menu"
          className={cn(
            'absolute top-[calc(100%+8px)] z-50 min-w-[216px] p-1.5',
            'bg-surface-high text-on-surface rounded-[22px] shadow-m3-popover border border-outline-variant/40',
            'animate-m3-popover-in origin-top',
            align === 'right' ? 'right-0' : 'left-0'
          )}
        >
          {items.map((item, idx) => (
            <button
              key={item.id}
              ref={(el) => {
                menuItemsRef.current[idx] = el;
              }}
              type="button"
              role="menuitem"
              disabled={item.disabled}
              onKeyDown={(e) => handleMenuKeyDown(e, idx)}
              onClick={() => {
                if (item.disabled) return;
                setOpen(false);
                item.onSelect();
              }}
              className={cn(
                'm3-state-layer w-full flex items-start gap-3 px-3.5 py-2.5 min-h-[44px] rounded-[16px] text-left cursor-pointer',
                'transition-colors duration-200 ease-m3-effects',
                'disabled:opacity-45 disabled:cursor-not-allowed',
                item.tone === 'danger' ? 'text-error' : 'text-on-surface'
              )}
            >
              {item.icon && (
                <span className="inline-flex shrink-0 items-center mt-0.5">{item.icon}</span>
              )}
              <span className="flex flex-col min-w-0 relative z-10">
                <span className="m3-label-large leading-snug">{item.label}</span>
                {item.description && (
                  <span className="m3-body-small text-on-surface-variant leading-snug mt-0.5">
                    {item.description}
                  </span>
                )}
              </span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
};

// ===========================================================================
// M3ConnectedButtonGroup / M3SegmentedGroup
// ===========================================================================

export interface M3ConnectedOption<T extends string> {
  value: T;
  label: string;
  icon?: React.ReactNode;
  ariaLabel?: string;
  disabled?: boolean;
}

export interface M3ConnectedButtonGroupProps<T extends string> {
  options: M3ConnectedOption<T>[];
  value: T;
  onChange: (value: T) => void;
  ariaLabel: string;
  size?: 'sm' | 'md';
  fullWidth?: boolean;
  className?: string;
}

export function M3ConnectedButtonGroup<T extends string>({
  options,
  value,
  onChange,
  ariaLabel,
  size = 'md',
  fullWidth = false,
  className,
}: M3ConnectedButtonGroupProps<T>) {
  return (
    <div
      role="group"
      aria-label={ariaLabel}
      className={cn(
        'inline-flex items-stretch gap-[3px]',
        fullWidth && 'w-full',
        className
      )}
    >
      {options.map((opt, idx) => {
        const isSelected = opt.value === value;
        const isFirst = idx === 0;
        const isLast = idx === options.length - 1;

        const radiusClass = isSelected
          ? 'rounded-full'
          : isFirst && isLast
          ? 'rounded-full'
          : isFirst
          ? 'rounded-l-full rounded-r-[7px]'
          : isLast
          ? 'rounded-l-[7px] rounded-r-full'
          : 'rounded-[7px]';

        return (
          <button
            key={opt.value}
            type="button"
            disabled={opt.disabled}
            aria-pressed={isSelected}
            aria-label={opt.ariaLabel ?? opt.label}
            onClick={() => onChange(opt.value)}
            className={cn(
              'm3-state-layer inline-flex items-center justify-center gap-1.5 font-semibold select-none cursor-pointer whitespace-nowrap',
              'transition-[border-radius,background-color,color,transform] duration-[380ms] ease-m3-spatial',
              'active:scale-[0.97]',
              'disabled:opacity-45 disabled:cursor-not-allowed disabled:pointer-events-none',
              size === 'sm' ? 'min-h-[44px] px-3.5 text-[0.8125rem]' : 'min-h-[44px] px-4 text-[0.875rem]',
              radiusClass,
              isSelected
                ? 'bg-secondary-container text-on-secondary-container'
                : 'bg-surface-high text-on-surface-variant hover:text-on-surface',
              fullWidth && 'flex-1'
            )}
          >
            {opt.icon && (
              <span className="inline-flex shrink-0 items-center relative z-10">{opt.icon}</span>
            )}
            <span className="relative z-10">{opt.label}</span>
          </button>
        );
      })}
    </div>
  );
}

export const M3SegmentedGroup = M3ConnectedButtonGroup;

// ===========================================================================
// M3FilterChip
// ===========================================================================

export interface M3FilterChipProps {
  label: string;
  selected: boolean;
  onToggle: () => void;
  icon?: React.ReactNode;
  count?: number;
  disabled?: boolean;
  className?: string;
}

export const M3FilterChip: React.FC<M3FilterChipProps> = ({
  label,
  selected,
  onToggle,
  icon,
  count,
  disabled = false,
  className,
}) => (
  <button
    type="button"
    disabled={disabled}
    aria-pressed={selected}
    onClick={onToggle}
    className={cn(
      'm3-state-layer inline-flex items-center gap-1.5 min-h-[44px] px-4 rounded-full text-[0.875rem] font-semibold select-none cursor-pointer whitespace-nowrap',
      'transition-[background-color,color,border-color,border-radius,transform] duration-[350ms] ease-m3-spatial',
      'active:scale-[0.96] disabled:opacity-45 disabled:cursor-not-allowed',
      selected
        ? 'bg-secondary-container text-on-secondary-container border border-transparent'
        : 'bg-surface-low text-on-surface-variant border border-outline-variant hover:border-outline hover:text-on-surface',
      className
    )}
  >
    <span
      className={cn(
        'inline-flex items-center justify-center overflow-hidden transition-[width,opacity,transform] duration-[350ms] ease-m3-spatial',
        selected ? 'w-4 opacity-100 scale-100' : icon ? 'w-4 opacity-100 scale-100' : 'w-0 opacity-0 scale-50'
      )}
    >
      {selected ? (
        <Check className="w-4 h-4 shrink-0" strokeWidth={2.5} aria-hidden="true" />
      ) : (
        icon && <span className="inline-flex shrink-0">{icon}</span>
      )}
    </span>
    <span className="relative z-10">{label}</span>
    {typeof count === 'number' && (
      <span
        className={cn(
          'relative z-10 inline-flex items-center justify-center min-w-[20px] h-5 px-1.5 rounded-full text-[0.6875rem] font-semibold tabular-nums',
          selected
            ? 'bg-on-secondary-container/15 text-on-secondary-container'
            : 'bg-surface-highest text-on-surface-variant'
        )}
      >
        {count}
      </span>
    )}
  </button>
);

// ===========================================================================
// M3Switch (Expressive Check / X inside thumb, >= 44px touch target)
// ===========================================================================

export interface M3SwitchProps {
  checked: boolean;
  onChange: (checked: boolean) => void;
  label?: string;
  description?: string;
  disabled?: boolean;
  id?: string;
  className?: string;
}

export const M3Switch: React.FC<M3SwitchProps> = ({
  checked,
  onChange,
  label,
  description,
  disabled = false,
  id,
  className,
}) => {
  const autoId = useId();
  const switchId = id ?? autoId;

  return (
    <label
      htmlFor={switchId}
      className={cn(
        'inline-flex items-center gap-3 min-h-[44px] cursor-pointer select-none',
        disabled && 'opacity-45 cursor-not-allowed',
        className
      )}
    >
      <button
        id={switchId}
        type="button"
        role="switch"
        aria-checked={checked}
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={cn(
          'group relative inline-flex items-center shrink-0 w-[56px] h-[32px] rounded-full p-[3px]',
          'transition-[background-color,border-color] duration-[350ms] ease-m3-spatial cursor-pointer',
          checked
            ? 'bg-primary border-2 border-primary'
            : 'bg-surface-highest border-2 border-outline'
        )}
      >
        {/* Expand invisible hit target vertically to 44px */}
        <span className="absolute -inset-y-1.5 -inset-x-0.5" aria-hidden="true" />
        {/* Expressive thumb with Check / X icon */}
        <span
          className={cn(
            'inline-flex items-center justify-center rounded-full shadow-none',
            'transition-[transform,width,height,background-color,color] duration-[380ms] ease-m3-spatial',
            'group-active:scale-110',
            checked
              ? 'w-[24px] h-[24px] translate-x-[22px] bg-on-primary text-primary'
              : 'w-[20px] h-[20px] translate-x-[2px] bg-outline text-surface-lowest'
          )}
        >
          {checked ? (
            <Check className="w-3.5 h-3.5" strokeWidth={3} aria-hidden="true" />
          ) : (
            <X className="w-3 h-3" strokeWidth={3} aria-hidden="true" />
          )}
        </span>
      </button>

      {(label || description) && (
        <span className="flex flex-col min-w-0">
          {label && <span className="m3-label-large text-on-surface leading-tight">{label}</span>}
          {description && (
            <span className="m3-body-small text-on-surface-variant leading-tight mt-0.5">
              {description}
            </span>
          )}
        </span>
      )}
    </label>
  );
};

// ===========================================================================
// M3Slider (Slim precision track + end stop-dot + expressive thumb + live tooltip)
// ===========================================================================

export interface M3SliderProps {
  value: number;
  min: number;
  max: number;
  step?: number;
  onChange: (value: number) => void;
  label?: string;
  formatValue?: (value: number) => string;
  disabled?: boolean;
  showValueLabel?: boolean;
  id?: string;
  className?: string;
}

export const M3Slider: React.FC<M3SliderProps> = ({
  value,
  min,
  max,
  step = 1,
  onChange,
  label,
  formatValue,
  disabled = false,
  showValueLabel = true,
  id,
  className,
}) => {
  const autoId = useId();
  const sliderId = id ?? autoId;
  const [engaged, setEngaged] = useState(false);

  const safeMax = max <= min ? min + 1 : max;
  const clamped = Math.max(min, Math.min(safeMax, value));
  const percent = ((clamped - min) / (safeMax - min)) * 100;
  const displayValue = formatValue ? formatValue(clamped) : String(clamped);

  return (
    <div className={cn('flex flex-col gap-1 w-full', disabled && 'opacity-45', className)}>
      {(label || showValueLabel) && (
        <div className="flex items-center justify-between gap-2">
          {label && (
            <label htmlFor={sliderId} className="m3-label-medium text-on-surface-variant">
              {label}
            </label>
          )}
          {showValueLabel && (
            <span className="m3-label-medium text-on-surface tabular-nums">{displayValue}</span>
          )}
        </div>
      )}

      <div
        className="relative flex items-center h-[44px] w-full group"
        onMouseEnter={() => setEngaged(true)}
        onMouseLeave={() => setEngaged(false)}
      >
        {/* Inactive Track */}
        <div className="w-full h-[6px] rounded-full bg-secondary-container overflow-visible relative">
          {/* Active Track Fill */}
          <div
            className="h-full rounded-full bg-primary transition-[width] duration-75 ease-out"
            style={{ width: `${percent}%` }}
          />
          {/* M3 End Stop-Dot */}
          {percent < 97 && (
            <span
              aria-hidden="true"
              className="absolute right-[2px] top-1/2 -translate-y-1/2 w-[4px] h-[4px] rounded-full bg-primary"
            />
          )}
        </div>

        {/* Expressive Vertical-Pill Thumb */}
        <div
          aria-hidden="true"
          className={cn(
            'absolute top-1/2 -translate-y-1/2 -translate-x-1/2 pointer-events-none',
            'rounded-full bg-primary ring-[3px] ring-surface-low',
            'transition-[width,height,transform] duration-[220ms] ease-m3-spatial',
            engaged ? 'w-[8px] h-[28px]' : 'w-[5px] h-[22px]'
          )}
          style={{ left: `${percent}%` }}
        />

        {/* Floating Live Value Tooltip Pill */}
        <div
          aria-hidden="true"
          className={cn(
            'absolute -top-6 -translate-x-1/2 pointer-events-none z-20',
            'px-2.5 py-1 rounded-full bg-inverse-surface text-inverse-on-surface',
            'm3-label-small tabular-nums shadow-m3-pill whitespace-nowrap',
            'transition-[opacity,transform] duration-[220ms] ease-m3-spatial',
            engaged ? 'opacity-100 scale-100 translate-y-0' : 'opacity-0 scale-75 translate-y-1'
          )}
          style={{ left: `clamp(24px, ${percent}%, calc(100% - 24px))` }}
        >
          {displayValue}
        </div>

        {/* Native accessible range overlay */}
        <input
          id={sliderId}
          type="range"
          min={min}
          max={max}
          step={step}
          value={clamped}
          disabled={disabled}
          onChange={(e) => onChange(Number(e.target.value))}
          onFocus={() => setEngaged(true)}
          onBlur={() => setEngaged(false)}
          onPointerDown={() => setEngaged(true)}
          onPointerUp={() => setEngaged(false)}
          className="m3-range-native absolute inset-0 w-full h-full z-10"
        />
      </div>
    </div>
  );
};

// ===========================================================================
// M3TextField (Filled & Outlined)
// ===========================================================================

export interface M3TextFieldProps
  extends Omit<React.InputHTMLAttributes<HTMLInputElement>, 'size'> {
  label?: string;
  helperText?: string;
  error?: string | null;
  variant?: 'filled' | 'outlined';
  shape?: 'squircle' | 'pill';
  leadingIcon?: React.ReactNode;
  trailingIcon?: React.ReactNode;
  leadingSlot?: React.ReactNode;
  trailingSlot?: React.ReactNode;
  tabularNums?: boolean;
  containerClassName?: string;
}

export const M3TextField = React.forwardRef<HTMLInputElement, M3TextFieldProps>(
  (
    {
      label,
      helperText,
      error,
      variant = 'outlined',
      shape = 'squircle',
      leadingIcon,
      trailingIcon,
      leadingSlot,
      trailingSlot,
      tabularNums = false,
      containerClassName,
      className,
      id,
      disabled,
      ...rest
    },
    ref
  ) => {
    const autoId = useId();
    const inputId = id ?? autoId;
    const messageId = `${inputId}-msg`;
    const hasError = Boolean(error);
    const leading = leadingSlot ?? leadingIcon;
    const trailing = trailingSlot ?? trailingIcon;

    const surfaceClasses =
      variant === 'filled'
        ? cn(
            'bg-surface-high border border-transparent border-b-2',
            hasError
              ? 'border-b-error focus-within:border-b-error'
              : 'border-b-outline focus-within:border-b-primary focus-within:bg-surface-highest'
          )
        : cn(
            'bg-surface-lowest border-[1.5px]',
            hasError
              ? 'border-error focus-within:border-error focus-within:ring-2 focus-within:ring-error/25'
              : 'border-outline-variant hover:border-outline focus-within:border-primary focus-within:ring-2 focus-within:ring-primary/20'
          );

    const radiusClass =
      shape === 'pill'
        ? 'rounded-full'
        : variant === 'filled'
        ? 'rounded-t-[18px] rounded-b-[6px]'
        : 'rounded-[18px] focus-within:rounded-[22px]';

    return (
      <div className={cn('flex flex-col gap-1.5 w-full', containerClassName)}>
        {label && (
          <label
            htmlFor={inputId}
            className={cn(
              'm3-label-large pl-1 transition-colors duration-200',
              hasError ? 'text-error' : 'text-on-surface'
            )}
          >
            {label}
          </label>
        )}

        <div
          className={cn(
            'flex items-center gap-2.5 min-h-[48px] px-4',
            'transition-[border-radius,border-color,background-color,box-shadow] duration-[280ms] ease-m3-spatial',
            disabled && 'opacity-45 cursor-not-allowed',
            surfaceClasses,
            radiusClass
          )}
        >
          {leading && (
            <span className="inline-flex shrink-0 items-center text-on-surface-variant">
              {leading}
            </span>
          )}

          <input
            ref={ref}
            id={inputId}
            disabled={disabled}
            aria-invalid={hasError || undefined}
            aria-describedby={error || helperText ? messageId : undefined}
            className={cn(
              'flex-1 min-w-0 bg-transparent text-on-surface placeholder:text-on-surface-variant/75',
              'm3-body-large py-2.5 focus:outline-none focus-visible:outline-none',
              tabularNums && 'tabular-nums font-mono text-[0.9375rem]',
              className
            )}
            {...rest}
          />

          {trailing && (
            <span className="inline-flex shrink-0 items-center text-on-surface-variant">
              {trailing}
            </span>
          )}
        </div>

        {(error || helperText) && (
          <p
            id={messageId}
            role={hasError ? 'alert' : undefined}
            className={cn(
              'm3-body-small pl-2 leading-snug',
              hasError ? 'text-error font-medium' : 'text-on-surface-variant'
            )}
          >
            {error ?? helperText}
          </p>
        )}
      </div>
    );
  }
);
M3TextField.displayName = 'M3TextField';

// ===========================================================================
// M3Carousel (Horizontal Multi-Browse / Uncontained with Peek & Scroll-Snap)
// ===========================================================================

export interface M3CarouselProps {
  children: React.ReactNode;
  ariaLabel?: string;
  showControls?: boolean;
  showDots?: boolean;
  className?: string;
  trackClassName?: string;
}

export const M3CarouselItem: React.FC<{
  children: React.ReactNode;
  className?: string;
}> = ({ children, className }) => (
  <div
    className={cn(
      'shrink-0 snap-start w-[82%] sm:w-[46%] lg:w-[32%] xl:w-[30%]',
      className
    )}
  >
    {children}
  </div>
);

export const M3Carousel: React.FC<M3CarouselProps> = ({
  children,
  ariaLabel = 'Highlights carousel',
  showControls = true,
  showDots = true,
  className,
  trackClassName,
}) => {
  const trackRef = useRef<HTMLDivElement>(null);
  const [activeIndex, setActiveIndex] = useState(0);
  const [canPrev, setCanPrev] = useState(false);
  const [canNext, setCanNext] = useState(true);
  const itemCount = React.Children.count(children);

  const updateScrollState = useCallback(() => {
    const el = trackRef.current;
    if (!el) return;
    const { scrollLeft, scrollWidth, clientWidth } = el;
    setCanPrev(scrollLeft > 8);
    setCanNext(scrollLeft + clientWidth < scrollWidth - 8);

    const firstChild = el.firstElementChild as HTMLElement | null;
    if (firstChild) {
      const cardSpan = firstChild.offsetWidth + 16; // 16px gap
      const idx = Math.round(scrollLeft / cardSpan);
      setActiveIndex(Math.max(0, Math.min(itemCount - 1, idx)));
    }
  }, [itemCount]);

  useEffect(() => {
    updateScrollState();
    const el = trackRef.current;
    if (!el) return;
    const onResize = () => updateScrollState();
    window.addEventListener('resize', onResize);
    return () => window.removeEventListener('resize', onResize);
  }, [updateScrollState]);

  const scrollByCard = (dir: -1 | 1) => {
    const el = trackRef.current;
    if (!el) return;
    const firstChild = el.firstElementChild as HTMLElement | null;
    const amount = firstChild ? firstChild.offsetWidth + 16 : 320;
    el.scrollBy({ left: dir * amount, behavior: 'smooth' });
  };

  const scrollToIndex = (index: number) => {
    const el = trackRef.current;
    if (!el) return;
    const target = el.children[index] as HTMLElement | undefined;
    if (target) {
      el.scrollTo({ left: target.offsetLeft, behavior: 'smooth' });
    }
  };

  return (
    <div
      role="region"
      aria-roledescription="carousel"
      aria-label={ariaLabel}
      className={cn('relative w-full', className)}
      onKeyDown={(e) => {
        if (e.key === 'ArrowRight') {
          e.preventDefault();
          scrollByCard(1);
        } else if (e.key === 'ArrowLeft') {
          e.preventDefault();
          scrollByCard(-1);
        }
      }}
    >
      <div
        ref={trackRef}
        onScroll={updateScrollState}
        tabIndex={0}
        className={cn('m3-carousel-track gap-4 pb-2 pr-8 rounded-[28px]', trackClassName)}
      >
        {children}
      </div>

      {(showControls || showDots) && itemCount > 1 && (
        <div className="flex items-center justify-between gap-4 mt-4">
          {showDots ? (
            <div className="flex items-center -ml-2" aria-label="Slide indicators">
              {Array.from({ length: itemCount }).map((_, idx) => {
                const active = idx === activeIndex;
                return (
                  <button
                    key={idx}
                    type="button"
                    aria-label={`Go to slide ${idx + 1}`}
                    aria-current={active ? 'true' : undefined}
                    onClick={() => scrollToIndex(idx)}
                    className={cn(
                      'inline-flex items-center justify-center min-w-[44px] min-h-[44px] rounded-full cursor-pointer group'
                    )}
                  >
                    <span
                      className={cn(
                        'block h-2 rounded-full transition-[width,background-color] duration-[350ms] ease-m3-spatial',
                        active
                          ? 'w-7 bg-primary'
                          : 'w-2 bg-outline-variant group-hover:bg-outline'
                      )}
                    />
                  </button>
                );
              })}
            </div>
          ) : (
            <div />
          )}

          {showControls && (
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                aria-label="Previous slide"
                disabled={!canPrev}
                onClick={() => scrollByCard(-1)}
                className={cn(
                  'm3-state-layer inline-flex items-center justify-center w-[44px] h-[44px] rounded-full cursor-pointer',
                  'bg-surface-high text-on-surface border border-outline-variant/50',
                  'transition-[transform,opacity,background-color] duration-200 ease-m3-spatial active:scale-95',
                  'disabled:opacity-35 disabled:cursor-not-allowed'
                )}
              >
                <ChevronLeft className="w-5 h-5" aria-hidden="true" />
              </button>
              <button
                type="button"
                aria-label="Next slide"
                disabled={!canNext}
                onClick={() => scrollByCard(1)}
                className={cn(
                  'm3-state-layer inline-flex items-center justify-center w-[44px] h-[44px] rounded-full cursor-pointer',
                  'bg-surface-high text-on-surface border border-outline-variant/50',
                  'transition-[transform,opacity,background-color] duration-200 ease-m3-spatial active:scale-95',
                  'disabled:opacity-35 disabled:cursor-not-allowed'
                )}
              >
                <ChevronRight className="w-5 h-5" aria-hidden="true" />
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

// ===========================================================================
// M3ThemePicker (Dynamic Mode + Organic Swatches + Custom Hex + Expressive Sliders)
// ===========================================================================

export interface M3ThemePickerProps {
  className?: string;
  align?: 'left' | 'right';
}

export const M3ThemePicker: React.FC<M3ThemePickerProps> = ({
  className,
  align = 'right',
}) => {
  const {
    mode,
    seed,
    roundness,
    chroma,
    presets,
    setMode,
    setSeed,
    setRoundness,
    setChroma,
    resetTheme,
  } = useM3Theme();

  const [open, setOpen] = useState(false);
  const [hexDraft, setHexDraft] = useState(seed);
  const [hexError, setHexError] = useState<string | null>(null);
  const rootRef = useRef<HTMLDivElement>(null);
  const buttonRef = useRef<HTMLButtonElement>(null);
  const panelId = useId();

  useEffect(() => {
    setHexDraft(seed);
    setHexError(null);
  }, [seed]);

  useEffect(() => {
    if (!open) return;
    const onPointerDown = (e: MouseEvent) => {
      if (rootRef.current && !rootRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false);
        buttonRef.current?.focus();
      }
    };
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [open]);

  const handleHexChange = (val: string) => {
    setHexDraft(val);
    if (isValidHexColor(val)) {
      setHexError(null);
      setSeed(val);
    } else if (val.trim().length > 0) {
      setHexError('Use #RRGGBB format');
    } else {
      setHexError(null);
    }
  };

  const modeOptions: { value: ThemeMode; label: string; icon: React.ReactNode }[] = [
    { value: 'light', label: 'Light', icon: <Sun className="w-4 h-4" aria-hidden="true" /> },
    { value: 'dark', label: 'Dark', icon: <Moon className="w-4 h-4" aria-hidden="true" /> },
    { value: 'system', label: 'Auto', icon: <Monitor className="w-4 h-4" aria-hidden="true" /> },
  ];

  return (
    <div ref={rootRef} className={cn('relative inline-flex', className)}>
      <button
        ref={buttonRef}
        type="button"
        aria-haspopup="dialog"
        aria-expanded={open}
        aria-controls={open ? panelId : undefined}
        aria-label="Customize theme and colors"
        onClick={() => setOpen((prev) => !prev)}
        className={cn(
          'm3-state-layer inline-flex items-center gap-2 min-h-[44px] px-3.5 rounded-full cursor-pointer select-none',
          'bg-surface-high text-on-surface border border-outline-variant/60',
          'transition-[border-radius,background-color,transform] duration-[350ms] ease-m3-spatial active:scale-[0.96]',
          open && 'bg-primary-container text-on-primary-container border-transparent'
        )}
      >
        <span
          className="inline-block w-3.5 h-3.5 rounded-full shrink-0 border border-outline/30"
          style={{ backgroundColor: seed }}
          aria-hidden="true"
        />
        <Palette className="w-4 h-4 shrink-0" aria-hidden="true" />
        <span className="m3-label-large hidden sm:inline">Theme</span>
      </button>

      {open && (
        <div
          id={panelId}
          role="dialog"
          aria-label="Theme studio"
          className={cn(
            'absolute top-[calc(100%+10px)] z-50 w-[min(328px,calc(100vw-24px))] p-5',
            'bg-surface-high text-on-surface rounded-[28px] shadow-m3-popover border border-outline-variant/45',
            'animate-m3-popover-in origin-top flex flex-col gap-5',
            align === 'right' ? 'right-0' : 'left-0'
          )}
        >
          {/* Header */}
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2.5">
              <M3ShapeBadge shape="cookie-9" morphTo="circle" interactive size={34} tone="primary">
                <Palette className="w-4 h-4" aria-hidden="true" />
              </M3ShapeBadge>
              <div>
                <h2 className="m3-title-small text-on-surface leading-tight">Expressive Theme</h2>
                <p className="m3-body-small text-on-surface-variant leading-tight">
                  Dynamic tonal seed & typography
                </p>
              </div>
            </div>
            <button
              type="button"
              aria-label="Close theme studio"
              onClick={() => setOpen(false)}
              className="m3-state-layer inline-flex items-center justify-center w-[44px] h-[44px] -mr-1.5 rounded-full text-on-surface-variant hover:text-on-surface cursor-pointer"
            >
              <X className="w-4 h-4" aria-hidden="true" />
            </button>
          </div>

          {/* Mode Segmented Group */}
          <div className="flex flex-col gap-2">
            <span className="m3-label-medium text-on-surface-variant">Appearance</span>
            <M3ConnectedButtonGroup
              ariaLabel="Theme appearance mode"
              options={modeOptions}
              value={mode}
              onChange={setMode}
              size="sm"
              fullWidth
            />
          </div>

          {/* Organic Seed Swatches */}
          <div className="flex flex-col gap-2.5">
            <span className="m3-label-medium text-on-surface-variant">Color Seed</span>
            <div className="flex items-center justify-between gap-1.5">
              {presets.map((preset) => {
                const isSelected = seed.toUpperCase() === preset.hex.toUpperCase();
                const checkColor = relativeLuminance(preset.hex) > 0.45 ? '#1B1825' : '#FFFFFF';
                return (
                  <button
                    key={preset.id}
                    type="button"
                    aria-label={`${preset.name} (${preset.hex})`}
                    aria-pressed={isSelected}
                    title={preset.name}
                    onClick={() => setSeed(preset.hex)}
                    className={cn(
                      'group relative inline-flex items-center justify-center w-[48px] h-[48px] rounded-full cursor-pointer',
                      'transition-transform duration-[320ms] ease-m3-spatial hover:scale-105 active:scale-95',
                      isSelected && 'ring-2 ring-primary ring-offset-2 ring-offset-surface-high'
                    )}
                  >
                    {/* Organic preset shape layer */}
                    <span
                      aria-hidden="true"
                      className={cn(
                        'absolute inset-[4px] transition-[opacity,transform] duration-[380ms] ease-m3-spatial',
                        isSelected
                          ? 'opacity-0 scale-90 rotate-12'
                          : 'opacity-100 scale-100 rotate-0 group-hover:opacity-0 group-hover:scale-90'
                      )}
                      style={{
                        backgroundColor: preset.hex,
                        clipPath: SHAPE_CLIP_PATH[preset.shape as M3ShapeName],
                        WebkitClipPath: SHAPE_CLIP_PATH[preset.shape as M3ShapeName],
                      }}
                    />
                    {/* Morphed circle layer */}
                    <span
                      aria-hidden="true"
                      className={cn(
                        'absolute inset-[4px] rounded-full transition-[opacity,transform] duration-[380ms] ease-m3-spatial',
                        isSelected
                          ? 'opacity-100 scale-100'
                          : 'opacity-0 scale-110 group-hover:opacity-100 group-hover:scale-100'
                      )}
                      style={{ backgroundColor: preset.hex }}
                    />
                    {isSelected && (
                      <Check
                        className="relative z-10 w-4 h-4"
                        strokeWidth={3}
                        style={{ color: checkColor }}
                        aria-hidden="true"
                      />
                    )}
                  </button>
                );
              })}
            </div>

            {/* Custom Hex Input */}
            <M3TextField
              variant="filled"
              label="Custom Hex"
              value={hexDraft}
              onChange={(e) => handleHexChange(e.target.value)}
              error={hexError}
              tabularNums
              placeholder="#5B4CE6"
              leadingSlot={
                <label className="relative inline-flex items-center justify-center w-7 h-7 rounded-full overflow-hidden border border-outline/40 cursor-pointer shrink-0">
                  <span
                    className="absolute inset-0"
                    style={{ backgroundColor: isValidHexColor(hexDraft) ? hexDraft : seed }}
                  />
                  <input
                    type="color"
                    aria-label="Pick custom seed color"
                    value={seed}
                    onChange={(e) => handleHexChange(e.target.value.toUpperCase())}
                    className="opacity-0 absolute inset-0 w-full h-full cursor-pointer"
                  />
                </label>
              }
            />
          </div>

          {/* Expressive Variable Axis & Surface Vibrancy Sliders */}
          <div className="flex flex-col gap-3 pt-1 border-t border-outline-variant/40">
            <M3Slider
              label="Font Roundness (ROND)"
              min={0}
              max={100}
              step={1}
              value={roundness}
              onChange={setRoundness}
              formatValue={(v) => `${v}%`}
            />
            <M3Slider
              label="Surface Vibrancy"
              min={60}
              max={140}
              step={5}
              value={Math.round(chroma * 100)}
              onChange={(v) => setChroma(v / 100)}
              formatValue={(v) => `${v}%`}
            />
          </div>

          {/* Footer Reset */}
          <div className="flex justify-end -mt-2">
            <M3Button
              variant="text"
              size="sm"
              leadingIcon={<RotateCcw className="w-3.5 h-3.5" aria-hidden="true" />}
              onClick={resetTheme}
            >
              Reset defaults
            </M3Button>
          </div>
        </div>
      )}
    </div>
  );
};

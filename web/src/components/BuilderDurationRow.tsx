import { AddIcon, CloseIcon, RemoveIcon } from './Icons.tsx';

export function StepperButton({
  label,
  disabled,
  compact = false,
  onClick,
  children,
}: {
  label: string;
  disabled?: boolean;
  compact?: boolean;
  onClick: () => void;
  children: React.ReactNode;
}) {
  return (
    <button
      type="button"
      aria-label={label}
      disabled={disabled}
      onClick={onClick}
      className={`flex shrink-0 items-center justify-center rounded-full bg-surface-container-high text-on-surface transition-colors hover:bg-surface-container-highest active:scale-95 disabled:opacity-35 ${
        compact ? 'h-9 w-9' : 'h-12 w-12'
      }`}
    >
      {children}
    </button>
  );
}

interface BuilderDurationRowProps {
  dotColorClass?: string;
  dotColorVar?: string;
  title: string;
  subtitle: string;
  valueText: string;
  valueColorClass?: string;
  valueColorVar?: string;
  compact?: boolean;
  onDecrease: () => void;
  onIncrease: () => void;
  onPick: () => void;
  onRemove?: () => void;
  decreaseLabel: string;
  increaseLabel: string;
  removeLabel?: string;
}

export function BuilderDurationRow({
  dotColorClass = '',
  dotColorVar,
  title,
  subtitle,
  valueText,
  valueColorClass = '',
  valueColorVar,
  compact = false,
  onDecrease,
  onIncrease,
  onPick,
  onRemove,
  decreaseLabel,
  increaseLabel,
  removeLabel,
}: BuilderDurationRowProps) {
  return (
    <div className={compact ? 'flex items-center justify-between gap-2 py-0.5' : 'flex flex-col gap-2 py-1'}>
      <div className="flex min-w-0 items-center justify-between gap-2">
        <div className="flex min-w-0 items-center gap-2">
          <span
            className={`h-2.5 w-2.5 shrink-0 rounded-full ${dotColorClass}`}
            style={dotColorVar ? { backgroundColor: dotColorVar } : undefined}
            aria-hidden="true"
          />
          <div className="min-w-0">
            <p className={`truncate font-semibold text-on-surface ${compact ? 'text-sm' : 'text-base'}`}>
              {title}
            </p>
            {subtitle ? (
              <p className="truncate text-xs text-on-surface-variant">{subtitle}</p>
            ) : null}
          </div>
        </div>
        {onRemove && !compact ? (
          <button
            type="button"
            aria-label={removeLabel}
            onClick={onRemove}
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high"
          >
            <CloseIcon className="h-4 w-4" />
          </button>
        ) : null}
      </div>

      <div className="flex shrink-0 items-center justify-end gap-1.5">
        <StepperButton label={decreaseLabel} compact={compact} onClick={onDecrease}>
          <RemoveIcon className={compact ? 'h-4 w-4' : 'h-5 w-5'} />
        </StepperButton>
        <button
          type="button"
          onClick={onPick}
          style={valueColorVar ? { color: valueColorVar } : undefined}
          className={`font-mono-tnum rounded-full bg-surface-container-high font-bold transition-colors hover:bg-surface-container-highest ${
            compact ? 'min-h-9 min-w-[70px] px-2.5 text-sm' : 'min-h-12 min-w-24 px-4 text-xl'
          } ${valueColorClass}`}
        >
          {valueText}
        </button>
        <StepperButton label={increaseLabel} compact={compact} onClick={onIncrease}>
          <AddIcon className={compact ? 'h-4 w-4' : 'h-5 w-5'} />
        </StepperButton>
      </div>
    </div>
  );
}

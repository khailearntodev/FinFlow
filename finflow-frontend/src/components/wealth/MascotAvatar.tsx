'use client';

import { cn } from '@/lib/utils';

export type MascotType =
  | 'TURTLE_CONSERVATIVE'
  | 'BEAVER_CAUTIOUS'
  | 'OWL_BALANCED'
  | 'FOX_GROWTH'
  | 'EAGLE_AGGRESSIVE';

interface MascotAvatarProps {
  type: MascotType;
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

const SIZE_CLASSES: Record<'sm' | 'md' | 'lg', string> = {
  sm: 'h-10 w-10',
  md: 'h-14 w-14',
  lg: 'h-20 w-20',
};

export function MascotAvatar({ type, size = 'md', className }: MascotAvatarProps) {
  return (
    <div
      className={cn(
        'flex shrink-0 items-center justify-center rounded-input bg-accent-soft text-accent',
        SIZE_CLASSES[size],
        className
      )}
      aria-hidden="true"
    >
      <svg viewBox="0 0 64 64" className="h-[78%] w-[78%]" fill="none">
        {type === 'TURTLE_CONSERVATIVE' && (
          <>
            <path d="M14 40C14 27 22 18 32 18C42 18 50 27 50 40H14Z" fill="var(--color-accent)" />
            <path d="M22 39C22 30 26.5 24 32 24C37.5 24 42 30 42 39" stroke="var(--color-paper)" strokeWidth="2.5" strokeLinecap="round" />
            <circle cx="52" cy="36" r="5" fill="var(--color-accent-deep)" />
            <circle cx="53.5" cy="35" r="1.2" fill="var(--color-paper)" />
            <path d="M18 40L16 47M28 40L28 47M38 40L38 47M46 40L48 47" stroke="var(--color-ink)" strokeWidth="3" strokeLinecap="round" />
          </>
        )}
        {type === 'BEAVER_CAUTIOUS' && (
          <>
            <circle cx="32" cy="34" r="16" fill="var(--color-accent)" />
            <circle cx="20" cy="22" r="5" fill="var(--color-accent-deep)" />
            <circle cx="44" cy="22" r="5" fill="var(--color-accent-deep)" />
            <circle cx="26" cy="31" r="2" fill="var(--color-paper)" />
            <circle cx="38" cy="31" r="2" fill="var(--color-paper)" />
            <ellipse cx="32" cy="38" rx="6" ry="4.5" fill="var(--color-paper)" />
            <rect x="29" y="40" width="2.5" height="5" rx="1" fill="var(--color-ink)" />
            <rect x="32.5" y="40" width="2.5" height="5" rx="1" fill="var(--color-ink)" />
          </>
        )}
        {type === 'OWL_BALANCED' && (
          <>
            <path d="M16 24L22 14L28 20H36L42 14L48 24V40C48 47 41 52 32 52C23 52 16 47 16 40V24Z" fill="var(--color-accent)" />
            <circle cx="25" cy="31" r="6" fill="var(--color-paper)" />
            <circle cx="39" cy="31" r="6" fill="var(--color-paper)" />
            <circle cx="25" cy="31" r="2.5" fill="var(--color-ink)" />
            <circle cx="39" cy="31" r="2.5" fill="var(--color-ink)" />
            <path d="M32 35L29 41H35L32 35Z" fill="var(--color-warning)" />
          </>
        )}
        {type === 'FOX_GROWTH' && (
          <>
            <path d="M14 14L26 24H38L50 14L48 36L32 52L16 36L14 14Z" fill="var(--color-accent)" />
            <path d="M16 36L32 52L48 36L38 38L32 45L26 38L16 36Z" fill="var(--color-paper)" />
            <circle cx="25" cy="32" r="2.2" fill="var(--color-paper)" />
            <circle cx="39" cy="32" r="2.2" fill="var(--color-paper)" />
            <circle cx="32" cy="48" r="2.5" fill="var(--color-ink)" />
          </>
        )}
        {type === 'EAGLE_AGGRESSIVE' && (
          <>
            <path d="M10 30C16 20 24 18 32 22C40 18 48 20 54 30L44 36L48 48L32 42L16 48L20 36L10 30Z" fill="var(--color-accent)" />
            <circle cx="32" cy="25" r="7" fill="var(--color-paper)" />
            <circle cx="30" cy="24" r="1.8" fill="var(--color-ink)" />
            <path d="M34 25L41 27L34 30V25Z" fill="var(--color-warning)" />
          </>
        )}
      </svg>
    </div>
  );
}

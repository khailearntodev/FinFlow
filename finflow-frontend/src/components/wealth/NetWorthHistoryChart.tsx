'use client';

import { usePrivacy } from '@/contexts/PrivacyContext';
import { cn } from '@/lib/utils';
import { formatCompactVnd, type NetWorthPoint } from '@/lib/wealth';

export function NetWorthHistoryChart({ points }: { points: NetWorthPoint[] }) {
  const { isHidden } = usePrivacy();

  if (points.length === 0) {
    return (
      <p className="py-8 text-center text-sm text-muted">
        Chưa có dữ liệu theo tháng. Mỗi lần bạn cập nhật tài sản, FinFlow sẽ ghi lại mốc của tháng đó nha!
      </p>
    );
  }

  const maxValue = Math.max(...points.map((point) => Math.max(point.netWorth, 0)), 1);
  const lastIndex = points.length - 1;

  return (
    <div>
      <div
        className="flex h-44 items-end gap-2 sm:gap-3"
        role="img"
        aria-label="Biểu đồ tài sản ròng theo từng tháng"
      >
        {points.map((point, index) => {
          const heightPercent = Math.max((Math.max(point.netWorth, 0) / maxValue) * 100, 4);
          const isCurrent = index === lastIndex;
          return (
            <div key={`${point.year}-${point.month}`} className="flex h-full min-w-0 flex-1 flex-col justify-end gap-1.5">
              <span className="truncate text-center font-outlier num text-[11px] text-muted">
                {isHidden ? '•••' : formatCompactVnd(point.netWorth)}
              </span>
              <div
                className={cn('w-full rounded-input', isCurrent ? 'bg-accent' : 'bg-accent-soft')}
                style={{ height: `${heightPercent}%` }}
              />
            </div>
          );
        })}
      </div>
      <div className="mt-2 flex gap-2 sm:gap-3">
        {points.map((point, index) => (
          <span
            key={`${point.year}-${point.month}-label`}
            className={cn(
              'min-w-0 flex-1 truncate text-center font-outlier num text-[11px]',
              index === lastIndex ? 'font-medium text-ink' : 'text-muted'
            )}
          >
            T{point.month}/{String(point.year).slice(-2)}
          </span>
        ))}
      </div>
      {points.length === 1 && (
        <p className="mt-4 text-xs text-muted">
          Mới có 1 mốc dữ liệu. Biểu đồ xu hướng sẽ đầy đặn dần theo từng tháng nha!
        </p>
      )}
    </div>
  );
}

'use client';

import { usePrivacy } from '@/contexts/PrivacyContext';
import {
  ASSET_TYPE_META,
  formatPercent,
  formatWealthCurrency,
  type AllocationSlice,
  type AssetType,
} from '@/lib/wealth';

export function AllocationChart({ slices }: { slices: AllocationSlice[] }) {
  const { isHidden } = usePrivacy();

  if (slices.length === 0) {
    return (
      <p className="py-8 text-center text-sm text-muted">
        Chưa có dữ liệu cơ cấu. Thêm tài sản đầu tiên để xem biểu đồ nha!
      </p>
    );
  }

  return (
    <div>
      <div
        className="flex h-3.5 w-full overflow-hidden rounded-pill bg-paper-3"
        role="img"
        aria-label={`Cơ cấu tài sản: ${slices
          .map((slice) => `${ASSET_TYPE_META[slice.key as AssetType]?.label ?? slice.key} ${formatPercent(slice.percent)}`)
          .join(', ')}`}
      >
        {slices.map((slice) => (
          <span
            key={slice.key}
            className={ASSET_TYPE_META[slice.key as AssetType]?.swatch ?? 'bg-muted'}
            style={{ width: `${Math.max(slice.percent, 0)}%` }}
          />
        ))}
      </div>

      <ul className="mt-5 space-y-3">
        {slices.map((slice) => {
          const meta = ASSET_TYPE_META[slice.key as AssetType];
          return (
            <li key={slice.key} className="flex items-center justify-between gap-3 text-sm">
              <span className="flex min-w-0 items-center gap-2.5">
                <span
                  className={`h-2.5 w-2.5 shrink-0 rounded-pill ${meta?.swatch ?? 'bg-muted'}`}
                  aria-hidden="true"
                />
                <span className="truncate font-medium text-ink">{meta?.label ?? slice.key}</span>
                <span className="shrink-0 text-xs text-muted">({slice.count})</span>
              </span>
              <span className="flex shrink-0 items-baseline gap-3">
                <span className="font-outlier num text-xs text-muted">
                  {formatWealthCurrency(slice.value, isHidden)}
                </span>
                <span className="w-14 text-right font-outlier num font-medium text-ink">
                  {formatPercent(slice.percent)}
                </span>
              </span>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

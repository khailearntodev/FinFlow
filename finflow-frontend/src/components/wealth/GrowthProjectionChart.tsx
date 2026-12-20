'use client';

import { useState } from 'react';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { formatCompactVnd, formatWealthCurrency, toNumber } from '@/lib/wealth';

export interface ProjectionPoint {
  year: number;
  principal: number;
  conservative: number;
  base: number;
  optimistic: number;
  realConservative: number;
  realBase: number;
  realOptimistic: number;
}

interface GrowthProjectionChartProps {
  points: ProjectionPoint[];
  showRealPurchasingPower: boolean;
}

export function GrowthProjectionChart({
  points,
  showRealPurchasingPower,
}: GrowthProjectionChartProps) {
  const { isHidden } = usePrivacy();
  const [selectedIndex, setSelectedIndex] = useState<number | null>(null);

  if (!points || points.length === 0) {
    return (
      <p className="py-10 text-center text-sm text-muted">
        Chưa có dữ liệu dự phóng. Thử điều chỉnh số năm hoặc số tiền góp định kỳ nhé!
      </p>
    );
  }

  const width = 760;
  const height = 280;
  const padLeft = 62;
  const padRight = 20;
  const padTop = 20;
  const padBottom = 34;
  const plotW = width - padLeft - padRight;
  const plotH = height - padTop - padBottom;

  const maxY = Math.max(
    ...points.map((p) =>
      Math.max(
        toNumber(p.optimistic),
        toNumber(p.base),
        toNumber(p.principal),
        1
      )
    )
  );

  const getX = (index: number) =>
    points.length <= 1 ? padLeft : padLeft + (index / (points.length - 1)) * plotW;
  const getY = (value: number) =>
    padTop + plotH - (Math.max(0, value) / maxY) * plotH;

  const buildPath = (getter: (p: ProjectionPoint) => number) =>
    points
      .map((p, idx) => `${idx === 0 ? 'M' : 'L'} ${getX(idx).toFixed(1)} ${getY(getter(p)).toFixed(1)}`)
      .join(' ');

  const activeIdx =
    selectedIndex !== null && selectedIndex < points.length
      ? selectedIndex
      : points.length - 1;
  const activePoint = points[activeIdx];

  const yTicks = [0, 0.25, 0.5, 0.75, 1];
  const stepX = Math.max(1, Math.ceil(points.length / 7));

  return (
    <div className="space-y-4">
      {/* Interactive Summary Bar for Active Year */}
      <div className="grid grid-cols-2 gap-3 rounded-input bg-paper-2/70 p-3.5 sm:grid-cols-5">
        <div>
          <p className="text-[11px] text-muted">Mốc thời gian</p>
          <p className="font-display text-sm font-bold text-ink">Năm {activePoint.year}</p>
        </div>
        <div>
          <p className="text-[11px] text-muted">Tổng vốn gốc</p>
          <p className="font-outlier num text-sm font-semibold text-ink-2">
            {formatWealthCurrency(toNumber(activePoint.principal), isHidden)}
          </p>
        </div>
        <div>
          <p className="text-[11px] text-muted">Kịch bản Thận trọng</p>
          <p className="font-outlier num text-sm font-semibold text-info-ink">
            {formatWealthCurrency(toNumber(activePoint.conservative), isHidden)}
          </p>
        </div>
        <div>
          <p className="text-[11px] text-muted">Kịch bản Cơ sở</p>
          <p className="font-outlier num text-sm font-bold text-accent">
            {formatWealthCurrency(toNumber(activePoint.base), isHidden)}
          </p>
        </div>
        <div>
          <p className="text-[11px] text-muted">
            {showRealPurchasingPower ? 'Sức mua thực (Cơ sở)' : 'Kịch bản Lạc quan'}
          </p>
          <p className="font-outlier num text-sm font-semibold text-warning-ink">
            {formatWealthCurrency(
              toNumber(showRealPurchasingPower ? activePoint.realBase : activePoint.optimistic),
              isHidden
            )}
          </p>
        </div>
      </div>

      {/* SVG Multi-line Chart */}
      <div className="w-full overflow-x-auto">
        <svg
          viewBox={`0 0 ${width} ${height}`}
          className="h-auto w-full min-w-[480px]"
          role="img"
          aria-label="Biểu đồ dự phóng tăng tiến tài sản theo các kịch bản"
        >
          {/* Horizontal gridlines + Y labels */}
          {yTicks.map((ratio) => {
            const val = maxY * ratio;
            const y = getY(val);
            return (
              <g key={ratio}>
                <line
                  x1={padLeft}
                  y1={y}
                  x2={width - padRight}
                  y2={y}
                  stroke="var(--color-rule)"
                  strokeDasharray={ratio === 0 ? undefined : '3 4'}
                  strokeWidth="1"
                />
                <text
                  x={padLeft - 8}
                  y={y + 4}
                  textAnchor="end"
                  fontSize="11"
                  fill="var(--color-muted)"
                  fontFamily="var(--font-outlier)"
                >
                  {isHidden ? '•••' : formatCompactVnd(val)}
                </text>
              </g>
            );
          })}

          {/* Optimistic line */}
          <path
            d={buildPath((p) => toNumber(p.optimistic))}
            fill="none"
            stroke="var(--color-warning)"
            strokeWidth="2"
            strokeOpacity="0.75"
          />

          {/* Base line */}
          <path
            d={buildPath((p) => toNumber(p.base))}
            fill="none"
            stroke="var(--color-accent)"
            strokeWidth="3"
          />

          {/* Real purchasing power (inflation adjusted) */}
          {showRealPurchasingPower && (
            <path
              d={buildPath((p) => toNumber(p.realBase))}
              fill="none"
              stroke="var(--color-accent-deep)"
              strokeWidth="2"
              strokeDasharray="6 4"
            />
          )}

          {/* Conservative line */}
          <path
            d={buildPath((p) => toNumber(p.conservative))}
            fill="none"
            stroke="var(--color-info)"
            strokeWidth="2"
            strokeOpacity="0.85"
          />

          {/* Principal line */}
          <path
            d={buildPath((p) => toNumber(p.principal))}
            fill="none"
            stroke="var(--color-muted)"
            strokeWidth="1.75"
            strokeDasharray="3 3"
          />

          {/* Active vertical guide */}
          <line
            x1={getX(activeIdx)}
            y1={padTop}
            x2={getX(activeIdx)}
            y2={padTop + plotH}
            stroke="var(--color-rule-strong)"
            strokeDasharray="3 3"
            strokeWidth="1"
          />
          <circle
            cx={getX(activeIdx)}
            cy={getY(toNumber(activePoint.base))}
            r="5"
            fill="var(--color-accent)"
            stroke="var(--color-surface)"
            strokeWidth="2"
          />

          {/* X labels & interactive hover targets */}
          {points.map((p, idx) => {
            const x = getX(idx);
            const showLabel = idx === 0 || idx === points.length - 1 || idx % stepX === 0;
            return (
              <g key={p.year}>
                {showLabel && (
                  <text
                    x={x}
                    y={height - 10}
                    textAnchor="middle"
                    fontSize="11"
                    fill={idx === activeIdx ? 'var(--color-ink)' : 'var(--color-muted)'}
                    fontWeight={idx === activeIdx ? '600' : '400'}
                    fontFamily="var(--font-outlier)"
                  >
                    N{p.year}
                  </text>
                )}
                <rect
                  x={x - plotW / Math.max(points.length * 2, 2)}
                  y={padTop}
                  width={plotW / Math.max(points.length, 1)}
                  height={plotH}
                  fill="transparent"
                  className="cursor-pointer"
                  onMouseEnter={() => setSelectedIndex(idx)}
                  onClick={() => setSelectedIndex(idx)}
                />
              </g>
            );
          })}
        </svg>
      </div>

      {/* Legend */}
      <div className="flex flex-wrap items-center gap-x-5 gap-y-2 text-xs text-muted">
        <span className="inline-flex items-center gap-1.5">
          <span className="h-0.5 w-4 bg-warning" aria-hidden="true" />
          <span>Lạc quan</span>
        </span>
        <span className="inline-flex items-center gap-1.5 font-semibold text-ink">
          <span className="h-0.5 w-4 bg-accent" aria-hidden="true" />
          <span>Cơ sở</span>
        </span>
        {showRealPurchasingPower && (
          <span className="inline-flex items-center gap-1.5 text-ink-2">
            <span className="h-0.5 w-4 border-t-2 border-dashed border-accent-deep" aria-hidden="true" />
            <span>Sức mua thực (trừ lạm phát)</span>
          </span>
        )}
        <span className="inline-flex items-center gap-1.5">
          <span className="h-0.5 w-4 bg-info" aria-hidden="true" />
          <span>Thận trọng</span>
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-0.5 w-4 border-t-2 border-dashed border-muted" aria-hidden="true" />
          <span>Tổng vốn gốc</span>
        </span>
      </div>
    </div>
  );
}

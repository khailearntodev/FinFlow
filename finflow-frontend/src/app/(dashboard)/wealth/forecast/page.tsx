'use client';

import { useCallback, useEffect, useMemo, useState } from 'react';
import { motion } from 'framer-motion';
import { SlidersHorizontal, Loader2, Info } from 'lucide-react';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { formatWealthCurrency, toNumber } from '@/lib/wealth';
import { PrivacyToggleButton } from '@/components/wealth/PrivacyToggleButton';
import { GrowthProjectionChart, type ProjectionPoint } from '@/components/wealth/GrowthProjectionChart';

interface ProjectionResult {
  years: number;
  inflationRate: number;
  extraMonthlyContribution: number;
  points: ProjectionPoint[];
  finalBreakdownByType: Record<string, number>;
}

export default function WealthForecastPage() {
  const { isHidden } = usePrivacy();
  const { showToast } = useToast();

  const [years, setYears] = useState(10);
  const [extraMonthly, setExtraMonthly] = useState('3000000');
  const [inflationRate, setInflationRate] = useState('4.0');
  const [showReal, setShowReal] = useState(true);

  const [result, setResult] = useState<ProjectionResult | null>(null);
  const [loading, setLoading] = useState(true);

  const runProjection = useCallback(
    async (y: number, monthly: number, inf: number) => {
      setLoading(true);
      try {
        const response = await wealthService.projection.calculate({
          years: y,
          extraMonthlyContribution: monthly,
          inflationRate: inf,
        });
        setResult(response.data);
      } catch (err: any) {
        showToast(getErrorMessage(err), 'error');
      } finally {
        setLoading(false);
      }
    },
    [showToast]
  );

  useEffect(() => {
    const timer = window.setTimeout(() => {
      runProjection(years, Math.max(0, Number(extraMonthly) || 0), Math.max(0, Number(inflationRate) || 0));
    }, 220);
    return () => window.clearTimeout(timer);
  }, [years, extraMonthly, inflationRate, runProjection]);

  const milestones = useMemo(() => {
    if (!result?.points?.length) return [];
    const targetYears = [1, 3, 5, 10, 15, 20, result.years].filter(
      (y, idx, arr) => y <= result.years && arr.indexOf(y) === idx
    );
    return targetYears
      .map((y) => result.points.find((p) => p.year === y))
      .filter((p): p is ProjectionPoint => Boolean(p));
  }, [result]);

  const finalPoint = result?.points?.[result.points.length - 1];
  const baseGain = finalPoint ? toNumber(finalPoint.base) - toNumber(finalPoint.principal) : 0;

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.18 }}
      className="space-y-6"
    >
      <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-ink sm:text-3xl">Dự phóng tăng tiến tài sản</h1>
          <p className="mt-1 text-sm text-muted">
            Mô phỏng lãi kép cố định, 3 kịch bản cho tài sản biến động và quy đổi sức mua thực sau lạm phát.
          </p>
        </div>
        <PrivacyToggleButton />
      </header>

      {/* Controls */}
      <section className="ff-surface shadow-card p-6 space-y-5">
        <div className="flex items-center gap-2 text-sm font-semibold text-ink">
          <SlidersHorizontal className="h-4 w-4 text-accent" aria-hidden="true" />
          <span>Tham số mô phỏng</span>
        </div>

        <div className="grid grid-cols-1 gap-5 sm:grid-cols-3">
          <div>
            <div className="mb-1.5 flex items-center justify-between text-sm">
              <label htmlFor="forecast-years" className="font-medium text-ink-2">
                Chân trời thời gian
              </label>
              <span className="font-outlier num font-semibold text-accent">{years} năm</span>
            </div>
            <input
              id="forecast-years"
              type="range"
              min="1"
              max="30"
              value={years}
              onChange={(e) => setYears(Number(e.target.value))}
              className="w-full accent-accent"
            />
            <div className="mt-1 flex justify-between font-outlier num text-[11px] text-muted">
              <span>1 năm</span>
              <span>15 năm</span>
              <span>30 năm</span>
            </div>
          </div>

          <div>
            <label htmlFor="forecast-monthly" className="mb-1.5 block text-sm font-medium text-ink-2">
              Góp thêm mỗi tháng (VND)
            </label>
            <input
              id="forecast-monthly"
              type="number"
              min="0"
              step="500000"
              value={extraMonthly}
              onChange={(e) => setExtraMonthly(e.target.value)}
              className="ff-input font-outlier num"
            />
          </div>

          <div>
            <label htmlFor="forecast-inflation" className="mb-1.5 block text-sm font-medium text-ink-2">
              Lạm phát giả định (%/năm)
            </label>
            <input
              id="forecast-inflation"
              type="number"
              min="0"
              max="25"
              step="0.5"
              value={inflationRate}
              onChange={(e) => setInflationRate(e.target.value)}
              className="ff-input font-outlier num"
            />
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-rule pt-4">
          <label className="flex cursor-pointer items-center gap-2.5 text-sm text-ink-2">
            <input
              type="checkbox"
              checked={showReal}
              onChange={(e) => setShowReal(e.target.checked)}
              className="h-4 w-4 accent-accent"
            />
            <span>Hiển thị đường quy đổi theo sức mua hiện tại (trừ lạm phát)</span>
          </label>
          {loading && (
            <span className="inline-flex items-center gap-1.5 text-xs text-muted">
              <Loader2 className="h-3.5 w-3.5 animate-spin motion-reduce:animate-none" aria-hidden="true" />
              <span>Đang tính toán…</span>
            </span>
          )}
        </div>
      </section>

      {/* Summary Hero */}
      {finalPoint && (
        <section className="ff-ink-panel p-6 sm:p-7">
          <dl className="grid grid-cols-1 gap-5 sm:grid-cols-3">
            <div>
              <dt className="text-xs text-ink-band-muted">Dự kiến sau {years} năm (Kịch bản Cơ sở)</dt>
              <dd className="mt-1 font-outlier num text-2xl font-bold text-paper">
                {formatWealthCurrency(toNumber(finalPoint.base), isHidden)}
              </dd>
            </div>
            <div>
              <dt className="text-xs text-ink-band-muted">Tổng vốn gốc đã nạp / Lãi kép sinh ra</dt>
              <dd className="mt-1 font-outlier num text-base font-medium text-paper">
                {formatWealthCurrency(toNumber(finalPoint.principal), isHidden)}{' '}
                <span className="text-accent-soft">
                  (+{formatWealthCurrency(Math.max(0, baseGain), isHidden)})
                </span>
              </dd>
            </div>
            <div>
              <dt className="text-xs text-ink-band-muted">Quy đổi sức mua hiện tại (lạm phát {inflationRate}%)</dt>
              <dd className="mt-1 font-outlier num text-xl font-semibold text-accent-soft">
                {formatWealthCurrency(toNumber(finalPoint.realBase), isHidden)}
              </dd>
            </div>
          </dl>
        </section>
      )}

      {/* Chart */}
      <section className="ff-surface shadow-card p-6">
        <h2 className="font-display text-base font-bold text-ink">Biểu đồ tăng trưởng đa kịch bản</h2>
        <p className="mb-4 mt-0.5 text-xs text-muted">
          Di chuột hoặc chạm vào từng mốc năm để xem chi tiết vốn gốc và 3 kịch bản.
        </p>
        <GrowthProjectionChart
          points={result?.points ?? []}
          showRealPurchasingPower={showReal}
        />
      </section>

      {/* Milestones Table */}
      {milestones.length > 0 && (
        <section className="ff-surface shadow-card overflow-hidden">
          <div className="border-b border-rule bg-paper-2/60 px-6 py-4">
            <h2 className="font-display text-base font-bold text-ink">Bảng tổng kết các mốc năm</h2>
          </div>
          <div className="overflow-x-auto p-6">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-rule text-xs text-muted">
                  <th className="py-2.5 pr-4 font-semibold">Mốc</th>
                  <th className="py-2.5 px-3 text-right font-semibold">Tổng vốn gốc</th>
                  <th className="py-2.5 px-3 text-right font-semibold">Thận trọng</th>
                  <th className="py-2.5 px-3 text-right font-semibold">Cơ sở</th>
                  <th className="py-2.5 px-3 text-right font-semibold">Lạc quan</th>
                  <th className="py-2.5 pl-3 text-right font-semibold">Sức mua thực</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-rule">
                {milestones.map((m) => (
                  <tr key={m.year}>
                    <td className="py-3 pr-4 font-semibold text-ink">Năm {m.year}</td>
                    <td className="py-3 px-3 text-right font-outlier num text-muted">
                      {formatWealthCurrency(toNumber(m.principal), isHidden)}
                    </td>
                    <td className="py-3 px-3 text-right font-outlier num text-info-ink">
                      {formatWealthCurrency(toNumber(m.conservative), isHidden)}
                    </td>
                    <td className="py-3 px-3 text-right font-outlier num font-semibold text-accent">
                      {formatWealthCurrency(toNumber(m.base), isHidden)}
                    </td>
                    <td className="py-3 px-3 text-right font-outlier num text-warning-ink">
                      {formatWealthCurrency(toNumber(m.optimistic), isHidden)}
                    </td>
                    <td className="py-3 pl-3 text-right font-outlier num text-ink">
                      {formatWealthCurrency(toNumber(m.realBase), isHidden)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      <p className="flex items-start gap-2 text-xs text-muted">
        <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" aria-hidden="true" />
        <span>
          Tài sản lãi cố định (Tiết kiệm, Trái phiếu) được tính theo lãi suất bạn đã nhập; các tài sản biến động (Vàng, Cổ phiếu, Quỹ, BĐS…) chỉ mang tính mô phỏng tham khảo theo 3 kịch bản giả định.
        </span>
      </p>
    </motion.div>
  );
}

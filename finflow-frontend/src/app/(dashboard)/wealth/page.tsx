'use client';

import { useCallback, useEffect, useState } from 'react';
import Link from 'next/link';
import { AnimatePresence, motion } from 'framer-motion';
import { ArrowUpRight, Plus, PiggyBank, AlertTriangle, Lock } from 'lucide-react';
import { useAuth } from '@/contexts/AuthContext';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn } from '@/lib/utils';
import { lockWealthSession } from '@/lib/wealthPin';
import {
  ASSET_TYPE_META,
  describeMaturity,
  formatPercent,
  formatSignedPercent,
  formatWealthCurrency,
  toNumber,
  type WealthOverview,
} from '@/lib/wealth';
import { PrivacyToggleButton } from '@/components/wealth/PrivacyToggleButton';
import { AllocationChart } from '@/components/wealth/AllocationChart';
import { NetWorthHistoryChart } from '@/components/wealth/NetWorthHistoryChart';
import { AssetFormModal } from '@/components/wealth/AssetFormModal';
import { MascotAvatar, type MascotType } from '@/components/wealth/MascotAvatar';

export default function WealthOverviewPage() {
  const { user } = useAuth();
  const { isHidden } = usePrivacy();
  const [overview, setOverview] = useState<WealthOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [hasPin, setHasPin] = useState(false);
  const [mascot, setMascot] = useState<{ type: MascotType; name: string; label: string } | null>(null);

  const load = useCallback(async () => {
    try {
      const [overviewRes, pinRes, riskRes] = await Promise.all([
        wealthService.getOverview(),
        wealthService.pin.getStatus().catch(() => ({ data: { hasPin: false } })),
        wealthService.riskProfile.get().catch(() => ({ data: null })),
      ]);
      setOverview(overviewRes.data);
      setHasPin(Boolean(pinRes.data?.hasPin));
      if (riskRes.data?.configured && riskRes.data?.mascotType) {
        setMascot({
          type: riskRes.data.mascotType,
          name: riskRes.data.mascotName,
          label: riskRes.data.profileLabel,
        });
      }
      setError(null);
    } catch (err: any) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const handleSaved = () => {
    setShowForm(false);
    setLoading(true);
    load();
  };

  if (loading) {
    return (
      <div className="space-y-6" aria-busy="true" aria-label="Đang tải tổng quan tài sản">
        <div className="flex items-end justify-between gap-4">
          <div className="space-y-2">
            <div className="h-8 w-56 rounded-input bg-paper-3/70 animate-pulse motion-reduce:animate-none" />
            <div className="h-4 w-72 rounded-input bg-paper-3/50 animate-pulse motion-reduce:animate-none" />
          </div>
          <div className="h-11 w-36 rounded-input bg-paper-3/70 animate-pulse motion-reduce:animate-none" />
        </div>
        <div className="ff-ink-panel h-44 animate-pulse motion-reduce:animate-none" />
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="ff-surface h-72 animate-pulse motion-reduce:animate-none lg:col-span-6" />
          <div className="ff-surface h-72 animate-pulse motion-reduce:animate-none lg:col-span-6" />
        </div>
      </div>
    );
  }

  if (error || !overview) {
    return (
      <div className="ff-surface mx-auto mt-8 max-w-xl p-10 text-center">
        <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-input bg-error-soft text-error">
          <AlertTriangle className="h-6 w-6" aria-hidden="true" />
        </div>
        <h1 className="font-display text-xl font-bold text-ink">Chưa tải được tài sản của bạn</h1>
        <p className="mt-2 text-sm text-muted">{error ?? 'Có lỗi xảy ra, thử lại giúp mình nha!'}</p>
        <button
          type="button"
          onClick={() => {
            setLoading(true);
            load();
          }}
          className="ff-btn-primary mt-6"
        >
          Thử lại
        </button>
      </div>
    );
  }

  const netWorth = toNumber(overview.netWorth);
  const profitLoss = toNumber(overview.profitLoss);
  const profitPercent = toNumber(overview.profitLossPercent);
  const isEmpty = overview.assetCount === 0;
  const upcomingMaturities = (overview.upcomingMaturities ?? overview.topAssets)
    .map((asset) => ({ asset, maturity: describeMaturity(asset.daysToMaturity) }))
    .filter((item) => item.maturity && item.maturity.tone !== 'muted');

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.18 }}
      className="space-y-6"
    >
      <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-ink sm:text-3xl">Tài sản cá nhân</h1>
          <p className="mt-1 text-sm text-muted">
            Chào {user?.fullName}, đây là bức tranh tài sản riêng của bạn.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          {hasPin && (
            <button
              type="button"
              onClick={() => lockWealthSession()}
              className="ff-btn-secondary"
            >
              <Lock className="h-4 w-4" aria-hidden="true" />
              <span>Khóa ngay</span>
            </button>
          )}
          <PrivacyToggleButton />
          <button type="button" onClick={() => setShowForm(true)} className="ff-btn-primary">
            <Plus className="h-4 w-4" aria-hidden="true" />
            <span>Thêm tài sản</span>
          </button>
        </div>
      </header>

      {isEmpty ? (
        <section className="ff-surface mx-auto max-w-xl p-10 text-center sm:p-14">
          <div className="mx-auto mb-5 flex h-14 w-14 items-center justify-center rounded-input bg-accent-soft text-accent">
            <PiggyBank className="h-7 w-7" aria-hidden="true" />
          </div>
          <h2 className="font-display text-xl font-bold text-ink">Chưa có tài sản nào</h2>
          <p className="mx-auto mt-2 max-w-[44ch] text-sm leading-relaxed text-muted">
            Thêm tiền mặt, sổ tiết kiệm, vàng, cổ phiếu… để FinFlow giúp bạn theo dõi tổng tài sản, lãi/lỗ và cơ cấu danh mục.
          </p>
          <button type="button" onClick={() => setShowForm(true)} className="ff-btn-primary mt-6">
            <Plus className="h-4 w-4" aria-hidden="true" />
            <span>Thêm tài sản đầu tiên</span>
          </button>
        </section>
      ) : (
        <>
          <section className="ff-ink-panel p-6 sm:p-8" aria-label="Tổng quan tài sản ròng">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
              <div>
                <p className="text-sm text-ink-band-muted">Tổng tài sản ròng</p>
                <p className="mt-2 break-words font-outlier num text-3xl font-medium text-paper sm:text-4xl">
                  {formatWealthCurrency(netWorth, isHidden)}
                </p>
              </div>
              {mascot ? (
                <Link
                  href="/wealth/risk-profile"
                  className="inline-flex items-center gap-3 rounded-input bg-ink-band-2 px-3.5 py-2.5 transition-colors hover:bg-accent/30"
                >
                  <MascotAvatar type={mascot.type} size="sm" />
                  <span className="text-left">
                    <span className="block text-xs font-semibold text-paper">{mascot.name}</span>
                    <span className="block text-[11px] text-ink-band-muted">{mascot.label}</span>
                  </span>
                </Link>
              ) : (
                <Link
                  href="/wealth/risk-profile"
                  className="inline-flex items-center gap-1.5 rounded-pill bg-ink-band-2 px-3.5 py-2 text-xs font-semibold text-accent-soft hover:bg-accent hover:text-accent-ink"
                >
                  <span>Khám phá linh vật khẩu vị</span>
                  <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>
              )}
            </div>
            <dl className="mt-6 grid grid-cols-1 gap-5 border-t border-ink-band-rule pt-5 sm:grid-cols-4">
              <div>
                <dt className="text-xs text-ink-band-muted">Tổng tài sản</dt>
                <dd className="mt-1 font-outlier num text-base font-medium text-paper">
                  {formatWealthCurrency(toNumber(overview.totalAssets), isHidden)}
                </dd>
              </div>
              <div>
                <dt className="text-xs text-ink-band-muted">Tổng khoản nợ</dt>
                <dd className="mt-1 font-outlier num text-base font-medium text-error-soft">
                  {formatWealthCurrency(toNumber(overview.totalLiabilities), isHidden)}
                </dd>
              </div>
              <div>
                <dt className="text-xs text-ink-band-muted">Lãi/lỗ tạm tính</dt>
                <dd
                  className={cn(
                    'mt-1 font-outlier num text-base font-medium',
                    profitLoss >= 0 ? 'text-accent-soft' : 'text-error-soft'
                  )}
                >
                  {profitLoss > 0 ? '+' : ''}
                  {formatWealthCurrency(profitLoss, isHidden)}{' '}
                  <span className="text-sm">({formatSignedPercent(profitPercent)})</span>
                </dd>
              </div>
              <div>
                <dt className="text-xs text-ink-band-muted">Số tài sản đang theo dõi</dt>
                <dd className="mt-1 font-outlier num text-base font-medium text-paper">{overview.assetCount}</dd>
              </div>
            </dl>
          </section>

          {upcomingMaturities.length > 0 && (
            <section className="ff-well p-4" aria-label="Tài sản sắp đáo hạn">
              <ul className="space-y-2">
                {upcomingMaturities.map(({ asset, maturity }) => (
                  <li key={asset.id} className="flex items-center gap-3 text-sm">
                    <AlertTriangle
                      className={cn('h-4 w-4 shrink-0', maturity?.tone === 'error' ? 'text-error' : 'text-warning')}
                      aria-hidden="true"
                    />
                    <span className="min-w-0 truncate text-ink">
                      <span className="font-semibold">{asset.name}</span> · {maturity?.label}
                    </span>
                  </li>
                ))}
              </ul>
            </section>
          )}

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <section className="ff-surface p-6 lg:col-span-6">
              <h2 className="font-display text-lg font-bold text-ink">Cơ cấu tài sản</h2>
              <p className="mb-5 mt-1 text-xs text-muted">Tỷ trọng theo từng loại tài sản đang nắm giữ.</p>
              <AllocationChart slices={overview.byType} />
            </section>

            <section className="ff-surface p-6 lg:col-span-6">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <h2 className="font-display text-lg font-bold text-ink">Xu hướng tài sản ròng</h2>
                  <p className="mb-5 mt-1 text-xs text-muted">Mốc cuối mỗi tháng, tối đa 12 tháng gần nhất.</p>
                </div>
              </div>
              <NetWorthHistoryChart points={overview.history} />
            </section>
          </div>

          <section className="ff-surface overflow-hidden">
            <div className="flex items-center justify-between gap-3 border-b border-rule bg-paper-2/60 px-6 py-4">
              <h2 className="font-display text-lg font-bold text-ink">Tài sản lớn nhất</h2>
              <Link
                href="/wealth/assets"
                className="inline-flex items-center gap-1 text-sm font-semibold text-accent hover:text-accent-deep"
              >
                <span>Xem tất cả</span>
                <ArrowUpRight className="h-4 w-4" aria-hidden="true" />
              </Link>
            </div>
            <ul className="divide-y divide-rule">
              {overview.topAssets.map((asset) => {
                const meta = ASSET_TYPE_META[asset.assetType];
                const pl = toNumber(asset.profitLoss);
                return (
                  <li key={asset.id} className="flex items-center justify-between gap-4 px-6 py-4">
                    <div className="flex min-w-0 items-center gap-3">
                      <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-input bg-accent-soft text-accent">
                        <meta.icon className="h-5 w-5" aria-hidden="true" />
                      </span>
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-ink">{asset.name}</p>
                        <p className="truncate text-xs text-muted">
                          {meta.label}
                          {asset.institution ? ` · ${asset.institution}` : ''}
                        </p>
                      </div>
                    </div>
                    <div className="shrink-0 text-right">
                      <p className="font-outlier num text-sm font-medium text-ink">
                        {formatWealthCurrency(toNumber(asset.currentValue), isHidden)}
                      </p>
                      <p
                        className={cn(
                          'font-outlier num text-xs',
                          pl > 0 ? 'text-success-ink' : pl < 0 ? 'text-error-ink' : 'text-muted'
                        )}
                      >
                        {formatSignedPercent(toNumber(asset.profitLossPercent))}
                      </p>
                    </div>
                  </li>
                );
              })}
            </ul>
          </section>

          <p className="text-xs text-muted">
            Phần lớn tài sản của bạn nằm ở nhóm{' '}
            <span className="font-semibold text-ink-2">
              {overview.byType[0] ? ASSET_TYPE_META[overview.byType[0].key as keyof typeof ASSET_TYPE_META]?.label : '—'}
            </span>
            {overview.byType[0] ? ` (${formatPercent(toNumber(overview.byType[0].percent))})` : ''}.
          </p>
        </>
      )}

      <AnimatePresence>
        {showForm && (
          <AssetFormModal asset={null} onClose={() => setShowForm(false)} onSaved={handleSaved} />
        )}
      </AnimatePresence>
    </motion.div>
  );
}

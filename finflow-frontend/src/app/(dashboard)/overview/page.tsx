'use client';

import { useCallback, useEffect, useMemo, useState } from 'react';
import Link from 'next/link';
import { motion } from 'framer-motion';
import {
  AlertTriangle,
  ArrowUpRight,
  CheckCircle2,
  Lock,
  PiggyBank,
  Plus,
  Receipt,
  Users,
  Wallet,
} from 'lucide-react';
import { useAuth } from '@/contexts/AuthContext';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { getErrorMessage, overviewService } from '@/services/api';
import { cn, formatCurrency, formatDate } from '@/lib/utils';
import { WEALTH_ENABLED } from '@/lib/workspaces';
import {
  ASSET_TYPE_META,
  formatPercent,
  formatSignedPercent,
  formatWealthCurrency,
  toNumber,
  type AllocationSlice,
  type AssetType,
} from '@/lib/wealth';
import { WEALTH_LOCK_EVENT, isWealthSessionUnlocked } from '@/lib/wealthPin';
import { PrivacyToggleButton } from '@/components/wealth/PrivacyToggleButton';
import { MascotAvatar, type MascotType } from '@/components/wealth/MascotAvatar';

interface SystemOverviewData {
  hasWealthPin: boolean;
  netWorthSummary: {
    totalAssets: number;
    totalLiabilities: number;
    netWorth: number;
    totalCostBasis: number;
    profitLoss: number;
    profitLossPercent: number;
    assetCount: number;
    topCategories: AllocationSlice[];
  };
  savingsPulse: {
    monthlyAssetDeposited: number;
    monthlyPersonalExpense: number;
  };
  familySummary: {
    familyId: string;
    familyName: string;
    role: string;
    memberCount: number;
    monthlyTotalExpense: number;
    monthlyBudget: number | null;
    budgetUsedPercent: number | null;
    billingDate: number;
    daysUntilBilling: number;
    pendingBillsCount: number;
    waitingConfirmBillsCount: number;
  } | null;
  actionItems: Array<{
    id: string;
    severity: 'HIGH' | 'MEDIUM' | 'INFO';
    source: 'FAMILY' | 'WEALTH';
    title: string;
    description: string;
    actionLabel: string;
    actionUrl: string;
  }>;
  recentActivities: Array<{
    id: string;
    source: 'FAMILY' | 'WEALTH';
    title: string;
    subtitle: string;
    amount: number;
    positive: boolean;
    date: string;
  }>;
  mascotSummary: {
    mascotType: MascotType;
    mascotName: string;
    profileLabel: string;
    riskScore: number;
    rebalanceNeeded: boolean;
  } | null;
  emergencyFund: {
    liquidAssets: number;
    monthlyExpense: number | null;
    expenseSource: string | null;
    runwayMonths: number | null;
    status: 'SOLID' | 'MODERATE' | 'LOW' | 'UNCONFIGURED';
  } | null;
  topGoal: {
    id: string;
    name: string;
    targetAmount: number;
    effectiveSavedAmount: number;
    progressPercent: number;
  } | null;
}

type ActivityFilter = 'ALL' | 'FAMILY' | 'WEALTH';

function getGreeting(): string {
  const hour = new Date().getHours();
  if (hour < 12) return 'Chào buổi sáng';
  if (hour < 18) return 'Chào buổi chiều';
  return 'Chào buổi tối';
}

export default function SystemOverviewPage() {
  const { user } = useAuth();
  const { isHidden } = usePrivacy();

  const [data, setData] = useState<SystemOverviewData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [activityFilter, setActivityFilter] = useState<ActivityFilter>('ALL');
  const [wealthUnlocked, setWealthUnlocked] = useState(false);

  const load = useCallback(async () => {
    try {
      const response = await overviewService.getSummary();
      setData(response.data);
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

  useEffect(() => {
    const sync = () => setWealthUnlocked(isWealthSessionUnlocked());
    sync();
    window.addEventListener(WEALTH_LOCK_EVENT, sync);
    return () => window.removeEventListener(WEALTH_LOCK_EVENT, sync);
  }, []);

  const visibleActions = useMemo(() => {
    if (!data) return [];
    return data.actionItems.filter((item) => WEALTH_ENABLED || item.source !== 'WEALTH');
  }, [data]);

  const visibleActivities = useMemo(() => {
    if (!data) return [];
    return data.recentActivities
      .filter((item) => WEALTH_ENABLED || item.source !== 'WEALTH')
      .filter((item) => activityFilter === 'ALL' || item.source === activityFilter);
  }, [data, activityFilter]);

  if (loading) {
    return (
      <div className="space-y-6" aria-busy="true" aria-label="Đang tải tổng quan hệ thống">
        <div className="flex items-end justify-between gap-4">
          <div className="space-y-2">
            <div className="h-8 w-60 rounded-input bg-paper-3/70 animate-pulse motion-reduce:animate-none" />
            <div className="h-4 w-72 rounded-input bg-paper-3/50 animate-pulse motion-reduce:animate-none" />
          </div>
          <div className="h-11 w-36 rounded-input bg-paper-3/70 animate-pulse motion-reduce:animate-none" />
        </div>
        <div className="ff-ink-panel h-44 animate-pulse motion-reduce:animate-none" />
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          <div className="ff-surface h-56 animate-pulse motion-reduce:animate-none" />
          <div className="ff-surface h-56 animate-pulse motion-reduce:animate-none" />
        </div>
      </div>
    );
  }

  if (error || !data) {
    return (
      <section className="ff-surface mx-auto mt-8 max-w-xl p-10 text-center">
        <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-input bg-error-soft text-error">
          <AlertTriangle className="h-6 w-6" aria-hidden="true" />
        </div>
        <h1 className="font-display text-xl font-bold text-ink">Chưa tải được tổng quan hệ thống</h1>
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
      </section>
    );
  }

  const pinLocked = WEALTH_ENABLED && data.hasWealthPin && !wealthUnlocked;
  const maskWealth = isHidden || pinLocked;
  const netWorth = toNumber(data.netWorthSummary.netWorth);
  const profitLoss = toNumber(data.netWorthSummary.profitLoss);
  const profitLossPercent = toNumber(data.netWorthSummary.profitLossPercent);
  const family = data.familySummary;
  const todayLabel = new Date().toLocaleDateString('vi-VN', {
    weekday: 'long',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.18 }}
      className="space-y-6"
    >
      {/* Header */}
      <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-xs font-medium text-muted capitalize">{todayLabel}</p>
          <h1 className="mt-1 font-display text-2xl font-bold text-ink sm:text-3xl">
            {getGreeting()}, {user?.fullName}
          </h1>
          <p className="mt-1 text-sm text-muted">
            Bức tranh tài chính hợp nhất giữa Chi tiêu gia đình và Tài sản cá nhân.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <PrivacyToggleButton />
          {family && (
            <Link href="/expenses" className="ff-btn-secondary">
              <Receipt className="h-4 w-4" aria-hidden="true" />
              <span>Ghi chi tiêu</span>
            </Link>
          )}
          {WEALTH_ENABLED && (
            <Link href="/wealth/assets" className="ff-btn-primary">
              <Plus className="h-4 w-4" aria-hidden="true" />
              <span>Thêm tài sản</span>
            </Link>
          )}
        </div>
      </header>

      {/* Tier 1: Unified Financial Pulse (ff-ink-panel) */}
      <section className="ff-ink-panel p-6 sm:p-8" aria-label="Bức tranh tài chính hợp nhất">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <p className="text-sm text-ink-band-muted">
              {WEALTH_ENABLED ? 'Tài sản ròng cá nhân' : 'Tổng chi tiêu gia đình tháng này'}
            </p>
            {WEALTH_ENABLED ? (
              pinLocked ? (
                <div className="mt-2 flex flex-wrap items-center gap-3">
                  <span className="font-outlier num text-2xl font-medium text-paper sm:text-3xl">
                    •••.••• ₫
                  </span>
                  <Link
                    href="/wealth"
                    className="inline-flex items-center gap-1.5 rounded-pill bg-ink-band-2 px-3 py-1 text-xs font-semibold text-paper hover:bg-accent"
                  >
                    <Lock className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Nhập mã 6 số để xem</span>
                  </Link>
                </div>
              ) : (
                <p className="mt-2 break-words font-outlier num text-3xl font-medium text-paper sm:text-4xl">
                  {formatWealthCurrency(netWorth, isHidden)}
                </p>
              )
            ) : (
              <p className="mt-2 break-words font-outlier num text-3xl font-medium text-paper sm:text-4xl">
                {family ? formatWealthCurrency(toNumber(family.monthlyTotalExpense), isHidden) : '0 ₫'}
              </p>
            )}
          </div>

          {WEALTH_ENABLED && data.mascotSummary && (
            <Link
              href="/wealth/risk-profile"
              className="inline-flex items-center gap-3 rounded-input bg-ink-band-2 px-3.5 py-2 transition-colors hover:bg-accent/30"
            >
              <MascotAvatar type={data.mascotSummary.mascotType} size="sm" />
              <span className="text-left">
                <span className="block text-xs font-semibold text-paper">{data.mascotSummary.mascotName}</span>
                <span className="block text-[11px] text-ink-band-muted">
                  {data.mascotSummary.profileLabel} · {data.mascotSummary.riskScore}/100
                </span>
              </span>
            </Link>
          )}
        </div>

        <dl className="mt-6 grid grid-cols-1 gap-5 border-t border-ink-band-rule pt-5 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <dt className="text-xs text-ink-band-muted">Quỹ dự phòng khẩn cấp</dt>
            <dd className="mt-1 font-outlier num text-base font-medium text-paper">
              {WEALTH_ENABLED && data.emergencyFund?.runwayMonths !== null && data.emergencyFund?.runwayMonths !== undefined
                ? `Đủ sống ${data.emergencyFund.runwayMonths} tháng`
                : WEALTH_ENABLED
                  ? 'Chưa có chi tiêu nền'
                  : 'Sắp ra mắt'}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-ink-band-muted">Tích lũy tài sản tháng này</dt>
            <dd className="mt-1 font-outlier num text-base font-medium text-paper">
              {WEALTH_ENABLED
                ? formatWealthCurrency(toNumber(data.savingsPulse.monthlyAssetDeposited), maskWealth)
                : 'Sắp ra mắt'}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-ink-band-muted">Chi tiêu gia đình tháng này</dt>
            <dd className="mt-1 font-outlier num text-base font-medium text-paper">
              {family ? formatWealthCurrency(toNumber(family.monthlyTotalExpense), isHidden) : 'Chưa tham gia'}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-ink-band-muted">Kỳ chốt sổ kế tiếp</dt>
            <dd className="mt-1 font-outlier num text-base font-medium text-paper">
              {family
                ? family.daysUntilBilling === 0
                  ? 'Hôm nay'
                  : `Còn ${family.daysUntilBilling} ngày (ngày ${family.billingDate})`
                : 'Chưa thiết lập'}
            </dd>
          </div>
        </dl>
      </section>

      {/* Tier 2: Action Center */}
      <section className="ff-surface overflow-hidden" aria-label="Việc cần xử lý ưu tiên">
        <div className="flex items-center justify-between border-b border-rule bg-paper-2/60 px-6 py-4">
          <h2 className="font-display text-base font-bold text-ink">Việc cần làm & Cảnh báo</h2>
          <span className="font-outlier num text-xs font-medium text-muted">
            {visibleActions.length} mục
          </span>
        </div>

        {visibleActions.length === 0 ? (
          <div className="flex items-center gap-3 px-6 py-5 text-sm text-ink-2">
            <CheckCircle2 className="h-5 w-5 shrink-0 text-success" aria-hidden="true" />
            <span>Mọi sổ sách chi tiêu và danh mục tài sản của bạn đang trong tầm kiểm soát.</span>
          </div>
        ) : (
          <ul className="divide-y divide-rule">
            {visibleActions.map((item) => (
              <li key={item.id} className="flex flex-col gap-3 px-6 py-4 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex min-w-0 items-start gap-3">
                  <span
                    className={cn(
                      'mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-input',
                      item.severity === 'HIGH'
                        ? 'bg-error-soft text-error'
                        : 'bg-warning-soft text-warning'
                    )}
                  >
                    <AlertTriangle className="h-4 w-4" aria-hidden="true" />
                  </span>
                  <div className="min-w-0">
                    <p className="text-sm font-semibold text-ink">{item.title}</p>
                    <p className="mt-0.5 text-xs text-muted">{item.description}</p>
                  </div>
                </div>
                <Link href={item.actionUrl} className="ff-btn-secondary min-h-[38px] shrink-0 px-3.5 text-xs">
                  <span>{item.actionLabel}</span>
                  <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>

      {/* Tier 3: Workspace Summary Cards */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        {/* Family Workspace Card */}
        <section className="ff-surface shadow-card flex flex-col justify-between p-6">
          <div>
            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <span className="flex h-10 w-10 items-center justify-center rounded-input bg-accent-soft text-accent">
                  <Wallet className="h-5 w-5" aria-hidden="true" />
                </span>
                <div>
                  <h2 className="font-display text-base font-bold text-ink">Chi tiêu gia đình</h2>
                  <p className="text-xs text-muted">
                    {family ? `${family.familyName} · ${family.memberCount} thành viên` : 'Chưa tham gia gia đình'}
                  </p>
                </div>
              </div>
              {family && (
                <span className="rounded-pill bg-paper-2 px-2.5 py-1 text-xs font-semibold text-ink-2">
                  {family.role === 'HEAD' ? 'Chủ hộ' : 'Thành viên'}
                </span>
              )}
            </div>

            {family ? (
              <div className="mt-5 space-y-3">
                <div className="flex items-baseline justify-between gap-2 text-sm">
                  <span className="text-muted">Tổng chi tháng này</span>
                  <span className="font-outlier num font-semibold text-ink">
                    {formatWealthCurrency(toNumber(family.monthlyTotalExpense), isHidden)}
                  </span>
                </div>

                {family.monthlyBudget && toNumber(family.monthlyBudget) > 0 && (
                  <div className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs text-muted">
                      <span>Ngân sách tháng</span>
                      <span className="font-outlier num">
                        {formatPercent(toNumber(family.budgetUsedPercent))} /{' '}
                        {formatWealthCurrency(toNumber(family.monthlyBudget), isHidden)}
                      </span>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-pill bg-paper-3">
                      <div
                        className={cn(
                          'h-full rounded-pill',
                          toNumber(family.budgetUsedPercent) >= 100
                            ? 'bg-error'
                            : toNumber(family.budgetUsedPercent) >= 80
                              ? 'bg-warning'
                              : 'bg-accent'
                        )}
                        style={{ width: `${Math.min(100, toNumber(family.budgetUsedPercent))}%` }}
                      />
                    </div>
                  </div>
                )}

                <div className="flex items-center justify-between text-xs text-muted pt-1">
                  <span>Hóa đơn chờ xử lý</span>
                  <span className="font-outlier num font-medium text-ink">
                    {family.pendingBillsCount + family.waitingConfirmBillsCount}
                  </span>
                </div>
              </div>
            ) : (
              <p className="mt-5 text-sm text-muted leading-relaxed">
                Tạo nhóm gia đình để ghi nhận chi tiêu chung, chia tiền công bằng và tự động chốt sổ hàng tháng.
              </p>
            )}
          </div>

          <div className="mt-6 pt-4 border-t border-rule flex items-center justify-between gap-3">
            {family ? (
              <Link href="/dashboard" className="ff-btn-secondary w-full">
                <span>Vào Chi tiêu gia đình</span>
                <ArrowUpRight className="h-4 w-4" aria-hidden="true" />
              </Link>
            ) : (
              <Link href="/family" className="ff-btn-primary w-full">
                <Users className="h-4 w-4" aria-hidden="true" />
                <span>Tạo gia đình mới</span>
              </Link>
            )}
          </div>
        </section>

        {/* Wealth Workspace Card */}
        <section
          className={cn(
            'ff-surface shadow-card flex flex-col justify-between p-6',
            !WEALTH_ENABLED && 'opacity-70'
          )}
        >
          <div>
            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <span className="flex h-10 w-10 items-center justify-center rounded-input bg-accent-soft text-accent">
                  <PiggyBank className="h-5 w-5" aria-hidden="true" />
                </span>
                <div>
                  <h2 className="font-display text-base font-bold text-ink">Tài sản cá nhân</h2>
                  <p className="text-xs text-muted">
                    {WEALTH_ENABLED
                      ? `${data.netWorthSummary.assetCount} tài sản đang theo dõi`
                      : 'Không gian tích sản riêng tư'}
                  </p>
                </div>
              </div>
              {!WEALTH_ENABLED && (
                <span className="rounded-pill bg-paper-3 px-2.5 py-1 text-xs font-semibold text-muted">
                  Sắp ra mắt
                </span>
              )}
              {WEALTH_ENABLED && data.hasWealthPin && (
                <span className="inline-flex items-center gap-1 rounded-pill bg-paper-2 px-2.5 py-1 text-xs font-semibold text-ink-2">
                  <Lock className="h-3 w-3 text-accent" aria-hidden="true" />
                  <span>Có mã PIN</span>
                </span>
              )}
            </div>

            {WEALTH_ENABLED ? (
              <div className="mt-5 space-y-3">
                <div className="flex items-baseline justify-between gap-2 text-sm">
                  <span className="text-muted">Tổng tài sản</span>
                  <span className="font-outlier num font-semibold text-ink">
                    {formatWealthCurrency(toNumber(data.netWorthSummary.totalAssets), maskWealth)}
                  </span>
                </div>

                {data.netWorthSummary.topCategories.length > 0 ? (
                  <div className="space-y-1.5">
                    {data.netWorthSummary.topCategories.map((slice) => {
                      const meta = ASSET_TYPE_META[slice.key as AssetType];
                      return (
                        <div key={slice.key} className="flex items-center justify-between text-xs">
                          <span className="text-muted">{meta?.label ?? slice.key}</span>
                          <span className="font-outlier num font-medium text-ink">
                            {formatPercent(toNumber(slice.percent))}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  <p className="text-xs text-muted">
                    Chưa có tài sản nào. Thêm tiền mặt, sổ tiết kiệm hoặc vàng để bắt đầu theo dõi.
                  </p>
                )}
              </div>
            ) : (
              <p className="mt-5 text-sm text-muted leading-relaxed">
                Tính năng quản lý tài sản cá nhân đang được hoàn thiện và sẽ sớm mở khóa trên môi trường này.
              </p>
            )}
          </div>

          <div className="mt-6 pt-4 border-t border-rule">
            {WEALTH_ENABLED ? (
              <Link href="/wealth" className="ff-btn-secondary w-full">
                <span>Vào Tài sản cá nhân</span>
                <ArrowUpRight className="h-4 w-4" aria-hidden="true" />
              </Link>
            ) : (
              <button type="button" disabled className="ff-btn-secondary w-full">
                <Lock className="h-4 w-4" aria-hidden="true" />
                <span>Sắp ra mắt</span>
              </button>
            )}
          </div>
        </section>
      </div>

      {/* Tier 4: Unified Recent Activity Feed */}
      <section className="ff-surface overflow-hidden" aria-label="Hoạt động gần đây">
        <div className="flex flex-col gap-3 border-b border-rule bg-paper-2/60 px-6 py-4 sm:flex-row sm:items-center sm:justify-between">
          <h2 className="font-display text-base font-bold text-ink">Hoạt động gần đây</h2>
          <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Lọc hoạt động">
            {(
              [
                { id: 'ALL', label: 'Tất cả' },
                { id: 'FAMILY', label: 'Chi tiêu' },
                ...(WEALTH_ENABLED ? [{ id: 'WEALTH' as const, label: 'Tài sản' }] : []),
              ] as const
            ).map((tab) => {
              const selected = activityFilter === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  onClick={() => setActivityFilter(tab.id)}
                  className={cn(
                    'min-h-[32px] rounded-pill px-3 text-xs font-semibold transition-colors',
                    selected
                      ? 'bg-accent text-accent-ink'
                      : 'bg-surface text-ink-2 hover:bg-paper-3'
                  )}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>
        </div>

        {visibleActivities.length === 0 ? (
          <p className="px-6 py-8 text-center text-sm text-muted">
            Chưa có hoạt động nào gần đây trong mục này.
          </p>
        ) : (
          <ul className="divide-y divide-rule">
            {visibleActivities.map((item) => {
              const isWealth = item.source === 'WEALTH';
              const displayAmount = isWealth
                ? formatWealthCurrency(toNumber(item.amount), maskWealth)
                : isHidden
                  ? '•••.••• ₫'
                  : formatCurrency(toNumber(item.amount));
              return (
                <li key={item.id} className="flex items-center justify-between gap-4 px-6 py-3.5">
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <span
                        className={cn(
                          'shrink-0 rounded-pill px-2 py-0.5 text-[11px] font-semibold',
                          isWealth ? 'bg-accent-soft text-accent' : 'bg-paper-2 text-ink-2'
                        )}
                      >
                        {isWealth ? 'Tài sản' : 'Chi tiêu'}
                      </span>
                      <p className="truncate text-sm font-semibold text-ink">{item.title}</p>
                    </div>
                    <p className="mt-0.5 truncate text-xs text-muted">
                      {item.date ? formatDate(item.date) : ''}
                      {item.subtitle ? ` · ${item.subtitle}` : ''}
                    </p>
                  </div>
                  <span
                    className={cn(
                      'shrink-0 font-outlier num text-sm font-medium',
                      item.positive ? 'text-success-ink' : 'text-ink'
                    )}
                  >
                    {item.positive ? '+' : '-'}
                    {displayAmount}
                  </span>
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </motion.div>
  );
}

'use client';

import { useEffect, useMemo, useState } from 'react';
import { createPortal } from 'react-dom';
import { motion } from 'framer-motion';
import { Loader2, RefreshCw, X } from 'lucide-react';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn, formatCurrency } from '@/lib/utils';
import {
  ASSET_TYPES,
  ASSET_TYPE_META,
  LIQUIDITY_LABELS,
  formatSignedPercent,
  type AssetType,
  type LiquidityLevel,
  type MarketQuote,
  type WealthAsset,
} from '@/lib/wealth';

interface AssetFormModalProps {
  asset: WealthAsset | null;
  onClose: () => void;
  onSaved: () => void;
}

interface FormState {
  name: string;
  assetType: AssetType;
  institution: string;
  symbol: string;
  currentValue: string;
  costBasis: string;
  avgBuyPrice: string;
  quantity: string;
  unit: string;
  unitPrice: string;
  annualInterestRate: string;
  expectedReturnRate: string;
  monthlyContribution: string;
  liquidityLevel: '' | LiquidityLevel;
  termMonths: string;
  startDate: string;
  maturityDate: string;
  autoRenew: boolean;
  notes: string;
}

const text = (value: string | number | null | undefined) =>
  value === null || value === undefined ? '' : String(value);

const numberOrNull = (value: string): number | null => {
  if (value.trim() === '') return null;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
};

const stringOrNull = (value: string): string | null => (value.trim() === '' ? null : value.trim());

const round2 = (value: number): string => String(Math.round(value * 100) / 100);

function buildInitialState(asset: WealthAsset | null): FormState {
  const usesUnitPricing = asset ? ASSET_TYPE_META[asset.assetType].usesUnitPricing : false;
  const inferredUnitPrice =
    asset?.unitPrice != null
      ? text(asset.unitPrice)
      : asset && asset.quantity > 0 && usesUnitPricing
        ? round2(asset.currentValue / asset.quantity)
        : '';

  const inferredAvgBuyPrice =
    asset && asset.quantity > 0 && usesUnitPricing && asset.costBasis > 0
      ? round2(asset.costBasis / asset.quantity)
      : '';

  return {
    name: asset?.name ?? '',
    assetType: asset?.assetType ?? 'CASH',
    institution: text(asset?.institution),
    symbol: text(asset?.symbol),
    currentValue: text(asset?.currentValue),
    costBasis: text(asset?.costBasis),
    avgBuyPrice: inferredAvgBuyPrice,
    quantity: asset ? text(asset.quantity) : '',
    unit: text(asset?.unit),
    unitPrice: inferredUnitPrice,
    annualInterestRate: text(asset?.annualInterestRate),
    expectedReturnRate: text(asset?.expectedReturnRate),
    monthlyContribution: text(asset?.monthlyContribution),
    liquidityLevel: asset?.liquidityLevel ?? '',
    termMonths: text(asset?.termMonths),
    startDate: text(asset?.startDate),
    maturityDate: text(asset?.maturityDate),
    autoRenew: asset?.autoRenew ?? false,
    notes: text(asset?.notes),
  };
}

function formatVndPreview(raw: string): string | null {
  const n = numberOrNull(raw);
  if (n === null || n <= 0) return null;
  return formatCurrency(n);
}

const fieldLabel = 'block text-sm font-medium text-ink-2 mb-1.5';
const numberInput = 'ff-input font-outlier num placeholder:font-body';

export function AssetFormModal({ asset, onClose, onSaved }: AssetFormModalProps) {
  const { showToast } = useToast();
  const [form, setForm] = useState<FormState>(() => buildInitialState(asset));
  const [saving, setSaving] = useState(false);
  const [fetchingQuote, setFetchingQuote] = useState(false);
  const [lastQuote, setLastQuote] = useState<MarketQuote | null>(null);
  const [manualValueTouched, setManualValueTouched] = useState(Boolean(asset));

  const isEdit = Boolean(asset);
  const meta = ASSET_TYPE_META[form.assetType];

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !saving) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [saving, onClose]);

  const dateRangeInvalid = useMemo(() => {
    if (!meta.usesInterest || !form.startDate || !form.maturityDate) return false;
    return form.maturityDate < form.startDate;
  }, [meta.usesInterest, form.startDate, form.maturityDate]);

  const savingsPreview = useMemo(() => {
    if (!meta.usesInterest) return null;
    const principal = numberOrNull(form.costBasis);
    const rate = numberOrNull(form.annualInterestRate);
    if (principal === null || principal <= 0 || rate === null || rate <= 0) return null;

    const term = numberOrNull(form.termMonths);
    const maturityInterest = term && term > 0 ? Math.round((principal * (rate / 100) * term) / 12) : null;

    let accruedInterest = 0;
    if (form.startDate) {
      const start = new Date(`${form.startDate}T00:00:00`);
      const now = new Date();
      if (!Number.isNaN(start.getTime()) && now > start) {
        const elapsedDays = Math.floor((now.getTime() - start.getTime()) / 86_400_000);
        const maxDays = term && term > 0 ? Math.round(term * 30.4375) : elapsedDays;
        const effectiveDays = Math.min(elapsedDays, maxDays);
        accruedInterest = Math.round((principal * (rate / 100) * effectiveDays) / 365);
      }
    }

    return {
      principal,
      accruedInterest,
      estimatedCurrent: principal + accruedInterest,
      maturityInterest,
      maturityTotal: maturityInterest !== null ? principal + maturityInterest : null,
    };
  }, [meta.usesInterest, form.costBasis, form.annualInterestRate, form.termMonths, form.startDate]);

  const pnlPreview = useMemo(() => {
    if (!meta.usesCostBasis) return null;
    const current = numberOrNull(form.currentValue);
    const cost = numberOrNull(form.costBasis);
    if (current === null || cost === null || cost <= 0) return null;
    const diff = current - cost;
    const pct = (diff / cost) * 100;
    return { diff, pct };
  }, [meta.usesCostBasis, form.currentValue, form.costBasis]);

  const update = <K extends keyof FormState>(key: K, value: FormState[K]) => {
    if (key === 'currentValue') {
      setManualValueTouched(true);
    }
    if (key === 'assetType') {
      setLastQuote(null);
      setManualValueTouched(false);
    }

    setForm((previous) => {
      const next = { ...previous, [key]: value };
      const nextMeta = ASSET_TYPE_META[next.assetType];

      if (key === 'assetType' && nextMeta.unitSuggestion && !previous.unit) {
        next.unit = nextMeta.unitSuggestion;
      }

      // Đồng bộ 2 chiều cho nhóm có Đơn giá (Vàng, Cổ phiếu, CCQ, Crypto)
      if (nextMeta.usesUnitPricing) {
        const qty = numberOrNull(next.quantity);

        if (key === 'quantity') {
          const price = numberOrNull(next.unitPrice);
          const avgBuy = numberOrNull(next.avgBuyPrice);
          if (qty !== null && qty >= 0) {
            if (price !== null && price >= 0) {
              next.currentValue = String(Math.round(qty * price));
            }
            if (avgBuy !== null && avgBuy >= 0) {
              next.costBasis = String(Math.round(qty * avgBuy));
            }
          }
        } else if (key === 'unitPrice') {
          const price = numberOrNull(next.unitPrice);
          if (qty !== null && qty >= 0 && price !== null && price >= 0) {
            next.currentValue = String(Math.round(qty * price));
          }
        } else if (key === 'currentValue') {
          const cur = numberOrNull(next.currentValue);
          if (qty !== null && qty > 0 && cur !== null && cur >= 0) {
            next.unitPrice = round2(cur / qty);
          }
        } else if (key === 'avgBuyPrice') {
          const avgBuy = numberOrNull(next.avgBuyPrice);
          if (qty !== null && qty >= 0 && avgBuy !== null && avgBuy >= 0) {
            next.costBasis = String(Math.round(qty * avgBuy));
          }
        } else if (key === 'costBasis') {
          const cost = numberOrNull(next.costBasis);
          if (qty !== null && qty > 0 && cost !== null && cost >= 0) {
            next.avgBuyPrice = round2(cost / qty);
          }
        }
      }

      // Đồng bộ 2 chiều Ngày bắt đầu ↔ Kỳ hạn ↔ Ngày đáo hạn
      if ((key === 'startDate' || key === 'termMonths') && next.startDate && next.termMonths) {
        const months = Number(next.termMonths);
        if (Number.isInteger(months) && months > 0 && months <= 600) {
          const base = new Date(`${next.startDate}T00:00:00`);
          if (!Number.isNaN(base.getTime())) {
            base.setMonth(base.getMonth() + months);
            next.maturityDate = base.toISOString().slice(0, 10);
          }
        }
      } else if (key === 'maturityDate' && next.startDate && next.maturityDate && next.maturityDate >= next.startDate) {
        const start = new Date(`${next.startDate}T00:00:00`);
        const end = new Date(`${next.maturityDate}T00:00:00`);
        if (!Number.isNaN(start.getTime()) && !Number.isNaN(end.getTime())) {
          const months = Math.max(
            1,
            Math.round((end.getFullYear() - start.getFullYear()) * 12 + (end.getMonth() - start.getMonth()) + (end.getDate() - start.getDate()) / 30.4375)
          );
          next.termMonths = String(months);
        }
      }

      // Với Tiết kiệm / Trái phiếu: tự cập nhật giá trị hiện tại từ tiền gửi + lãi tạm tính nếu user chưa tự sửa
      if (
        !manualValueTouched &&
        nextMeta.usesInterest &&
        (key === 'costBasis' || key === 'annualInterestRate' || key === 'startDate' || key === 'termMonths' || key === 'maturityDate')
      ) {
        const principal = numberOrNull(next.costBasis);
        if (principal !== null && principal >= 0) {
          const rate = numberOrNull(next.annualInterestRate) ?? 0;
          let accrued = 0;
          if (rate > 0 && next.startDate) {
            const start = new Date(`${next.startDate}T00:00:00`);
            const now = new Date();
            if (!Number.isNaN(start.getTime()) && now > start) {
              const days = Math.floor((now.getTime() - start.getTime()) / 86_400_000);
              const term = numberOrNull(next.termMonths);
              const maxDays = term && term > 0 ? Math.round(term * 30.4375) : days;
              accrued = Math.round((principal * (rate / 100) * Math.min(days, maxDays)) / 365);
            }
          }
          next.currentValue = String(Math.round(principal + accrued));
        }
      }

      return next;
    });
  };

  const handleFetchMarketPrice = async () => {
    if (!meta.marketSource) return;
    const cleaned = form.symbol.trim().toUpperCase();
    if (!cleaned) {
      showToast(
        form.assetType === 'CRYPTO'
          ? 'Nhập mã crypto trước nha (VD: BTC, ETH, SOL)!'
          : 'Nhập mã cổ phiếu trước nha (VD: FPT, VCB, HPG)!',
        'error'
      );
      return;
    }

    setFetchingQuote(true);
    try {
      const response = await wealthService.market.getQuote(
        form.assetType as 'CRYPTO' | 'STOCK',
        cleaned
      );
      const quote: MarketQuote = response.data;
      setLastQuote(quote);

      setForm((previous) => {
        const unitPriceRounded = Math.round(quote.unitPriceVnd);
        const qty = numberOrNull(previous.quantity);
        const nextCurrent =
          qty !== null && qty > 0 ? String(Math.round(qty * quote.unitPriceVnd)) : previous.currentValue;
        const nextName = previous.name.trim()
          ? previous.name
          : form.assetType === 'CRYPTO'
            ? `${quote.symbol} (OKX)`
            : `Cổ phiếu ${quote.symbol}`;
        return {
          ...previous,
          symbol: quote.symbol,
          name: nextName,
          unit: previous.unit || meta.unitSuggestion,
          unitPrice: String(unitPriceRounded),
          currentValue: nextCurrent,
        };
      });

      showToast(
        `Đã lấy giá ${quote.symbol} từ ${quote.source}: ${formatCurrency(quote.unitPriceVnd)}`,
        'success'
      );
    } catch (error: any) {
      showToast(getErrorMessage(error), 'error');
    } finally {
      setFetchingQuote(false);
    }
  };

  const handleSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    if (dateRangeInvalid) {
      showToast('Ngày đáo hạn phải sau ngày bắt đầu nha!', 'error');
      return;
    }
    setSaving(true);

    const payload = {
      name: form.name.trim(),
      assetType: form.assetType,
      institution: stringOrNull(form.institution),
      symbol: meta.marketSource ? stringOrNull(form.symbol.toUpperCase()) : null,
      currentValue: numberOrNull(form.currentValue),
      costBasis: meta.usesCostBasis ? numberOrNull(form.costBasis) : null,
      quantity: meta.usesQuantity ? numberOrNull(form.quantity) : null,
      unit: meta.usesQuantity ? stringOrNull(form.unit) : null,
      unitPrice: meta.usesUnitPricing ? numberOrNull(form.unitPrice) : null,
      annualInterestRate: meta.usesInterest ? numberOrNull(form.annualInterestRate) : null,
      expectedReturnRate: meta.usesExpectedReturn ? numberOrNull(form.expectedReturnRate) : null,
      monthlyContribution: numberOrNull(form.monthlyContribution),
      liquidityLevel: form.liquidityLevel === '' ? null : form.liquidityLevel,
      termMonths: meta.usesInterest ? numberOrNull(form.termMonths) : null,
      startDate: meta.usesInterest ? stringOrNull(form.startDate) : null,
      maturityDate: meta.usesInterest ? stringOrNull(form.maturityDate) : null,
      autoRenew: meta.usesInterest ? form.autoRenew : false,
      notes: stringOrNull(form.notes),
    };

    try {
      if (asset) {
        await wealthService.updateAsset(asset.id, payload);
        showToast('Đã cập nhật tài sản!', 'success');
      } else {
        await wealthService.createAsset(payload);
        showToast('Đã thêm tài sản mới!', 'success');
      }
      onSaved();
    } catch (error: any) {
      showToast(getErrorMessage(error), 'error');
    } finally {
      setSaving(false);
    }
  };

  if (typeof document === 'undefined') return null;

  const currentValuePreview = formatVndPreview(form.currentValue);
  const costBasisPreview = formatVndPreview(form.costBasis);
  const unitPricePreview = formatVndPreview(form.unitPrice);
  const avgBuyPreview = formatVndPreview(form.avgBuyPrice);
  const unitDisplay = form.unit || meta.unitSuggestion || 'đơn vị';

  return createPortal(
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      transition={{ duration: 0.16 }}
      className="fixed inset-0 z-[450] flex items-end sm:items-center justify-center p-4 bg-ink/45"
      onClick={() => {
        if (!saving) onClose();
      }}
    >
      <motion.div
        role="dialog"
        aria-modal="true"
        aria-labelledby="asset-form-title"
        initial={{ opacity: 0, y: 12, scale: 0.98 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        exit={{ opacity: 0, y: 8, scale: 0.98 }}
        transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
        onClick={(event) => event.stopPropagation()}
        className="flex max-h-[92dvh] w-full max-w-2xl flex-col overflow-hidden rounded-card border border-rule bg-surface shadow-lift"
      >
        <div className="flex shrink-0 items-center justify-between border-b border-rule bg-paper-2/60 px-6 py-4">
          <h2 id="asset-form-title" className="font-display text-lg font-bold text-ink">
            {isEdit ? 'Sửa tài sản' : 'Thêm tài sản mới'}
          </h2>
          <button
            type="button"
            onClick={onClose}
            disabled={saving}
            aria-label="Đóng"
            className="flex h-9 w-9 items-center justify-center rounded-input text-muted transition-colors hover:bg-paper-3 hover:text-ink"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
          <div className="min-h-0 flex-1 space-y-5 overflow-y-auto p-6">
            <div>
              <span className={fieldLabel}>Loại tài sản</span>
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-3" role="radiogroup" aria-label="Loại tài sản">
                {ASSET_TYPES.map((type) => {
                  const typeMeta = ASSET_TYPE_META[type];
                  const selected = form.assetType === type;
                  return (
                    <button
                      key={type}
                      type="button"
                      role="radio"
                      aria-checked={selected}
                      onClick={() => update('assetType', type)}
                      className={cn(
                        'flex min-h-[44px] items-center gap-2 rounded-input border px-3 text-left text-sm font-medium transition-colors',
                        selected
                          ? 'border-accent bg-accent-soft/50 text-ink'
                          : 'border-rule text-ink-2 hover:bg-paper-2'
                      )}
                    >
                      <typeMeta.icon className="h-4 w-4 shrink-0 text-accent" aria-hidden="true" />
                      <span className="truncate">{typeMeta.label}</span>
                    </button>
                  );
                })}
              </div>
              <p className="mt-2 text-xs text-muted">{meta.hint}</p>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              {meta.marketSource && (
                <div className="sm:col-span-2">
                  <label htmlFor="asset-symbol" className={fieldLabel}>
                    {form.assetType === 'CRYPTO' ? 'Mã Crypto (lấy giá OKX)' : 'Mã cổ phiếu (lấy giá DNSE)'}
                  </label>
                  <div className="flex flex-col gap-2 sm:flex-row">
                    <input
                      id="asset-symbol"
                      type="text"
                      maxLength={20}
                      value={form.symbol}
                      onChange={(event) => update('symbol', event.target.value.toUpperCase())}
                      placeholder={meta.symbolPlaceholder}
                      className="ff-input font-outlier uppercase sm:flex-1"
                    />
                    <button
                      type="button"
                      disabled={fetchingQuote || !form.symbol.trim()}
                      onClick={handleFetchMarketPrice}
                      className="ff-btn-secondary shrink-0"
                    >
                      <RefreshCw
                        className={cn(
                          'h-4 w-4',
                          fetchingQuote && 'animate-spin motion-reduce:animate-none'
                        )}
                        aria-hidden="true"
                      />
                      <span>{fetchingQuote ? 'Đang lấy giá…' : `Lấy giá ${meta.marketSource}`}</span>
                    </button>
                  </div>
                  {lastQuote && (
                    <p className="mt-1.5 text-xs text-accent font-medium num">
                      Giá {lastQuote.symbol} ({lastQuote.source}): {formatCurrency(lastQuote.unitPriceVnd)}
                      {lastQuote.rawCurrency === 'USDT'
                        ? ` (${lastQuote.rawPrice} USDT × ${new Intl.NumberFormat('vi-VN').format(lastQuote.exchangeRateUsed)})`
                        : ''}
                    </p>
                  )}
                </div>
              )}

              <div className="sm:col-span-2">
                <label htmlFor="asset-name" className={fieldLabel}>Tên tài sản</label>
                <input
                  id="asset-name"
                  type="text"
                  required
                  maxLength={120}
                  value={form.name}
                  onChange={(event) => update('name', event.target.value)}
                  placeholder={meta.namePlaceholder}
                  className="ff-input"
                />
              </div>

              <div>
                <label htmlFor="asset-institution" className={fieldLabel}>Nơi lưu giữ (tùy chọn)</label>
                <input
                  id="asset-institution"
                  type="text"
                  maxLength={100}
                  value={form.institution}
                  onChange={(event) => update('institution', event.target.value)}
                  placeholder={meta.institutionPlaceholder}
                  className="ff-input"
                />
              </div>

              <div>
                <label htmlFor="asset-liquidity" className={fieldLabel}>Mức thanh khoản</label>
                <select
                  id="asset-liquidity"
                  value={form.liquidityLevel}
                  onChange={(event) => update('liquidityLevel', event.target.value as '' | LiquidityLevel)}
                  className="ff-input"
                >
                  <option value="">Mặc định theo loại tài sản</option>
                  {(Object.keys(LIQUIDITY_LABELS) as LiquidityLevel[]).map((level) => (
                    <option key={level} value={level}>{LIQUIDITY_LABELS[level]}</option>
                  ))}
                </select>
              </div>

              {meta.usesQuantity && (
                <>
                  <div>
                    <label htmlFor="asset-quantity" className={fieldLabel}>
                      {form.assetType === 'REAL_ESTATE' ? 'Diện tích / Quy mô (tùy chọn)' : 'Số lượng'}
                    </label>
                    <input
                      id="asset-quantity"
                      type="number"
                      inputMode="decimal"
                      min="0"
                      step="any"
                      value={form.quantity}
                      onChange={(event) => update('quantity', event.target.value)}
                      placeholder={
                        form.assetType === 'STOCK'
                          ? 'VD: 1000'
                          : form.assetType === 'CRYPTO'
                            ? 'VD: 0.05'
                            : form.assetType === 'REAL_ESTATE'
                              ? 'VD: 72'
                              : 'VD: 5'
                      }
                      className={numberInput}
                    />
                  </div>
                  <div>
                    <label htmlFor="asset-unit" className={fieldLabel}>Đơn vị</label>
                    <input
                      id="asset-unit"
                      type="text"
                      maxLength={20}
                      value={form.unit}
                      onChange={(event) => update('unit', event.target.value)}
                      placeholder={meta.unitSuggestion ? `VD: ${meta.unitSuggestion}` : 'VD: cái'}
                      className="ff-input"
                    />
                  </div>
                </>
              )}

              {meta.usesUnitPricing && (
                <>
                  <div>
                    <label htmlFor="asset-avg-buy" className={fieldLabel}>
                      Giá mua TB (VND / {unitDisplay})
                    </label>
                    <input
                      id="asset-avg-buy"
                      type="number"
                      inputMode="decimal"
                      min="0"
                      step="any"
                      value={form.avgBuyPrice}
                      onChange={(event) => update('avgBuyPrice', event.target.value)}
                      placeholder="Tự tính Giá vốn"
                      className={numberInput}
                    />
                    {avgBuyPreview && (
                      <p className="mt-1 text-xs text-muted num">{avgBuyPreview}</p>
                    )}
                  </div>
                  <div>
                    <label htmlFor="asset-unit-price" className={fieldLabel}>
                      Đơn giá hiện tại (VND / {unitDisplay})
                    </label>
                    <input
                      id="asset-unit-price"
                      type="number"
                      inputMode="decimal"
                      min="0"
                      step="any"
                      value={form.unitPrice}
                      onChange={(event) => update('unitPrice', event.target.value)}
                      placeholder={meta.marketSource ? `Lấy từ ${meta.marketSource} hoặc nhập` : 'VD: 8500000'}
                      className={numberInput}
                    />
                    {unitPricePreview && (
                      <p className="mt-1 text-xs text-muted num">{unitPricePreview}</p>
                    )}
                  </div>
                </>
              )}

              {meta.usesCostBasis && (
                <div>
                  <label htmlFor="asset-cost-basis" className={fieldLabel}>
                    {form.assetType === 'SAVINGS' || form.assetType === 'BOND'
                      ? 'Tiền gốc ban đầu (VND)'
                      : 'Tổng giá vốn (VND)'}
                  </label>
                  <input
                    id="asset-cost-basis"
                    type="number"
                    inputMode="decimal"
                    min="0"
                    step="any"
                    value={form.costBasis}
                    onChange={(event) => update('costBasis', event.target.value)}
                    placeholder={
                      meta.usesUnitPricing
                        ? 'Tự tính từ SL × Giá mua TB'
                        : isEdit
                          ? 'VD: 45000000'
                          : 'Bỏ trống nếu bằng giá trị hiện tại'
                    }
                    className={numberInput}
                  />
                  {costBasisPreview && (
                    <p className="mt-1 text-xs text-muted num">{costBasisPreview}</p>
                  )}
                </div>
              )}

              <div className={cn(!meta.usesCostBasis && 'sm:col-span-2')}>
                <label htmlFor="asset-current-value" className={fieldLabel}>
                  {form.assetType === 'CASH'
                    ? 'Số dư hiện tại (VND)'
                    : meta.usesUnitPricing
                      ? 'Tổng giá trị hiện tại (VND)'
                      : 'Giá trị hiện tại (VND)'}
                </label>
                <input
                  id="asset-current-value"
                  type="number"
                  inputMode="decimal"
                  required
                  min="0"
                  step="any"
                  value={form.currentValue}
                  onChange={(event) => update('currentValue', event.target.value)}
                  placeholder={meta.usesUnitPricing ? 'Tự tính từ SL × Đơn giá' : 'VD: 50000000'}
                  className={numberInput}
                />
                {currentValuePreview && (
                  <p className="mt-1 text-xs text-accent font-medium num">{currentValuePreview}</p>
                )}
              </div>

              {pnlPreview && (
                <div className="sm:col-span-2 flex flex-wrap items-center justify-between gap-2 rounded-input border border-rule bg-paper-2 px-3.5 py-2 text-xs">
                  <span className="text-muted">Lãi / Lỗ tạm tính so với giá vốn</span>
                  <span
                    className={cn(
                      'font-outlier font-semibold num',
                      pnlPreview.diff > 0
                        ? 'text-accent'
                        : pnlPreview.diff < 0
                          ? 'text-error-ink'
                          : 'text-ink-2'
                    )}
                  >
                    {pnlPreview.diff > 0 ? '+' : ''}
                    {formatCurrency(pnlPreview.diff)} ({formatSignedPercent(pnlPreview.pct)})
                  </span>
                </div>
              )}

              {meta.usesInterest && (
                <>
                  <div>
                    <label htmlFor="asset-interest" className={fieldLabel}>Lãi suất (%/năm)</label>
                    <input
                      id="asset-interest"
                      type="number"
                      inputMode="decimal"
                      min="0"
                      max="100"
                      step="any"
                      value={form.annualInterestRate}
                      onChange={(event) => update('annualInterestRate', event.target.value)}
                      placeholder="VD: 5.6"
                      className={numberInput}
                    />
                  </div>
                  <div>
                    <label htmlFor="asset-term" className={fieldLabel}>Kỳ hạn (tháng)</label>
                    <input
                      id="asset-term"
                      type="number"
                      inputMode="numeric"
                      min="0"
                      step="1"
                      value={form.termMonths}
                      onChange={(event) => update('termMonths', event.target.value)}
                      placeholder="VD: 12"
                      className={numberInput}
                    />
                  </div>
                  <div>
                    <label htmlFor="asset-start" className={fieldLabel}>Ngày bắt đầu</label>
                    <input
                      id="asset-start"
                      type="date"
                      value={form.startDate}
                      onChange={(event) => update('startDate', event.target.value)}
                      className="ff-input font-outlier num"
                    />
                  </div>
                  <div>
                    <label htmlFor="asset-maturity" className={fieldLabel}>Ngày đáo hạn</label>
                    <input
                      id="asset-maturity"
                      type="date"
                      value={form.maturityDate}
                      onChange={(event) => update('maturityDate', event.target.value)}
                      className="ff-input font-outlier num"
                    />
                    {dateRangeInvalid && (
                      <p className="mt-1 text-xs font-medium text-error-ink">
                        Ngày đáo hạn phải sau ngày bắt đầu.
                      </p>
                    )}
                  </div>
                  {savingsPreview && (
                    <div className="sm:col-span-2 rounded-input border border-rule bg-paper-2 px-3.5 py-2.5 text-xs text-ink-2 space-y-1">
                      {savingsPreview.accruedInterest > 0 && (
                        <p className="num">
                          Lãi tạm tính đến hôm nay:{' '}
                          <strong className="text-accent">+{formatCurrency(savingsPreview.accruedInterest)}</strong>
                          {' '}→ Giá trị ước tính: <strong className="text-ink">{formatCurrency(savingsPreview.estimatedCurrent)}</strong>
                        </p>
                      )}
                      {savingsPreview.maturityInterest !== null && savingsPreview.maturityTotal !== null && (
                        <p className="num">
                          Lãi dự kiến khi đáo hạn:{' '}
                          <strong className="text-accent">+{formatCurrency(savingsPreview.maturityInterest)}</strong>
                          {' '}→ Tổng nhận về: <strong className="text-ink">{formatCurrency(savingsPreview.maturityTotal)}</strong>
                        </p>
                      )}
                    </div>
                  )}
                  <label className="flex cursor-pointer items-center gap-3 text-sm text-ink-2 sm:col-span-2">
                    <input
                      type="checkbox"
                      checked={form.autoRenew}
                      onChange={(event) => update('autoRenew', event.target.checked)}
                      className="h-4 w-4 accent-accent"
                    />
                    <span>Tự động tái tục khi đáo hạn</span>
                  </label>
                </>
              )}

              {meta.usesExpectedReturn && (
                <div>
                  <label htmlFor="asset-expected-return" className={fieldLabel}>Tỷ suất kỳ vọng (%/năm)</label>
                  <input
                    id="asset-expected-return"
                    type="number"
                    inputMode="decimal"
                    min="-100"
                    step="any"
                    value={form.expectedReturnRate}
                    onChange={(event) => update('expectedReturnRate', event.target.value)}
                    placeholder="VD: 8"
                    className={numberInput}
                  />
                </div>
              )}

              <div>
                <label htmlFor="asset-contribution" className={fieldLabel}>Dự kiến góp thêm mỗi tháng (VND)</label>
                <input
                  id="asset-contribution"
                  type="number"
                  inputMode="decimal"
                  min="0"
                  step="any"
                  value={form.monthlyContribution}
                  onChange={(event) => update('monthlyContribution', event.target.value)}
                  placeholder="VD: 2000000"
                  className={numberInput}
                />
              </div>

              <div className="sm:col-span-2">
                <label htmlFor="asset-notes" className={fieldLabel}>Ghi chú (tùy chọn)</label>
                <textarea
                  id="asset-notes"
                  rows={2}
                  maxLength={500}
                  value={form.notes}
                  onChange={(event) => update('notes', event.target.value)}
                  placeholder="Thông tin cần nhớ về tài sản này"
                  className="ff-input resize-none"
                />
              </div>
            </div>
          </div>

          <div className="flex shrink-0 flex-col-reverse gap-3 border-t border-rule bg-paper-2/60 px-6 py-4 sm:flex-row sm:justify-end">
            <button type="button" onClick={onClose} disabled={saving} className="ff-btn-secondary w-full sm:w-auto">
              Hủy
            </button>
            <button type="submit" disabled={saving || dateRangeInvalid} className="ff-btn-primary w-full sm:w-auto">
              {saving && (
                <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />
              )}
              <span>{saving ? 'Đang lưu…' : isEdit ? 'Lưu thay đổi' : 'Thêm tài sản'}</span>
            </button>
          </div>
        </form>
      </motion.div>
    </motion.div>,
    document.body
  );
}

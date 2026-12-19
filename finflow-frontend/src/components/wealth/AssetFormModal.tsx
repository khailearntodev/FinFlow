'use client';

import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { motion } from 'framer-motion';
import { Loader2, X } from 'lucide-react';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn } from '@/lib/utils';
import {
  ASSET_TYPES,
  ASSET_TYPE_META,
  LIQUIDITY_LABELS,
  type AssetType,
  type LiquidityLevel,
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
  currentValue: string;
  costBasis: string;
  quantity: string;
  unit: string;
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

function buildInitialState(asset: WealthAsset | null): FormState {
  return {
    name: asset?.name ?? '',
    assetType: asset?.assetType ?? 'CASH',
    institution: text(asset?.institution),
    currentValue: text(asset?.currentValue),
    costBasis: text(asset?.costBasis),
    quantity: asset ? text(asset.quantity) : '',
    unit: text(asset?.unit),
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

const fieldLabel = 'block text-sm font-medium text-ink-2 mb-1.5';
const numberInput = 'ff-input font-outlier num placeholder:font-body';

export function AssetFormModal({ asset, onClose, onSaved }: AssetFormModalProps) {
  const { showToast } = useToast();
  const [form, setForm] = useState<FormState>(() => buildInitialState(asset));
  const [saving, setSaving] = useState(false);

  const isEdit = Boolean(asset);
  const meta = ASSET_TYPE_META[form.assetType];

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !saving) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [saving, onClose]);

  const update = <K extends keyof FormState>(key: K, value: FormState[K]) =>
    setForm((previous) => ({ ...previous, [key]: value }));

  const handleSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    setSaving(true);

    const payload = {
      name: form.name.trim(),
      assetType: form.assetType,
      institution: stringOrNull(form.institution),
      currentValue: numberOrNull(form.currentValue),
      costBasis: numberOrNull(form.costBasis),
      quantity: meta.usesQuantity ? numberOrNull(form.quantity) : null,
      unit: meta.usesQuantity ? stringOrNull(form.unit) : null,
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
              <div className="sm:col-span-2">
                <label htmlFor="asset-name" className={fieldLabel}>Tên tài sản</label>
                <input
                  id="asset-name"
                  type="text"
                  required
                  maxLength={120}
                  value={form.name}
                  onChange={(event) => update('name', event.target.value)}
                  placeholder="VD: Sổ tiết kiệm MB 12 tháng"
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
                  placeholder="VD: MB Bank, SJC, VPS"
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

              <div>
                <label htmlFor="asset-current-value" className={fieldLabel}>Giá trị hiện tại (VND)</label>
                <input
                  id="asset-current-value"
                  type="number"
                  inputMode="decimal"
                  required
                  min="0"
                  step="any"
                  value={form.currentValue}
                  onChange={(event) => update('currentValue', event.target.value)}
                  placeholder="VD: 50000000"
                  className={numberInput}
                />
              </div>

              <div>
                <label htmlFor="asset-cost-basis" className={fieldLabel}>
                  Giá vốn (VND){isEdit ? '' : ', bỏ trống nếu bằng giá trị hiện tại'}
                </label>
                <input
                  id="asset-cost-basis"
                  type="number"
                  inputMode="decimal"
                  min="0"
                  step="any"
                  value={form.costBasis}
                  onChange={(event) => update('costBasis', event.target.value)}
                  placeholder="VD: 45000000"
                  className={numberInput}
                />
              </div>

              {meta.usesQuantity && (
                <>
                  <div>
                    <label htmlFor="asset-quantity" className={fieldLabel}>Số lượng</label>
                    <input
                      id="asset-quantity"
                      type="number"
                      inputMode="decimal"
                      min="0"
                      step="any"
                      value={form.quantity}
                      onChange={(event) => update('quantity', event.target.value)}
                      placeholder="VD: 5"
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
                  </div>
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
            <button type="submit" disabled={saving} className="ff-btn-primary w-full sm:w-auto">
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

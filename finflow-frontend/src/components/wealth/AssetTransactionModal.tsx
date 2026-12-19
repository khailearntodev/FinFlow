'use client';

import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { motion } from 'framer-motion';
import { Loader2, X } from 'lucide-react';
import { useToast } from '@/contexts/ToastContext';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn } from '@/lib/utils';
import {
  formatWealthCurrency,
  type AssetTransactionType,
  type WealthAsset,
} from '@/lib/wealth';

interface AssetTransactionModalProps {
  asset: WealthAsset;
  onClose: () => void;
  onSaved: () => void;
}

type ActionType = Exclude<AssetTransactionType, 'INITIAL'>;

const ACTIONS: { type: ActionType; label: string; amountLabel: string; hint: string }[] = [
  {
    type: 'DEPOSIT',
    label: 'Nạp thêm',
    amountLabel: 'Số tiền nạp thêm (VND)',
    hint: 'Tăng cả giá vốn và giá trị hiện tại của tài sản.',
  },
  {
    type: 'WITHDRAW',
    label: 'Rút bớt',
    amountLabel: 'Số tiền rút (VND)',
    hint: 'Giảm giá trị tài sản, giá vốn giảm theo cùng tỷ lệ.',
  },
  {
    type: 'REVALUE',
    label: 'Cập nhật giá trị',
    amountLabel: 'Giá trị mới của tài sản (VND)',
    hint: 'Chỉ đổi giá trị thị trường, giữ nguyên giá vốn để tính lãi/lỗ.',
  },
  {
    type: 'INTEREST',
    label: 'Nhận lãi',
    amountLabel: 'Số tiền lãi nhận được (VND)',
    hint: 'Cộng thêm vào giá trị tài sản, không tính là vốn bỏ thêm.',
  },
];

const localToday = () => new Date().toLocaleDateString('en-CA');

export function AssetTransactionModal({ asset, onClose, onSaved }: AssetTransactionModalProps) {
  const { showToast } = useToast();
  const { isHidden } = usePrivacy();
  const [type, setType] = useState<ActionType>('DEPOSIT');
  const [amount, setAmount] = useState('');
  const [date, setDate] = useState(localToday());
  const [note, setNote] = useState('');
  const [saving, setSaving] = useState(false);

  const action = ACTIONS.find((item) => item.type === type) ?? ACTIONS[0];

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !saving) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [saving, onClose]);

  const handleSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    setSaving(true);
    try {
      await wealthService.recordTransaction(asset.id, {
        type,
        amount: Number(amount),
        transactionDate: date || null,
        note: note.trim() || null,
      });
      showToast('Đã ghi nhận biến động tài sản!', 'success');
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
        aria-labelledby="asset-tx-title"
        initial={{ opacity: 0, y: 12, scale: 0.98 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        exit={{ opacity: 0, y: 8, scale: 0.98 }}
        transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
        onClick={(event) => event.stopPropagation()}
        className="flex max-h-[92dvh] w-full max-w-md flex-col overflow-hidden rounded-card border border-rule bg-surface shadow-lift"
      >
        <div className="flex shrink-0 items-center justify-between border-b border-rule bg-paper-2/60 px-6 py-4">
          <div className="min-w-0">
            <h2 id="asset-tx-title" className="font-display text-lg font-bold text-ink">
              Ghi nhận biến động
            </h2>
            <p className="truncate text-xs text-muted">
              {asset.name} · hiện có{' '}
              <span className="font-outlier num">{formatWealthCurrency(asset.currentValue, isHidden)}</span>
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={saving}
            aria-label="Đóng"
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-input text-muted transition-colors hover:bg-paper-3 hover:text-ink"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
          <div className="min-h-0 flex-1 space-y-5 overflow-y-auto p-6">
            <div className="grid grid-cols-2 gap-2" role="radiogroup" aria-label="Loại thao tác">
              {ACTIONS.map((item) => {
                const selected = item.type === type;
                return (
                  <button
                    key={item.type}
                    type="button"
                    role="radio"
                    aria-checked={selected}
                    onClick={() => setType(item.type)}
                    className={cn(
                      'min-h-[44px] rounded-input border px-3 text-sm font-medium transition-colors',
                      selected
                        ? 'border-accent bg-accent-soft/50 text-ink'
                        : 'border-rule text-ink-2 hover:bg-paper-2'
                    )}
                  >
                    {item.label}
                  </button>
                );
              })}
            </div>
            <p className="text-xs text-muted">{action.hint}</p>

            <div>
              <label htmlFor="tx-amount" className="mb-1.5 block text-sm font-medium text-ink-2">
                {action.amountLabel}
              </label>
              <input
                id="tx-amount"
                type="number"
                inputMode="decimal"
                required
                min="0"
                step="any"
                value={amount}
                onChange={(event) => setAmount(event.target.value)}
                placeholder="VD: 2000000"
                className="ff-input font-outlier num placeholder:font-body"
              />
            </div>

            <div>
              <label htmlFor="tx-date" className="mb-1.5 block text-sm font-medium text-ink-2">Ngày giao dịch</label>
              <input
                id="tx-date"
                type="date"
                max={localToday()}
                value={date}
                onChange={(event) => setDate(event.target.value)}
                className="ff-input font-outlier num"
              />
            </div>

            <div>
              <label htmlFor="tx-note" className="mb-1.5 block text-sm font-medium text-ink-2">Ghi chú (tùy chọn)</label>
              <input
                id="tx-note"
                type="text"
                maxLength={500}
                value={note}
                onChange={(event) => setNote(event.target.value)}
                placeholder="VD: Góp tháng 12"
                className="ff-input"
              />
            </div>
          </div>

          <div className="flex shrink-0 flex-col-reverse gap-3 border-t border-rule bg-paper-2/60 px-6 py-4 sm:flex-row sm:justify-end">
            <button type="button" onClick={onClose} disabled={saving} className="ff-btn-secondary w-full sm:w-auto">
              Hủy
            </button>
            <button type="submit" disabled={saving || amount === ''} className="ff-btn-primary w-full sm:w-auto">
              {saving && (
                <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />
              )}
              <span>{saving ? 'Đang lưu…' : 'Ghi nhận'}</span>
            </button>
          </div>
        </form>
      </motion.div>
    </motion.div>,
    document.body
  );
}

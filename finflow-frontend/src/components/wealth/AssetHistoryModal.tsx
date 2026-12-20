'use client';

import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { motion } from 'framer-motion';
import { Loader2, X } from 'lucide-react';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn, formatDate } from '@/lib/utils';
import {
  TRANSACTION_LABELS,
  formatWealthCurrency,
  toNumber,
  type WealthAsset,
  type WealthTransaction,
} from '@/lib/wealth';

export function AssetHistoryModal({ asset, onClose }: { asset: WealthAsset; onClose: () => void }) {
  const { isHidden } = usePrivacy();
  const [items, setItems] = useState<WealthTransaction[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    wealthService
      .getTransactions(asset.id)
      .then((response) => {
        if (!cancelled) setItems(response.data);
      })
      .catch((err) => {
        if (!cancelled) setError(getErrorMessage(err));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [asset.id]);

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onClose]);

  if (typeof document === 'undefined') return null;

  return createPortal(
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      transition={{ duration: 0.16 }}
      className="fixed inset-0 z-[450] flex items-end sm:items-center justify-center p-4 bg-ink/45"
      onClick={onClose}
    >
      <motion.div
        role="dialog"
        aria-modal="true"
        aria-labelledby="asset-history-title"
        initial={{ opacity: 0, y: 12, scale: 0.98 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        exit={{ opacity: 0, y: 8, scale: 0.98 }}
        transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
        onClick={(event) => event.stopPropagation()}
        className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-card border border-rule bg-surface shadow-lift"
      >
        <div className="flex shrink-0 items-center justify-between border-b border-rule bg-paper-2/60 px-6 py-4">
          <div className="min-w-0">
            <h2 id="asset-history-title" className="font-display text-lg font-bold text-ink">
              Lịch sử biến động
            </h2>
            <p className="truncate text-xs text-muted">{asset.name}</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng"
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-input text-muted transition-colors hover:bg-paper-3 hover:text-ink"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <div className="min-h-0 flex-1 overflow-y-auto p-6">
          {loading && (
            <div className="flex justify-center py-8">
              <Loader2 className="h-6 w-6 animate-spin text-accent motion-reduce:animate-none" aria-hidden="true" />
            </div>
          )}
          {error && <p className="py-6 text-center text-sm text-error-ink">{error}</p>}
          {!loading && !error && items.length === 0 && (
            <p className="py-6 text-center text-sm text-muted">Chưa có biến động nào được ghi nhận.</p>
          )}
          {!loading && !error && items.length > 0 && (
            <ul className="divide-y divide-rule">
              {items.map((item) => {
                const delta = toNumber(item.amountDelta);
                return (
                  <li key={item.id} className="flex items-start justify-between gap-4 py-3">
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-ink">{TRANSACTION_LABELS[item.type]}</p>
                      <p className="text-xs text-muted">
                        <span className="font-outlier num">{formatDate(item.transactionDate)}</span>
                        {item.note ? ` · ${item.note}` : ''}
                      </p>
                    </div>
                    <div className="shrink-0 text-right">
                      <p
                        className={cn(
                          'font-outlier num text-sm font-medium',
                          delta > 0 ? 'text-success-ink' : delta < 0 ? 'text-error-ink' : 'text-ink'
                        )}
                      >
                        {delta > 0 ? '+' : ''}
                        {formatWealthCurrency(delta, isHidden)}
                      </p>
                      <p className="font-outlier num text-xs text-muted">
                        Còn {formatWealthCurrency(toNumber(item.valueAfter), isHidden)}
                      </p>
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      </motion.div>
    </motion.div>,
    document.body
  );
}

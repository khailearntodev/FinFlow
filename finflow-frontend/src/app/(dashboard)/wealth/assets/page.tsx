'use client';

import { useCallback, useEffect, useMemo, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import {
  Plus,
  Search,
  ArrowUpDown,
  History,
  Pencil,
  Archive,
  RotateCcw,
  Trash2,
  PiggyBank,
  AlertTriangle,
  Download,
  RefreshCw,
} from 'lucide-react';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn } from '@/lib/utils';
import {
  ASSET_TYPES,
  ASSET_TYPE_META,
  LIQUIDITY_LABELS,
  describeMaturity,
  formatSignedPercent,
  formatWealthCurrency,
  toNumber,
  type AssetType,
  type MarketSyncResult,
  type WealthAsset,
} from '@/lib/wealth';
import { PrivacyToggleButton } from '@/components/wealth/PrivacyToggleButton';
import { AssetFormModal } from '@/components/wealth/AssetFormModal';
import { AssetTransactionModal } from '@/components/wealth/AssetTransactionModal';
import { AssetHistoryModal } from '@/components/wealth/AssetHistoryModal';
import { LiabilitiesSection } from '@/components/wealth/LiabilitiesSection';
import { ConfirmModal } from '@/components/ConfirmModal';

type FilterType = 'ALL' | AssetType;

export default function WealthAssetsPage() {
  const { isHidden } = usePrivacy();
  const { showToast } = useToast();

  const [assets, setAssets] = useState<WealthAsset[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [selectedType, setSelectedType] = useState<FilterType>('ALL');
  const [activeTab, setActiveTab] = useState<'assets' | 'liabilities'>('assets');
  const [searchQuery, setSearchQuery] = useState('');
  const [showArchived, setShowArchived] = useState(false);

  const [editingAsset, setEditingAsset] = useState<WealthAsset | null>(null);
  const [showFormModal, setShowFormModal] = useState(false);
  const [txAsset, setTxAsset] = useState<WealthAsset | null>(null);
  const [historyAsset, setHistoryAsset] = useState<WealthAsset | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<{ asset: WealthAsset; permanent: boolean } | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [syncingPrices, setSyncingPrices] = useState(false);

  const hasSyncableAssets = useMemo(
    () =>
      assets.some(
        (asset) =>
          !asset.archived &&
          (asset.assetType === 'CRYPTO' || asset.assetType === 'STOCK') &&
          Boolean(asset.symbol) &&
          toNumber(asset.quantity) > 0
      ),
    [assets]
  );

  const handleSyncPrices = async () => {
    setSyncingPrices(true);
    try {
      const response = await wealthService.market.syncPrices();
      const result: MarketSyncResult = response.data;
      await loadAssets();
      if (result.updatedCount > 0) {
        showToast(
          `Đã cập nhật ${result.updatedCount} tài sản theo giá thị trường${
            result.failedCount > 0 ? ` (${result.failedCount} mã lỗi)` : ''
          }!`,
          'success'
        );
      } else if (result.failedCount > 0) {
        showToast(`Không thể đồng bộ ${result.failedCount} mã tài sản, bạn thử lại sau nha!`, 'error');
      } else {
        showToast('Giá thị trường hiện tại chưa thay đổi so với danh mục.', 'info');
      }
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSyncingPrices(false);
    }
  };

  const handleExportExcel = async () => {
    setExporting(true);
    try {
      const response = await wealthService.exportExcel();
      const blob = new Blob([response.data], {
        type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `FinFlow_TaiSanCaNhan_${new Date().toISOString().slice(0, 10).replace(/-/g, '')}.xlsx`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
      showToast('Đã xuất báo cáo Excel 3 sheet thành công!', 'success');
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setExporting(false);
    }
  };

  const loadAssets = useCallback(async () => {
    try {
      const response = await wealthService.listAssets({
        includeArchived: showArchived,
      });
      setAssets(response.data);
      setError(null);
    } catch (err: any) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [showArchived]);

  useEffect(() => {
    setLoading(true);
    loadAssets();
  }, [loadAssets]);

  const filteredAssets = useMemo(() => {
    const keyword = searchQuery.trim().toLowerCase();
    return assets.filter((asset) => {
      if (selectedType !== 'ALL' && asset.assetType !== selectedType) return false;
      if (!keyword) return true;
      const nameMatch = asset.name.toLowerCase().includes(keyword);
      const instMatch = (asset.institution ?? '').toLowerCase().includes(keyword);
      const symbolMatch = (asset.symbol ?? '').toLowerCase().includes(keyword);
      const typeMatch = ASSET_TYPE_META[asset.assetType].label.toLowerCase().includes(keyword);
      return nameMatch || instMatch || symbolMatch || typeMatch;
    });
  }, [assets, selectedType, searchQuery]);

  const activeTotal = useMemo(
    () =>
      filteredAssets
        .filter((asset) => !asset.archived)
        .reduce((sum, asset) => sum + toNumber(asset.currentValue), 0),
    [filteredAssets]
  );

  const handleSaved = () => {
    setShowFormModal(false);
    setEditingAsset(null);
    setTxAsset(null);
    loadAssets();
  };

  const handleRestore = async (asset: WealthAsset) => {
    try {
      await wealthService.restoreAsset(asset.id);
      showToast(`Đã khôi phục "${asset.name}"!`, 'success');
      loadAssets();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await wealthService.deleteAsset(deleteTarget.asset.id, deleteTarget.permanent);
      showToast(
        deleteTarget.permanent
          ? `Đã xóa vĩnh viễn "${deleteTarget.asset.name}".`
          : `Đã lưu trữ "${deleteTarget.asset.name}".`,
        'success'
      );
      setDeleteTarget(null);
      loadAssets();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setDeleting(false);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.18 }}
      className="space-y-6"
    >
      <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-ink sm:text-3xl">Danh mục tài sản</h1>
          <p className="mt-1 text-sm text-muted">
            Quản lý chi tiết từng khoản tiền mặt, tiết kiệm, vàng, cổ phiếu và ghi nhận biến động.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <PrivacyToggleButton />
          {hasSyncableAssets && (
            <button
              type="button"
              disabled={syncingPrices}
              onClick={handleSyncPrices}
              className="ff-btn-secondary"
            >
              <RefreshCw
                className={cn(
                  'h-4 w-4',
                  syncingPrices && 'animate-spin motion-reduce:animate-none'
                )}
                aria-hidden="true"
              />
              <span>{syncingPrices ? 'Đang đồng bộ…' : 'Đồng bộ giá'}</span>
            </button>
          )}
          <button
            type="button"
            disabled={exporting || assets.length === 0}
            onClick={handleExportExcel}
            className="ff-btn-secondary"
          >
            <Download className="h-4 w-4" aria-hidden="true" />
            <span>{exporting ? 'Đang xuất…' : 'Xuất Excel'}</span>
          </button>
          <button
            type="button"
            onClick={() => {
              setEditingAsset(null);
              setShowFormModal(true);
            }}
            className="ff-btn-primary"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            <span>Thêm tài sản</span>
          </button>
        </div>
      </header>

      {/* Assets vs Liabilities Tab Switcher */}
      <div className="flex flex-wrap gap-2 border-b border-rule pb-3" role="tablist">
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'assets'}
          onClick={() => setActiveTab('assets')}
          className={cn(
            'min-h-[40px] rounded-input px-4 text-sm font-semibold transition-colors',
            activeTab === 'assets'
              ? 'bg-accent text-accent-ink'
              : 'bg-paper-2 text-ink-2 hover:bg-paper-3'
          )}
        >
          Tài sản của tôi ({assets.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'liabilities'}
          onClick={() => setActiveTab('liabilities')}
          className={cn(
            'min-h-[40px] rounded-input px-4 text-sm font-semibold transition-colors',
            activeTab === 'liabilities'
              ? 'bg-accent text-accent-ink'
              : 'bg-paper-2 text-ink-2 hover:bg-paper-3'
          )}
        >
          Khoản nợ cá nhân
        </button>
      </div>

      {activeTab === 'liabilities' ? (
        <LiabilitiesSection />
      ) : (
      <>
      {/* Filter & Search Bar */}
      <section className="ff-surface p-4 sm:p-5 space-y-4">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="relative flex-1 max-w-md">
            <Search
              className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-muted"
              aria-hidden="true"
            />
            <input
              type="search"
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              placeholder="Tìm theo tên tài sản, ngân hàng, sàn…"
              aria-label="Tìm kiếm tài sản"
              className="ff-input pl-10"
            />
          </div>

          <div className="flex flex-wrap items-center justify-between gap-4 sm:justify-end">
            <label className="flex cursor-pointer items-center gap-2 text-sm text-ink-2">
              <input
                type="checkbox"
                checked={showArchived}
                onChange={(event) => setShowArchived(event.target.checked)}
                className="h-4 w-4 accent-accent"
              />
              <span>Hiện mục đã lưu trữ</span>
            </label>
            <div className="text-right">
              <p className="text-xs text-muted">Tổng đang lọc</p>
              <p className="font-outlier num text-sm font-semibold text-ink">
                {formatWealthCurrency(activeTotal, isHidden)}
              </p>
            </div>
          </div>
        </div>

        <div className="flex flex-wrap gap-2" role="tablist" aria-label="Lọc theo loại tài sản">
          <button
            type="button"
            role="tab"
            aria-selected={selectedType === 'ALL'}
            onClick={() => setSelectedType('ALL')}
            className={cn(
              'min-h-[36px] rounded-pill px-3.5 text-xs font-semibold transition-colors',
              selectedType === 'ALL'
                ? 'bg-accent text-accent-ink'
                : 'bg-paper-2 text-ink-2 hover:bg-paper-3'
            )}
          >
            Tất cả ({assets.length})
          </button>
          {ASSET_TYPES.map((type) => {
            const count = assets.filter((item) => item.assetType === type).length;
            if (count === 0 && selectedType !== type) return null;
            const selected = selectedType === type;
            return (
              <button
                key={type}
                type="button"
                role="tab"
                aria-selected={selected}
                onClick={() => setSelectedType(type)}
                className={cn(
                  'min-h-[36px] rounded-pill px-3.5 text-xs font-semibold transition-colors',
                  selected
                    ? 'bg-accent text-accent-ink'
                    : 'bg-paper-2 text-ink-2 hover:bg-paper-3'
                )}
              >
                {ASSET_TYPE_META[type].label} ({count})
              </button>
            );
          })}
        </div>
      </section>

      {loading ? (
        <div className="space-y-3" aria-busy="true" aria-label="Đang tải danh mục tài sản">
          {[1, 2, 3].map((item) => (
            <div key={item} className="ff-surface h-28 animate-pulse motion-reduce:animate-none" />
          ))}
        </div>
      ) : error ? (
        <section className="ff-surface p-10 text-center">
          <div className="mx-auto mb-3 flex h-11 w-11 items-center justify-center rounded-input bg-error-soft text-error">
            <AlertTriangle className="h-5 w-5" aria-hidden="true" />
          </div>
          <p className="text-sm font-medium text-ink">{error}</p>
          <button
            type="button"
            onClick={() => {
              setLoading(true);
              loadAssets();
            }}
            className="ff-btn-primary mt-4"
          >
            Thử lại
          </button>
        </section>
      ) : filteredAssets.length === 0 ? (
        <section className="ff-surface p-10 text-center sm:p-14">
          <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-input bg-accent-soft text-accent">
            <PiggyBank className="h-6 w-6" aria-hidden="true" />
          </div>
          <h2 className="font-display text-lg font-bold text-ink">
            {assets.length === 0 ? 'Chưa có tài sản nào' : 'Không tìm thấy tài sản phù hợp'}
          </h2>
          <p className="mx-auto mt-1.5 max-w-[42ch] text-sm text-muted">
            {assets.length === 0
              ? 'Bắt đầu bằng cách thêm khoản tiền mặt, sổ tiết kiệm, vàng hoặc cổ phiếu đầu tiên của bạn.'
              : 'Thử xóa từ khóa tìm kiếm hoặc chuyển bộ lọc về Tất cả.'}
          </p>
          {assets.length === 0 && (
            <button
              type="button"
              onClick={() => {
                setEditingAsset(null);
                setShowFormModal(true);
              }}
              className="ff-btn-primary mt-5"
            >
              <Plus className="h-4 w-4" aria-hidden="true" />
              <span>Thêm tài sản đầu tiên</span>
            </button>
          )}
        </section>
      ) : (
        <div className="space-y-3">
          {filteredAssets.map((asset) => {
            const meta = ASSET_TYPE_META[asset.assetType];
            const pl = toNumber(asset.profitLoss);
            const plPercent = toNumber(asset.profitLossPercent);
            const maturity = describeMaturity(asset.daysToMaturity);

            return (
              <article
                key={asset.id}
                className={cn(
                  'ff-surface shadow-card p-5 transition-colors',
                  asset.archived && 'opacity-70 bg-paper-2/50'
                )}
              >
                <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
                  <div className="flex min-w-0 items-start gap-3.5">
                    <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-input bg-accent-soft text-accent">
                      <meta.icon className="h-5 w-5" aria-hidden="true" />
                    </span>
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="truncate font-display text-base font-bold text-ink">{asset.name}</h2>
                        {asset.symbol && (
                          <span className="rounded-pill bg-accent-soft px-2.5 py-0.5 font-outlier text-xs font-semibold text-accent">
                            {asset.symbol}
                          </span>
                        )}
                        <span className="rounded-pill bg-paper-2 px-2.5 py-0.5 text-xs font-medium text-ink-2">
                          {meta.label}
                        </span>
                        {asset.archived && (
                          <span className="rounded-pill bg-paper-3 px-2.5 py-0.5 text-xs font-semibold text-muted">
                            Đã lưu trữ
                          </span>
                        )}
                        {maturity && (
                          <span
                            className={cn(
                              'rounded-pill px-2.5 py-0.5 text-xs font-semibold',
                              maturity.tone === 'error'
                                ? 'bg-error-soft text-error-ink'
                                : maturity.tone === 'warning'
                                  ? 'bg-warning-soft text-warning-ink'
                                  : 'bg-paper-2 text-muted'
                            )}
                          >
                            {maturity.label}
                          </span>
                        )}
                      </div>

                      <p className="mt-1 text-xs text-muted">
                        {[
                          asset.institution,
                          LIQUIDITY_LABELS[asset.liquidityLevel],
                          asset.annualInterestRate !== null ? `Lãi suất ${asset.annualInterestRate}%/năm` : null,
                          meta.usesQuantity && asset.quantity
                            ? `${asset.quantity}${asset.unit ? ` ${asset.unit}` : ''}`
                            : null,
                        ]
                          .filter(Boolean)
                          .join(' · ')}
                      </p>
                      {asset.notes && <p className="mt-1.5 text-xs text-ink-2">{asset.notes}</p>}
                    </div>
                  </div>

                  <div className="flex flex-col gap-3 border-t border-rule pt-3 sm:flex-row sm:items-center sm:justify-between lg:border-t-0 lg:pt-0 lg:gap-6">
                    <div className="text-left sm:text-right">
                      <p className="font-outlier num text-lg font-semibold text-ink">
                        {formatWealthCurrency(toNumber(asset.currentValue), isHidden)}
                      </p>
                      <p className="text-xs text-muted">
                        Vốn:{' '}
                        <span className="font-outlier num">
                          {formatWealthCurrency(toNumber(asset.costBasis), isHidden)}
                        </span>{' '}
                        ·{' '}
                        <span
                          className={cn(
                            'font-outlier num font-medium',
                            pl > 0 ? 'text-success-ink' : pl < 0 ? 'text-error-ink' : 'text-muted'
                          )}
                        >
                          {formatSignedPercent(plPercent)}
                        </span>
                      </p>
                    </div>

                    <div className="flex flex-wrap items-center gap-2">
                      {!asset.archived ? (
                        <>
                          <button
                            type="button"
                            onClick={() => setTxAsset(asset)}
                            className="ff-btn-secondary min-h-[38px] px-3 text-xs"
                          >
                            <ArrowUpDown className="h-3.5 w-3.5" aria-hidden="true" />
                            <span>Biến động</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => setHistoryAsset(asset)}
                            aria-label={`Xem lịch sử ${asset.name}`}
                            className="flex h-9 w-9 items-center justify-center rounded-input border border-rule text-muted transition-colors hover:bg-paper-2 hover:text-ink"
                          >
                            <History className="h-4 w-4" aria-hidden="true" />
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setEditingAsset(asset);
                              setShowFormModal(true);
                            }}
                            aria-label={`Sửa ${asset.name}`}
                            className="flex h-9 w-9 items-center justify-center rounded-input border border-rule text-muted transition-colors hover:bg-paper-2 hover:text-ink"
                          >
                            <Pencil className="h-4 w-4" aria-hidden="true" />
                          </button>
                          <button
                            type="button"
                            onClick={() => setDeleteTarget({ asset, permanent: false })}
                            aria-label={`Lưu trữ ${asset.name}`}
                            className="flex h-9 w-9 items-center justify-center rounded-input border border-rule text-muted transition-colors hover:bg-warning-soft hover:text-warning-ink"
                          >
                            <Archive className="h-4 w-4" aria-hidden="true" />
                          </button>
                        </>
                      ) : (
                        <>
                          <button
                            type="button"
                            onClick={() => handleRestore(asset)}
                            className="ff-btn-secondary min-h-[38px] px-3 text-xs"
                          >
                            <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
                            <span>Khôi phục</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => setDeleteTarget({ asset, permanent: true })}
                            aria-label={`Xóa vĩnh viễn ${asset.name}`}
                            className="flex h-9 w-9 items-center justify-center rounded-input border border-error text-error-ink transition-colors hover:bg-error hover:text-accent-ink"
                          >
                            <Trash2 className="h-4 w-4" aria-hidden="true" />
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}
      </>
      )}

      <AnimatePresence>
        {showFormModal && (
          <AssetFormModal
            asset={editingAsset}
            onClose={() => {
              setShowFormModal(false);
              setEditingAsset(null);
            }}
            onSaved={handleSaved}
          />
        )}
      </AnimatePresence>

      <AnimatePresence>
        {txAsset && (
          <AssetTransactionModal
            asset={txAsset}
            onClose={() => setTxAsset(null)}
            onSaved={handleSaved}
          />
        )}
      </AnimatePresence>

      <AnimatePresence>
        {historyAsset && (
          <AssetHistoryModal asset={historyAsset} onClose={() => setHistoryAsset(null)} />
        )}
      </AnimatePresence>

      <ConfirmModal
        isOpen={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleConfirmDelete}
        isLoading={deleting}
        type={deleteTarget?.permanent ? 'danger' : 'warning'}
        title={deleteTarget?.permanent ? 'Xóa vĩnh viễn tài sản' : 'Lưu trữ tài sản'}
        message={
          deleteTarget?.permanent
            ? `Bạn có chắc muốn xóa vĩnh viễn "${deleteTarget.asset.name}" cùng toàn bộ lịch sử biến động? Thao tác này không thể hoàn tác.`
            : `Lưu trữ "${deleteTarget?.asset.name}" sẽ ẩn tài sản khỏi tổng tài sản ròng hiện tại. Bạn vẫn có thể khôi phục bất kỳ lúc nào.`
        }
        confirmText={deleteTarget?.permanent ? 'Xóa vĩnh viễn' : 'Lưu trữ'}
      />
    </motion.div>
  );
}

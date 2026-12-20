import {
  Banknote,
  PiggyBank,
  Coins,
  LineChart,
  Layers,
  FileText,
  Building2,
  Bitcoin,
  CircleDashed,
  type LucideIcon,
} from 'lucide-react';
import { formatCurrency } from '@/lib/utils';

export type AssetType =
  | 'CASH'
  | 'SAVINGS'
  | 'GOLD'
  | 'BOND'
  | 'STOCK'
  | 'MUTUAL_FUND'
  | 'REAL_ESTATE'
  | 'CRYPTO'
  | 'OTHER';

export type AllocationGroup = 'DEFENSIVE' | 'INCOME_HEDGE' | 'GROWTH' | 'ALTERNATIVE';
export type LiquidityLevel = 'HIGH' | 'MEDIUM' | 'LOW';
export type AssetTransactionType = 'INITIAL' | 'DEPOSIT' | 'WITHDRAW' | 'REVALUE' | 'INTEREST';

export interface WealthAsset {
  id: string;
  name: string;
  assetType: AssetType;
  allocationGroup: AllocationGroup;
  institution: string | null;
  symbol: string | null;
  quantity: number;
  unit: string | null;
  unitPrice: number | null;
  priceUpdatedAt: string | null;
  costBasis: number;
  currentValue: number;
  profitLoss: number;
  profitLossPercent: number;
  annualInterestRate: number | null;
  expectedReturnRate: number | null;
  monthlyContribution: number | null;
  liquidityLevel: LiquidityLevel;
  termMonths: number | null;
  startDate: string | null;
  maturityDate: string | null;
  daysToMaturity: number | null;
  autoRenew: boolean;
  notes: string | null;
  archived: boolean;
}

export interface WealthTransaction {
  id: string;
  assetId: string;
  type: AssetTransactionType;
  amountDelta: number;
  valueAfter: number;
  transactionDate: string;
  note: string | null;
}

export interface AllocationSlice {
  key: string;
  value: number;
  percent: number;
  count: number;
}

export interface NetWorthPoint {
  year: number;
  month: number;
  totalAssets: number;
  totalLiabilities: number;
  netWorth: number;
}

export interface WealthOverview {
  totalAssets: number;
  totalCostBasis: number;
  profitLoss: number;
  profitLossPercent: number;
  totalLiabilities: number;
  netWorth: number;
  assetCount: number;
  byType: AllocationSlice[];
  byGroup: AllocationSlice[];
  history: NetWorthPoint[];
  topAssets: WealthAsset[];
  upcomingMaturities?: WealthAsset[];
}

export interface MarketQuote {
  symbol: string;
  assetType: AssetType;
  unitPriceVnd: number;
  rawPrice: number;
  rawCurrency: string;
  exchangeRateUsed: number;
  source: string;
  fetchedAt: string;
}

export interface MarketSyncResult {
  updatedCount: number;
  unchangedCount: number;
  failedCount: number;
  syncedAt: string;
  items: Array<{
    assetId: string;
    name: string;
    symbol: string;
    assetType: AssetType;
    status: 'UPDATED' | 'UNCHANGED' | 'FAILED';
    previousValue: number;
    newValue: number;
    unitPriceVnd: number | null;
    source: string | null;
    message: string;
  }>;
}

export interface AssetTypeMeta {
  label: string;
  hint: string;
  icon: LucideIcon;
  /** Lớp nền theo token Dose, dùng cho biểu đồ và chấm màu. */
  swatch: string;
  usesCostBasis: boolean;
  usesQuantity: boolean;
  usesUnitPricing: boolean;
  marketSource: 'OKX' | 'DNSE' | null;
  symbolPlaceholder: string;
  usesInterest: boolean;
  usesExpectedReturn: boolean;
  unitSuggestion: string;
  namePlaceholder: string;
  institutionPlaceholder: string;
}

export const ASSET_TYPE_META: Record<AssetType, AssetTypeMeta> = {
  CASH: {
    label: 'Tiền mặt',
    hint: 'Tiền trong ví, tài khoản thanh toán, ví điện tử.',
    icon: Banknote,
    swatch: 'bg-accent',
    usesCostBasis: false,
    usesQuantity: false,
    usesUnitPricing: false,
    marketSource: null,
    symbolPlaceholder: '',
    usesInterest: false,
    usesExpectedReturn: false,
    unitSuggestion: 'VND',
    namePlaceholder: 'VD: Tài khoản thanh toán MB, Ví tiền mặt',
    institutionPlaceholder: 'VD: MB Bank, MoMo, Tiền mặt tại nhà',
  },
  SAVINGS: {
    label: 'Tiết kiệm ngân hàng',
    hint: 'Sổ tiết kiệm có kỳ hạn hoặc không kỳ hạn. Tự tính lãi dự kiến theo kỳ hạn.',
    icon: PiggyBank,
    swatch: 'bg-accent-deep',
    usesCostBasis: true,
    usesQuantity: false,
    usesUnitPricing: false,
    marketSource: null,
    symbolPlaceholder: '',
    usesInterest: true,
    usesExpectedReturn: false,
    unitSuggestion: 'VND',
    namePlaceholder: 'VD: Sổ tiết kiệm MB 12 tháng',
    institutionPlaceholder: 'VD: MB Bank, Vietcombank, Techcombank',
  },
  GOLD: {
    label: 'Vàng',
    hint: 'Vàng miếng, vàng nhẫn. Nhập số lượng và đơn giá để tự tính tổng giá trị.',
    icon: Coins,
    swatch: 'bg-warning',
    usesCostBasis: true,
    usesQuantity: true,
    usesUnitPricing: true,
    marketSource: null,
    symbolPlaceholder: '',
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'chỉ',
    namePlaceholder: 'VD: Vàng nhẫn 9999, Vàng miếng SJC',
    institutionPlaceholder: 'VD: SJC, PNJ, Bảo Tín Minh Châu',
  },
  BOND: {
    label: 'Trái phiếu',
    hint: 'Trái phiếu doanh nghiệp hoặc chính phủ. Tự tính lãi dự kiến theo kỳ hạn.',
    icon: FileText,
    swatch: 'bg-info',
    usesCostBasis: true,
    usesQuantity: false,
    usesUnitPricing: false,
    marketSource: null,
    symbolPlaceholder: '',
    usesInterest: true,
    usesExpectedReturn: false,
    unitSuggestion: 'VND',
    namePlaceholder: 'VD: Trái phiếu doanh nghiệp kỳ hạn 24T',
    institutionPlaceholder: 'VD: TCBS, SSI, VNDirect',
  },
  STOCK: {
    label: 'Cổ phiếu',
    hint: 'Cổ phiếu Việt Nam hỗ trợ lấy giá tự động từ DNSE OpenAPI (chỉ đọc).',
    icon: LineChart,
    swatch: 'bg-ink-2',
    usesCostBasis: true,
    usesQuantity: true,
    usesUnitPricing: true,
    marketSource: 'DNSE',
    symbolPlaceholder: 'VD: FPT, VCB, HPG',
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'cổ phiếu',
    namePlaceholder: 'VD: Cổ phiếu FPT, Danh mục VN30',
    institutionPlaceholder: 'VD: DNSE, SSI, VPS, TCBS',
  },
  MUTUAL_FUND: {
    label: 'Chứng chỉ quỹ',
    hint: 'Quỹ mở, quỹ ETF. Nhập số lượng CCQ và NAV hiện tại để tự tính giá trị.',
    icon: Layers,
    swatch: 'bg-success',
    usesCostBasis: true,
    usesQuantity: true,
    usesUnitPricing: true,
    marketSource: null,
    symbolPlaceholder: '',
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'CCQ',
    namePlaceholder: 'VD: Quỹ mở DCDS, ETF E1VFVN30',
    institutionPlaceholder: 'VD: Fmarket, Dragon Capital, VinaCapital',
  },
  REAL_ESTATE: {
    label: 'Bất động sản',
    hint: 'Nhà, đất, căn hộ cho thuê hoặc để ở.',
    icon: Building2,
    swatch: 'bg-ink',
    usesCostBasis: true,
    usesQuantity: true,
    usesUnitPricing: false,
    marketSource: null,
    symbolPlaceholder: '',
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'm²',
    namePlaceholder: 'VD: Căn hộ 2PN Quận 9, Đất nền',
    institutionPlaceholder: 'VD: TP.HCM, Hà Nội, Bình Dương',
  },
  CRYPTO: {
    label: 'Tiền mã hóa',
    hint: 'Hỗ trợ lấy giá thị trường trực tiếp từ OKX (chỉ đọc) quy đổi sang VND.',
    icon: Bitcoin,
    swatch: 'bg-warning-ink',
    usesCostBasis: true,
    usesQuantity: true,
    usesUnitPricing: true,
    marketSource: 'OKX',
    symbolPlaceholder: 'VD: BTC, ETH, SOL',
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'coin',
    namePlaceholder: 'VD: Bitcoin (BTC), Ethereum (ETH)',
    institutionPlaceholder: 'VD: OKX, Binance, Ví lạnh Ledger',
  },
  OTHER: {
    label: 'Khác',
    hint: 'Những tài sản không thuộc các nhóm trên.',
    icon: CircleDashed,
    swatch: 'bg-muted',
    usesCostBasis: true,
    usesQuantity: false,
    usesUnitPricing: false,
    marketSource: null,
    symbolPlaceholder: '',
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: '',
    namePlaceholder: 'VD: Bảo hiểm tích lũy, Góp vốn kinh doanh',
    institutionPlaceholder: 'VD: Tên tổ chức hoặc nơi quản lý',
  },
};

export const ASSET_TYPES = Object.keys(ASSET_TYPE_META) as AssetType[];

export const GROUP_LABELS: Record<AllocationGroup, string> = {
  DEFENSIVE: 'Phòng thủ',
  INCOME_HEDGE: 'Thu nhập & trú ẩn',
  GROWTH: 'Tăng trưởng',
  ALTERNATIVE: 'Thay thế',
};

export const LIQUIDITY_LABELS: Record<LiquidityLevel, string> = {
  HIGH: 'Thanh khoản cao',
  MEDIUM: 'Thanh khoản vừa',
  LOW: 'Thanh khoản thấp',
};

export const TRANSACTION_LABELS: Record<AssetTransactionType, string> = {
  INITIAL: 'Khởi tạo',
  DEPOSIT: 'Nạp thêm',
  WITHDRAW: 'Rút bớt',
  REVALUE: 'Cập nhật giá trị',
  INTEREST: 'Nhận lãi',
};

export const HIDDEN_AMOUNT = '•••.••• ₫';

export function toNumber(value: unknown): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : 0;
}

export function formatWealthCurrency(amount: number, hidden: boolean): string {
  return hidden ? HIDDEN_AMOUNT : formatCurrency(amount);
}

export function formatSignedPercent(value: number): string {
  const formatted = new Intl.NumberFormat('vi-VN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(Math.abs(value));
  if (value > 0) return `+${formatted}%`;
  if (value < 0) return `-${formatted}%`;
  return `${formatted}%`;
}

export function formatPercent(value: number): string {
  return `${new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 }).format(value)}%`;
}

/** Rút gọn số tiền cho nhãn biểu đồ: 1,2 tỷ / 350 tr / 80 k. */
export function formatCompactVnd(amount: number): string {
  const abs = Math.abs(amount);
  const sign = amount < 0 ? '-' : '';
  const fmt = (n: number) => new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 }).format(n);
  if (abs >= 1_000_000_000) return `${sign}${fmt(abs / 1_000_000_000)} tỷ`;
  if (abs >= 1_000_000) return `${sign}${fmt(abs / 1_000_000)} tr`;
  if (abs >= 1_000) return `${sign}${fmt(abs / 1_000)} k`;
  return `${sign}${fmt(abs)}`;
}

export function describeMaturity(daysToMaturity: number | null): { label: string; tone: 'warning' | 'error' | 'muted' } | null {
  if (daysToMaturity === null) return null;
  if (daysToMaturity < 0) return { label: `Đã quá hạn ${Math.abs(daysToMaturity)} ngày`, tone: 'error' };
  if (daysToMaturity === 0) return { label: 'Đáo hạn hôm nay', tone: 'warning' };
  if (daysToMaturity <= 7) return { label: `Đáo hạn sau ${daysToMaturity} ngày`, tone: 'warning' };
  return { label: `Còn ${daysToMaturity} ngày đáo hạn`, tone: 'muted' };
}

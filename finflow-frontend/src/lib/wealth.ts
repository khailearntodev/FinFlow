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
  quantity: number;
  unit: string | null;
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

export interface AssetTypeMeta {
  label: string;
  hint: string;
  icon: LucideIcon;
  /** Lớp nền theo token Dose, dùng cho biểu đồ và chấm màu. */
  swatch: string;
  usesQuantity: boolean;
  usesInterest: boolean;
  usesExpectedReturn: boolean;
  unitSuggestion: string;
}

export const ASSET_TYPE_META: Record<AssetType, AssetTypeMeta> = {
  CASH: {
    label: 'Tiền mặt',
    hint: 'Tiền trong ví, tài khoản thanh toán, ví điện tử.',
    icon: Banknote,
    swatch: 'bg-accent',
    usesQuantity: false,
    usesInterest: false,
    usesExpectedReturn: false,
    unitSuggestion: 'VND',
  },
  SAVINGS: {
    label: 'Tiết kiệm ngân hàng',
    hint: 'Sổ tiết kiệm có kỳ hạn hoặc không kỳ hạn.',
    icon: PiggyBank,
    swatch: 'bg-accent-deep',
    usesQuantity: false,
    usesInterest: true,
    usesExpectedReturn: false,
    unitSuggestion: 'VND',
  },
  GOLD: {
    label: 'Vàng',
    hint: 'Vàng miếng, vàng nhẫn, vàng trang sức.',
    icon: Coins,
    swatch: 'bg-warning',
    usesQuantity: true,
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'chỉ',
  },
  BOND: {
    label: 'Trái phiếu',
    hint: 'Trái phiếu doanh nghiệp hoặc chính phủ.',
    icon: FileText,
    swatch: 'bg-info',
    usesQuantity: true,
    usesInterest: true,
    usesExpectedReturn: false,
    unitSuggestion: 'trái phiếu',
  },
  STOCK: {
    label: 'Cổ phiếu',
    hint: 'Cổ phiếu niêm yết hoặc chưa niêm yết.',
    icon: LineChart,
    swatch: 'bg-ink-2',
    usesQuantity: true,
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'cổ phiếu',
  },
  MUTUAL_FUND: {
    label: 'Chứng chỉ quỹ',
    hint: 'Quỹ mở, quỹ ETF.',
    icon: Layers,
    swatch: 'bg-success',
    usesQuantity: true,
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'CCQ',
  },
  REAL_ESTATE: {
    label: 'Bất động sản',
    hint: 'Nhà, đất, căn hộ cho thuê hoặc để ở.',
    icon: Building2,
    swatch: 'bg-ink',
    usesQuantity: true,
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'm²',
  },
  CRYPTO: {
    label: 'Tiền mã hóa',
    hint: 'Bitcoin, Ethereum và các loại tiền mã hóa khác.',
    icon: Bitcoin,
    swatch: 'bg-warning-ink',
    usesQuantity: true,
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: 'coin',
  },
  OTHER: {
    label: 'Khác',
    hint: 'Những tài sản không thuộc các nhóm trên.',
    icon: CircleDashed,
    swatch: 'bg-muted',
    usesQuantity: false,
    usesInterest: false,
    usesExpectedReturn: true,
    unitSuggestion: '',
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

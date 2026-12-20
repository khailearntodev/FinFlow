import {
  LayoutDashboard,
  Receipt,
  Users,
  CreditCard,
  History,
  PiggyBank,
  Landmark,
  Wallet,
  Compass,
  ShieldCheck,
  TrendingUp,
  Target,
  type LucideIcon,
} from 'lucide-react';

export type WorkspaceId = 'family' | 'wealth';
export type StartDestination = 'overview' | WorkspaceId;

export interface WorkspaceMenuItem {
  name: string;
  href: string;
  icon: LucideIcon;
}

export interface WorkspaceConfig {
  id: WorkspaceId;
  name: string;
  shortName: string;
  description: string;
  home: string;
  prefixes: string[];
  icon: LucideIcon;
  menu: WorkspaceMenuItem[];
}

export interface StartDestinationConfig {
  id: StartDestination;
  name: string;
  description: string;
  home: string;
  icon: LucideIcon;
}

export const WORKSPACES: Record<WorkspaceId, WorkspaceConfig> = {
  family: {
    id: 'family',
    name: 'Chi tiêu gia đình',
    shortName: 'Chi tiêu',
    description: 'Ghi sổ chi tiêu chung, chia tiền và chốt sổ công nợ hàng tháng cùng cả nhà.',
    home: '/dashboard',
    prefixes: ['/dashboard', '/expenses', '/family', '/settlement', '/audit'],
    icon: Wallet,
    menu: [
      { name: 'Tổng quan', icon: LayoutDashboard, href: '/dashboard' },
      { name: 'Chi tiêu', icon: Receipt, href: '/expenses' },
      { name: 'Gia đình', icon: Users, href: '/family' },
      { name: 'Thanh toán', icon: CreditCard, href: '/settlement' },
      { name: 'Lịch sử', icon: History, href: '/audit' },
    ],
  },
  wealth: {
    id: 'wealth',
    name: 'Tài sản cá nhân',
    shortName: 'Tài sản',
    description: 'Theo dõi tiền mặt, tiết kiệm, vàng, cổ phiếu… của riêng bạn, không cần có gia đình.',
    home: '/wealth',
    prefixes: ['/wealth'],
    icon: PiggyBank,
    menu: [
      { name: 'Tổng quan tài sản', icon: LayoutDashboard, href: '/wealth' },
      { name: 'Danh mục tài sản', icon: Landmark, href: '/wealth/assets' },
      { name: 'Khẩu vị & Linh vật', icon: ShieldCheck, href: '/wealth/risk-profile' },
      { name: 'Dự phóng tăng trưởng', icon: TrendingUp, href: '/wealth/forecast' },
      { name: 'Mục tiêu & Cố vấn', icon: Target, href: '/wealth/advisor' },
    ],
  },
};

export const WORKSPACE_LIST: WorkspaceConfig[] = [WORKSPACES.family, WORKSPACES.wealth];

export const START_DESTINATIONS: StartDestinationConfig[] = [
  {
    id: 'overview',
    name: 'Tổng quan hệ thống',
    description: 'Xem bức tranh tổng thể hợp nhất cả Chi tiêu gia đình lẫn Tài sản cá nhân trên một màn hình.',
    home: '/overview',
    icon: Compass,
  },
  {
    id: 'family',
    name: WORKSPACES.family.name,
    description: WORKSPACES.family.description,
    home: WORKSPACES.family.home,
    icon: WORKSPACES.family.icon,
  },
  {
    id: 'wealth',
    name: WORKSPACES.wealth.name,
    description: WORKSPACES.wealth.description,
    home: WORKSPACES.wealth.home,
    icon: WORKSPACES.wealth.icon,
  },
];

export const ACTIVE_WORKSPACE_KEY = 'finflow_active_workspace';
export const PREFERRED_WORKSPACE_KEY = 'finflow_preferred_workspace';
export const PENDING_CHOICE_KEY = 'finflow_pending_workspace_choice';

export const WEALTH_ENABLED = process.env.NEXT_PUBLIC_ENABLE_WEALTH === 'true';

export function isWorkspaceEnabled(id: StartDestination): boolean {
  if (id === 'wealth') return WEALTH_ENABLED;
  return true;
}

export function isWorkspaceId(value: unknown): value is WorkspaceId {
  return value === 'family' || value === 'wealth';
}

export function isStartDestination(value: unknown): value is StartDestination {
  return value === 'overview' || isWorkspaceId(value);
}

export function resolveDestinationHome(dest: StartDestination): string {
  if (dest === 'overview') return '/overview';
  return WORKSPACES[dest].home;
}

export function resolveWorkspaceFromPath(pathname: string): WorkspaceId | null {
  for (const workspace of WORKSPACE_LIST) {
    if (workspace.prefixes.some((prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`))) {
      return workspace.id;
    }
  }
  return null;
}

function safeGet(storage: 'local' | 'session', key: string): string | null {
  if (typeof window === 'undefined') return null;
  try {
    return (storage === 'local' ? window.localStorage : window.sessionStorage).getItem(key);
  } catch {
    return null;
  }
}

function safeSet(storage: 'local' | 'session', key: string, value: string | null) {
  if (typeof window === 'undefined') return;
  try {
    const target = storage === 'local' ? window.localStorage : window.sessionStorage;
    if (value === null) {
      target.removeItem(key);
    } else {
      target.setItem(key, value);
    }
  } catch {
    // Bỏ qua lỗi truy cập storage
  }
}

export function readActiveWorkspace(): WorkspaceId {
  const stored = safeGet('local', ACTIVE_WORKSPACE_KEY);
  return isWorkspaceId(stored) && isWorkspaceEnabled(stored) ? stored : 'family';
}

export function writeActiveWorkspace(id: WorkspaceId) {
  safeSet('local', ACTIVE_WORKSPACE_KEY, id);
}

export function readPreferredWorkspace(): StartDestination | null {
  const stored = safeGet('local', PREFERRED_WORKSPACE_KEY);
  return isStartDestination(stored) && isWorkspaceEnabled(stored) ? stored : null;
}

export function writePreferredWorkspace(id: StartDestination | null) {
  safeSet('local', PREFERRED_WORKSPACE_KEY, id);
}

export function markPendingWorkspaceChoice() {
  safeSet('session', PENDING_CHOICE_KEY, '1');
}

export function hasPendingWorkspaceChoice(): boolean {
  return safeGet('session', PENDING_CHOICE_KEY) === '1';
}

export function clearPendingWorkspaceChoice() {
  safeSet('session', PENDING_CHOICE_KEY, null);
}

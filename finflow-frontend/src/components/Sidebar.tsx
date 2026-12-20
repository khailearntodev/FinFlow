'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useEffect, useState } from 'react';
import { LogOut, Menu, X, Lock, Compass } from 'lucide-react';
import { motion, AnimatePresence } from 'framer-motion';
import { useAuth } from '@/contexts/AuthContext';
import { cn } from '@/lib/utils';
import {
  WORKSPACES,
  WORKSPACE_LIST,
  isWorkspaceEnabled,
  readActiveWorkspace,
  resolveWorkspaceFromPath,
  writeActiveWorkspace,
  type WorkspaceId,
} from '@/lib/workspaces';
import { Logo } from './Logo';
import { ConfirmModal } from '@/components/ConfirmModal';

export const Sidebar = () => {
  const pathname = usePathname();
  const router = useRouter();
  const { logout, user } = useAuth();
  const [isLogoutModalOpen, setIsLogoutModalOpen] = useState(false);
  const [isOpen, setIsOpen] = useState(false);
  const [activeWorkspace, setActiveWorkspace] = useState<WorkspaceId>('family');

  useEffect(() => {
    const resolved = resolveWorkspaceFromPath(pathname);
    if (resolved && isWorkspaceEnabled(resolved)) {
      setActiveWorkspace(resolved);
      writeActiveWorkspace(resolved);
    } else {
      setActiveWorkspace(readActiveWorkspace());
    }
  }, [pathname]);

  const currentWorkspace = WORKSPACES[activeWorkspace];
  const menuItems = currentWorkspace.menu;
  const roleLabel = !user?.family
    ? 'Cá nhân'
    : user.role === 'HEAD'
      ? 'Chủ hộ'
      : 'Thành viên';

  const handleSwitchWorkspace = (id: WorkspaceId) => {
    if (!isWorkspaceEnabled(id)) return;
    setActiveWorkspace(id);
    writeActiveWorkspace(id);
    setIsOpen(false);
    router.push(WORKSPACES[id].home);
  };

  return (
    <>
      {/* Mobile Header Bar */}
      <div className="lg:hidden fixed top-0 inset-x-0 z-[310] h-16 bg-surface border-b border-rule px-4 flex items-center justify-between">
        <Link href="/overview" onClick={() => setIsOpen(false)} className="flex items-center shrink-0">
          <Logo className="h-9 w-[132px]" />
        </Link>
        <button
          type="button"
          onClick={() => setIsOpen(!isOpen)}
          aria-label={isOpen ? 'Đóng menu điều hướng' : 'Mở menu điều hướng'}
          aria-expanded={isOpen}
          className="flex h-11 w-11 items-center justify-center rounded-input border border-rule bg-paper text-ink hover:bg-paper-2 transition-colors"
        >
          {isOpen ? (
            <X className="h-5 w-5" aria-hidden="true" />
          ) : (
            <Menu className="h-5 w-5" aria-hidden="true" />
          )}
        </button>
      </div>

      {/* Mobile Scrim */}
      <AnimatePresence>
        {isOpen && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.18 }}
            className="fixed inset-0 bg-ink/45 z-[290] lg:hidden"
            onClick={() => setIsOpen(false)}
          />
        )}
      </AnimatePresence>

      <aside
        className={cn(
          'fixed left-0 top-0 h-dvh w-64 bg-paper-2 border-r border-rule flex flex-col z-[300] transition-transform duration-200 ease-out motion-reduce:transition-none',
          isOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        )}
      >
        <div className="px-5 py-5 border-b border-rule space-y-3">
          <Link href="/overview" className="block" onClick={() => setIsOpen(false)}>
            <Logo />
          </Link>

          <Link
            href="/overview"
            onClick={() => setIsOpen(false)}
            aria-current={pathname === '/overview' ? 'page' : undefined}
            className={cn(
              'flex min-h-[40px] items-center gap-2.5 rounded-input px-3 text-sm font-semibold transition-colors',
              pathname === '/overview'
                ? 'bg-accent text-accent-ink'
                : 'bg-surface/80 border border-rule text-ink hover:bg-surface'
            )}
          >
            <Compass
              className={cn('h-4 w-4 shrink-0', pathname === '/overview' ? 'text-accent-ink' : 'text-accent')}
              aria-hidden="true"
            />
            <span className="truncate">Tổng quan hệ thống</span>
          </Link>

          {/* Workspace Switcher */}
          <div
            role="group"
            aria-label="Chuyển không gian làm việc"
            className="grid grid-cols-2 gap-1 rounded-input bg-paper-3/80 p-1"
          >
            {WORKSPACE_LIST.map((workspace) => {
              const enabled = isWorkspaceEnabled(workspace.id);
              const selected = enabled && workspace.id === activeWorkspace;
              return (
                <button
                  key={workspace.id}
                  type="button"
                  disabled={!enabled}
                  title={enabled ? workspace.name : `${workspace.name} (Sắp ra mắt)`}
                  onClick={() => handleSwitchWorkspace(workspace.id)}
                  aria-pressed={selected}
                  className={cn(
                    'flex min-h-[36px] items-center justify-center gap-1.5 rounded-input px-2 text-xs font-semibold transition-colors',
                    !enabled
                      ? 'cursor-not-allowed text-muted opacity-55'
                      : selected
                        ? 'bg-surface text-ink shadow-card'
                        : 'text-ink-2 hover:text-ink'
                  )}
                >
                  {enabled ? (
                    <workspace.icon className="h-3.5 w-3.5 shrink-0 text-accent" aria-hidden="true" />
                  ) : (
                    <Lock className="h-3 w-3 shrink-0 text-muted" aria-hidden="true" />
                  )}
                  <span className="truncate">{workspace.shortName}</span>
                </button>
              );
            })}
          </div>

          {activeWorkspace === 'family' && user?.family?.name && (
            <p className="text-xs font-medium text-muted truncate">
              {user.family.name}
            </p>
          )}
          {activeWorkspace === 'wealth' && (
            <p className="text-xs font-medium text-muted truncate">
              Không gian tài sản riêng
            </p>
          )}
        </div>

        <nav aria-label="Điều hướng chính" className="flex-1 px-3 py-4 space-y-1 overflow-y-auto">
          {menuItems.map((item) => {
            const isExactRoot = item.href === '/wealth' || item.href === '/dashboard';
            const isActive = isExactRoot
              ? pathname === item.href
              : pathname === item.href || pathname.startsWith(`${item.href}/`);
            return (
              <Link
                key={item.href}
                href={item.href}
                onClick={() => setIsOpen(false)}
                aria-current={isActive ? 'page' : undefined}
                className={cn(
                  'relative flex items-center gap-3 px-3.5 py-2.5 min-h-[44px] rounded-input text-sm font-medium whitespace-nowrap transition-colors',
                  isActive
                    ? 'text-accent-ink'
                    : 'text-ink-2 hover:bg-paper-3/70 hover:text-ink'
                )}
              >
                {isActive && (
                  <motion.span
                    layoutId={`sidebar-active-pill-${activeWorkspace}`}
                    transition={{ type: 'spring', stiffness: 460, damping: 36 }}
                    className="absolute inset-0 rounded-input bg-accent"
                    aria-hidden="true"
                  />
                )}
                <item.icon
                  className={cn(
                    'relative z-10 h-[18px] w-[18px] shrink-0',
                    isActive ? 'text-accent-ink' : 'text-muted'
                  )}
                  aria-hidden="true"
                />
                <span className="relative z-10">{item.name}</span>
              </Link>
            );
          })}
        </nav>

        <div className="p-3 border-t border-rule space-y-1.5">
          <Link
            href="/profile"
            onClick={() => setIsOpen(false)}
            className={cn(
              'flex items-center gap-3 px-3 py-2.5 min-h-[44px] rounded-input border transition-colors',
              pathname === '/profile'
                ? 'bg-surface border-accent text-ink'
                : 'bg-surface/80 border-rule hover:bg-surface hover:border-rule-strong'
            )}
          >
            <div className="h-9 w-9 shrink-0 rounded-input bg-accent-soft text-accent font-display font-bold text-sm flex items-center justify-center">
              {user?.fullName?.charAt(0)?.toUpperCase() || 'U'}
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold text-ink truncate">
                {user?.fullName || 'Người dùng'}
              </p>
              <p className="text-xs text-muted truncate">{roleLabel}</p>
            </div>
          </Link>

          <button
            type="button"
            onClick={() => setIsLogoutModalOpen(true)}
            className="flex w-full items-center gap-3 px-3.5 py-2.5 min-h-[44px] rounded-input text-sm font-medium text-error-ink hover:bg-error-soft whitespace-nowrap transition-colors"
          >
            <LogOut className="h-[18px] w-[18px] shrink-0" aria-hidden="true" />
            <span>Đăng xuất</span>
          </button>
        </div>
      </aside>

      <ConfirmModal
        isOpen={isLogoutModalOpen}
        onClose={() => setIsLogoutModalOpen(false)}
        onConfirm={logout}
        title="Đăng xuất khỏi FinFlow"
        message="Bạn có chắc chắn muốn kết thúc phiên làm việc hiện tại?"
        type="warning"
        confirmText="Đăng xuất"
      />
    </>
  );
};

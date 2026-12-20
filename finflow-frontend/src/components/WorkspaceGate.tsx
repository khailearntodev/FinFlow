'use client';

import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { useRouter } from 'next/navigation';
import { AnimatePresence, motion } from 'framer-motion';
import { useAuth } from '@/contexts/AuthContext';
import {
  START_DESTINATIONS,
  clearPendingWorkspaceChoice,
  hasPendingWorkspaceChoice,
  isWorkspaceEnabled,
  isWorkspaceId,
  resolveDestinationHome,
  writeActiveWorkspace,
  writePreferredWorkspace,
  type StartDestination,
} from '@/lib/workspaces';
import { cn } from '@/lib/utils';

/**
 * Hộp thoại bắt buộc chọn không gian làm việc ngay sau khi đăng nhập
 * (trừ khi người dùng đã chọn "ghi nhớ" ở lần trước).
 */
export function WorkspaceGate() {
  const { user } = useAuth();
  const router = useRouter();
  const [mounted, setMounted] = useState(false);
  const [open, setOpen] = useState(false);
  const [remember, setRemember] = useState(false);

  useEffect(() => {
    setMounted(true);
  }, []);

  useEffect(() => {
    if (user && hasPendingWorkspaceChoice()) {
      setOpen(true);
    }
  }, [user]);

  const choose = (id: StartDestination) => {
    if (!isWorkspaceEnabled(id)) return;
    if (isWorkspaceId(id)) {
      writeActiveWorkspace(id);
    }
    writePreferredWorkspace(remember ? id : null);
    clearPendingWorkspaceChoice();
    setOpen(false);
    router.push(resolveDestinationHome(id));
  };

  if (!mounted) return null;

  return createPortal(
    <AnimatePresence>
      {open && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.16 }}
          className="fixed inset-0 z-[450] flex items-end sm:items-center justify-center p-4 sm:p-6 bg-ink/55"
        >
          <motion.div
            role="dialog"
            aria-modal="true"
            aria-labelledby="workspace-gate-title"
            aria-describedby="workspace-gate-desc"
            initial={{ opacity: 0, y: 12, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 8, scale: 0.98 }}
            transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
            className="w-full max-w-lg max-h-[92dvh] overflow-y-auto rounded-card bg-surface border border-rule p-6 sm:p-7 shadow-lift"
          >
            <h2 id="workspace-gate-title" className="font-display text-xl sm:text-2xl font-bold text-ink">
              Hôm nay bạn muốn làm gì?
            </h2>
            <p id="workspace-gate-desc" className="mt-2 text-sm text-muted leading-relaxed">
              Chọn không gian làm việc để bắt đầu. Bạn có thể chuyển qua lại bất cứ lúc nào ở đầu thanh điều hướng.
            </p>

            <div className="mt-5 space-y-3">
              {START_DESTINATIONS.map((workspace, index) => {
                const enabled = isWorkspaceEnabled(workspace.id);
                return (
                  <button
                    key={workspace.id}
                    type="button"
                    disabled={!enabled}
                    autoFocus={index === 0 && enabled}
                    onClick={() => choose(workspace.id)}
                    className={cn(
                      'flex w-full items-start gap-4 rounded-input border p-4 text-left transition-colors',
                      enabled
                        ? 'border-rule-strong bg-surface hover:border-accent hover:bg-accent-soft/40'
                        : 'cursor-not-allowed border-rule bg-paper-2/60 opacity-60'
                    )}
                  >
                    <span
                      className={cn(
                        'flex h-11 w-11 shrink-0 items-center justify-center rounded-input',
                        enabled ? 'bg-accent-soft text-accent' : 'bg-paper-3 text-muted'
                      )}
                    >
                      <workspace.icon className="h-5 w-5" aria-hidden="true" />
                    </span>
                    <span className="min-w-0 flex-1">
                      <span className="flex items-center gap-2">
                        <span className="font-display text-base font-bold text-ink">{workspace.name}</span>
                        {!enabled && (
                          <span className="rounded-pill bg-paper-3 px-2 py-0.5 text-[11px] font-semibold text-muted">
                            Sắp ra mắt
                          </span>
                        )}
                      </span>
                      <span className="mt-1 block text-sm text-muted leading-relaxed">{workspace.description}</span>
                    </span>
                  </button>
                );
              })}
            </div>

            <label className="mt-5 flex cursor-pointer items-start gap-3 text-sm text-ink-2">
              <input
                type="checkbox"
                checked={remember}
                onChange={(event) => setRemember(event.target.checked)}
                className="mt-0.5 h-4 w-4 shrink-0 accent-accent"
              />
              <span>
                Ghi nhớ lựa chọn này, lần sau đăng nhập vào thẳng không gian đã chọn
                <span className="block text-xs text-muted">Bạn có thể đổi lại trong trang Thông tin cá nhân.</span>
              </span>
            </label>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>,
    document.body
  );
}

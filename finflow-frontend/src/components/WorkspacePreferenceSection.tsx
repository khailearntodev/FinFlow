'use client';

import { useEffect, useState } from 'react';
import { Compass } from 'lucide-react';
import { useToast } from '@/contexts/ToastContext';
import {
  START_DESTINATIONS,
  isWorkspaceEnabled,
  readPreferredWorkspace,
  writePreferredWorkspace,
  type StartDestination,
} from '@/lib/workspaces';
import { cn } from '@/lib/utils';

type Choice = StartDestination | 'ASK';

export function WorkspacePreferenceSection() {
  const { showToast } = useToast();
  const [choice, setChoice] = useState<Choice>('ASK');

  useEffect(() => {
    setChoice(readPreferredWorkspace() ?? 'ASK');
  }, []);

  const handleChange = (next: Choice) => {
    setChoice(next);
    writePreferredWorkspace(next === 'ASK' ? null : next);
    showToast(
      next === 'ASK'
        ? 'Lần sau đăng nhập mình sẽ hỏi bạn muốn vào không gian nào nha!'
        : 'Đã lưu không gian mặc định cho những lần đăng nhập sau!',
      'success'
    );
  };

  const options: { value: Choice; label: string; description: string; disabled?: boolean }[] = [
    { value: 'ASK', label: 'Hỏi mỗi lần đăng nhập', description: 'Hiện hộp thoại để bạn chọn không gian làm việc.' },
    ...START_DESTINATIONS.map((workspace) => {
      const enabled = isWorkspaceEnabled(workspace.id);
      return {
        value: workspace.id as Choice,
        label: enabled ? workspace.name : `${workspace.name} (Sắp ra mắt)`,
        description: enabled
          ? 'Vào thẳng không gian này sau khi đăng nhập.'
          : 'Không gian này đang tạm khóa trên môi trường hiện tại.',
        disabled: !enabled,
      };
    }),
  ];

  return (
    <section className="ff-surface shadow-card overflow-hidden">
      <div className="px-6 py-4 border-b border-rule bg-paper-2/60 flex items-center gap-2.5">
        <Compass className="h-4 w-4 text-accent" aria-hidden="true" />
        <h3 className="font-display text-base font-bold text-ink">Không gian khi đăng nhập</h3>
      </div>

      <fieldset className="p-6 space-y-2">
        <legend className="sr-only">Chọn không gian làm việc mặc định</legend>
        {options.map((option) => {
          const selected = choice === option.value;
          return (
            <label
              key={option.value}
              className={cn(
                'flex items-start gap-3 rounded-input border px-4 py-3 transition-colors',
                option.disabled
                  ? 'cursor-not-allowed border-rule bg-paper-2/60 opacity-60'
                  : selected
                    ? 'cursor-pointer border-accent bg-accent-soft/40'
                    : 'cursor-pointer border-rule hover:bg-paper-2'
              )}
            >
              <input
                type="radio"
                name="workspace-preference"
                value={option.value}
                disabled={option.disabled}
                checked={selected}
                onChange={() => {
                  if (!option.disabled) handleChange(option.value);
                }}
                className="mt-1 h-4 w-4 shrink-0 accent-accent"
              />
              <span className="min-w-0">
                <span className="block text-sm font-semibold text-ink">{option.label}</span>
                <span className="block text-xs text-muted">{option.description}</span>
              </span>
            </label>
          );
        })}
      </fieldset>
    </section>
  );
}

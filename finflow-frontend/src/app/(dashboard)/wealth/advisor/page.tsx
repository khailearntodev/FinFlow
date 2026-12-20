'use client';

import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import {
  Target,
  Bell,
  Sparkles,
  Plus,
  Trash2,
  Send,
  Loader2,
  AlertTriangle,
  CheckCircle2,
} from 'lucide-react';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn, formatDate } from '@/lib/utils';
import { formatPercent, formatWealthCurrency, toNumber, type WealthAsset } from '@/lib/wealth';
import { PrivacyToggleButton } from '@/components/wealth/PrivacyToggleButton';

interface GoalItem {
  id: string;
  name: string;
  targetAmount: number;
  currentSavedAmount: number;
  effectiveSavedAmount: number;
  remainingAmount: number;
  progressPercent: number;
  monthlyContribution: number | null;
  targetDate: string | null;
  estimatedMonthsToGoal: number | null;
  requiredMonthly: number | null;
  behindSchedule: boolean;
  linkedAssetIds: string[];
  status: 'IN_PROGRESS' | 'COMPLETED' | 'PAUSED';
}

type ReminderCategory = 'SAVINGS' | 'DEBT' | 'INVESTMENT' | 'CUSTOM';
type ReminderFrequency = 'WEEKLY' | 'MONTHLY' | 'ONCE';

const REMINDER_CATEGORY_LABELS: Record<ReminderCategory, string> = {
  SAVINGS: 'Tiết kiệm',
  DEBT: 'Trả nợ / Thẻ tín dụng',
  INVESTMENT: 'Đầu tư định kỳ (DCA)',
  CUSTOM: 'Tùy chỉnh',
};

interface ReminderItem {
  id: string;
  title: string;
  category: ReminderCategory;
  targetAmount: number | null;
  frequency: ReminderFrequency;
  dayOfMonth: number | null;
  dayOfWeek: number | null;
  specificDate: string | null;
  customMessage: string | null;
  reminderTime: string | null;
  enabled: boolean;
  lastSentDate: string | null;
}

interface AiAdviceItem {
  id: string;
  healthScore: number;
  summary: string;
  strengths: string[];
  risks: string[];
  actionPlan: string[];
  providerUsed: string;
  modelUsed: string;
  createdAt: string;
}

interface AiOverviewData {
  dailyLimit: number;
  usedToday: number;
  remainingToday: number;
  anyProviderConfigured: boolean;
  latest: AiAdviceItem | null;
  history: AiAdviceItem[];
}

const WEEKDAYS = [
  { value: 1, label: 'Thứ 2' },
  { value: 2, label: 'Thứ 3' },
  { value: 3, label: 'Thứ 4' },
  { value: 4, label: 'Thứ 5' },
  { value: 5, label: 'Thứ 6' },
  { value: 6, label: 'Thứ 7' },
  { value: 7, label: 'Chủ nhật' },
];

type TabId = 'goals' | 'reminders' | 'ai';

export default function WealthAdvisorPage() {
  const { isHidden } = usePrivacy();
  const { showToast } = useToast();

  const [tab, setTab] = useState<TabId>('goals');
  const [goals, setGoals] = useState<GoalItem[]>([]);
  const [reminders, setReminders] = useState<ReminderItem[]>([]);
  const [assets, setAssets] = useState<WealthAsset[]>([]);
  const [loading, setLoading] = useState(true);

  // Goal form state
  const [showGoalForm, setShowGoalForm] = useState(false);
  const [goalForm, setGoalForm] = useState({
    name: '',
    targetAmount: '',
    currentSavedAmount: '',
    monthlyContribution: '',
    targetDate: '',
    linkedAssetIds: [] as string[],
  });
  const [savingGoal, setSavingGoal] = useState(false);

  // Reminder form state
  const [showReminderForm, setShowReminderForm] = useState(false);
  const [reminderForm, setReminderForm] = useState({
    title: '',
    category: 'SAVINGS' as ReminderCategory,
    targetAmount: '',
    frequency: 'MONTHLY' as ReminderFrequency,
    dayOfMonth: '5',
    dayOfWeek: '1',
    specificDate: '',
    customMessage: '',
    reminderTime: '08:00',
  });
  const [savingReminder, setSavingReminder] = useState(false);
  const [testingId, setTestingId] = useState<string | null>(null);
  const [aiData, setAiData] = useState<AiOverviewData | null>(null);
  const [analyzingAi, setAnalyzingAi] = useState(false);

  const loadAll = useCallback(async () => {
    try {
      const [gRes, rRes, aRes, aiRes] = await Promise.all([
        wealthService.goals.list(),
        wealthService.reminders.list(),
        wealthService.listAssets({ includeArchived: false }),
        wealthService.advisor.getOverview().catch(() => ({ data: null })),
      ]);
      setGoals(gRes.data);
      setReminders(rRes.data);
      setAssets(aRes.data);
      setAiData(aiRes.data);
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  const handleAnalyzeAi = async () => {
    setAnalyzingAi(true);
    try {
      await wealthService.advisor.analyze();
      showToast('Cố vấn AI đã hoàn tất phân tích danh mục của bạn!', 'success');
      loadAll();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setAnalyzingAi(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCreateGoal = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingGoal(true);
    try {
      await wealthService.goals.create({
        name: goalForm.name.trim(),
        targetAmount: Number(goalForm.targetAmount),
        currentSavedAmount: goalForm.currentSavedAmount ? Number(goalForm.currentSavedAmount) : 0,
        monthlyContribution: goalForm.monthlyContribution ? Number(goalForm.monthlyContribution) : null,
        targetDate: goalForm.targetDate || null,
        linkedAssetIds: goalForm.linkedAssetIds,
      });
      showToast('Đã tạo mục tiêu tài chính mới!', 'success');
      setShowGoalForm(false);
      setGoalForm({
        name: '',
        targetAmount: '',
        currentSavedAmount: '',
        monthlyContribution: '',
        targetDate: '',
        linkedAssetIds: [],
      });
      loadAll();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSavingGoal(false);
    }
  };

  const handleDeleteGoal = async (id: string) => {
    try {
      await wealthService.goals.delete(id);
      showToast('Đã xóa mục tiêu.', 'success');
      loadAll();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    }
  };

  const handleCreateReminder = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingReminder(true);
    try {
      await wealthService.reminders.create({
        title: reminderForm.title.trim(),
        category: reminderForm.category,
        targetAmount: reminderForm.targetAmount ? Number(reminderForm.targetAmount) : null,
        frequency: reminderForm.frequency,
        dayOfMonth: reminderForm.frequency === 'MONTHLY' ? Number(reminderForm.dayOfMonth) : null,
        dayOfWeek: reminderForm.frequency === 'WEEKLY' ? Number(reminderForm.dayOfWeek) : null,
        specificDate: reminderForm.frequency === 'ONCE' ? reminderForm.specificDate : null,
        customMessage: reminderForm.customMessage.trim() || null,
        reminderTime: reminderForm.reminderTime || '08:00',
        enabled: true,
      });
      showToast('Đã tạo lịch nhắc qua Email!', 'success');
      setShowReminderForm(false);
      setReminderForm({
        title: '',
        category: 'SAVINGS',
        targetAmount: '',
        frequency: 'MONTHLY',
        dayOfMonth: '5',
        dayOfWeek: '1',
        specificDate: '',
        customMessage: '',
        reminderTime: '08:00',
      });
      loadAll();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSavingReminder(false);
    }
  };

  const handleToggleReminder = async (item: ReminderItem) => {
    try {
      await wealthService.reminders.update(item.id, {
        title: item.title,
        category: item.category,
        targetAmount: item.targetAmount,
        frequency: item.frequency,
        dayOfMonth: item.dayOfMonth,
        dayOfWeek: item.dayOfWeek,
        specificDate: item.specificDate,
        customMessage: item.customMessage,
        reminderTime: item.reminderTime || '08:00',
        enabled: !item.enabled,
      });
      loadAll();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    }
  };

  const handleSendTest = async (id: string) => {
    setTestingId(id);
    try {
      const res = await wealthService.reminders.sendTest(id);
      showToast(res.data?.message || 'Đã gửi email nhắc thử!', 'success');
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setTestingId(null);
    }
  };

  const handleDeleteReminder = async (id: string) => {
    try {
      await wealthService.reminders.delete(id);
      showToast('Đã xóa lịch nhắc.', 'success');
      loadAll();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    }
  };

  const toggleLinkedAsset = (assetId: string) => {
    setGoalForm((prev) => ({
      ...prev,
      linkedAssetIds: prev.linkedAssetIds.includes(assetId)
        ? prev.linkedAssetIds.filter((id) => id !== assetId)
        : [...prev.linkedAssetIds, assetId],
    }));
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
          <h1 className="font-display text-2xl font-bold text-ink sm:text-3xl">Mục tiêu, Nhắc Email & Cố vấn</h1>
          <p className="mt-1 text-sm text-muted">
            Theo dõi đích đến tài chính, đặt lịch nhắc tiết kiệm định kỳ và nhận phân tích danh mục.
          </p>
        </div>
        <PrivacyToggleButton />
      </header>

      {/* Tabs */}
      <div className="flex flex-wrap gap-2 border-b border-rule pb-3" role="tablist">
        {(
          [
            { id: 'goals', label: 'Mục tiêu tài chính', icon: Target },
            { id: 'reminders', label: 'Lịch nhắc Email', icon: Bell },
            { id: 'ai', label: 'Cố vấn AI', icon: Sparkles },
          ] as const
        ).map((item) => {
          const active = tab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setTab(item.id)}
              className={cn(
                'inline-flex min-h-[40px] items-center gap-2 rounded-input px-4 text-sm font-semibold transition-colors',
                active
                  ? 'bg-accent text-accent-ink'
                  : 'bg-paper-2 text-ink-2 hover:bg-paper-3'
              )}
            >
              <item.icon className="h-4 w-4" aria-hidden="true" />
              <span>{item.label}</span>
            </button>
          );
        })}
      </div>

      {loading ? (
        <div className="ff-surface h-48 animate-pulse motion-reduce:animate-none" />
      ) : tab === 'goals' ? (
        <div className="space-y-5">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-lg font-bold text-ink">Danh sách mục tiêu ({goals.length})</h2>
            <button
              type="button"
              onClick={() => setShowGoalForm(!showGoalForm)}
              className="ff-btn-primary"
            >
              <Plus className="h-4 w-4" aria-hidden="true" />
              <span>{showGoalForm ? 'Đóng biểu mẫu' : 'Thêm mục tiêu'}</span>
            </button>
          </div>

          {showGoalForm && (
            <form onSubmit={handleCreateGoal} className="ff-surface shadow-card p-6 space-y-4">
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div className="sm:col-span-2">
                  <label htmlFor="goal-name" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Tên mục tiêu
                  </label>
                  <input
                    id="goal-name"
                    type="text"
                    required
                    value={goalForm.name}
                    onChange={(e) => setGoalForm({ ...goalForm, name: e.target.value })}
                    placeholder="VD: Quỹ dự phòng 6 tháng, Mua xe 150 triệu…"
                    className="ff-input"
                  />
                </div>
                <div>
                  <label htmlFor="goal-target" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Số tiền mục tiêu (VND)
                  </label>
                  <input
                    id="goal-target"
                    type="number"
                    required
                    min="1"
                    value={goalForm.targetAmount}
                    onChange={(e) => setGoalForm({ ...goalForm, targetAmount: e.target.value })}
                    className="ff-input font-outlier num"
                  />
                </div>
                <div>
                  <label htmlFor="goal-saved" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Đã tích lũy (nếu không liên kết tài sản)
                  </label>
                  <input
                    id="goal-saved"
                    type="number"
                    min="0"
                    disabled={goalForm.linkedAssetIds.length > 0}
                    value={goalForm.currentSavedAmount}
                    onChange={(e) => setGoalForm({ ...goalForm, currentSavedAmount: e.target.value })}
                    className="ff-input font-outlier num"
                  />
                </div>
                <div>
                  <label htmlFor="goal-monthly" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Dự kiến góp mỗi tháng (VND)
                  </label>
                  <input
                    id="goal-monthly"
                    type="number"
                    min="0"
                    value={goalForm.monthlyContribution}
                    onChange={(e) => setGoalForm({ ...goalForm, monthlyContribution: e.target.value })}
                    className="ff-input font-outlier num"
                  />
                </div>
                <div>
                  <label htmlFor="goal-date" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Hạn mục tiêu (tùy chọn)
                  </label>
                  <input
                    id="goal-date"
                    type="date"
                    value={goalForm.targetDate}
                    onChange={(e) => setGoalForm({ ...goalForm, targetDate: e.target.value })}
                    className="ff-input font-outlier num"
                  />
                </div>
              </div>

              {assets.length > 0 && (
                <div>
                  <p className="mb-2 text-sm font-medium text-ink-2">
                    Liên kết tài sản (tự cộng số dư thực tế):
                  </p>
                  <div className="flex flex-wrap gap-2">
                    {assets.map((asset) => {
                      const checked = goalForm.linkedAssetIds.includes(asset.id);
                      return (
                        <button
                          key={asset.id}
                          type="button"
                          onClick={() => toggleLinkedAsset(asset.id)}
                          className={cn(
                            'rounded-pill border px-3 py-1.5 text-xs font-semibold transition-colors',
                            checked
                              ? 'border-accent bg-accent-soft text-accent'
                              : 'border-rule bg-surface text-ink-2 hover:bg-paper-2'
                          )}
                        >
                          {asset.name}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}

              <div className="flex justify-end gap-2">
                <button type="button" onClick={() => setShowGoalForm(false)} className="ff-btn-secondary">
                  Hủy
                </button>
                <button type="submit" disabled={savingGoal} className="ff-btn-primary">
                  {savingGoal && <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />}
                  <span>Lưu mục tiêu</span>
                </button>
              </div>
            </form>
          )}

          {goals.length === 0 ? (
            <section className="ff-surface p-10 text-center">
              <p className="text-sm text-muted">Chưa có mục tiêu tài chính nào. Hãy tạo mục tiêu đầu tiên của bạn!</p>
            </section>
          ) : (
            <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
              {goals.map((g) => (
                <article key={g.id} className="ff-surface shadow-card p-5 space-y-3">
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <div className="flex items-center gap-2">
                        <h3 className="font-display text-base font-bold text-ink">{g.name}</h3>
                        {g.status === 'COMPLETED' && (
                          <span className="inline-flex items-center gap-1 rounded-pill bg-success-soft px-2 py-0.5 text-xs font-semibold text-success-ink">
                            <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                            Hoàn thành
                          </span>
                        )}
                      </div>
                      <p className="mt-0.5 text-xs text-muted">
                        {g.targetDate ? `Hạn: ${formatDate(g.targetDate)}` : 'Không giới hạn ngày'}
                        {g.estimatedMonthsToGoal !== null && g.remainingAmount > 0
                          ? ` · Dự kiến còn ~${g.estimatedMonthsToGoal} tháng`
                          : ''}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleDeleteGoal(g.id)}
                      aria-label={`Xóa mục tiêu ${g.name}`}
                      className="flex h-8 w-8 items-center justify-center rounded-input text-muted hover:bg-error-soft hover:text-error-ink"
                    >
                      <Trash2 className="h-4 w-4" aria-hidden="true" />
                    </button>
                  </div>

                  <div className="space-y-1.5">
                    <div className="flex items-baseline justify-between text-sm">
                      <span className="font-outlier num font-semibold text-ink">
                        {formatWealthCurrency(toNumber(g.effectiveSavedAmount), isHidden)}
                      </span>
                      <span className="font-outlier num text-xs text-muted">
                        / {formatWealthCurrency(toNumber(g.targetAmount), isHidden)} ({formatPercent(toNumber(g.progressPercent))})
                      </span>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-pill bg-paper-3">
                      <div
                        className="h-full rounded-pill bg-accent"
                        style={{ width: `${Math.min(100, toNumber(g.progressPercent))}%` }}
                      />
                    </div>
                  </div>

                  {g.behindSchedule && g.requiredMonthly && (
                    <p className="flex items-start gap-2 rounded-input bg-warning-soft px-3 py-2 text-xs text-warning-ink">
                      <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                      <span>
                        Để kịp hạn, cần góp khoảng{' '}
                        <strong className="font-outlier num">
                          {formatWealthCurrency(toNumber(g.requiredMonthly), isHidden)}/tháng
                        </strong>
                        .
                      </span>
                    </p>
                  )}
                </article>
              ))}
            </div>
          )}
        </div>
      ) : tab === 'reminders' ? (
        <div className="space-y-5">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-lg font-bold text-ink">Lịch nhắc Email tùy chỉnh ({reminders.length})</h2>
            <button
              type="button"
              onClick={() => setShowReminderForm(!showReminderForm)}
              className="ff-btn-primary"
            >
              <Plus className="h-4 w-4" aria-hidden="true" />
              <span>{showReminderForm ? 'Đóng biểu mẫu' : 'Tạo lịch nhắc'}</span>
            </button>
          </div>

          {showReminderForm && (
            <form onSubmit={handleCreateReminder} className="ff-surface shadow-card p-6 space-y-4">
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div>
                  <label htmlFor="rem-title" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Tiêu đề nhắc nhở
                  </label>
                  <input
                    id="rem-title"
                    type="text"
                    required
                    value={reminderForm.title}
                    onChange={(e) => setReminderForm({ ...reminderForm, title: e.target.value })}
                    placeholder="VD: Thanh toán thẻ tín dụng, Góp quỹ DCA…"
                    className="ff-input"
                  />
                </div>
                <div>
                  <label htmlFor="rem-category" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Phân loại
                  </label>
                  <select
                    id="rem-category"
                    value={reminderForm.category}
                    onChange={(e) =>
                      setReminderForm({ ...reminderForm, category: e.target.value as ReminderCategory })
                    }
                    className="ff-input"
                  >
                    {(Object.keys(REMINDER_CATEGORY_LABELS) as ReminderCategory[]).map((cat) => (
                      <option key={cat} value={cat}>
                        {REMINDER_CATEGORY_LABELS[cat]}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="rem-amount" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Số tiền dự kiến (VND, tùy chọn)
                  </label>
                  <input
                    id="rem-amount"
                    type="number"
                    min="0"
                    value={reminderForm.targetAmount}
                    onChange={(e) => setReminderForm({ ...reminderForm, targetAmount: e.target.value })}
                    className="ff-input font-outlier num"
                  />
                </div>
                <div>
                  <label htmlFor="rem-freq" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Tần suất
                  </label>
                  <select
                    id="rem-freq"
                    value={reminderForm.frequency}
                    onChange={(e) =>
                      setReminderForm({ ...reminderForm, frequency: e.target.value as ReminderFrequency })
                    }
                    className="ff-input"
                  >
                    <option value="MONTHLY">Hàng tháng</option>
                    <option value="WEEKLY">Hàng tuần</option>
                    <option value="ONCE">Một lần vào ngày cụ thể</option>
                  </select>
                </div>
                {reminderForm.frequency === 'MONTHLY' ? (
                  <div>
                    <label htmlFor="rem-dom" className="mb-1.5 block text-sm font-medium text-ink-2">
                      Ngày trong tháng (1 – 28)
                    </label>
                    <input
                      id="rem-dom"
                      type="number"
                      min="1"
                      max="28"
                      required
                      value={reminderForm.dayOfMonth}
                      onChange={(e) => setReminderForm({ ...reminderForm, dayOfMonth: e.target.value })}
                      className="ff-input font-outlier num"
                    />
                  </div>
                ) : reminderForm.frequency === 'WEEKLY' ? (
                  <div>
                    <label htmlFor="rem-dow" className="mb-1.5 block text-sm font-medium text-ink-2">
                      Ngày trong tuần
                    </label>
                    <select
                      id="rem-dow"
                      value={reminderForm.dayOfWeek}
                      onChange={(e) => setReminderForm({ ...reminderForm, dayOfWeek: e.target.value })}
                      className="ff-input"
                    >
                      {WEEKDAYS.map((d) => (
                        <option key={d.value} value={d.value}>
                          {d.label}
                        </option>
                      ))}
                    </select>
                  </div>
                ) : (
                  <div>
                    <label htmlFor="rem-date" className="mb-1.5 block text-sm font-medium text-ink-2">
                      Ngày gửi cụ thể
                    </label>
                    <input
                      id="rem-date"
                      type="date"
                      required
                      value={reminderForm.specificDate}
                      onChange={(e) => setReminderForm({ ...reminderForm, specificDate: e.target.value })}
                      className="ff-input font-outlier num"
                    />
                  </div>
                )}
                <div>
                  <label htmlFor="rem-time" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Giờ gửi email (giờ VN)
                  </label>
                  <input
                    id="rem-time"
                    type="time"
                    required
                    value={reminderForm.reminderTime}
                    onChange={(e) => setReminderForm({ ...reminderForm, reminderTime: e.target.value })}
                    className="ff-input font-outlier num"
                  />
                </div>
                <div className="sm:col-span-2">
                  <label htmlFor="rem-msg" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Nội dung lời nhắc riêng (tùy chọn)
                  </label>
                  <textarea
                    id="rem-msg"
                    rows={2}
                    maxLength={500}
                    value={reminderForm.customMessage}
                    onChange={(e) => setReminderForm({ ...reminderForm, customMessage: e.target.value })}
                    placeholder="Ghi chú hiển thị trực tiếp trong email (VD: Chuyển vào STK… hoặc mua thêm 100 cp FPT)"
                    className="ff-input resize-none"
                  />
                </div>
              </div>
              <div className="flex justify-end gap-2">
                <button type="button" onClick={() => setShowReminderForm(false)} className="ff-btn-secondary">
                  Hủy
                </button>
                <button type="submit" disabled={savingReminder} className="ff-btn-primary">
                  {savingReminder && <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />}
                  <span>Lưu lịch nhắc</span>
                </button>
              </div>
            </form>
          )}

          {reminders.length === 0 ? (
            <section className="ff-surface p-10 text-center">
              <p className="text-sm text-muted">
                Chưa có lịch nhắc nào. Tạo lịch nhắc định kỳ để FinFlow gửi email nhắc bạn tích lũy đúng hẹn (08:00 giờ VN).
              </p>
            </section>
          ) : (
            <div className="space-y-3">
              {reminders.map((r) => (
                <article
                  key={r.id}
                  className={cn(
                    'ff-surface shadow-card flex flex-col gap-3 p-5 sm:flex-row sm:items-center sm:justify-between',
                    !r.enabled && 'opacity-65'
                  )}
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h3 className="font-display text-base font-bold text-ink">{r.title}</h3>
                      <span className="rounded-pill bg-paper-2 px-2.5 py-0.5 text-xs font-medium text-ink-2">
                        {REMINDER_CATEGORY_LABELS[r.category ?? 'SAVINGS']}
                      </span>
                    </div>
                    <p className="mt-0.5 text-xs text-muted">
                      {r.frequency === 'MONTHLY'
                        ? `Ngày ${r.dayOfMonth} hàng tháng (${r.reminderTime || '08:00'})`
                        : r.frequency === 'WEEKLY'
                          ? `${WEEKDAYS.find((w) => w.value === r.dayOfWeek)?.label ?? 'Hàng tuần'} (${r.reminderTime || '08:00'})`
                          : `Một lần ngày ${r.specificDate ? formatDate(r.specificDate) : '—'} (${r.reminderTime || '08:00'})`}
                      {r.targetAmount ? ` · ${formatWealthCurrency(toNumber(r.targetAmount), isHidden)}` : ''}
                    </p>
                    {r.customMessage && (
                      <p className="mt-1 text-xs text-ink-2">{r.customMessage}</p>
                    )}
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      onClick={() => handleToggleReminder(r)}
                      className="ff-btn-secondary min-h-[36px] px-3 text-xs"
                    >
                      {r.enabled ? 'Đang bật' : 'Đã tắt'}
                    </button>
                    <button
                      type="button"
                      disabled={testingId === r.id}
                      onClick={() => handleSendTest(r.id)}
                      className="ff-btn-secondary min-h-[36px] px-3 text-xs"
                    >
                      {testingId === r.id ? (
                        <Loader2 className="h-3.5 w-3.5 animate-spin motion-reduce:animate-none" aria-hidden="true" />
                      ) : (
                        <Send className="h-3.5 w-3.5" aria-hidden="true" />
                      )}
                      <span>Gửi thử ngay</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDeleteReminder(r.id)}
                      aria-label={`Xóa lịch nhắc ${r.title}`}
                      className="flex h-9 w-9 items-center justify-center rounded-input border border-rule text-muted hover:bg-error-soft hover:text-error-ink"
                    >
                      <Trash2 className="h-4 w-4" aria-hidden="true" />
                    </button>
                  </div>
                </article>
              ))}
            </div>
          )}
        </div>
      ) : (
        <div className="space-y-5">
          <section className="ff-surface shadow-card p-6 flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="font-display text-lg font-bold text-ink">Cố vấn phân tích danh mục AI</h2>
              <p className="mt-1 text-xs text-muted">
                Dữ liệu gửi phân tích đã được ẩn danh hoàn toàn (không gửi tên, email, SĐT, số tài khoản).
                {aiData && aiData.dailyLimit > 0
                  ? ` Còn ${aiData.remainingToday}/${aiData.dailyLimit} lượt hôm nay.`
                  : ''}
              </p>
            </div>
            <button
              type="button"
              disabled={analyzingAi}
              onClick={handleAnalyzeAi}
              className="ff-btn-primary shrink-0"
            >
              {analyzingAi ? (
                <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />
              ) : (
                <Sparkles className="h-4 w-4" aria-hidden="true" />
              )}
              <span>{analyzingAi ? 'Đang phân tích…' : 'Phân tích danh mục ngay'}</span>
            </button>
          </section>

          {aiData && !aiData.anyProviderConfigured && (
            <div className="ff-well flex items-start gap-3 p-4 text-xs text-ink-2">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-warning" aria-hidden="true" />
              <span>
                Chưa phát hiện khóa API trong <code>.env</code>. Hãy điền ít nhất một trong các biến{' '}
                <code>GEMINI_API_KEY</code>, <code>GROQ_API_KEY</code> hoặc <code>OPENROUTER_API_KEY</code> (hệ thống tự fallback theo thứ tự Gemini → Groq → OpenRouter).
              </span>
            </div>
          )}

          {aiData?.latest ? (
            <section className="space-y-4">
              <div className="ff-ink-panel p-6 sm:p-7">
                <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <p className="text-xs text-ink-band-muted">Điểm sức khỏe tài chính</p>
                    <p className="mt-1 font-outlier num text-3xl font-bold text-paper">
                      {aiData.latest.healthScore}/100
                    </p>
                  </div>
                  <span className="rounded-pill bg-ink-band-2 px-3 py-1 text-xs font-medium text-ink-band-muted">
                    Nguồn: {aiData.latest.providerUsed} ({aiData.latest.modelUsed})
                  </span>
                </div>
                <p className="mt-4 text-sm text-paper/90 leading-relaxed">{aiData.latest.summary}</p>
              </div>

              <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
                <article className="ff-surface shadow-card p-5 space-y-2.5">
                  <h3 className="font-display text-sm font-bold text-success-ink">Điểm mạnh</h3>
                  <ul className="space-y-1.5 text-sm text-ink-2">
                    {aiData.latest.strengths.map((s, idx) => (
                      <li key={idx}>• {s}</li>
                    ))}
                  </ul>
                </article>
                <article className="ff-surface shadow-card p-5 space-y-2.5">
                  <h3 className="font-display text-sm font-bold text-warning-ink">Rủi ro cần chú ý</h3>
                  <ul className="space-y-1.5 text-sm text-ink-2">
                    {aiData.latest.risks.map((r, idx) => (
                      <li key={idx}>• {r}</li>
                    ))}
                  </ul>
                </article>
                <article className="ff-surface shadow-card p-5 space-y-2.5">
                  <h3 className="font-display text-sm font-bold text-accent">Kế hoạch tháng tới</h3>
                  <ul className="space-y-1.5 text-sm text-ink-2">
                    {aiData.latest.actionPlan.map((a, idx) => (
                      <li key={idx}>• {a}</li>
                    ))}
                  </ul>
                </article>
              </div>

              <p className="text-xs text-muted">
                Lưu ý miễn trừ trách nhiệm: Nhận xét từ AI chỉ mang tính tham khảo về cơ cấu danh mục và quản trị rủi ro, không phải khuyến nghị mua/bán tài sản hay tư vấn đầu tư chuyên nghiệp.
              </p>
            </section>
          ) : (
            <section className="ff-surface p-10 text-center">
              <p className="text-sm text-muted">
                Chưa có bản phân tích nào. Bấm nút <strong>Phân tích danh mục ngay</strong> ở trên để nhận đánh giá sức khỏe tài chính cá nhân.
              </p>
            </section>
          )}
        </div>
      )}
    </motion.div>
  );
}

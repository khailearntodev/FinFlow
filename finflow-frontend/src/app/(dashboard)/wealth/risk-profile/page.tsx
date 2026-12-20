'use client';

import { useCallback, useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import {
  AlertTriangle,
  ArrowLeft,
  ArrowRight,
  Check,
  Loader2,
  RefreshCw,
  Save,
  SlidersHorizontal,
} from 'lucide-react';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { cn } from '@/lib/utils';
import {
  GROUP_LABELS,
  formatPercent,
  formatWealthCurrency,
  toNumber,
  type AllocationGroup,
} from '@/lib/wealth';
import { MascotAvatar, type MascotType } from '@/components/wealth/MascotAvatar';
import { PrivacyToggleButton } from '@/components/wealth/PrivacyToggleButton';

interface RebalanceItem {
  group: AllocationGroup;
  groupLabel: string;
  currentValue: number;
  currentPercent: number;
  targetPercent: number;
  driftPercent: number;
  suggestedAmount: number;
  projectedPercent: number;
}

interface RebalancePlan {
  newCash: number;
  totalAfter: number;
  items: RebalanceItem[];
}

interface RiskProfileData {
  configured: boolean;
  riskScore: number;
  mascotType?: MascotType;
  mascotName?: string;
  profileLabel?: string;
  description?: string;
  answers?: number[];
  targetAllocation?: Record<AllocationGroup, number>;
  actualAllocation?: Record<AllocationGroup, number>;
  drifts?: Record<AllocationGroup, number>;
  rebalanceNeeded: boolean;
  totalAssets: number;
  suggestedMonthlyCash: number;
  monthlyExpenseBaseline: number | null;
  defaultRebalancePlan?: RebalancePlan;
}

const QUESTIONS: { question: string; options: { label: string; score: number }[] }[] = [
  {
    question: 'Bạn dự định nắm giữ phần lớn tài sản tích lũy trong bao lâu?',
    options: [
      { label: 'Dưới 1 năm, có thể cần rút bất cứ lúc nào', score: 0 },
      { label: 'Từ 1 đến 3 năm', score: 1 },
      { label: 'Từ 3 đến 5 năm', score: 2 },
      { label: 'Từ 5 đến 10 năm', score: 3 },
      { label: 'Trên 10 năm, tích sản dài hạn', score: 4 },
    ],
  },
  {
    question: 'Nếu danh mục đầu tư bất ngờ giảm 20% trong vài tháng, bạn sẽ làm gì?',
    options: [
      { label: 'Bán hết ngay để giữ phần vốn còn lại', score: 0 },
      { label: 'Bán bớt một phần để bớt lo lắng', score: 1 },
      { label: 'Giữ nguyên, không mua thêm cũng không bán', score: 2 },
      { label: 'Chờ thị trường ổn định rồi mua thêm dần', score: 3 },
      { label: 'Xem đây là cơ hội tốt để mua tích sản mạnh hơn', score: 4 },
    ],
  },
  {
    question: 'Mục tiêu ưu tiên hàng đầu của bạn khi tích trữ tài sản là gì?',
    options: [
      { label: 'Bảo toàn vốn tuyệt đối, tuyệt đối không lỗ', score: 0 },
      { label: 'Giữ sức mua vượt nhẹ lạm phát', score: 1 },
      { label: 'Cân bằng giữa an toàn và tăng trưởng ổn định', score: 2 },
      { label: 'Tăng trưởng tài sản nhanh hơn gửi ngân hàng', score: 3 },
      { label: 'Tối đa hóa lợi nhuận dài hạn, chấp nhận biến động mạnh', score: 4 },
    ],
  },
  {
    question: 'Mức độ ổn định thu nhập hiện tại của bạn như thế nào?',
    options: [
      { label: 'Chưa ổn định, biến động mạnh theo tháng', score: 0 },
      { label: 'Tạm ổn nhưng dễ bị ảnh hưởng theo mùa/dự án', score: 1 },
      { label: 'Khá ổn định, đủ chi tiêu và dư chút ít', score: 2 },
      { label: 'Ổn định cao, đều đặn tích lũy mỗi tháng', score: 3 },
      { label: 'Rất vững chắc, có nhiều nguồn thu nhập dự phòng', score: 4 },
    ],
  },
  {
    question: 'Kinh nghiệm của bạn với các kênh đầu tư (vàng, quỹ, cổ phiếu, BĐS…)?',
    options: [
      { label: 'Chưa từng đầu tư, chủ yếu giữ tiền mặt/tiết kiệm', score: 0 },
      { label: 'Mới tìm hiểu, chỉ từng mua ít vàng hoặc gửi tiết kiệm', score: 1 },
      { label: 'Đã từng mua chứng chỉ quỹ hoặc vài mã cổ phiếu cơ bản', score: 2 },
      { label: 'Có kinh nghiệm đầu tư trên 2 năm, hiểu rõ rủi ro', score: 3 },
      { label: 'Kinh nghiệm dày dạn qua nhiều chu kỳ thị trường', score: 4 },
    ],
  },
  {
    question: 'Bạn đã có quỹ dự phòng khẩn cấp (tiền mặt/tiết kiệm dễ rút) chưa?',
    options: [
      { label: 'Chưa có, hầu như không có khoản dự phòng', score: 0 },
      { label: 'Đủ sống khoảng 1 – 2 tháng chi tiêu', score: 1 },
      { label: 'Đủ sống khoảng 3 – 5 tháng chi tiêu', score: 2 },
      { label: 'Đủ sống từ 6 – 12 tháng chi tiêu', score: 3 },
      { label: 'Trên 12 tháng chi tiêu, hoàn toàn yên tâm', score: 4 },
    ],
  },
  {
    question: 'Giữa 2 kịch bản đầu tư trong 1 năm, bạn nghiêng về phương án nào hơn?',
    options: [
      { label: 'Chắc chắn lời 5%, không có rủi ro lỗ', score: 0 },
      { label: 'Có thể lời 8%, rủi ro lỗ nhẹ tối đa -2%', score: 1 },
      { label: 'Có thể lời 12%, rủi ro lỗ tạm thời khoảng -8%', score: 2 },
      { label: 'Có thể lời 18%, rủi ro lỗ tạm thời khoảng -15%', score: 3 },
      { label: 'Có thể lời 30%+, chấp nhận rủi ro lỗ sâu -25% trở lên', score: 4 },
    ],
  },
];

const GROUPS: AllocationGroup[] = ['DEFENSIVE', 'INCOME_HEDGE', 'GROWTH', 'ALTERNATIVE'];

export default function WealthRiskProfilePage() {
  const { isHidden } = usePrivacy();
  const { showToast } = useToast();

  const [profile, setProfile] = useState<RiskProfileData | null>(null);
  const [loading, setLoading] = useState(true);
  const [quizMode, setQuizMode] = useState(false);
  const [step, setStep] = useState(0);
  const [answers, setAnswers] = useState<number[]>(Array(QUESTIONS.length).fill(-1));
  const [savingQuiz, setSavingQuiz] = useState(false);

  const [editingTarget, setEditingTarget] = useState(false);
  const [customTarget, setCustomTarget] = useState<Record<AllocationGroup, number>>({
    DEFENSIVE: 30,
    INCOME_HEDGE: 25,
    GROWTH: 35,
    ALTERNATIVE: 10,
  });
  const [savingTarget, setSavingTarget] = useState(false);

  const [newCashInput, setNewCashInput] = useState('5000000');
  const [rebalancePlan, setRebalancePlan] = useState<RebalancePlan | null>(null);
  const [calculatingPlan, setCalculatingPlan] = useState(false);

  const load = useCallback(async () => {
    try {
      const response = await wealthService.riskProfile.get();
      const data: RiskProfileData = response.data;
      setProfile(data);
      if (!data.configured) {
        setQuizMode(true);
      } else {
        setQuizMode(false);
        if (data.targetAllocation) {
          setCustomTarget({
            DEFENSIVE: toNumber(data.targetAllocation.DEFENSIVE),
            INCOME_HEDGE: toNumber(data.targetAllocation.INCOME_HEDGE),
            GROWTH: toNumber(data.targetAllocation.GROWTH),
            ALTERNATIVE: toNumber(data.targetAllocation.ALTERNATIVE),
          });
        }
        if (data.suggestedMonthlyCash) {
          setNewCashInput(String(Math.round(toNumber(data.suggestedMonthlyCash))));
        }
        if (data.defaultRebalancePlan) {
          setRebalancePlan(data.defaultRebalancePlan);
        }
      }
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    load();
  }, [load]);

  const handleSelectAnswer = (score: number) => {
    const next = [...answers];
    next[step] = score;
    setAnswers(next);
  };

  const handleSubmitQuiz = async () => {
    if (answers.some((a) => a < 0)) {
      showToast('Bạn trả lời đủ cả 7 câu khảo sát giúp mình nha!', 'error');
      return;
    }
    setSavingQuiz(true);
    try {
      const response = await wealthService.riskProfile.save({ answers });
      const data: RiskProfileData = response.data;
      setProfile(data);
      setQuizMode(false);
      setStep(0);
      if (data.targetAllocation) {
        setCustomTarget({
          DEFENSIVE: toNumber(data.targetAllocation.DEFENSIVE),
          INCOME_HEDGE: toNumber(data.targetAllocation.INCOME_HEDGE),
          GROWTH: toNumber(data.targetAllocation.GROWTH),
          ALTERNATIVE: toNumber(data.targetAllocation.ALTERNATIVE),
        });
      }
      if (data.defaultRebalancePlan) {
        setRebalancePlan(data.defaultRebalancePlan);
      }
      showToast(`Khẩu vị của bạn là ${data.mascotName}!`, 'success');
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSavingQuiz(false);
    }
  };

  const targetSum = GROUPS.reduce((sum, g) => sum + toNumber(customTarget[g]), 0);

  const handleSaveCustomTarget = async (e: React.FormEvent) => {
    e.preventDefault();
    if (Math.abs(targetSum - 100) > 0.01) {
      showToast(`Tổng tỷ trọng phải bằng 100% (hiện tại ${targetSum}%).`, 'error');
      return;
    }
    setSavingTarget(true);
    try {
      const response = await wealthService.riskProfile.save({
        customTargetAllocation: customTarget,
      });
      setProfile(response.data);
      if (response.data.defaultRebalancePlan) {
        setRebalancePlan(response.data.defaultRebalancePlan);
      }
      setEditingTarget(false);
      showToast('Đã lưu tỷ trọng mục tiêu mới!', 'success');
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSavingTarget(false);
    }
  };

  const handleRecalculateRebalance = async (e: React.FormEvent) => {
    e.preventDefault();
    setCalculatingPlan(true);
    try {
      const response = await wealthService.riskProfile.rebalancePlan(Number(newCashInput) || 0);
      setRebalancePlan(response.data);
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setCalculatingPlan(false);
    }
  };

  if (loading) {
    return (
      <div className="space-y-6" aria-busy="true" aria-label="Đang tải khẩu vị rủi ro">
        <div className="h-10 w-64 rounded-input bg-paper-3/70 animate-pulse motion-reduce:animate-none" />
        <div className="ff-surface h-72 animate-pulse motion-reduce:animate-none" />
      </div>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.18 }}
      className="space-y-6"
    >
      <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-ink sm:text-3xl">Khẩu vị rủi ro & Linh vật</h1>
          <p className="mt-1 text-sm text-muted">
            Xác định phong cách tích sản phù hợp và nhận gợi ý tái cân bằng danh mục không cần bán tháo.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2.5">
          <PrivacyToggleButton />
          {profile?.configured && !quizMode && (
            <button
              type="button"
              onClick={() => {
                setAnswers(profile.answers?.length === 7 ? [...profile.answers] : Array(7).fill(-1));
                setStep(0);
                setQuizMode(true);
              }}
              className="ff-btn-secondary"
            >
              <RefreshCw className="h-4 w-4" aria-hidden="true" />
              <span>Làm lại khảo sát</span>
            </button>
          )}
        </div>
      </header>

      {quizMode ? (
        <section className="ff-surface shadow-card mx-auto max-w-2xl p-6 sm:p-8 space-y-6">
          <div className="space-y-2">
            <div className="flex items-center justify-between text-xs font-medium text-muted">
              <span>Câu hỏi {step + 1} / {QUESTIONS.length}</span>
              <span className="font-outlier num">{Math.round(((step + 1) / QUESTIONS.length) * 100)}%</span>
            </div>
            <div className="h-2 w-full overflow-hidden rounded-pill bg-paper-3">
              <div
                className="h-full rounded-pill bg-accent transition-transform duration-200"
                style={{ width: `${((step + 1) / QUESTIONS.length) * 100}%` }}
              />
            </div>
          </div>

          <h2 className="font-display text-lg font-bold text-ink sm:text-xl">
            {QUESTIONS[step].question}
          </h2>

          <div className="space-y-2.5" role="radiogroup" aria-label={QUESTIONS[step].question}>
            {QUESTIONS[step].options.map((option) => {
              const selected = answers[step] === option.score;
              return (
                <button
                  key={option.score}
                  type="button"
                  role="radio"
                  aria-checked={selected}
                  onClick={() => handleSelectAnswer(option.score)}
                  className={cn(
                    'flex w-full items-center justify-between gap-3 rounded-input border px-4 py-3.5 text-left text-sm font-medium transition-colors',
                    selected
                      ? 'border-accent bg-accent-soft/50 text-ink'
                      : 'border-rule text-ink-2 hover:bg-paper-2'
                  )}
                >
                  <span>{option.label}</span>
                  {selected && <Check className="h-4 w-4 shrink-0 text-accent" aria-hidden="true" />}
                </button>
              );
            })}
          </div>

          <div className="flex items-center justify-between gap-3 pt-2 border-t border-rule">
            <button
              type="button"
              onClick={() => {
                if (step > 0) setStep(step - 1);
                else if (profile?.configured) setQuizMode(false);
              }}
              disabled={step === 0 && !profile?.configured}
              className="ff-btn-secondary"
            >
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
              <span>{step === 0 && profile?.configured ? 'Hủy' : 'Câu trước'}</span>
            </button>

            {step < QUESTIONS.length - 1 ? (
              <button
                type="button"
                disabled={answers[step] < 0}
                onClick={() => setStep(step + 1)}
                className="ff-btn-primary"
              >
                <span>Câu tiếp theo</span>
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </button>
            ) : (
              <button
                type="button"
                disabled={savingQuiz || answers.some((a) => a < 0)}
                onClick={handleSubmitQuiz}
                className="ff-btn-primary"
              >
                {savingQuiz && (
                  <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />
                )}
                <span>{savingQuiz ? 'Đang chấm điểm…' : 'Xem linh vật của tôi'}</span>
              </button>
            )}
          </div>
        </section>
      ) : profile?.configured && profile.mascotType ? (
        <>
          {/* Mascot Hero Card */}
          <section className="ff-ink-panel p-6 sm:p-8">
            <div className="flex flex-col gap-5 sm:flex-row sm:items-center">
              <MascotAvatar type={profile.mascotType} size="lg" />
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2.5">
                  <span className="rounded-pill bg-ink-band-2 px-3 py-1 text-xs font-semibold text-accent-soft">
                    {profile.profileLabel}
                  </span>
                  <span className="font-outlier num text-xs text-ink-band-muted">
                    Điểm khẩu vị: {profile.riskScore}/100
                  </span>
                </div>
                <h2 className="mt-2 font-display text-2xl font-bold text-paper">{profile.mascotName}</h2>
                <p className="mt-1.5 text-sm text-ink-band-muted leading-relaxed">{profile.description}</p>
              </div>
            </div>
          </section>

          {profile.rebalanceNeeded && (
            <div className="ff-well flex items-start gap-3 p-4 text-sm text-ink">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-warning" aria-hidden="true" />
              <span>
                Danh mục hiện tại đang lệch trên <strong>10%</strong> so với tỷ trọng mục tiêu của{' '}
                <strong>{profile.mascotName}</strong>. Xem gợi ý phân bổ dòng tiền mới bên dưới để kéo về chuẩn mà không cần bán tháo.
              </span>
            </div>
          )}

          {/* Actual vs Target Allocation */}
          <section className="ff-surface shadow-card overflow-hidden">
            <div className="flex items-center justify-between gap-3 border-b border-rule bg-paper-2/60 px-6 py-4">
              <div>
                <h2 className="font-display text-base font-bold text-ink">Tỷ trọng Thực tế vs Mục tiêu</h2>
                <p className="text-xs text-muted">So sánh 4 trụ cột phân bổ tài sản của bạn.</p>
              </div>
              <button
                type="button"
                onClick={() => setEditingTarget(!editingTarget)}
                className="ff-btn-secondary min-h-[36px] px-3 text-xs"
              >
                <SlidersHorizontal className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{editingTarget ? 'Đóng chỉnh sửa' : 'Tùy chỉnh mục tiêu'}</span>
              </button>
            </div>

            <div className="p-6 space-y-5">
              {editingTarget ? (
                <form onSubmit={handleSaveCustomTarget} className="space-y-4">
                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    {GROUPS.map((group) => (
                      <div key={group}>
                        <label htmlFor={`target-${group}`} className="mb-1.5 block text-sm font-medium text-ink-2">
                          {GROUP_LABELS[group]} (%)
                        </label>
                        <input
                          id={`target-${group}`}
                          type="number"
                          min="0"
                          max="100"
                          step="1"
                          value={customTarget[group]}
                          onChange={(e) =>
                            setCustomTarget({ ...customTarget, [group]: Number(e.target.value) || 0 })
                          }
                          className="ff-input font-outlier num"
                        />
                      </div>
                    ))}
                  </div>
                  <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                    <p
                      className={cn(
                        'font-outlier num text-sm font-semibold',
                        Math.abs(targetSum - 100) <= 0.01 ? 'text-success-ink' : 'text-error-ink'
                      )}
                    >
                      Tổng tỷ trọng: {targetSum}% {Math.abs(targetSum - 100) <= 0.01 ? '(Hợp lệ)' : '(Cần đúng 100%)'}
                    </p>
                    <button
                      type="submit"
                      disabled={savingTarget || Math.abs(targetSum - 100) > 0.01}
                      className="ff-btn-primary"
                    >
                      <Save className="h-4 w-4" aria-hidden="true" />
                      <span>{savingTarget ? 'Đang lưu…' : 'Lưu tỷ trọng mục tiêu'}</span>
                    </button>
                  </div>
                </form>
              ) : (
                <div className="space-y-4">
                  {GROUPS.map((group) => {
                    const actual = toNumber(profile.actualAllocation?.[group]);
                    const target = toNumber(profile.targetAllocation?.[group]);
                    const drift = toNumber(profile.drifts?.[group]);
                    return (
                      <div key={group} className="space-y-1.5">
                        <div className="flex items-center justify-between gap-2 text-sm">
                          <span className="font-semibold text-ink">{GROUP_LABELS[group]}</span>
                          <span className="font-outlier num text-xs text-muted">
                            Thực tế <strong className="text-ink">{formatPercent(actual)}</strong> · Mục tiêu{' '}
                            <strong className="text-accent">{formatPercent(target)}</strong>
                            {Math.abs(drift) >= 10 && profile.totalAssets > 0 && (
                              <span className="ml-2 text-warning-ink">
                                ({drift > 0 ? `+${formatPercent(drift)}` : formatPercent(drift)})
                              </span>
                            )}
                          </span>
                        </div>
                        <div className="relative h-2.5 w-full overflow-hidden rounded-pill bg-paper-3">
                          <div
                            className="h-full rounded-pill bg-accent"
                            style={{ width: `${Math.min(100, actual)}%` }}
                          />
                          <div
                            className="absolute top-0 bottom-0 w-0.5 bg-ink"
                            style={{ left: `${Math.min(100, target)}%` }}
                            title={`Mục tiêu: ${target}%`}
                          />
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </section>

          {/* Smart Rebalancing Calculator */}
          <section className="ff-surface shadow-card overflow-hidden">
            <div className="border-b border-rule bg-paper-2/60 px-6 py-4">
              <h2 className="font-display text-base font-bold text-ink">
                Gợi ý tái cân bằng thông minh (không cần bán tháo)
              </h2>
              <p className="mt-0.5 text-xs text-muted">
                Nhập khoản tiền dự kiến tích lũy thêm tháng này để xem nên phân bổ vào nhóm nào đang thiếu.
              </p>
            </div>

            <div className="p-6 space-y-5">
              <form onSubmit={handleRecalculateRebalance} className="flex flex-col gap-3 sm:flex-row sm:items-end">
                <div className="flex-1 max-w-sm">
                  <label htmlFor="rebalance-cash" className="mb-1.5 block text-sm font-medium text-ink-2">
                    Số tiền dự kiến nạp thêm (VND)
                  </label>
                  <input
                    id="rebalance-cash"
                    type="number"
                    min="0"
                    step="100000"
                    value={newCashInput}
                    onChange={(e) => setNewCashInput(e.target.value)}
                    className="ff-input font-outlier num"
                  />
                </div>
                <button type="submit" disabled={calculatingPlan} className="ff-btn-primary">
                  {calculatingPlan && (
                    <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />
                  )}
                  <span>Tính phân bổ</span>
                </button>
              </form>

              {rebalancePlan && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-rule text-xs text-muted">
                        <th className="py-2.5 pr-4 font-semibold">Nhóm tài sản</th>
                        <th className="py-2.5 px-3 text-right font-semibold">Hiện có</th>
                        <th className="py-2.5 px-3 text-right font-semibold">Mục tiêu</th>
                        <th className="py-2.5 px-3 text-right font-semibold">Gợi ý nạp thêm</th>
                        <th className="py-2.5 pl-3 text-right font-semibold">Sau khi nạp</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-rule">
                      {rebalancePlan.items.map((item) => (
                        <tr key={item.group}>
                          <td className="py-3 pr-4 font-medium text-ink">{item.groupLabel}</td>
                          <td className="py-3 px-3 text-right font-outlier num text-muted">
                            {formatPercent(toNumber(item.currentPercent))}
                          </td>
                          <td className="py-3 px-3 text-right font-outlier num text-ink-2">
                            {formatPercent(toNumber(item.targetPercent))}
                          </td>
                          <td className="py-3 px-3 text-right font-outlier num font-semibold text-accent">
                            {toNumber(item.suggestedAmount) > 0
                              ? `+${formatWealthCurrency(toNumber(item.suggestedAmount), isHidden)}`
                              : '0 ₫'}
                          </td>
                          <td className="py-3 pl-3 text-right font-outlier num text-ink">
                            {formatPercent(toNumber(item.projectedPercent))}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </section>
        </>
      ) : null}
    </motion.div>
  );
}

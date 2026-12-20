'use client';

import { useCallback, useEffect, useState } from 'react';
import { CreditCard, Plus, Trash2, Check, Loader2 } from 'lucide-react';
import { usePrivacy } from '@/contexts/PrivacyContext';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { formatWealthCurrency, toNumber } from '@/lib/wealth';

interface LiabilityItem {
  id: string;
  name: string;
  lender: string | null;
  liabilityType: 'MORTGAGE' | 'CONSUMER_LOAN' | 'CREDIT_CARD' | 'PERSONAL_DEBT' | 'OTHER';
  remainingBalance: number;
  annualInterestRate: number | null;
  monthlyPayment: number | null;
  dueDayOfMonth: number | null;
  remindByEmail: boolean;
  remindDaysBefore: number | null;
  reminderTime: string | null;
  notes: string | null;
}

const LIABILITY_LABELS: Record<LiabilityItem['liabilityType'], string> = {
  MORTGAGE: 'Vay mua nhà / BĐS',
  CONSUMER_LOAN: 'Vay tiêu dùng / Trả góp',
  CREDIT_CARD: 'Dư nợ thẻ tín dụng',
  PERSONAL_DEBT: 'Vay người thân / Bạn bè',
  OTHER: 'Khoản nợ khác',
};

export function LiabilitiesSection() {
  const { isHidden } = usePrivacy();
  const { showToast } = useToast();

  const [items, setItems] = useState<LiabilityItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [saving, setSaving] = useState(false);
  const [payingId, setPayingId] = useState<string | null>(null);
  const [payAmount, setPayAmount] = useState('');

  const [form, setForm] = useState({
    name: '',
    lender: '',
    liabilityType: 'CONSUMER_LOAN' as LiabilityItem['liabilityType'],
    remainingBalance: '',
    annualInterestRate: '',
    monthlyPayment: '',
    dueDayOfMonth: '',
    remindByEmail: true,
    remindDaysBefore: '3',
    reminderTime: '08:00',
  });

  const load = useCallback(async () => {
    try {
      const res = await wealthService.liabilities.list();
      setItems(res.data);
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    load();
  }, [load]);

  const totalDebt = items.reduce((sum, i) => sum + toNumber(i.remainingBalance), 0);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      await wealthService.liabilities.create({
        name: form.name.trim(),
        lender: form.lender.trim() || null,
        liabilityType: form.liabilityType,
        remainingBalance: Number(form.remainingBalance),
        annualInterestRate: form.annualInterestRate ? Number(form.annualInterestRate) : null,
        monthlyPayment: form.monthlyPayment ? Number(form.monthlyPayment) : null,
        dueDayOfMonth: form.dueDayOfMonth ? Number(form.dueDayOfMonth) : null,
        remindByEmail: form.remindByEmail,
        remindDaysBefore: form.remindDaysBefore !== '' ? Number(form.remindDaysBefore) : 3,
        reminderTime: form.reminderTime || '08:00',
      });
      showToast('Đã thêm khoản nợ và cập nhật tài sản ròng!', 'success');
      setShowForm(false);
      setForm({
        name: '',
        lender: '',
        liabilityType: 'CONSUMER_LOAN',
        remainingBalance: '',
        annualInterestRate: '',
        monthlyPayment: '',
        dueDayOfMonth: '',
        remindByEmail: true,
        remindDaysBefore: '3',
        reminderTime: '08:00',
      });
      load();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSaving(false);
    }
  };

  const handlePay = async (id: string) => {
    const amount = Number(payAmount);
    if (!amount || amount <= 0) {
      showToast('Nhập số tiền đã trả lớn hơn 0 nha!', 'error');
      return;
    }
    try {
      await wealthService.liabilities.pay(id, amount);
      showToast('Đã ghi nhận thanh toán khoản nợ!', 'success');
      setPayingId(null);
      setPayAmount('');
      load();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    }
  };

  const handleDelete = async (id: string) => {
    try {
      await wealthService.liabilities.delete(id);
      showToast('Đã xóa khoản nợ.', 'success');
      load();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    }
  };

  return (
    <div className="space-y-5">
      <div className="ff-surface p-5 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs text-muted">Tổng dư nợ cá nhân hiện tại</p>
          <p className="mt-1 font-outlier num text-2xl font-bold text-error-ink">
            {formatWealthCurrency(totalDebt, isHidden)}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowForm(!showForm)}
          className="ff-btn-primary"
        >
          <Plus className="h-4 w-4" aria-hidden="true" />
          <span>{showForm ? 'Đóng biểu mẫu' : 'Thêm khoản nợ'}</span>
        </button>
      </div>

      {showForm && (
        <form onSubmit={handleCreate} className="ff-surface shadow-card p-6 space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="debt-name" className="mb-1.5 block text-sm font-medium text-ink-2">
                Tên khoản nợ
              </label>
              <input
                id="debt-name"
                type="text"
                required
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                placeholder="VD: Vay mua nhà, Trả góp 0%…"
                className="ff-input"
              />
            </div>
            <div>
              <label htmlFor="debt-type" className="mb-1.5 block text-sm font-medium text-ink-2">
                Loại nợ
              </label>
              <select
                id="debt-type"
                value={form.liabilityType}
                onChange={(e) =>
                  setForm({ ...form, liabilityType: e.target.value as LiabilityItem['liabilityType'] })
                }
                className="ff-input"
              >
                {(Object.keys(LIABILITY_LABELS) as LiabilityItem['liabilityType'][]).map((k) => (
                  <option key={k} value={k}>
                    {LIABILITY_LABELS[k]}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="debt-lender" className="mb-1.5 block text-sm font-medium text-ink-2">
                Bên cho vay (tùy chọn)
              </label>
              <input
                id="debt-lender"
                type="text"
                value={form.lender}
                onChange={(e) => setForm({ ...form, lender: e.target.value })}
                placeholder="VD: Vietcombank, VPBank…"
                className="ff-input"
              />
            </div>
            <div>
              <label htmlFor="debt-balance" className="mb-1.5 block text-sm font-medium text-ink-2">
                Dư nợ còn lại (VND)
              </label>
              <input
                id="debt-balance"
                type="number"
                required
                min="0"
                value={form.remainingBalance}
                onChange={(e) => setForm({ ...form, remainingBalance: e.target.value })}
                className="ff-input font-outlier num"
              />
            </div>
            <div>
              <label htmlFor="debt-rate" className="mb-1.5 block text-sm font-medium text-ink-2">
                Lãi suất (%/năm, tùy chọn)
              </label>
              <input
                id="debt-rate"
                type="number"
                min="0"
                max="100"
                step="0.1"
                value={form.annualInterestRate}
                onChange={(e) => setForm({ ...form, annualInterestRate: e.target.value })}
                className="ff-input font-outlier num"
              />
            </div>
            <div>
              <label htmlFor="debt-monthly" className="mb-1.5 block text-sm font-medium text-ink-2">
                Số tiền trả mỗi tháng (VND, tùy chọn)
              </label>
              <input
                id="debt-monthly"
                type="number"
                min="0"
                value={form.monthlyPayment}
                onChange={(e) => setForm({ ...form, monthlyPayment: e.target.value })}
                placeholder="VD: 5000000"
                className="ff-input font-outlier num placeholder:font-body"
              />
            </div>
            <div>
              <label htmlFor="debt-due" className="mb-1.5 block text-sm font-medium text-ink-2">
                Ngày đến hạn hàng tháng (1–28)
              </label>
              <input
                id="debt-due"
                type="number"
                min="1"
                max="28"
                value={form.dueDayOfMonth}
                onChange={(e) => setForm({ ...form, dueDayOfMonth: e.target.value })}
                className="ff-input font-outlier num"
              />
            </div>
            {form.dueDayOfMonth && (
              <>
                <label className="flex cursor-pointer items-center gap-3 text-sm text-ink-2 sm:self-end sm:pb-2.5">
                  <input
                    type="checkbox"
                    checked={form.remindByEmail}
                    onChange={(e) => setForm({ ...form, remindByEmail: e.target.checked })}
                    className="h-4 w-4 accent-accent"
                  />
                  <span>Tự động gửi email nhắc trả nợ</span>
                </label>
                {form.remindByEmail && (
                  <>
                    <div>
                      <label htmlFor="debt-remind-days" className="mb-1.5 block text-sm font-medium text-ink-2">
                        Nhắc trước hạn (ngày, 0–14)
                      </label>
                      <input
                        id="debt-remind-days"
                        type="number"
                        min="0"
                        max="14"
                        value={form.remindDaysBefore}
                        onChange={(e) => setForm({ ...form, remindDaysBefore: e.target.value })}
                        className="ff-input font-outlier num"
                      />
                    </div>
                    <div>
                      <label htmlFor="debt-remind-time" className="mb-1.5 block text-sm font-medium text-ink-2">
                        Giờ gửi email (giờ VN)
                      </label>
                      <input
                        id="debt-remind-time"
                        type="time"
                        value={form.reminderTime}
                        onChange={(e) => setForm({ ...form, reminderTime: e.target.value })}
                        className="ff-input font-outlier num"
                      />
                    </div>
                  </>
                )}
              </>
            )}
          </div>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setShowForm(false)} className="ff-btn-secondary">
              Hủy
            </button>
            <button type="submit" disabled={saving} className="ff-btn-primary">
              {saving && <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />}
              <span>Lưu khoản nợ</span>
            </button>
          </div>
        </form>
      )}

      {loading ? (
        <div className="ff-surface h-32 animate-pulse motion-reduce:animate-none" />
      ) : items.length === 0 ? (
        <section className="ff-surface p-10 text-center">
          <div className="mx-auto mb-3 flex h-11 w-11 items-center justify-center rounded-input bg-success-soft text-success-ink">
            <CreditCard className="h-5 w-5" aria-hidden="true" />
          </div>
          <p className="text-sm font-semibold text-ink">Bạn không có khoản nợ nào được ghi nhận</p>
          <p className="mt-1 text-xs text-muted">
            Nếu có khoản vay, trả góp hoặc thẻ tín dụng, thêm vào đây để tính đúng Tài sản ròng thực (Net Worth).
          </p>
        </section>
      ) : (
        <div className="space-y-3">
          {items.map((item) => (
            <article key={item.id} className="ff-surface shadow-card p-5 space-y-3">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <h3 className="font-display text-base font-bold text-ink">{item.name}</h3>
                    <span className="rounded-pill bg-paper-2 px-2.5 py-0.5 text-xs font-medium text-ink-2">
                      {LIABILITY_LABELS[item.liabilityType]}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-muted">
                    {[
                      item.lender,
                      item.annualInterestRate !== null ? `Lãi suất ${item.annualInterestRate}%/năm` : null,
                      item.dueDayOfMonth ? `Hạn trả: ngày ${item.dueDayOfMonth} hàng tháng` : null,
                      item.dueDayOfMonth && item.remindByEmail
                        ? `Nhắc email lúc ${item.reminderTime || '08:00'} (trước ${item.remindDaysBefore ?? 3} ngày)`
                        : null,
                    ]
                      .filter(Boolean)
                      .join(' · ')}
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-3">
                  <p className="font-outlier num text-lg font-semibold text-error-ink">
                    {formatWealthCurrency(toNumber(item.remainingBalance), isHidden)}
                  </p>
                  <button
                    type="button"
                    onClick={() => {
                      setPayingId(payingId === item.id ? null : item.id);
                      setPayAmount(item.monthlyPayment ? String(item.monthlyPayment) : '');
                    }}
                    className="ff-btn-secondary min-h-[36px] px-3 text-xs"
                  >
                    <Check className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Trả bớt</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => handleDelete(item.id)}
                    aria-label={`Xóa khoản nợ ${item.name}`}
                    className="flex h-9 w-9 items-center justify-center rounded-input border border-rule text-muted hover:bg-error-soft hover:text-error-ink"
                  >
                    <Trash2 className="h-4 w-4" aria-hidden="true" />
                  </button>
                </div>
              </div>

              {payingId === item.id && (
                <div className="flex flex-col gap-2 border-t border-rule pt-3 sm:flex-row sm:items-center">
                  <input
                    type="number"
                    min="1"
                    value={payAmount}
                    onChange={(e) => setPayAmount(e.target.value)}
                    placeholder="Số tiền đã trả (VND)"
                    className="ff-input max-w-xs font-outlier num placeholder:font-body"
                  />
                  <button
                    type="button"
                    onClick={() => handlePay(item.id)}
                    className="ff-btn-primary min-h-[40px]"
                  >
                    Xác nhận đã trả
                  </button>
                </div>
              )}
            </article>
          ))}
        </div>
      )}
    </div>
  );
}

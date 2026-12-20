'use client';

import { useCallback, useEffect, useState } from 'react';
import { Lock, Loader2, ShieldCheck } from 'lucide-react';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import { WEALTH_ENABLED } from '@/lib/workspaces';
import { lockWealthSession, markWealthUnlocked, type WealthPinStatus } from '@/lib/wealthPin';

export function WealthPinSettingsSection() {
  const { showToast } = useToast();
  const [status, setStatus] = useState<WealthPinStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [mode, setMode] = useState<'idle' | 'setup' | 'change' | 'disable'>('idle');
  const [submitting, setSubmitting] = useState(false);

  const [pin, setPin] = useState('');
  const [confirmPin, setConfirmPin] = useState('');
  const [oldPin, setOldPin] = useState('');
  const [accountPassword, setAccountPassword] = useState('');

  const loadStatus = useCallback(async () => {
    if (!WEALTH_ENABLED) {
      setLoading(false);
      return;
    }
    try {
      const response = await wealthService.pin.getStatus();
      setStatus(response.data);
    } catch {
      // Ignore quietly on profile screen
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadStatus();
  }, [loadStatus]);

  if (!WEALTH_ENABLED) return null;

  const resetForms = () => {
    setPin('');
    setConfirmPin('');
    setOldPin('');
    setAccountPassword('');
    setMode('idle');
  };

  const handleSetup = async (e: React.FormEvent) => {
    e.preventDefault();
    if (pin !== confirmPin) {
      showToast('Mã khóa xác nhận chưa khớp nha!', 'error');
      return;
    }
    setSubmitting(true);
    try {
      const res = await wealthService.pin.setup({ pin, autoLockMinutes: 15 });
      setStatus(res.data);
      markWealthUnlocked();
      showToast('Đã bật mã khóa 6 số cho Tài sản cá nhân!', 'success');
      resetForms();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleChange = async (e: React.FormEvent) => {
    e.preventDefault();
    if (pin !== confirmPin) {
      showToast('Mã khóa mới xác nhận chưa khớp nha!', 'error');
      return;
    }
    setSubmitting(true);
    try {
      const res = await wealthService.pin.change({ oldPin, newPin: pin });
      setStatus(res.data);
      showToast('Đã đổi mã khóa 6 số thành công!', 'success');
      resetForms();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDisable = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const res = await wealthService.pin.reset({ accountPassword, newPin: null });
      setStatus(res.data);
      lockWealthSession();
      showToast('Đã tắt mã khóa 6 số.', 'success');
      resetForms();
    } catch (err: any) {
      showToast(getErrorMessage(err), 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const digitsOnly = (value: string) => value.replace(/\D/g, '').slice(0, 6);

  return (
    <section className="ff-surface shadow-card overflow-hidden">
      <div className="px-6 py-4 border-b border-rule bg-paper-2/60 flex items-center justify-between gap-2">
        <div className="flex items-center gap-2.5">
          <Lock className="h-4 w-4 text-accent" aria-hidden="true" />
          <h3 className="font-display text-base font-bold text-ink">Mã khóa 6 số (Tài sản cá nhân)</h3>
        </div>
        {status?.hasPin && (
          <span className="inline-flex items-center gap-1 rounded-pill bg-success-soft px-2.5 py-0.5 text-xs font-semibold text-success-ink">
            <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Đang bật</span>
          </span>
        )}
      </div>

      <div className="p-6 space-y-4">
        {loading ? (
          <p className="text-sm text-muted">Đang tải trạng thái bảo mật…</p>
        ) : mode === 'idle' ? (
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <p className="text-sm text-muted">
              {status?.hasPin
                ? `Tự động khóa sau ${status.autoLockMinutes} phút không thao tác hoặc khi đóng trình duyệt.`
                : 'Bảo vệ số dư và danh mục tài sản riêng bằng mã PIN 6 chữ số (mã hóa BCrypt).'}
            </p>
            <div className="flex flex-wrap gap-2 shrink-0">
              {!status?.hasPin ? (
                <button type="button" onClick={() => setMode('setup')} className="ff-btn-primary">
                  Bật mã khóa 6 số
                </button>
              ) : (
                <>
                  <button type="button" onClick={() => setMode('change')} className="ff-btn-secondary">
                    Đổi mã khóa
                  </button>
                  <button type="button" onClick={() => setMode('disable')} className="ff-btn-danger">
                    Tắt mã khóa
                  </button>
                </>
              )}
            </div>
          </div>
        ) : mode === 'setup' ? (
          <form onSubmit={handleSetup} className="space-y-4">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="pin-setup-new" className="mb-1.5 block text-sm font-medium text-ink-2">
                  Mã khóa 6 số
                </label>
                <input
                  id="pin-setup-new"
                  type="password"
                  inputMode="numeric"
                  required
                  minLength={6}
                  maxLength={6}
                  value={pin}
                  onChange={(e) => setPin(digitsOnly(e.target.value))}
                  placeholder="Nhập 6 chữ số"
                  className="ff-input font-outlier num placeholder:font-body"
                />
              </div>
              <div>
                <label htmlFor="pin-setup-confirm" className="mb-1.5 block text-sm font-medium text-ink-2">
                  Nhập lại mã khóa
                </label>
                <input
                  id="pin-setup-confirm"
                  type="password"
                  inputMode="numeric"
                  required
                  minLength={6}
                  maxLength={6}
                  value={confirmPin}
                  onChange={(e) => setConfirmPin(digitsOnly(e.target.value))}
                  placeholder="Nhập lại 6 chữ số"
                  className="ff-input font-outlier num placeholder:font-body"
                />
              </div>
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" disabled={submitting} onClick={resetForms} className="ff-btn-secondary">
                Hủy
              </button>
              <button type="submit" disabled={submitting || pin.length !== 6} className="ff-btn-primary">
                {submitting && <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />}
                <span>{submitting ? 'Đang lưu…' : 'Lưu mã khóa'}</span>
              </button>
            </div>
          </form>
        ) : mode === 'change' ? (
          <form onSubmit={handleChange} className="space-y-4">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label htmlFor="pin-change-old" className="mb-1.5 block text-sm font-medium text-ink-2">
                  Mã khóa cũ
                </label>
                <input
                  id="pin-change-old"
                  type="password"
                  inputMode="numeric"
                  required
                  minLength={6}
                  maxLength={6}
                  value={oldPin}
                  onChange={(e) => setOldPin(digitsOnly(e.target.value))}
                  placeholder="6 chữ số cũ"
                  className="ff-input font-outlier num placeholder:font-body"
                />
              </div>
              <div>
                <label htmlFor="pin-change-new" className="mb-1.5 block text-sm font-medium text-ink-2">
                  Mã khóa mới
                </label>
                <input
                  id="pin-change-new"
                  type="password"
                  inputMode="numeric"
                  required
                  minLength={6}
                  maxLength={6}
                  value={pin}
                  onChange={(e) => setPin(digitsOnly(e.target.value))}
                  placeholder="6 chữ số mới"
                  className="ff-input font-outlier num placeholder:font-body"
                />
              </div>
              <div>
                <label htmlFor="pin-change-confirm" className="mb-1.5 block text-sm font-medium text-ink-2">
                  Xác nhận mã mới
                </label>
                <input
                  id="pin-change-confirm"
                  type="password"
                  inputMode="numeric"
                  required
                  minLength={6}
                  maxLength={6}
                  value={confirmPin}
                  onChange={(e) => setConfirmPin(digitsOnly(e.target.value))}
                  placeholder="Nhập lại 6 số"
                  className="ff-input font-outlier num placeholder:font-body"
                />
              </div>
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" disabled={submitting} onClick={resetForms} className="ff-btn-secondary">
                Hủy
              </button>
              <button type="submit" disabled={submitting} className="ff-btn-primary">
                {submitting && <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />}
                <span>{submitting ? 'Đang cập nhật…' : 'Cập nhật mã khóa'}</span>
              </button>
            </div>
          </form>
        ) : (
          <form onSubmit={handleDisable} className="space-y-4">
            <div>
              <label htmlFor="pin-disable-pwd" className="mb-1.5 block text-sm font-medium text-ink-2">
                Xác nhận bằng mật khẩu tài khoản
              </label>
              <input
                id="pin-disable-pwd"
                type="password"
                required
                autoComplete="current-password"
                value={accountPassword}
                onChange={(e) => setAccountPassword(e.target.value)}
                placeholder="Nhập mật khẩu đăng nhập FinFlow"
                className="ff-input"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" disabled={submitting} onClick={resetForms} className="ff-btn-secondary">
                Hủy
              </button>
              <button type="submit" disabled={submitting} className="ff-btn-danger">
                {submitting && <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />}
                <span>{submitting ? 'Đang tắt…' : 'Xác nhận tắt khóa'}</span>
              </button>
            </div>
          </form>
        )}
      </div>
    </section>
  );
}

'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import { Lock, Loader2, KeyRound, ShieldCheck } from 'lucide-react';
import { useToast } from '@/contexts/ToastContext';
import { getErrorMessage, wealthService } from '@/services/api';
import {
  WEALTH_LOCK_EVENT,
  isWealthSessionUnlocked,
  lockWealthSession,
  markWealthUnlocked,
  touchWealthActivity,
  type WealthPinStatus,
} from '@/lib/wealthPin';

export function WealthPinGate({ children }: { children: React.ReactNode }) {
  const { showToast } = useToast();
  const [status, setStatus] = useState<WealthPinStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [unlocked, setUnlocked] = useState(false);

  const [digits, setDigits] = useState<string[]>(['', '', '', '', '', '']);
  const [verifying, setVerifying] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const [resetMode, setResetMode] = useState(false);
  const [accountPassword, setAccountPassword] = useState('');
  const [newPin, setNewPin] = useState('');
  const [resetting, setResetting] = useState(false);

  const inputRefs = useRef<Array<HTMLInputElement | null>>([]);

  const loadStatus = useCallback(async () => {
    try {
      const response = await wealthService.pin.getStatus();
      const nextStatus: WealthPinStatus = response.data;
      setStatus(nextStatus);
      if (!nextStatus.hasPin) {
        setUnlocked(true);
      } else {
        setUnlocked(isWealthSessionUnlocked(nextStatus.autoLockMinutes));
      }
    } catch {
      // Nếu lỗi mạng tạm thời, không tự động mở khóa dữ liệu nhạy cảm
      setUnlocked(false);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadStatus();
  }, [loadStatus]);

  useEffect(() => {
    const syncLock = () => {
      if (!status?.hasPin) return;
      setUnlocked(isWealthSessionUnlocked(status.autoLockMinutes));
    };
    window.addEventListener(WEALTH_LOCK_EVENT, syncLock);
    return () => window.removeEventListener(WEALTH_LOCK_EVENT, syncLock);
  }, [status]);

  // Theo dõi idle timeout để tự động khóa lại sau autoLockMinutes phút không thao tác
  useEffect(() => {
    if (!status?.hasPin || !unlocked) return;
    const onActivity = () => touchWealthActivity();
    const events: Array<keyof WindowEventMap> = ['click', 'keydown', 'scroll'];
    events.forEach((evt) => window.addEventListener(evt, onActivity, { passive: true }));

    const interval = window.setInterval(() => {
      if (!isWealthSessionUnlocked(status.autoLockMinutes)) {
        lockWealthSession();
        setUnlocked(false);
      }
    }, 30_000);

    return () => {
      events.forEach((evt) => window.removeEventListener(evt, onActivity));
      window.clearInterval(interval);
    };
  }, [status, unlocked]);

  const submitPin = useCallback(
    async (pinValue: string) => {
      if (verifying || pinValue.length !== 6) return;
      setVerifying(true);
      setErrorMessage(null);
      try {
        await wealthService.pin.verify({ pin: pinValue });
        markWealthUnlocked();
        setUnlocked(true);
        setDigits(['', '', '', '', '', '']);
      } catch (err: any) {
        setErrorMessage(getErrorMessage(err));
        setDigits(['', '', '', '', '', '']);
        inputRefs.current[0]?.focus();
        loadStatus();
      } finally {
        setVerifying(false);
      }
    },
    [verifying, loadStatus]
  );

  const handleDigitChange = (index: number, raw: string) => {
    const cleaned = raw.replace(/\D/g, '');
    if (!cleaned) {
      const next = [...digits];
      next[index] = '';
      setDigits(next);
      return;
    }

    // Hỗ trợ dán cả chuỗi 6 số
    if (cleaned.length > 1) {
      const pasted = cleaned.slice(0, 6).split('');
      const next = ['', '', '', '', '', ''];
      pasted.forEach((ch, idx) => {
        next[idx] = ch;
      });
      setDigits(next);
      if (pasted.length === 6) {
        submitPin(next.join(''));
      } else {
        inputRefs.current[Math.min(pasted.length, 5)]?.focus();
      }
      return;
    }

    const next = [...digits];
    next[index] = cleaned;
    setDigits(next);
    if (index < 5) {
      inputRefs.current[index + 1]?.focus();
    } else {
      const fullPin = next.join('');
      if (fullPin.length === 6) {
        submitPin(fullPin);
      }
    }
  };

  const handleKeyDown = (index: number, event: React.KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Backspace' && !digits[index] && index > 0) {
      inputRefs.current[index - 1]?.focus();
    }
  };

  const handleResetPin = async (event: React.FormEvent) => {
    event.preventDefault();
    setResetting(true);
    setErrorMessage(null);
    try {
      const trimmedNewPin = newPin.trim();
      const response = await wealthService.pin.reset({
        accountPassword,
        newPin: trimmedNewPin ? trimmedNewPin : null,
      });
      setStatus(response.data);
      markWealthUnlocked();
      setUnlocked(true);
      setResetMode(false);
      setAccountPassword('');
      setNewPin('');
      showToast(
        trimmedNewPin ? 'Đã đặt lại mã khóa 6 số mới!' : 'Đã tắt mã khóa 6 số.',
        'success'
      );
    } catch (err: any) {
      setErrorMessage(getErrorMessage(err));
    } finally {
      setResetting(false);
    }
  };

  if (loading) {
    return (
      <div className="flex min-h-[50dvh] flex-col items-center justify-center gap-3 text-muted">
        <Loader2 className="h-6 w-6 animate-spin text-accent motion-reduce:animate-none" aria-hidden="true" />
        <p className="text-sm">Đang kiểm tra bảo mật không gian Tài sản…</p>
      </div>
    );
  }

  if (unlocked || !status?.hasPin) {
    return <>{children}</>;
  }

  return (
    <section className="ff-surface mx-auto mt-6 max-w-md p-6 sm:p-8 shadow-card">
      <div className="text-center">
        <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-input bg-accent-soft text-accent">
          {resetMode ? (
            <KeyRound className="h-6 w-6" aria-hidden="true" />
          ) : (
            <Lock className="h-6 w-6" aria-hidden="true" />
          )}
        </div>
        <h1 className="font-display text-xl font-bold text-ink">
          {resetMode ? 'Đặt lại mã khóa 6 số' : 'Nhập mã khóa Tài sản'}
        </h1>
        <p className="mt-1.5 text-sm text-muted">
          {resetMode
            ? 'Xác nhận bằng mật khẩu đăng nhập tài khoản để đặt mã mới hoặc tắt khóa.'
            : 'Không gian Tài sản cá nhân đang được bảo vệ bằng mã khóa 6 số.'}
        </p>
      </div>

      {errorMessage && (
        <p role="alert" className="mt-4 rounded-input bg-error-soft px-3.5 py-2.5 text-xs font-medium text-error-ink">
          {errorMessage}
        </p>
      )}

      {!resetMode ? (
        <div className="mt-6 space-y-5">
          <div className="grid grid-cols-6 gap-2" aria-label="Nhập 6 chữ số mã khóa">
            {digits.map((digit, index) => (
              <input
                key={index}
                ref={(el) => {
                  inputRefs.current[index] = el;
                }}
                type="password"
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={6}
                disabled={verifying || status.locked}
                value={digit}
                aria-label={`Chữ số thứ ${index + 1}`}
                onChange={(e) => handleDigitChange(index, e.target.value)}
                onKeyDown={(e) => handleKeyDown(index, e)}
                className="ff-input h-12 px-0 text-center font-outlier text-lg font-bold num"
              />
            ))}
          </div>

          <button
            type="button"
            disabled={verifying || status.locked || digits.join('').length !== 6}
            onClick={() => submitPin(digits.join(''))}
            className="ff-btn-primary w-full"
          >
            {verifying ? (
              <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />
            ) : (
              <ShieldCheck className="h-4 w-4" aria-hidden="true" />
            )}
            <span>{verifying ? 'Đang xác thực…' : 'Mở khóa'}</span>
          </button>

          <div className="flex items-center justify-between text-xs text-muted">
            <span>
              {status.locked
                ? 'Đang tạm khóa 15 phút do nhập sai nhiều lần.'
                : `Còn ${status.remainingAttempts} lần thử.`}
            </span>
            <button
              type="button"
              onClick={() => {
                setErrorMessage(null);
                setResetMode(true);
              }}
              className="font-semibold text-accent hover:text-accent-deep"
            >
              Quên mã PIN?
            </button>
          </div>
        </div>
      ) : (
        <form onSubmit={handleResetPin} className="mt-5 space-y-4">
          <div>
            <label htmlFor="pin-reset-pwd" className="mb-1.5 block text-sm font-medium text-ink-2">
              Mật khẩu tài khoản
            </label>
            <input
              id="pin-reset-pwd"
              type="password"
              required
              autoComplete="current-password"
              value={accountPassword}
              onChange={(e) => setAccountPassword(e.target.value)}
              placeholder="Nhập mật khẩu đăng nhập FinFlow"
              className="ff-input"
            />
          </div>

          <div>
            <label htmlFor="pin-reset-new" className="mb-1.5 block text-sm font-medium text-ink-2">
              Mã khóa 6 số mới (để trống nếu muốn tắt khóa)
            </label>
            <input
              id="pin-reset-new"
              type="password"
              inputMode="numeric"
              maxLength={6}
              value={newPin}
              onChange={(e) => setNewPin(e.target.value.replace(/\D/g, '').slice(0, 6))}
              placeholder="VD: 123456"
              className="ff-input font-outlier num placeholder:font-body"
            />
          </div>

          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <button
              type="button"
              disabled={resetting}
              onClick={() => {
                setErrorMessage(null);
                setResetMode(false);
              }}
              className="ff-btn-secondary w-full sm:w-auto"
            >
              Quay lại
            </button>
            <button type="submit" disabled={resetting} className="ff-btn-primary w-full sm:w-auto">
              {resetting && (
                <Loader2 className="h-4 w-4 animate-spin motion-reduce:animate-none" aria-hidden="true" />
              )}
              <span>{resetting ? 'Đang xử lý…' : 'Xác nhận'}</span>
            </button>
          </div>
        </form>
      )}
    </section>
  );
}

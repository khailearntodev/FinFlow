export interface WealthPinStatus {
  hasPin: boolean;
  locked: boolean;
  lockedUntil: string | null;
  remainingAttempts: number;
  autoLockMinutes: number;
}

const UNLOCKED_AT_KEY = 'finflow_wealth_unlocked_at';
export const WEALTH_LOCK_EVENT = 'finflow-wealth-lock-change';

function dispatchLockChange() {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new Event(WEALTH_LOCK_EVENT));
  }
}

export function markWealthUnlocked() {
  if (typeof window === 'undefined') return;
  try {
    window.sessionStorage.setItem(UNLOCKED_AT_KEY, String(Date.now()));
    dispatchLockChange();
  } catch {
    // Ignore sessionStorage errors
  }
}

export function touchWealthActivity() {
  if (typeof window === 'undefined') return;
  try {
    if (window.sessionStorage.getItem(UNLOCKED_AT_KEY)) {
      window.sessionStorage.setItem(UNLOCKED_AT_KEY, String(Date.now()));
    }
  } catch {
    // Ignore sessionStorage errors
  }
}

export function lockWealthSession() {
  if (typeof window === 'undefined') return;
  try {
    window.sessionStorage.removeItem(UNLOCKED_AT_KEY);
    dispatchLockChange();
  } catch {
    // Ignore sessionStorage errors
  }
}

export function isWealthSessionUnlocked(autoLockMinutes = 15): boolean {
  if (typeof window === 'undefined') return false;
  try {
    const raw = window.sessionStorage.getItem(UNLOCKED_AT_KEY);
    if (!raw) return false;
    const timestamp = Number(raw);
    if (!Number.isFinite(timestamp)) return false;
    const maxAgeMs = Math.max(1, autoLockMinutes) * 60 * 1000;
    if (Date.now() - timestamp > maxAgeMs) {
      window.sessionStorage.removeItem(UNLOCKED_AT_KEY);
      return false;
    }
    return true;
  } catch {
    return false;
  }
}

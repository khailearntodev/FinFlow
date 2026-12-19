'use client';

import { Eye, EyeOff } from 'lucide-react';
import { usePrivacy } from '@/contexts/PrivacyContext';

export function PrivacyToggleButton() {
  const { isHidden, togglePrivacy } = usePrivacy();

  return (
    <button
      type="button"
      onClick={togglePrivacy}
      aria-pressed={isHidden}
      className="ff-btn-secondary"
    >
      {isHidden ? (
        <EyeOff className="h-4 w-4" aria-hidden="true" />
      ) : (
        <Eye className="h-4 w-4" aria-hidden="true" />
      )}
      <span>{isHidden ? 'Hiện số dư' : 'Ẩn số dư'}</span>
    </button>
  );
}

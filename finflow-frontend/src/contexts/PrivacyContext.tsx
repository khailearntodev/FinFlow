'use client';

import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';

const PRIVACY_KEY = 'finflow_privacy_mode';

interface PrivacyContextType {
  isHidden: boolean;
  togglePrivacy: () => void;
}

const PrivacyContext = createContext<PrivacyContextType | undefined>(undefined);

export const PrivacyProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [isHidden, setIsHidden] = useState(false);

  useEffect(() => {
    try {
      setIsHidden(window.localStorage.getItem(PRIVACY_KEY) === '1');
    } catch {
      // Bỏ qua lỗi truy cập storage
    }
  }, []);

  const togglePrivacy = useCallback(() => {
    setIsHidden((previous) => {
      const next = !previous;
      try {
        window.localStorage.setItem(PRIVACY_KEY, next ? '1' : '0');
      } catch {
        // Bỏ qua lỗi truy cập storage
      }
      return next;
    });
  }, []);

  return (
    <PrivacyContext.Provider value={{ isHidden, togglePrivacy }}>
      {children}
    </PrivacyContext.Provider>
  );
};

export const usePrivacy = () => {
  const context = useContext(PrivacyContext);
  if (context === undefined) {
    throw new Error('usePrivacy must be used within a PrivacyProvider');
  }
  return context;
};

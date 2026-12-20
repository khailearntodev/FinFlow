'use client';

import { useEffect } from 'react';
import { useRouter } from 'next/navigation';
import { WEALTH_ENABLED } from '@/lib/workspaces';
import { WealthPinGate } from '@/components/wealth/WealthPinGate';

export default function WealthLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter();

  useEffect(() => {
    if (!WEALTH_ENABLED) {
      router.replace('/dashboard');
    }
  }, [router]);

  if (!WEALTH_ENABLED) return null;

  return <WealthPinGate>{children}</WealthPinGate>;
}

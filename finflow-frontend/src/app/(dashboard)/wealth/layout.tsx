'use client';

import { useEffect } from 'react';
import { useRouter } from 'next/navigation';
import { WEALTH_ENABLED } from '@/lib/workspaces';

export default function WealthLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter();

  useEffect(() => {
    if (!WEALTH_ENABLED) {
      router.replace('/dashboard');
    }
  }, [router]);

  if (!WEALTH_ENABLED) return null;

  return <>{children}</>;
}

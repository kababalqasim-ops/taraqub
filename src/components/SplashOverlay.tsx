import React, { useEffect, useState } from 'react';
import { APP_VERSION_NAME } from '../types/taraqqub';
import { BrandMark } from './BrandMark';
import { BroadcastBackdrop } from './BroadcastBackdrop';

interface SplashOverlayProps {
  visible: boolean;
  onFinished: () => void;
}

export const SplashOverlay: React.FC<SplashOverlayProps> = ({ visible, onFinished }) => {
  const [wordVisible, setWordVisible] = useState(false);

  useEffect(() => {
    if (!visible) return;
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reduced) {
      setWordVisible(true);
      const t = window.setTimeout(onFinished, 250);
      return () => window.clearTimeout(t);
    }
    const t1 = window.setTimeout(() => setWordVisible(true), 860);
    const t2 = window.setTimeout(onFinished, 1580);
    return () => {
      window.clearTimeout(t1);
      window.clearTimeout(t2);
    };
  }, [visible, onFinished]);

  if (!visible) return null;

  return (
    <button
      type="button"
      onClick={onFinished}
      aria-label="تخطي المقدمة"
      className="fixed inset-0 z-50 block h-full w-full border-0 p-0 text-center focus-visible:outline-none"
    >
      <BroadcastBackdrop animated={false} className="flex h-full w-full flex-col items-center justify-center">
        <div className="flex flex-col items-center gap-3 px-6">
          <BrandMark size={168} animate />
          <span
            className="font-brand text-5xl font-bold text-[#F5FAF6] transition-all duration-400"
            style={{
              opacity: wordVisible ? 1 : 0,
              transform: wordVisible ? 'translateY(0)' : 'translateY(12px)',
            }}
          >
            ترقّب
          </span>
        </div>
        <span className="fixed bottom-6 left-1/2 -translate-x-1/2 text-xs font-medium text-[#F5FAF6]/55 tabular-nums">
          {APP_VERSION_NAME}
        </span>
      </BroadcastBackdrop>
    </button>
  );
};

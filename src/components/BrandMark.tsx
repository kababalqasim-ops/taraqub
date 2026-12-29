import React, { useEffect, useState } from 'react';

const BRAND_PARTS = [
  { src: '/assets/brand/brand_part_base.png', delay: 0, dx: -10, dy: 17, rot: -5 },
  { src: '/assets/brand/brand_part_ribbon.png', delay: 140, dx: 22, dy: 11, rot: 7 },
  { src: '/assets/brand/brand_part_slender.png', delay: 280, dx: -20, dy: 5, rot: -7 },
  { src: '/assets/brand/brand_part_upper.png', delay: 420, dx: 18, dy: -8, rot: 6 },
  { src: '/assets/brand/brand_part_cap.png', delay: 560, dx: 7, dy: -24, rot: -11 },
];

interface BrandMarkProps {
  size?: number;
  animate?: boolean;
  className?: string;
}

export const BrandMark: React.FC<BrandMarkProps> = ({ size = 48, animate = false, className = '' }) => {
  const [assembled, setAssembled] = useState(!animate);

  useEffect(() => {
    if (!animate) {
      setAssembled(true);
      return;
    }
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reduced) {
      setAssembled(true);
      return;
    }
    setAssembled(false);
    const id = window.requestAnimationFrame(() => {
      window.setTimeout(() => setAssembled(true), 1250);
    });
    return () => window.cancelAnimationFrame(id);
  }, [animate]);

  return (
    <div
      className={`relative shrink-0 overflow-hidden rounded-[4px] bg-[#0D1A2B] flex items-center justify-center ${className}`}
      style={{ width: size, height: size }}
      aria-label="شعار ترقّب"
    >
      {assembled ? (
        <img
          src="/assets/brand/taraqqub_icon_fg.png"
          alt="شعار ترقّب"
          className="h-full w-full object-contain"
          draggable={false}
        />
      ) : (
        BRAND_PARTS.map((part, i) => (
          <img
            key={part.src}
            src={part.src}
            alt=""
            aria-hidden="true"
            draggable={false}
            className="absolute inset-0 h-full w-full object-contain"
            style={{
              animation: `taraqqub-part-rise 520ms cubic-bezier(0.16, 1, 0.3, 1) ${part.delay}ms both`,
              transformOrigin: 'center center',
              zIndex: i + 1,
            }}
          />
        ))
      )}
    </div>
  );
};

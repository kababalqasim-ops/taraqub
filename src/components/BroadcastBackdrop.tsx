import React from 'react';

interface BroadcastBackdropProps {
  motionKey?: string | number;
  animated?: boolean;
  className?: string;
  children?: React.ReactNode;
}

export const BroadcastBackdrop: React.FC<BroadcastBackdropProps> = ({
  motionKey = 'static',
  animated = true,
  className = '',
  children,
}) => {
  return (
    <div className={`stage-backdrop relative overflow-hidden ${className}`}>
      {/* Warm copper ambient glow matching StudioDesign.kt */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0"
        style={{
          background:
            'radial-gradient(circle at 14% 12%, rgba(172, 111, 67, 0.24) 0%, rgba(172, 111, 67, 0) 58%)',
        }}
      />
      {/* Malwiya sweeping curve lines */}
      <svg
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 h-full w-full"
        viewBox="0 0 800 480"
        preserveAspectRatio="none"
      >
        {[0, 1, 2, 3, 4].map((i) => {
          const y = 384 + i * 26;
          return (
            <path
              key={i}
              d={`M -140 ${y} C 56 ${y - 8}, 408 ${y - 32}, 696 ${y - 112} C 832 ${y - 152}, 880 ${y - 178}, 900 ${y - 208}`}
              fill="none"
              stroke="rgba(244, 188, 145, 1)"
              strokeOpacity={0.058 + i * 0.012}
              strokeWidth="1.2"
            />
          );
        })}
        {animated && (
          <path
            key={String(motionKey)}
            d="M -140 436 C 56 428, 408 404, 696 324 C 832 284, 880 258, 900 228"
            fill="none"
            stroke="#F4BC91"
            strokeWidth="2.5"
            className="animate-copper-glint"
          />
        )}
      </svg>
      <div className="relative z-10">{children}</div>
    </div>
  );
};

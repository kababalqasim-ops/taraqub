import React from 'react';
import { WINNER_DISPLAY_MODES, WinnerDisplayMode } from '../types/taraqqub';

interface WinnerModeSwitcherProps {
  selectedMode: WinnerDisplayMode;
  onSelectMode: (mode: WinnerDisplayMode) => void;
}

const LayoutDiagram: React.FC<{ mode: WinnerDisplayMode; selected: boolean }> = ({ mode, selected }) => {
  const accent = selected ? '#F4BC91' : 'currentColor';
  const strokeColor = selected ? 'rgba(244, 188, 145, 0.7)' : 'currentColor';
  const fillSoft = selected ? 'rgba(244, 188, 145, 0.22)' : 'currentColor';
  const softOpacity = selected ? 1 : 0.14;

  const rect = (x: number, y: number, w: number, h: number, first = false, key?: string) => (
    <rect
      key={key}
      x={x}
      y={y}
      width={w}
      height={h}
      rx="1.5"
      fill={first ? accent : fillSoft}
      fillOpacity={first ? 1 : softOpacity}
      stroke={first ? 'none' : strokeColor}
      strokeOpacity={first ? 0 : 0.45}
      strokeWidth="1"
    />
  );

  return (
    <svg viewBox="0 0 100 48" className="h-11 w-full" aria-hidden="true">
      {mode === WinnerDisplayMode.PYRAMID && (
        <>
          {rect(36, 2, 28, 20, true, 'p1')}
          {rect(10, 28, 38, 17, false, 'p2')}
          {rect(52, 28, 38, 17, false, 'p3')}
        </>
      )}
      {mode === WinnerDisplayMode.CHAMPION && (
        <>
          {rect(13, 2, 74, 27, true, 'c1')}
          {rect(18, 34, 64, 5, false, 'c2')}
          {rect(18, 42, 64, 5, false, 'c3')}
        </>
      )}
      {mode === WinnerDisplayMode.SEQUENCE &&
        [0, 1, 2, 3].map((i) => rect(13, 2 + i * 11.5, 74, 8, i === 0, `s${i}`))}
      {mode === WinnerDisplayMode.STRIP &&
        [0, 1].flatMap((row) =>
          [0, 1].map((col) => rect(8 + col * 44, 4 + row * 22, 40, 16, row === 0 && col === 0, `st${row}${col}`))
        )}
      {mode === WinnerDisplayMode.GRID &&
        [0, 1].flatMap((row) =>
          [0, 1, 2].map((col) => rect(7 + col * 30, 3 + row * 23, 26, 19, row === 0 && col === 0, `g${row}${col}`))
        )}
      {mode === WinnerDisplayMode.AUTO_SIZE && (
        <>
          {rect(3, 10, 26, 26, true, 'a1')}
          {rect(52, 4, 19, 15, false, 'a2')}
          {rect(75, 4, 19, 15, false, 'a3')}
          {rect(52, 27, 19, 15, false, 'a4')}
          {rect(75, 27, 19, 15, false, 'a5')}
          <line x1="34" y1="24" x2="46" y2="24" stroke="currentColor" strokeWidth="1.8" />
        </>
      )}
      {mode === WinnerDisplayMode.AUTO_ROUND && (
        <>
          {rect(7, 3, 37, 17, true, 'r1')}
          {rect(7, 27, 17, 15, false, 'r2')}
          {rect(27, 27, 17, 15, false, 'r3')}
          {[0, 1, 2].map((i) => rect(59, 4 + i * 14, 34, 10, i === 0, `r_s${i}`))}
          <line x1="47" y1="24" x2="55" y2="24" stroke="currentColor" strokeWidth="1.8" />
        </>
      )}
    </svg>
  );
};

export const WinnerModeSwitcher: React.FC<WinnerModeSwitcherProps> = ({ selectedMode, onSelectMode }) => {
  return (
    <div role="radiogroup" aria-label="طريقة ترتيب الفائزين" className="grid grid-cols-2 gap-2 sm:grid-cols-3">
      {WINNER_DISPLAY_MODES.map(({ mode, label }) => {
        const selected = mode === selectedMode;
        return (
          <button
            key={mode}
            type="button"
            role="radio"
            aria-checked={selected}
            onClick={() => onSelectMode(mode)}
            className={`flex flex-col items-center gap-2 rounded-[4px] border px-2.5 py-2.5 text-center transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[var(--taraqqub-primary)] ${
              selected
                ? 'border-[var(--taraqqub-primary)] bg-[var(--taraqqub-primary-soft)] text-[var(--taraqqub-ink)]'
                : 'border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] text-[var(--taraqqub-ink-muted)] hover:border-[var(--taraqqub-border)] hover:text-[var(--taraqqub-ink)]'
            }`}
          >
            <LayoutDiagram mode={mode} selected={selected} />
            <span className="text-xs font-medium whitespace-nowrap">{label}</span>
          </button>
        );
      })}
    </div>
  );
};

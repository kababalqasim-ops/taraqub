import React, { useEffect, useRef, useState } from 'react';
import { Trophy } from 'lucide-react';
import { WinnerDisplayMode, type AudiencePresentation, type AudienceWinner } from '../types/taraqqub';
import { formatDeltaSeconds } from '../domain/arabicNormalizer';
import { BrandMark } from '../components/BrandMark';
import { BroadcastBackdrop } from '../components/BroadcastBackdrop';

interface BroadcastAudienceScreenProps {
  presentation: AudiencePresentation;
  backgroundPath: string;
  backgroundDim: number;
  onExit: () => void;
  onStart: () => void;
  onFinish: () => void;
  onNext: () => void;
}

function rankTint(rank: number): string {
  if (rank === 1) return '#F4BC91';
  if (rank === 2) return '#D7E1EE';
  if (rank === 3) return '#E3B397';
  return '#C2D0D7';
}

export const BroadcastAudienceScreen: React.FC<BroadcastAudienceScreenProps> = ({
  presentation: stage,
  backgroundPath,
  backgroundDim,
  onExit,
  onStart,
  onFinish,
  onNext,
}) => {
  const prevCountRef = useRef(stage.winners.length);
  const [flashTick, setFlashTick] = useState(0);
  const pressTimerRef = useRef<number | null>(null);

  useEffect(() => {
    if (stage.winners.length > prevCountRef.current) {
      setFlashTick((t) => t + 1);
    }
    prevCountRef.current = stage.winners.length;
  }, [stage.winners.length]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onExit();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onExit]);

  const startLongPress = () => {
    pressTimerRef.current = window.setTimeout(() => onExit(), 650);
  };

  const cancelLongPress = () => {
    if (pressTimerRef.current !== null) {
      window.clearTimeout(pressTimerRef.current);
      pressTimerRef.current = null;
    }
  };

  const renderWinners = () => {
    const list = stage.winners;
    if (stage.layout === WinnerDisplayMode.PYRAMID) {
      return (
        <div className="space-y-3">
          <StageWinnerHero winner={list[0]} />
          {list.length > 1 && (
            <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
              {list.slice(1, 3).map((w) => (
                <StageWinnerTile key={`rank_${w.rank}`} winner={w} />
              ))}
            </div>
          )}
          <div className="space-y-2">
            {list.slice(3).map((w) => (
              <StageWinnerRow key={`rank_${w.rank}`} winner={w} />
            ))}
          </div>
        </div>
      );
    }

    if (stage.layout === WinnerDisplayMode.CHAMPION) {
      return (
        <div className="space-y-3">
          <StageWinnerHero winner={list[0]} prominent />
          <div className="space-y-2">
            {list.slice(1).map((w) => (
              <StageWinnerRow key={`rank_${w.rank}`} winner={w} />
            ))}
          </div>
        </div>
      );
    }

    if (stage.layout === WinnerDisplayMode.STRIP) {
      return (
        <div className="grid grid-cols-2 gap-2.5 md:grid-cols-3">
          {list.map((w) => (
            <StageWinnerTile key={`strip_${w.rank}`} winner={w} compact />
          ))}
        </div>
      );
    }

    if (stage.layout === WinnerDisplayMode.GRID) {
      return (
        <div className="grid grid-cols-2 gap-2.5 md:grid-cols-3 lg:grid-cols-4">
          {list.map((w) => (
            <StageWinnerTile key={`grid_${w.rank}`} winner={w} />
          ))}
        </div>
      );
    }

    return (
      <div className="space-y-2">
        {list.map((w) => (
          <StageWinnerRow key={`seq_${w.rank}`} winner={w} />
        ))}
      </div>
    );
  };

  return (
    <div className="stage-backdrop relative flex min-h-screen w-full flex-col overflow-hidden text-[#F5FAF6]">
      <div className="pointer-events-none absolute inset-0">
        <BroadcastBackdrop motionKey={`${stage.questionCounter}_${stage.finished}`} className="h-full w-full" />
        {backgroundPath && (
          <>
            <img src={backgroundPath} alt="" className="absolute inset-0 h-full w-full object-cover" />
            <div
              className="absolute inset-0 bg-[#081724]"
              style={{ opacity: Math.max(0.5, Math.min(0.85, backgroundDim)) }}
            />
          </>
        )}
      </div>

      {/* Top broadcast header */}
      <div className="relative z-10 mx-auto flex w-full max-w-[940px] items-center gap-3 px-4 py-3">
        <button
          type="button"
          onPointerDown={startLongPress}
          onPointerUp={cancelLongPress}
          onPointerLeave={cancelLongPress}
          onDoubleClick={onExit}
          title="اضغط مطولًا أو انقر مرتين للعودة إلى المبدع"
          className="shrink-0 rounded-[4px] focus-visible:outline-2 focus-visible:outline-[#F4BC91]"
        >
          <BrandMark size={52} />
        </button>

        <div className="min-w-0 flex-1">
          <div className="font-brand text-2xl font-bold leading-tight text-[#FFF6E7]">ترقّب</div>
          {stage.brand !== 'ترقّب' && (
            <div className="truncate text-xs text-[#C2D0D7]">{stage.brand}</div>
          )}
        </div>

        <span
          className={`text-xs font-semibold whitespace-nowrap ${
            stage.invalid || stage.pending ? 'text-[#F4BC91]' : 'text-[#9ADDC1]'
          }`}
        >
          {stage.status}
        </span>

        <button
          type="button"
          onClick={onExit}
          className="rounded-[4px] border border-[#C2D0D7]/30 px-3 py-1.5 text-xs font-medium text-[#C2D0D7] transition-colors hover:border-[#FFF6E7]/60 hover:text-[#FFF6E7]"
        >
          العودة
        </button>
      </div>

      {stage.finished && !stage.invalid && (
        <div className="relative z-10 mx-auto flex w-full max-w-[940px] items-center gap-3 px-5 py-1.5">
          <div className="h-px flex-1 bg-[#F4BC91]/70" />
          <span className="text-sm font-semibold text-[#F4BC91]">ختام الجولة</span>
          <div className="h-px flex-1 bg-[#F4BC91]/70" />
        </div>
      )}

      {/* Main stage body */}
      <main className="relative z-10 mx-auto w-full max-w-[940px] flex-1 space-y-4 overflow-y-auto px-5 py-3">
        <div className="flex flex-col items-center gap-2 border-b border-[#F4BC91]/30 pb-4 text-center">
          {stage.logoPath && (
            <img
              src={stage.logoPath}
              alt="صورة البث"
              className="h-16 w-16 rounded-full object-cover ring-2 ring-[#F4BC91]/40"
            />
          )}
          <h1 className="text-3xl font-bold text-[#FFF6E7] sm:text-4xl">{stage.question}</h1>
          {(stage.questionCounter || stage.simulation) && (
            <div className="flex items-center gap-2 text-xs text-[#C2D0D7]">
              {stage.questionCounter && <span className="tabular-nums">{stage.questionCounter}</span>}
              {stage.questionCounter && stage.simulation && <span aria-hidden="true">·</span>}
              {stage.simulation && <span className="font-semibold text-[#F4BC91]">محاكاة</span>}
            </div>
          )}
        </div>

        {/* Accepted result signal cue */}
        <div
          key={flashTick}
          className={`flex min-h-[42px] items-center justify-between px-3 py-2 ${
            flashTick > 0 ? 'animate-arrival-flash' : ''
          }`}
        >
          <span className="text-xs text-[#C2D0D7]">الفائزون المسجّلون</span>
          <span className="text-xl font-bold text-[#F4BC91] tabular-nums">{stage.winners.length}</span>
        </div>

        {stage.winners.length === 0 ? (
          <div className="flex flex-col items-center gap-4 py-10 text-center">
            {!stage.invalid && !stage.pending ? (
              <BrandMark size={96} />
            ) : (
              <Trophy className="h-12 w-12 text-[#F4BC91]" />
            )}
            <h2 className="text-xl font-semibold text-[#FFF6E7]">
              {stage.invalid
                ? 'لا توجد نتيجة معتمدة'
                : stage.pending
                ? 'بانتظار تأكيد النتيجة'
                : 'لم يُسجّل فائز بعد'}
            </h2>
            {!stage.invalid && !stage.pending && stage.status === 'الجولة جارية' && (
              <div className="h-[3px] w-44 overflow-hidden bg-[#C2D0D7]/25">
                <div className="animate-listen-sweep h-full w-1/4 bg-[#F4BC91]" />
              </div>
            )}
          </div>
        ) : (
          <div className="space-y-3 pb-6">
            <div className="flex items-center gap-2">
              <Trophy className="h-5 w-5 text-[#F4BC91]" />
              <h2 className="text-lg font-semibold text-[#F5FAF6]">ترتيب الفائزين</h2>
            </div>
            {renderWinners()}
          </div>
        )}
      </main>

      {/* Bottom round control bar */}
      {(stage.canStart || stage.canFinish || stage.pending || stage.finished) && (
        <div className="relative z-10 border-t border-[#C2D0D7]/25 bg-[#091824]/60 px-4 py-3 backdrop-blur-sm">
          <button
            type="button"
            disabled={stage.finished ? !stage.canNext : stage.saving || (!stage.canStart && !stage.canFinish)}
            onClick={() => {
              if (stage.finished) onNext();
              else if (stage.canStart) onStart();
              else onFinish();
            }}
            className="mx-auto block min-h-[48px] w-full max-w-[520px] rounded-[4px] bg-[#F4BC91] px-4 py-2.5 text-sm font-bold text-[#24170F] transition-opacity hover:opacity-95 disabled:opacity-45"
          >
            {stage.saving
              ? 'جاري حفظ الجولة…'
              : stage.pending
              ? 'إعادة محاولة الحفظ'
              : stage.finished
              ? 'الجولة القادمة'
              : stage.canStart
              ? 'بدء الجولة'
              : 'إنهاء الجولة'}
          </button>
        </div>
      )}
    </div>
  );
};

const StageAvatar: React.FC<{ winner: AudienceWinner; size: number }> = ({ winner, size }) => {
  const tint = rankTint(winner.rank);
  return (
    <div
      className="relative flex shrink-0 items-center justify-center overflow-hidden rounded-full bg-[#244252] font-semibold text-[#F5FAF6]"
      style={{ width: size, height: size, border: `2px solid ${tint}` }}
    >
      <span>{winner.name.slice(0, 1)}</span>
      {winner.avatarUrl && (
        <img
          src={winner.avatarUrl}
          alt=""
          referrerPolicy="no-referrer"
          className="absolute inset-0 h-full w-full object-cover"
          onError={(e) => {
            e.currentTarget.style.display = 'none';
          }}
        />
      )}
    </div>
  );
};

const StageWinnerHero: React.FC<{ winner: AudienceWinner; prominent?: boolean }> = ({
  winner,
  prominent = false,
}) => (
  <div
    className={`animate-winner-enter relative overflow-hidden rounded-[6px] ${prominent ? 'py-7' : 'py-5'} px-4 text-center`}
    style={{
      background: 'linear-gradient(180deg, #254455 0%, #173144 75%, rgba(23,49,68,0.6) 100%)',
    }}
  >
    <div className="relative z-10 flex flex-col items-center gap-2">
      <span className="text-sm font-medium text-[#F4BC91]">المركز الأول</span>
      {winner.avatarUrl ? (
        <StageAvatar winner={winner} size={prominent ? 96 : 80} />
      ) : (
        <div className="text-5xl font-bold text-[#F4BC91] tabular-nums">{winner.rank}</div>
      )}
      <div className="max-w-full truncate text-2xl font-bold text-[#FFF6E7] sm:text-3xl">
        {winner.name}
      </div>
      <div dir="ltr" className="text-xl font-semibold text-[#F4BC91] tabular-nums">
        {formatDeltaSeconds(winner.elapsedMs)}
      </div>
    </div>
  </div>
);

const StageWinnerTile: React.FC<{ winner: AudienceWinner; compact?: boolean }> = ({
  winner,
  compact = false,
}) => {
  const tint = rankTint(winner.rank);
  const animate = winner.rank <= 8;
  return (
    <div
      className={`${animate ? 'animate-winner-enter' : ''} rounded-[6px] ${
        winner.rank === 1 ? 'bg-[#244252]' : 'bg-[#173144]'
      } ${compact ? 'p-3' : 'px-3 py-4 text-center'}`}
    >
      {compact ? (
        <div className="space-y-1.5">
          <div className="flex items-center gap-2">
            <span className="text-base font-bold tabular-nums" style={{ color: tint }}>
              {winner.rank}
            </span>
            {winner.avatarUrl && <StageAvatar winner={winner} size={32} />}
            <span className="min-w-0 flex-1 truncate text-sm font-medium text-[#FFF6E7]">
              {winner.name}
            </span>
          </div>
          <div dir="ltr" className="text-right text-xs font-semibold tabular-nums" style={{ color: tint }}>
            {formatDeltaSeconds(winner.elapsedMs)}
          </div>
        </div>
      ) : (
        <div className="flex flex-col items-center gap-2">
          <div className="flex items-center gap-2">
            <span className="text-2xl font-bold tabular-nums" style={{ color: tint }}>
              {winner.rank}
            </span>
            {winner.avatarUrl && <StageAvatar winner={winner} size={44} />}
          </div>
          <div className="max-w-full truncate text-sm font-medium text-[#F5FAF6]">{winner.name}</div>
          <div dir="ltr" className="text-xs font-semibold tabular-nums" style={{ color: tint }}>
            {formatDeltaSeconds(winner.elapsedMs)}
          </div>
        </div>
      )}
    </div>
  );
};

const StageWinnerRow: React.FC<{ winner: AudienceWinner }> = ({ winner }) => {
  const tint = rankTint(winner.rank);
  const animate = winner.rank <= 8;
  return (
    <div
      className={`${animate ? 'animate-winner-enter' : ''} flex items-center gap-3 rounded-[6px] px-3.5 py-3 ${
        winner.rank === 1 ? 'bg-[#244252]' : 'bg-[#173144]'
      }`}
    >
      <span className="w-8 text-center text-base font-bold tabular-nums" style={{ color: tint }}>
        {winner.rank}
      </span>
      {winner.avatarUrl && <StageAvatar winner={winner} size={38} />}
      <span className="min-w-0 flex-1 truncate text-sm font-medium text-[#F5FAF6]">
        {winner.name}
      </span>
      <span dir="ltr" className="text-sm font-semibold tabular-nums" style={{ color: tint }}>
        {formatDeltaSeconds(winner.elapsedMs)}
      </span>
    </div>
  );
};

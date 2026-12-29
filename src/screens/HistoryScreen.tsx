import React, { useEffect, useMemo, useState } from 'react';
import { Award, Download, Gauge, History, Image as ImageIcon, Trash2 } from 'lucide-react';
import { ROUND_TTL_MS, RoundMode, type RoundHistory } from '../types/taraqqub';
import { formatDeltaSeconds } from '../domain/arabicNormalizer';
import { exportRoundCsv, exportRoundImage } from '../domain/exportUtils';
import { computeRoundAnalytics } from '../domain/roundAnalytics';
import { Modal } from '../components/Modal';

interface HistoryScreenProps {
  rounds: RoundHistory[];
  onDeleteRound: (roundId: string) => void;
}

function rankBadgeStyle(rank: number): string {
  if (rank === 1) return 'bg-[#F4BC91]/30 text-[#9A4326] dark:bg-[#F4BC91]/20 dark:text-[#F4BC91]';
  if (rank === 2) return 'bg-[#D7E1EE]/70 text-[#264154] dark:bg-[#D7E1EE]/20 dark:text-[#D7E1EE]';
  if (rank === 3) return 'bg-[#E3B397]/40 text-[#7A3B20] dark:bg-[#E3B397]/20 dark:text-[#E3B397]';
  return 'bg-[var(--taraqqub-surface-alt)] text-[var(--taraqqub-ink-muted)]';
}

export const HistoryScreen: React.FC<HistoryScreenProps> = ({ rounds, onDeleteRound }) => {
  const [now, setNow] = useState(() => Date.now());
  const [notice, setNotice] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<RoundHistory | null>(null);

  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), 30_000);
    return () => window.clearInterval(id);
  }, []);

  useEffect(() => {
    if (!notice) return;
    const t = window.setTimeout(() => setNotice(null), 3500);
    return () => window.clearTimeout(t);
  }, [notice]);

  const visibleRounds = useMemo(
    () => rounds.filter((r) => r.createdAtMs >= now - ROUND_TTL_MS),
    [rounds, now]
  );

  const analytics = useMemo(() => computeRoundAnalytics(visibleRounds, 5), [visibleRounds]);

  const handleExportCsv = (round: RoundHistory) => {
    try {
      exportRoundCsv(round);
      setNotice('تم حفظ ملف CSV');
    } catch {
      setNotice('تعذّر حفظ الملف');
    }
  };

  const handleExportImage = (round: RoundHistory) => {
    const ok = exportRoundImage(round);
    setNotice(ok ? 'تم حفظ صورة النتائج' : 'تعذّر حفظ الصورة');
  };

  return (
    <div className="mx-auto w-full max-w-[780px] space-y-5 px-4 py-5 pb-24 sm:px-5 md:pb-8">
      <header className="space-y-1">
        <h1 className="text-2xl font-bold text-[var(--taraqqub-ink)]">السجل</h1>
        <p className="text-sm text-[var(--taraqqub-ink-muted)]">نتائج الجولات الأخيرة (آخر 30 دقيقة)</p>
      </header>

      {notice && (
        <div
          role="status"
          className="animate-fade-in rounded-[4px] border border-[var(--taraqqub-primary)]/35 bg-[var(--taraqqub-primary-soft)] px-3.5 py-2.5 text-sm font-medium text-[var(--taraqqub-primary)]"
        >
          {notice}
        </div>
      )}

      {visibleRounds.length === 0 ? (
        <div className="flex flex-col items-center gap-3 rounded-[4px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] px-5 py-12 text-center">
          <div className="flex h-12 w-12 items-center justify-center rounded-full bg-[var(--taraqqub-primary-soft)] text-[var(--taraqqub-primary)]">
            <History className="h-6 w-6" />
          </div>
          <p className="text-base font-medium text-[var(--taraqqub-ink)]">لا توجد جولات محفوظة بعد</p>
          <p className="max-w-sm text-sm text-[var(--taraqqub-ink-muted)]">
            عند إنهاء أي جولة من لوحة المبدع أو شاشة العرض، ستظهر نتائجها وإحصائياتها هنا لمدة 30 دقيقة.
          </p>
        </div>
      ) : (
        <>
          {(analytics.topAnswerers.length > 0 || analytics.fastestAnswers.length > 0) && (
            <section className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              {analytics.topAnswerers.length > 0 && (
                <div className="rounded-[4px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] p-4">
                  <div className="mb-3 flex items-center gap-2.5">
                    <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#F4BC91]/25 text-[#9A4326] dark:text-[#F4BC91]">
                      <Award className="h-5 w-5" />
                    </div>
                    <h2 className="text-base font-semibold text-[var(--taraqqub-ink)]">أكثر 5 إجابةً</h2>
                  </div>
                  <div className="divide-y divide-[var(--taraqqub-divider)] border-t border-[var(--taraqqub-divider)]">
                    {analytics.topAnswerers.map((stat) => (
                      <div key={stat.username} className="flex items-center gap-2.5 py-2.5">
                        <span
                          className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-xs font-bold tabular-nums ${rankBadgeStyle(
                            stat.rank
                          )}`}
                        >
                          {stat.rank}
                        </span>
                        <span
                          dir="ltr"
                          className="min-w-0 flex-1 truncate text-right text-sm font-medium text-[var(--taraqqub-ink)]"
                        >
                          @{stat.username}
                        </span>
                        <span className="shrink-0 text-xs font-semibold text-[var(--taraqqub-primary)] tabular-nums">
                          {stat.correctCount} إجابة
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {analytics.fastestAnswers.length > 0 && (
                <div className="rounded-[4px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] p-4">
                  <div className="mb-3 flex items-center gap-2.5">
                    <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[var(--taraqqub-primary-soft)] text-[var(--taraqqub-primary)]">
                      <Gauge className="h-5 w-5" />
                    </div>
                    <h2 className="text-base font-semibold text-[var(--taraqqub-ink)]">أسرع 5</h2>
                  </div>
                  <div className="divide-y divide-[var(--taraqqub-divider)] border-t border-[var(--taraqqub-divider)]">
                    {analytics.fastestAnswers.map((stat) => (
                      <div key={`${stat.username}_${stat.questionLabel}_${stat.rank}`} className="flex items-center gap-2.5 py-2.5">
                        <span
                          className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-xs font-bold tabular-nums ${rankBadgeStyle(
                            stat.rank
                          )}`}
                        >
                          {stat.rank}
                        </span>
                        <div className="min-w-0 flex-1">
                          <div dir="ltr" className="truncate text-right text-sm font-medium text-[var(--taraqqub-ink)]">
                            @{stat.username}
                          </div>
                          <div className="truncate text-xs text-[var(--taraqqub-ink-muted)]">
                            {stat.questionLabel}
                          </div>
                        </div>
                        <span
                          dir="ltr"
                          className="shrink-0 text-xs font-semibold text-[var(--taraqqub-primary)] tabular-nums"
                        >
                          {formatDeltaSeconds(stat.deltaMs)}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </section>
          )}

          <section className="divide-y divide-[var(--taraqqub-divider)] border-y border-[var(--taraqqub-divider)]">
            {visibleRounds.map((round) => (
              <article key={round.id} className="space-y-3 py-4">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div className="min-w-0">
                    <h3 className="text-lg font-semibold text-[var(--taraqqub-ink)]">
                      {round.promptLabel || 'جولة'}
                    </h3>
                    <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-[var(--taraqqub-ink-muted)]">
                      <span className="tabular-nums">{round.totalParticipants} مشارك</span>
                      <span aria-hidden="true">·</span>
                      <span className="tabular-nums">{round.topWinners.length} فائز</span>
                      {round.mode === RoundMode.SIMULATION && (
                        <>
                          <span aria-hidden="true">·</span>
                          <span className="font-semibold text-[var(--taraqqub-secondary)]">محاكاة</span>
                        </>
                      )}
                      <span aria-hidden="true">·</span>
                      <span className="tabular-nums">
                        {new Date(round.createdAtMs).toLocaleTimeString('ar-IQ', {
                          hour: '2-digit',
                          minute: '2-digit',
                        })}
                      </span>
                    </div>
                  </div>
                </div>

                {round.topWinners.length > 0 ? (
                  <div className="divide-y divide-[var(--taraqqub-divider)]/60 rounded-[4px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)]">
                    {round.topWinners.map((w) => (
                      <div key={`${round.id}_${w.rank}_${w.username}`} className="flex items-center gap-3 px-3 py-2 text-sm">
                        <span className="w-6 text-center font-semibold text-[var(--taraqqub-ink-muted)] tabular-nums">
                          {w.rank}
                        </span>
                        <span className="min-w-0 flex-1 truncate font-medium text-[var(--taraqqub-ink)]">
                          {w.username}
                        </span>
                        <span dir="ltr" className="shrink-0 text-xs font-medium text-[var(--taraqqub-ink-muted)] tabular-nums">
                          {formatDeltaSeconds(w.deltaMs)}
                        </span>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-sm text-[var(--taraqqub-ink-muted)]">لم يُسجّل فائزون في هذه الجولة.</p>
                )}

                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    onClick={() => handleExportCsv(round)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-1.5 text-xs font-medium text-[var(--taraqqub-primary)] transition-colors hover:bg-[var(--taraqqub-primary-soft)]"
                  >
                    <Download className="h-3.5 w-3.5" />
                    CSV
                  </button>
                  <button
                    type="button"
                    onClick={() => handleExportImage(round)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-1.5 text-xs font-medium text-[var(--taraqqub-primary)] transition-colors hover:bg-[var(--taraqqub-primary-soft)]"
                  >
                    <ImageIcon className="h-3.5 w-3.5" />
                    صورة
                  </button>
                  <button
                    type="button"
                    onClick={() => setDeleting(round)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-[4px] px-3 py-1.5 text-xs font-medium text-[var(--taraqqub-danger)] transition-colors hover:bg-[var(--taraqqub-danger)]/10"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    حذف
                  </button>
                </div>
              </article>
            ))}
          </section>
        </>
      )}

      <Modal
        open={Boolean(deleting)}
        title="حذف الجولة؟"
        onClose={() => setDeleting(null)}
        actions={
          <>
            <button
              type="button"
              onClick={() => setDeleting(null)}
              className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)] hover:bg-[var(--taraqqub-surface-alt)]"
            >
              إلغاء
            </button>
            <button
              type="button"
              onClick={() => {
                if (deleting) onDeleteRound(deleting.id);
                setDeleting(null);
              }}
              className="rounded-[4px] bg-[var(--taraqqub-danger)] px-4 py-2 text-sm font-semibold text-white hover:opacity-95"
            >
              حذف
            </button>
          </>
        }
      >
        <p className="text-sm text-[var(--taraqqub-ink-muted)]">
          سيتم حذف نتائج «{deleting?.promptLabel || 'الجولة'}» من السجل المحلي.
        </p>
      </Modal>
    </div>
  );
};

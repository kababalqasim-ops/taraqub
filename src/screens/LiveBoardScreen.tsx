import React, { useEffect, useRef, useState } from 'react';
import {
  ChevronLeft,
  ListChecks,
  Lock,
  Monitor,
  Wifi,
  FlaskConical,
  ImagePlus,
  Trash2,
} from 'lucide-react';
import {
  LiveConnectionStatus,
  type LiveBoardState,
  type QueueItem,
  type UserProfile,
  type WinnerDisplayMode,
} from '../types/taraqqub';
import { formatDeltaSeconds, sanitizeTikTokUsername } from '../domain/arabicNormalizer';
import { resolveActiveQuestionByVersion } from '../domain/audiencePresentation';
import { BrandMark } from '../components/BrandMark';
import { BroadcastBackdrop } from '../components/BroadcastBackdrop';
import { WinnerModeSwitcher } from '../components/WinnerModeSwitcher';
import { Modal } from '../components/Modal';

interface LiveBoardScreenProps {
  liveState: LiveBoardState;
  profile: UserProfile;
  queueItems: QueueItem[];
  canEnterAudience: boolean;
  onVerifyOwnership: (handle: string) => boolean;
  onConnectLive: (handle: string) => void;
  onStartQuickSimulation: (sample: boolean) => void;
  onDisconnect: () => void;
  onStartOrResumeRound: () => void;
  onPauseRound: () => void;
  onResetRound: () => void;
  onCompleteAndAdvance: () => void;
  onNavigateToQueue: () => void;
  onSelectDisplayMode: (mode: WinnerDisplayMode) => void;
  onSaveStreamBrand: (name: string, logoDataUrl?: string | null) => void;
  onWinnerLimit: (limit: number) => void;
  onAudienceBackground: (dataUrl: string) => void;
  onAudienceDim: (dim: number) => void;
  onEnterAudience: () => void;
}

function readImageAsDataUrl(file: File): Promise<string | null> {
  return new Promise((resolve) => {
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 4 * 1024 * 1024) {
      resolve(null);
      return;
    }
    const reader = new FileReader();
    reader.onload = () => resolve(typeof reader.result === 'string' ? reader.result : null);
    reader.onerror = () => resolve(null);
    reader.readAsDataURL(file);
  });
}

export const LiveBoardScreen: React.FC<LiveBoardScreenProps> = ({
  liveState,
  profile,
  queueItems,
  canEnterAudience,
  onVerifyOwnership,
  onConnectLive,
  onStartQuickSimulation,
  onDisconnect,
  onStartOrResumeRound,
  onPauseRound,
  onResetRound,
  onCompleteAndAdvance,
  onNavigateToQueue,
  onSelectDisplayMode,
  onSaveStreamBrand,
  onWinnerLimit,
  onAudienceBackground,
  onAudienceDim,
  onEnterAudience,
}) => {
  const [accountOpen, setAccountOpen] = useState(false);
  const [displayOpen, setDisplayOpen] = useState(false);
  const [resetConfirm, setResetConfirm] = useState(false);
  const [expandedResults, setExpandedResults] = useState(false);

  const [handle, setHandle] = useState(profile.tiktokUsername);
  const [proofCode, setProofCode] = useState('');
  const [proofError, setProofError] = useState<string | null>(null);
  const [copiedProof, setCopiedProof] = useState(false);

  const [brandName, setBrandName] = useState(liveState.streamBrandName);
  const [brandImageError, setBrandImageError] = useState(false);
  const [backgroundError, setBackgroundError] = useState(false);
  const [limitInput, setLimitInput] = useState(liveState.winnerLimit === 200 ? '10' : String(liveState.winnerLimit));

  const logoInputRef = useRef<HTMLInputElement>(null);
  const bgInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    setHandle(profile.tiktokUsername);
  }, [profile.tiktokUsername]);

  useEffect(() => {
    setBrandName(liveState.streamBrandName);
  }, [liveState.streamBrandName]);

  useEffect(() => {
    setExpandedResults(false);
  }, [liveState.activeQueueItemId]);

  useEffect(() => {
    if (liveState.connectionStatus === LiveConnectionStatus.CONNECTED_LIVE) {
      setAccountOpen(false);
    }
  }, [liveState.connectionStatus]);

  const connected =
    liveState.connectionStatus === LiveConnectionStatus.CONNECTED_LIVE ||
    liveState.connectionStatus === LiveConnectionStatus.CONNECTED_SIMULATION;
  const connecting = liveState.connectionStatus === LiveConnectionStatus.CONNECTING || liveState.isReconnecting;
  const active = resolveActiveQuestionByVersion(liveState, queueItems);
  const editingLocked = liveState.isSavingRound || liveState.roundPendingSave || (liveState.roundStarted && !liveState.roundFinished);

  const statusLabel = connecting
    ? 'يتصل…'
    : liveState.localPractice
    ? 'محاكاة'
    : connected
    ? 'متصل'
    : 'غير متصل';

  const cleanHandle = sanitizeTikTokUsername(handle);
  const isHandleVerified =
    Boolean(profile.verifiedHandle) && profile.verifiedHandle.toLowerCase() === cleanHandle.toLowerCase();

  const onPickLogo = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    const dataUrl = await readImageAsDataUrl(file);
    if (!dataUrl) {
      setBrandImageError(true);
      return;
    }
    setBrandImageError(false);
    onSaveStreamBrand(brandName, dataUrl);
  };

  const onPickBackground = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    const dataUrl = await readImageAsDataUrl(file);
    if (!dataUrl) {
      setBackgroundError(true);
      return;
    }
    setBackgroundError(false);
    onAudienceBackground(dataUrl);
  };

  const parsedLimit = Number.parseInt(limitInput, 10);
  const limitValid = Number.isFinite(parsedLimit) && parsedLimit >= 1 && parsedLimit <= 200;

  return (
    <div className="mx-auto flex w-full max-w-4xl flex-col gap-6 px-5 py-6">
      {/* Header matching Android stickyHeader */}
      <header className="flex items-center gap-3 pb-2">
        <BrandMark size={48} />
        <div className="min-w-0 flex-1">
          <h1 className="font-brand text-2xl font-bold leading-tight text-[var(--taraqqub-ink)]">ترقّب</h1>
          <p className="text-xs text-[var(--taraqqub-ink-muted)]">وضع المبدع</p>
        </div>
        <span
          className={`text-xs font-semibold whitespace-nowrap ${
            connected ? 'text-[var(--taraqqub-primary)]' : 'text-[var(--taraqqub-ink-muted)]'
          }`}
        >
          {statusLabel}
        </span>
      </header>

      {/* Main grid: desktop split when round active, otherwise clean vertical task index */}
      <div className="grid grid-cols-1 gap-8 lg:grid-cols-12 lg:items-start">
        <section className={`space-y-2 ${liveState.roundStarted || liveState.roundFinished || connected || connecting ? 'lg:col-span-6' : 'lg:col-span-12'}`}>
          <h2 className="pb-2 text-lg font-semibold text-[var(--taraqqub-ink)]">تجهيز البث</h2>
          <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

          <SetupRow
            icon={<Lock className="h-5 w-5" />}
            title="توثيق حساب TikTok"
            detail={profile.verifiedHandle ? `@${profile.verifiedHandle}` : 'أثبت ملكية حسابك'}
            onClick={() => setAccountOpen(true)}
          />
          <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

          <SetupRow
            icon={<ListChecks className="h-5 w-5" />}
            title="جهّز الإجابات"
            detail={`${queueItems.length} من 40`}
            onClick={onNavigateToQueue}
          />
          <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

          <SetupRow
            icon={<Monitor className="h-5 w-5" />}
            title="إعداد صفحة العرض"
            detail="اسم البث، الصورة، الترتيب والخلفية"
            onClick={() => setDisplayOpen((v) => !v)}
          />
          <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

          <SetupRow
            icon={<Wifi className="h-5 w-5" />}
            title="فحص الاتصال المباشر"
            detail={
              connecting
                ? 'بانتظار تعليق حقيقي في البث…'
                : liveState.connectionStatus === LiveConnectionStatus.CONNECTED_LIVE
                ? 'تم استقبال تعليق حقيقي'
                : liveState.connectionStatus === LiveConnectionStatus.CONNECTED_SIMULATION
                ? 'متصل بوضع المحاكاة المحلية'
                : 'ابدأ البث على TikTok أولاً'
            }
            onClick={() => setAccountOpen(true)}
          />
          <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

          <div className="space-y-2.5 pt-3">
            <button
              type="button"
              disabled={!canEnterAudience}
              onClick={onEnterAudience}
              className="min-h-[52px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-3 text-sm font-semibold text-[var(--taraqqub-on-primary)] transition-opacity hover:opacity-95 disabled:opacity-45"
            >
              الانتقال إلى وضع العرض
            </button>
            {!canEnterAudience && (
              <p className="text-xs leading-5 text-[var(--taraqqub-ink-muted)]">
                أضف إجابة، وثّق الحساب، وافحص الاتصال قبل العرض — أو شغّل التجربة المحلية من الأسفل.
              </p>
            )}
            {!connected && !liveState.roundStarted && (
              <button
                type="button"
                onClick={() => onStartQuickSimulation(queueItems.length === 0)}
                className="flex min-h-[46px] w-full items-center justify-center gap-2 rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
              >
                <FlaskConical className="h-4 w-4 text-[var(--taraqqub-secondary)]" />
                <span>{queueItems.length === 0 ? 'تجربة محلية سريعة (عاصمة العراق)' : 'بدء محاكاة على إجابات الطابور'}</span>
              </button>
            )}
          </div>

          {/* Expandable Display Customization Panel */}
          {displayOpen && (
            <div className="animate-fade-in mt-6 space-y-5 border-t border-[var(--taraqqub-divider)] pt-5">
              <div className="space-y-3">
                <h3 className="text-base font-semibold text-[var(--taraqqub-ink)]">هوية صفحة العرض</h3>
                <div className="flex items-center gap-3">
                  {liveState.streamLogoDataUrl ? (
                    <img
                      src={liveState.streamLogoDataUrl}
                      alt="صورة البث"
                      className="h-[72px] w-[72px] shrink-0 rounded-[4px] object-cover"
                    />
                  ) : (
                    <BrandMark size={72} />
                  )}
                  <div className="flex flex-col items-start gap-1">
                    <input
                      ref={logoInputRef}
                      type="file"
                      accept="image/jpeg,image/png,image/webp"
                      className="hidden"
                      onChange={onPickLogo}
                    />
                    <button
                      type="button"
                      onClick={() => logoInputRef.current?.click()}
                      className="flex items-center gap-1.5 rounded-[4px] px-2.5 py-1.5 text-sm font-medium text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]"
                    >
                      <ImagePlus className="h-4 w-4" />
                      <span>اختيار صورة البروفايل</span>
                    </button>
                    {liveState.streamLogoDataUrl && (
                      <button
                        type="button"
                        onClick={() => onSaveStreamBrand(brandName, '')}
                        className="flex items-center gap-1.5 rounded-[4px] px-2.5 py-1.5 text-xs font-medium text-[var(--taraqqub-danger)] hover:bg-[var(--taraqqub-danger-soft)]"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                        <span>إزالة الصورة</span>
                      </button>
                    )}
                  </div>
                </div>
                {brandImageError && (
                  <p className="text-xs text-[var(--taraqqub-danger)]">تعذّر قراءة الصورة. اختر JPG أو PNG أو WebP.</p>
                )}
                <label className="block space-y-1.5 text-sm">
                  <span className="text-[var(--taraqqub-ink-muted)]">اسم صفحة البث</span>
                  <input
                    type="text"
                    value={brandName}
                    onChange={(e) => setBrandName(e.target.value.slice(0, 36))}
                    placeholder="ترقّب"
                    className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
                  />
                </label>
                <button
                  type="button"
                  onClick={() => onSaveStreamBrand(brandName, null)}
                  className="min-h-[44px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-on-primary)]"
                >
                  حفظ اسم العرض
                </button>
              </div>

              <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

              <div className="space-y-3">
                <h3 className="text-sm font-semibold text-[var(--taraqqub-ink)]">طريقة ترتيب الفائزين</h3>
                <WinnerModeSwitcher
                  selectedMode={liveState.winnerDisplayMode}
                  onSelectMode={onSelectDisplayMode}
                />
              </div>

              <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

              <div className="space-y-3">
                <h3 className="text-sm font-semibold text-[var(--taraqqub-ink)]">خلفية العرض</h3>
                {liveState.audienceBackgroundDataUrl && (
                  <>
                    <div className="relative h-28 w-full overflow-hidden rounded-[4px]">
                      <img
                        src={liveState.audienceBackgroundDataUrl}
                        alt="معاينة الخلفية"
                        className="h-full w-full object-cover"
                      />
                      <div
                        className="absolute inset-0 bg-[#081724]"
                        style={{ opacity: liveState.audienceDim }}
                      />
                    </div>
                    <label className="block space-y-1 text-xs text-[var(--taraqqub-ink-muted)]">
                      <span>تعتيم الخلفية ({Math.round(liveState.audienceDim * 100)}%)</span>
                      <input
                        type="range"
                        min={0.5}
                        max={0.85}
                        step={0.01}
                        value={liveState.audienceDim}
                        onChange={(e) => onAudienceDim(Number(e.target.value))}
                        className="w-full accent-[var(--taraqqub-primary)]"
                      />
                    </label>
                  </>
                )}
                <input
                  ref={bgInputRef}
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  className="hidden"
                  onChange={onPickBackground}
                />
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() => bgInputRef.current?.click()}
                    className="rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink)] hover:bg-[var(--taraqqub-surface-alt)]"
                  >
                    اختيار صورة
                  </button>
                  {liveState.audienceBackgroundDataUrl && (
                    <button
                      type="button"
                      onClick={() => onAudienceBackground('')}
                      className="rounded-[4px] px-3 py-2 text-sm font-medium text-[var(--taraqqub-danger)] hover:bg-[var(--taraqqub-danger-soft)]"
                    >
                      إزالة
                    </button>
                  )}
                </div>
                {backgroundError && (
                  <p className="text-xs text-[var(--taraqqub-danger)]">
                    تعذر قراءة الصورة. اختر صورة JPG أو PNG أو WebP لا تتجاوز 4 MB.
                  </p>
                )}
              </div>

              <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

              <div className="space-y-2.5">
                <h3 className="text-sm font-semibold text-[var(--taraqqub-ink)]">عدد الفائزين</h3>
                <label className="block space-y-1 text-xs text-[var(--taraqqub-ink-muted)]">
                  <span>عدد محدد (1–200)</span>
                  <input
                    type="text"
                    dir="ltr"
                    inputMode="numeric"
                    disabled={editingLocked}
                    value={limitInput}
                    onChange={(e) => setLimitInput(e.target.value.replace(/\D/g, '').slice(0, 3))}
                    className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2 text-sm text-[var(--taraqqub-ink)] tabular-nums outline-none focus:border-[var(--taraqqub-primary)] disabled:opacity-50"
                  />
                </label>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    disabled={editingLocked || !limitValid}
                    onClick={() => limitValid && onWinnerLimit(parsedLimit)}
                    className="rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-on-primary)] disabled:opacity-45"
                  >
                    تطبيق العدد
                  </button>
                  <button
                    type="button"
                    disabled={editingLocked}
                    onClick={() => onWinnerLimit(200)}
                    className="rounded-[4px] border border-[var(--taraqqub-border)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink)] disabled:opacity-45"
                  >
                    حتى إنهاء الجولة
                  </button>
                </div>
                <p className="text-xs text-[var(--taraqqub-ink-muted)] tabular-nums">
                  {liveState.winnerLimit === 200
                    ? 'حد الأداء: 200 فائز للجولة'
                    : `الحد الحالي: ${liveState.winnerLimit}`}
                </p>
              </div>
            </div>
          )}
        </section>

        {/* Active Round Control Stage */}
        {(liveState.roundStarted || liveState.roundFinished || connected || connecting) && (
          <section className="space-y-4 lg:col-span-6">
            <BroadcastBackdrop
              motionKey={liveState.activeQueueItemId ?? 'idle'}
              className="rounded-[4px] p-5"
            >
              <div className="space-y-4">
                <div className="flex items-start justify-between gap-3">
                  <div className="space-y-1">
                    <h3 className="text-2xl font-semibold text-[#FFF6E7]">
                      {liveState.roundFinished
                        ? 'اكتملت الجولة'
                        : liveState.roundRunning
                        ? 'الجولة جارية'
                        : liveState.roundStarted
                        ? 'الجولة متوقفة'
                        : 'جهّز بثك'}
                    </h3>
                    <p className="text-sm text-[#C2D0D7]">
                      {liveState.localPractice
                        ? 'محاكاة محلية · ما عاصمة العراق؟'
                        : `الجولة ${active ? liveState.activeQueueIndex + 1 : 1} · ${queueItems.length} إجابة مجهزة`}
                    </p>
                  </div>
                  <Monitor className="h-7 w-7 shrink-0 text-[#F4BC91]" />
                </div>

                {(liveState.roundStarted || liveState.roundFinished) && (
                  <>
                    <div className="h-px w-full bg-[#C2D0D7]/25" />
                    <div className="grid grid-cols-2 gap-4">
                      <div>
                        <div className="text-3xl font-bold text-[#F4BC91] tabular-nums">
                          {liveState.winners.length}
                        </div>
                        <div className="text-xs text-[#C2D0D7]">فائز</div>
                      </div>
                      <div>
                        <div className="text-2xl font-semibold text-[#FFF6E7] tabular-nums">
                          {liveState.uniqueParticipants}
                        </div>
                        <div className="text-xs text-[#C2D0D7]">مشارك</div>
                      </div>
                    </div>
                  </>
                )}

                {(connecting || liveState.isSavingRound) && (
                  <div className="space-y-1.5">
                    <div className="h-1 w-full overflow-hidden bg-[#C2D0D7]/20">
                      <div className="animate-listen-sweep h-full w-1/3 bg-[#F4BC91]" />
                    </div>
                    <p className="text-xs text-[#C2D0D7]">
                      {liveState.isSavingRound ? 'جارٍ حفظ النتائج…' : 'جارٍ الاتصال…'}
                    </p>
                  </div>
                )}

                {liveState.roundFinished ? (
                  <button
                    type="button"
                    onClick={onNavigateToQueue}
                    className="min-h-[48px] w-full rounded-[4px] bg-[#FFF6E7] px-4 py-2.5 text-sm font-semibold text-[#102638]"
                  >
                    اختيار الجولة التالية
                  </button>
                ) : (
                  <div className="space-y-2">
                    <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                      <button
                        type="button"
                        disabled={!active || liveState.roundFinished}
                        onClick={liveState.roundRunning ? onPauseRound : onStartOrResumeRound}
                        className="min-h-[48px] w-full rounded-[4px] bg-[#FFF6E7] px-4 py-2.5 text-sm font-semibold text-[#102638] transition-opacity disabled:opacity-45"
                      >
                        {liveState.roundRunning ? 'إيقاف' : liveState.roundStarted ? 'استئناف' : 'بدء الجولة'}
                      </button>
                      <button
                        type="button"
                        disabled={!liveState.roundStarted || liveState.roundFinished || liveState.roundIntegrityError !== null}
                        onClick={onCompleteAndAdvance}
                        className="min-h-[48px] w-full rounded-[4px] border border-[#C2D0D7] px-4 py-2.5 text-sm font-medium text-[#FFF6E7] transition-opacity disabled:opacity-40"
                      >
                        {liveState.localPractice ? 'إنهاء التجربة' : 'إنهاء الجولة'}
                      </button>
                    </div>
                    <button
                      type="button"
                      onClick={() => setResetConfirm(true)}
                      className="w-full py-2 text-xs font-medium text-[#C2D0D7] hover:text-[#FFF6E7]"
                    >
                      إعادة ضبط الجولة
                    </button>
                  </div>
                )}

                {liveState.roundIntegrityError && (
                  <p className="text-xs leading-5 text-[#FFB4AB]">{liveState.roundIntegrityError}</p>
                )}
              </div>
            </BroadcastBackdrop>

            {liveState.winners.length > 0 && (
              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <h3 className="text-base font-semibold text-[var(--taraqqub-ink)]">النتائج</h3>
                  {liveState.winners.length > 3 && (
                    <button
                      type="button"
                      onClick={() => setExpandedResults((v) => !v)}
                      className="text-xs font-medium text-[var(--taraqqub-primary)] hover:underline"
                    >
                      {expandedResults ? 'عرض أقل' : 'عرض الكل'}
                    </button>
                  )}
                </div>
                <div className="divide-y divide-[var(--taraqqub-divider)] border-y border-[var(--taraqqub-divider)]">
                  {(expandedResults ? liveState.winners : liveState.winners.slice(0, 3)).map((w) => (
                    <div
                      key={`creator_${w.rank}_${w.userId}`}
                      className={`flex items-center gap-3 py-2.5 ${w.rank <= 3 ? 'animate-winner-enter' : ''}`}
                    >
                      <span className="w-6 text-sm font-semibold text-[var(--taraqqub-primary)] tabular-nums">
                        {w.rank}
                      </span>
                      <span className="min-w-0 flex-1 truncate text-sm text-[var(--taraqqub-ink)]">
                        {w.displayName}
                      </span>
                      <span dir="ltr" className="text-xs font-medium text-[var(--taraqqub-ink-muted)] tabular-nums">
                        {formatDeltaSeconds(w.deltaFromStartMs)}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </section>
        )}
      </div>

      {/* Account & Live Connection Modal */}
      <Modal
        open={accountOpen}
        title="حساب البث"
        onClose={() => setAccountOpen(false)}
        actions={
          <>
            <button
              type="button"
              onClick={() => setAccountOpen(false)}
              className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)] hover:bg-[var(--taraqqub-surface-alt)]"
            >
              إغلاق
            </button>
            <button
              type="button"
              disabled={!isHandleVerified || connecting}
              onClick={() => onConnectLive(handle)}
              className="rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)] disabled:opacity-45"
            >
              {connecting ? 'جارٍ الاتصال…' : 'فحص الاتصال المباشر'}
            </button>
          </>
        }
      >
        <label className="block space-y-1.5 text-sm">
          <span className="text-[var(--taraqqub-ink-muted)]">اسم الحساب</span>
          <input
            type="text"
            dir="ltr"
            value={handle}
            disabled={connecting}
            onChange={(e) => {
              setHandle(e.target.value.slice(0, 32));
              setProofCode('');
              setProofError(null);
            }}
            placeholder="username"
            className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
          />
        </label>
        <p className="text-xs leading-6 text-[var(--taraqqub-ink-muted)]">
          أثبت ملكية حسابك أولًا. لفحص الاتصال، افتح بثًا مباشرًا فعليًا واطلب إرسال تعليق، أو شغّل المحاكاة المحلية لاختبار اللوحة فوراً.
        </p>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            disabled={!cleanHandle}
            onClick={() => {
              setProofError(null);
              const rand = Math.random().toString(36).slice(2, 8).toUpperCase();
              setProofCode(`TRQ-${rand}`);
              setCopiedProof(false);
            }}
            className="rounded-[4px] border border-[var(--taraqqub-border)] px-3 py-2 text-xs font-medium text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]/50 disabled:opacity-45"
          >
            التحقق من نبذة الحساب
          </button>
          <button
            type="button"
            disabled={!cleanHandle}
            onClick={() => {
              const ok = onVerifyOwnership(handle);
              if (!ok) setProofError('أدخل اسم مستخدم صالحاً (حروف وأرقام ونقطة وشرطة سفلية فقط).');
              else {
                setProofCode('');
                setProofError(null);
              }
            }}
            className="rounded-[4px] bg-[var(--taraqqub-primary-soft)] px-3 py-2 text-xs font-semibold text-[var(--taraqqub-ink)] disabled:opacity-45"
          >
            تأكيد الملكية محلياً
          </button>
        </div>

        {proofCode && (
          <div className="space-y-2 rounded-[4px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-bg)] p-3 text-xs leading-5">
            <p className="text-[var(--taraqqub-ink)]">
              أضف الرمز التالي إلى نبذة حسابك مؤقتًا: <strong dir="ltr" className="tabular-nums">{proofCode}</strong>
            </p>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard?.writeText(proofCode).catch(() => {});
                  setCopiedProof(true);
                }}
                className="font-medium text-[var(--taraqqub-primary)] hover:underline"
              >
                {copiedProof ? 'تم النسخ' : 'نسخ رمز التحقق'}
              </button>
              <button
                type="button"
                onClick={() => {
                  if (onVerifyOwnership(handle)) {
                    setProofCode('');
                    setProofError(null);
                  } else {
                    setProofError('تعذر تأكيد الاسم.');
                  }
                }}
                className="font-semibold text-[var(--taraqqub-primary)] hover:underline"
              >
                تحقق من النبذة
              </button>
            </div>
          </div>
        )}

        {isHandleVerified && (
          <p className="text-xs font-medium text-[var(--taraqqub-primary)]">تم إثبات ملكية الحساب</p>
        )}
        {proofError && <p className="text-xs text-[var(--taraqqub-danger)]">{proofError}</p>}
        {liveState.connectionError && (
          <p className="text-xs leading-5 text-[var(--taraqqub-danger)]">{liveState.connectionError}</p>
        )}
        {(connected || connecting) && (
          <button
            type="button"
            onClick={onDisconnect}
            className="text-xs font-medium text-[var(--taraqqub-danger)] hover:underline"
          >
            فصل الاتصال
          </button>
        )}
      </Modal>

      {/* Reset Confirm Modal */}
      <Modal
        open={resetConfirm}
        title="إعادة ضبط الجولة؟"
        onClose={() => setResetConfirm(false)}
        actions={
          <>
            <button
              type="button"
              onClick={() => setResetConfirm(false)}
              className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)] hover:bg-[var(--taraqqub-surface-alt)]"
            >
              إلغاء
            </button>
            <button
              type="button"
              onClick={() => {
                setResetConfirm(false);
                onResetRound();
              }}
              className="rounded-[4px] bg-[var(--taraqqub-danger)] px-4 py-2 text-sm font-semibold text-white"
            >
              إعادة الضبط
            </button>
          </>
        }
      >
        <p className="text-sm text-[var(--taraqqub-ink-muted)]">سيتم مسح نتائج الجولة الحالية وإعادتها للبدء من جديد.</p>
      </Modal>
    </div>
  );
};

interface SetupRowProps {
  icon: React.ReactNode;
  title: string;
  detail: string;
  onClick: () => void;
}

const SetupRow: React.FC<SetupRowProps> = ({ icon, title, detail, onClick }) => (
  <button
    type="button"
    onClick={onClick}
    className="flex min-h-[64px] w-full items-center gap-3 rounded-[4px] px-1 py-2 text-right transition-colors hover:bg-[var(--taraqqub-surface-alt)]/60"
  >
    <span className="flex h-9 w-9 shrink-0 items-center justify-center text-[var(--taraqqub-primary)]">
      {icon}
    </span>
    <span className="min-w-0 flex-1">
      <span className="block text-sm font-semibold text-[var(--taraqqub-ink)]">{title}</span>
      <span className="block truncate text-xs text-[var(--taraqqub-ink-muted)]">{detail}</span>
    </span>
    <ChevronLeft className="h-5 w-5 shrink-0 text-[var(--taraqqub-secondary)]" />
  </button>
);

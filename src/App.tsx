import React, { useEffect, useMemo, useState } from 'react';
import { History, ListChecks, Radio, Settings } from 'lucide-react';
import {
  AppAppearance,
  LiveConnectionStatus,
  PRACTICE_QUESTION,
  QueueItemStatus,
  TabDestination,
  type AuthUser,
} from './types/taraqqub';
import {
  loadActiveUser,
  loadAppearance,
  loadConsentAccepted,
  loadGuideCompleted,
  saveActiveUser,
  saveAppearance,
  saveConsentAccepted,
  saveGuideCompleted,
} from './data/storage';
import { buildAudiencePresentation } from './domain/audiencePresentation';
import { useLiveSession } from './state/useLiveSession';
import { BrandMark } from './components/BrandMark';
import { Modal } from './components/Modal';
import { SplashOverlay } from './components/SplashOverlay';
import { EntryConsentScreen } from './screens/EntryConsentScreen';
import { AuthScreen } from './screens/AuthScreen';
import { LiveBoardScreen } from './screens/LiveBoardScreen';
import { QueueScreen } from './screens/QueueScreen';
import { HistoryScreen } from './screens/HistoryScreen';
import { SettingsScreen } from './screens/SettingsScreen';
import { BroadcastAudienceScreen } from './screens/BroadcastAudienceScreen';

const NAV_ITEMS: ReadonlyArray<{ tab: TabDestination; label: string; icon: React.ReactNode }> = [
  { tab: TabDestination.LIVE, label: 'المبدع', icon: <Radio className="h-5 w-5" /> },
  { tab: TabDestination.QUEUE, label: 'الإجابات', icon: <ListChecks className="h-5 w-5" /> },
  { tab: TabDestination.HISTORY, label: 'السجل', icon: <History className="h-5 w-5" /> },
  { tab: TabDestination.SETTINGS, label: 'الإعدادات', icon: <Settings className="h-5 w-5" /> },
];

const GUIDE_STEPS: ReadonlyArray<{ title: string; body: string }> = [
  {
    title: 'أضف إجاباتك',
    body: 'انتقل إلى تبويب «الإجابات» لإضافة حتى 40 جولة مع صيغ متعددة لكل سؤال.',
  },
  {
    title: 'وصّل البث أو جرّب محلياً',
    body: 'أثبت ملكية حساب TikTok أو شغّل المحاكاة المحلية فوراً لاختبار الترتيب والسرعة.',
  },
  {
    title: 'اعرض النتائج بأمان',
    body: 'افتح «شاشة العرض» لعرض الفائزين فقط دون كشف الإجابات الخاصة أو بيانات حسابك.',
  },
];

export const App: React.FC = () => {
  const [splashVisible, setSplashVisible] = useState(true);
  const [consentAccepted, setConsentAccepted] = useState(() => loadConsentAccepted());
  const [user, setUser] = useState<AuthUser | null>(() => loadActiveUser());
  const [appearance, setAppearance] = useState<AppAppearance>(() => loadAppearance());

  useEffect(() => {
    const root = document.documentElement;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const apply = () => {
      const dark =
        appearance === AppAppearance.DARK ||
        (appearance === AppAppearance.SYSTEM && mq.matches);
      root.classList.toggle('dark', dark);
    };
    apply();
    mq.addEventListener('change', apply);
    return () => mq.removeEventListener('change', apply);
  }, [appearance]);

  const handleAppearanceChange = (next: AppAppearance) => {
    setAppearance(next);
    saveAppearance(next);
  };

  const handleConsentAccepted = () => {
    saveConsentAccepted();
    setConsentAccepted(true);
  };

  const handleAuthSuccess = (nextUser: AuthUser) => {
    saveActiveUser(nextUser);
    setUser(nextUser);
  };

  const handleSignedOut = () => {
    saveActiveUser(null);
    setUser(null);
  };

  return (
    <>
      {!consentAccepted ? (
        <EntryConsentScreen onAccepted={handleConsentAccepted} />
      ) : !user ? (
        <AuthScreen onAuthSuccess={handleAuthSuccess} />
      ) : (
        <AuthenticatedShell
          key={user.uid}
          user={user}
          appearance={appearance}
          onChangeAppearance={handleAppearanceChange}
          onSignedOut={handleSignedOut}
        />
      )}
      <SplashOverlay visible={splashVisible} onFinished={() => setSplashVisible(false)} />
    </>
  );
};

interface AuthenticatedShellProps {
  user: AuthUser;
  appearance: AppAppearance;
  onChangeAppearance: (value: AppAppearance) => void;
  onSignedOut: () => void;
}

const AuthenticatedShell: React.FC<AuthenticatedShellProps> = ({
  user,
  appearance,
  onChangeAppearance,
  onSignedOut,
}) => {
  const session = useLiveSession(user, onSignedOut);
  const [tab, setTab] = useState<TabDestination>(TabDestination.LIVE);
  const [audienceMode, setAudienceMode] = useState(false);
  const [guideStep, setGuideStep] = useState<number>(() => (loadGuideCompleted(user.uid) ? -1 : 0));

  const audienceQueue = useMemo(
    () => (session.liveState.localPractice ? [PRACTICE_QUESTION] : session.queueItems),
    [session.liveState.localPractice, session.queueItems]
  );

  const canEnterAudience = useMemo(() => {
    const status = session.liveState.connectionStatus;
    if (status === LiveConnectionStatus.CONNECTED_SIMULATION) return true;
    if (status === LiveConnectionStatus.CONNECTED_LIVE) {
      return (
        audienceQueue.length > 0 &&
        audienceQueue.some((q) => q.status !== QueueItemStatus.COMPLETED)
      );
    }
    return session.liveState.roundStarted || session.liveState.roundFinished;
  }, [
    audienceQueue,
    session.liveState.connectionStatus,
    session.liveState.roundFinished,
    session.liveState.roundStarted,
  ]);

  const audiencePresentation = useMemo(
    () => buildAudiencePresentation(session.liveState, audienceQueue, session.profile),
    [session.liveState, audienceQueue, session.profile]
  );

  const finishGuide = () => {
    saveGuideCompleted(user.uid);
    setGuideStep(-1);
  };

  if (audienceMode) {
    return (
      <BroadcastAudienceScreen
        presentation={audiencePresentation}
        backgroundPath={session.liveState.audienceBackgroundDataUrl}
        backgroundDim={session.liveState.audienceDim}
        onExit={() => setAudienceMode(false)}
        onStart={session.startOrResumeRound}
        onFinish={session.finishAudienceRound}
        onNext={session.startNextAudienceRound}
      />
    );
  }

  return (
    <div className="flex min-h-screen bg-[var(--taraqqub-bg)] text-[var(--taraqqub-ink)]">
      {/* Desktop Side Rail */}
      <aside className="hidden w-[220px] shrink-0 flex-col border-l border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)] px-3 py-5 md:flex">
        <div className="mb-6 flex items-center gap-2.5 px-2">
          <BrandMark size={38} />
          <div className="min-w-0">
            <div className="font-brand text-2xl font-bold leading-none text-[var(--taraqqub-primary)]">
              ترقّب
            </div>
            <div className="truncate text-xs text-[var(--taraqqub-ink-muted)]">
              {session.profile.displayName}
            </div>
          </div>
        </div>

        <nav aria-label="التنقل الرئيسي" className="space-y-1">
          {NAV_ITEMS.map((item) => {
            const active = tab === item.tab;
            return (
              <button
                key={item.tab}
                type="button"
                onClick={() => setTab(item.tab)}
                className={`flex min-h-[46px] w-full items-center gap-3 rounded-[4px] px-3 text-sm font-medium transition-colors ${
                  active
                    ? 'bg-[var(--taraqqub-primary-soft)] text-[var(--taraqqub-primary)]'
                    : 'text-[var(--taraqqub-ink-muted)] hover:bg-[var(--taraqqub-surface-alt)] hover:text-[var(--taraqqub-ink)]'
                }`}
              >
                {item.icon}
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>
      </aside>

      {/* Main Content */}
      <main className="min-w-0 flex-1">
        {tab === TabDestination.LIVE && (
          <LiveBoardScreen
            liveState={session.liveState}
            profile={session.profile}
            queueItems={session.queueItems}
            canEnterAudience={canEnterAudience}
            onVerifyOwnership={session.verifyAndSaveOwnership}
            onConnectLive={session.connectLiveStream}
            onStartQuickSimulation={(sample) => {
              session.startSimulationStream(
                session.profile.tiktokUsername || 'taraqqub_live',
                false,
                sample
              );
            }}
            onDisconnect={session.disconnectStream}
            onStartOrResumeRound={session.startOrResumeRound}
            onPauseRound={session.pauseRound}
            onResetRound={session.resetCurrentRound}
            onCompleteAndAdvance={session.completeRoundAndAdvance}
            onNavigateToQueue={() => setTab(TabDestination.QUEUE)}
            onSelectDisplayMode={session.setWinnerDisplayMode}
            onSaveStreamBrand={session.saveStreamBrand}
            onWinnerLimit={session.setWinnerLimit}
            onAudienceBackground={session.setAudienceBackground}
            onAudienceDim={session.setAudienceDim}
            onEnterAudience={() => setAudienceMode(true)}
          />
        )}

        {tab === TabDestination.QUEUE && (
          <QueueScreen
            queueItems={session.queueItems}
            activeIndex={session.liveState.activeQueueIndex}
            privacyMaskEnabled={session.profile.privacyMaskInQueue}
            writeState={session.writeState}
            onClearWriteError={session.clearWriteError}
            onTogglePrivacyMask={(enabled) =>
              session.updateToggleSetting('privacyMaskInQueue', enabled)
            }
            onAddAnswer={session.addQueueAnswer}
            onAddBulkAnswers={session.addBulkQueueAnswers}
            onUpdateAnswer={session.updateQueueAnswer}
            onMoveItem={session.moveQueueItem}
            onDeleteItem={session.deleteQueueItem}
            onActivateItem={(index) => {
              if (session.selectQueueIndex(index)) setTab(TabDestination.LIVE);
            }}
          />
        )}

        {tab === TabDestination.HISTORY && (
          <HistoryScreen
            rounds={session.rounds}
            onDeleteRound={session.deleteRoundHistory}
          />
        )}

        {tab === TabDestination.SETTINGS && (
          <SettingsScreen
            profile={session.profile}
            appearance={appearance}
            onChangeAppearance={onChangeAppearance}
            screenPrivacyEnabled={session.liveState.screenPrivacyEnabled}
            isDeletingData={session.liveState.isDeletingAccountData}
            initialApiKey={session.prefs.bridgeApiKey}
            developerTools={session.developerTools}
            onToggleSetting={session.updateToggleSetting}
            onToggleScreenPrivacy={session.setScreenPrivacyEnabled}
            onSaveConnectionSettings={session.saveConnectionSettings}
            onStartCalmSimulation={() => {
              session.startSimulationStream(
                session.profile.tiktokUsername || 'taraqqub_live',
                false,
                session.queueItems.length === 0
              );
              setTab(TabDestination.LIVE);
            }}
            onStartBurstSimulation={() => {
              session.startSimulationStream(
                session.profile.tiktokUsername || 'taraqqub_live',
                true,
                session.queueItems.length === 0
              );
              setTab(TabDestination.LIVE);
            }}
            onSignOut={session.signOut}
            onDeleteAllData={session.deleteAllData}
          />
        )}
      </main>

      {/* Mobile Bottom Navigation */}
      <nav
        aria-label="التنقل السفلي"
        className="fixed inset-x-0 bottom-0 z-30 flex items-center justify-around border-t border-[var(--taraqqub-divider)] bg-[var(--taraqqub-surface)]/95 px-2 py-1 backdrop-blur-sm md:hidden"
      >
        {NAV_ITEMS.map((item) => {
          const active = tab === item.tab;
          return (
            <button
              key={item.tab}
              type="button"
              onClick={() => setTab(item.tab)}
              className={`flex min-h-[54px] flex-1 flex-col items-center justify-center gap-1 rounded-[4px] px-1 text-xs font-medium transition-colors ${
                active
                  ? 'text-[var(--taraqqub-primary)]'
                  : 'text-[var(--taraqqub-ink-muted)] hover:text-[var(--taraqqub-ink)]'
              }`}
            >
              {item.icon}
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>

      {/* Notice Toast */}
      {session.notice && (
        <div
          role="status"
          onClick={session.dismissNotice}
          className="animate-fade-in fixed bottom-20 left-1/2 z-40 w-[calc(100%-2rem)] max-w-md -translate-x-1/2 cursor-pointer rounded-[4px] bg-[#163C43] px-4 py-3 text-center text-sm font-medium text-[#F5FAF6] shadow-lg md:bottom-6"
        >
          {session.notice}
        </div>
      )}

      {/* 3-Step First-Use Guide */}
      <Modal
        open={guideStep >= 0 && guideStep < GUIDE_STEPS.length}
        title={GUIDE_STEPS[Math.max(0, guideStep)]?.title ?? ''}
        onClose={finishGuide}
        actions={
          <>
            <button
              type="button"
              onClick={finishGuide}
              className="rounded-[4px] px-3.5 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)] hover:bg-[var(--taraqqub-surface-alt)]"
            >
              تخطي
            </button>
            <button
              type="button"
              onClick={() => {
                if (guideStep >= GUIDE_STEPS.length - 1) finishGuide();
                else setGuideStep((s) => s + 1);
              }}
              className="rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)]"
            >
              {guideStep >= GUIDE_STEPS.length - 1 ? 'ابدأ الآن' : 'التالي'}
            </button>
          </>
        }
      >
        <p className="text-sm leading-7 text-[var(--taraqqub-ink-muted)]">
          {GUIDE_STEPS[Math.max(0, guideStep)]?.body}
        </p>
        <div className="flex items-center justify-center gap-1.5 pt-2">
          {GUIDE_STEPS.map((_, i) => (
            <span
              key={i}
              className={`h-1.5 rounded-full transition-all ${
                i === guideStep
                  ? 'w-6 bg-[var(--taraqqub-primary)]'
                  : 'w-1.5 bg-[var(--taraqqub-divider)]'
              }`}
            />
          ))}
        </div>
      </Modal>
    </div>
  );
};

export default App;

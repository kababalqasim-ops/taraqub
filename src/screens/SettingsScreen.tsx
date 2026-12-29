import React, { useEffect, useState } from 'react';
import {
  AtSign,
  Bolt,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  ExternalLink,
  Eye,
  FlaskConical,
  History,
  Lock,
  Palette,
} from 'lucide-react';
import {
  APP_APPEARANCE_OPTIONS,
  AppAppearance,
  DEFAULT_DEV_TIKTOK_URL,
  LEGAL_DOCUMENTS,
  LegalDocKey,
  type UserProfile,
} from '../types/taraqqub';
import { BrandMark } from '../components/BrandMark';
import { LegalDocumentModal } from '../components/LegalDocumentModal';
import { Modal } from '../components/Modal';
import { SupportCenter } from './SupportCenter';

type ToggleKey =
  | 'showAvatars'
  | 'autoAdvanceQueue'
  | 'smartArabicMatch'
  | 'equivalentDigits'
  | 'equivalentCommas'
  | 'privacyMaskInQueue';

interface SettingsScreenProps {
  profile: UserProfile;
  appearance: AppAppearance;
  onChangeAppearance: (value: AppAppearance) => void;
  screenPrivacyEnabled: boolean;
  isDeletingData: boolean;
  initialApiKey: string;
  developerTools: boolean;
  onToggleSetting: (key: ToggleKey, value: boolean) => void;
  onToggleScreenPrivacy: (enabled: boolean) => void;
  onSaveConnectionSettings: (tiktokUser: string, wssUrl: string, apiKey: string) => void;
  onStartCalmSimulation: () => void;
  onStartBurstSimulation: () => void;
  onSignOut: () => void;
  onDeleteAllData: () => void;
}

export const SettingsScreen: React.FC<SettingsScreenProps> = ({
  profile,
  appearance,
  onChangeAppearance,
  screenPrivacyEnabled,
  isDeletingData,
  initialApiKey,
  developerTools,
  onToggleSetting,
  onToggleScreenPrivacy,
  onSaveConnectionSettings,
  onStartCalmSimulation,
  onStartBurstSimulation,
  onSignOut,
  onDeleteAllData,
}) => {
  const [expanded, setExpanded] = useState<string>('appearance');
  const [advancedOpen, setAdvancedOpen] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [openLegal, setOpenLegal] = useState<LegalDocKey | null>(null);

  const [handle, setHandle] = useState(profile.tiktokUsername);
  const [bridge, setBridge] = useState(profile.wssBridgeUrl);
  const [token, setToken] = useState(initialApiKey);

  useEffect(() => setHandle(profile.tiktokUsername), [profile.tiktokUsername]);
  useEffect(() => setBridge(profile.wssBridgeUrl), [profile.wssBridgeUrl]);
  useEffect(() => setToken(initialApiKey), [initialApiKey]);

  const toggle = (key: string) => setExpanded((cur) => (cur === key ? '' : key));
  const currentAppearanceLabel =
    APP_APPEARANCE_OPTIONS.find((opt) => opt.value === appearance)?.label ?? 'تلقائي';

  return (
    <div className="mx-auto w-full max-w-[780px] space-y-1 px-4 py-5 pb-24 sm:px-5 md:pb-8">
      <header className="flex items-center gap-3 pb-4">
        <BrandMark size={44} />
        <h1 className="text-2xl font-bold text-[var(--taraqqub-ink)]">الإعدادات</h1>
      </header>

      <SettingsSection
        title="المظهر"
        summary={currentAppearanceLabel}
        icon={<Palette className="h-5 w-5" />}
        expanded={expanded === 'appearance'}
        onToggle={() => toggle('appearance')}
      >
        <div role="radiogroup" aria-label="المظهر" className="space-y-1">
          {APP_APPEARANCE_OPTIONS.map((opt) => {
            const selected = appearance === opt.value;
            return (
              <label
                key={opt.value}
                className="flex min-h-[48px] cursor-pointer items-center gap-3 rounded-[4px] px-2 hover:bg-[var(--taraqqub-surface-alt)]"
              >
                <input
                  type="radio"
                  name="app-appearance"
                  checked={selected}
                  onChange={() => onChangeAppearance(opt.value)}
                  className="h-4 w-4 accent-[var(--taraqqub-primary)]"
                />
                <span className="text-sm font-medium text-[var(--taraqqub-ink)]">{opt.label}</span>
              </label>
            );
          })}
        </div>
      </SettingsSection>

      <SettingsSection
        title="مطابقة الإجابات"
        summary="قواعد قبول الصيغ والرموز"
        icon={<CheckCircle2 className="h-5 w-5" />}
        expanded={expanded === 'matching'}
        onToggle={() => toggle('matching')}
      >
        <SettingsToggle
          label="مطابقة عربية ذكية"
          detail="توحيد الهمزات والتشكيل عند تفعيلها"
          checked={profile.smartArabicMatch}
          onChange={(v) => onToggleSetting('smartArabicMatch', v)}
        />
        <SettingsToggle
          label="تكافؤ الأرقام"
          detail="١٢٣ و 123"
          checked={profile.equivalentDigits}
          onChange={(v) => onToggleSetting('equivalentDigits', v)}
        />
        <SettingsToggle
          label="تكافؤ الفاصلتين"
          detail="، و ,"
          checked={profile.equivalentCommas}
          onChange={(v) => onToggleSetting('equivalentCommas', v)}
        />
        <p className="pt-1 text-xs leading-5 text-[var(--taraqqub-ink-muted)]">
          تُثبّت قواعد المطابقة عند بدء الجولة حفاظاً على العدالة.
        </p>
      </SettingsSection>

      <SettingsSection
        title="خصوصية العرض"
        summary="الصور، الإجابات والتقاط الشاشة"
        icon={<Eye className="h-5 w-5" />}
        expanded={expanded === 'display_privacy'}
        onToggle={() => toggle('display_privacy')}
      >
        <SettingsToggle
          label="صور المشاركين"
          detail="إيقافها يقلل تحميل الصور في البث"
          checked={profile.showAvatars}
          onChange={(v) => onToggleSetting('showAvatars', v)}
        />
        <SettingsToggle
          label="إخفاء الإجابات في الطابور"
          checked={profile.privacyMaskInQueue}
          onChange={(v) => onToggleSetting('privacyMaskInQueue', v)}
        />
        <SettingsToggle
          label="منع تصوير الشاشة"
          detail="خيار تفضيلي لا يقيّد التقاط المتصفح بالكامل"
          checked={screenPrivacyEnabled}
          onChange={onToggleScreenPrivacy}
        />
        <SettingsToggle
          label="الانتقال التلقائي للجولة التالية"
          checked={profile.autoAdvanceQueue}
          onChange={(v) => onToggleSetting('autoAdvanceQueue', v)}
        />
      </SettingsSection>

      <SettingsSection
        title="الحساب"
        summary={profile.email || 'حساب TikTok'}
        icon={<AtSign className="h-5 w-5" />}
        expanded={expanded === 'account'}
        onToggle={() => toggle('account')}
      >
        <p className="text-sm text-[var(--taraqqub-ink-muted)]">
          {profile.email || 'مسجل عبر TikTok'}
        </p>
        <label className="block space-y-1 text-sm">
          <span className="text-[var(--taraqqub-ink-muted)]">حساب البث</span>
          <input
            type="text"
            dir="ltr"
            value={handle}
            onChange={(e) => setHandle(e.target.value.slice(0, 32))}
            placeholder="rabieealiraqi"
            className="min-h-[44px] w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-bg)] px-3 py-2 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
          />
        </label>
        <p className="text-xs leading-5 text-[var(--taraqqub-ink-muted)]">
          توثيق الملكية وفحص الاتصال من الصفحة الرئيسية.
        </p>

        <button
          type="button"
          onClick={() => setAdvancedOpen((v) => !v)}
          className="text-sm font-medium text-[var(--taraqqub-primary)] hover:underline"
        >
          {advancedOpen ? 'إخفاء إعدادات الوسيط' : 'إعدادات الاتصال المتقدمة'}
        </button>

        {advancedOpen && (
          <div className="animate-fade-in space-y-2.5 rounded-[4px] border border-[var(--taraqqub-divider)] bg-[var(--taraqqub-bg)] p-3">
            <p className="text-xs leading-5 text-[var(--taraqqub-ink-muted)]">
              يمكن إدخال حتى أربعة عناوين WSS موثوقة مفصولة بفاصلة. يُرسل اسم البث إليها والمفتاح لأول وسيط مخصص فقط.
            </p>
            <label className="block space-y-1 text-sm">
              <span className="text-[var(--taraqqub-ink-muted)]">عنوان الوسيط WSS</span>
              <input
                type="text"
                dir="ltr"
                value={bridge}
                onChange={(e) => setBridge(e.target.value)}
                placeholder="wss://relay.example.com/ws"
                className="min-h-[42px] w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2 text-xs text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
              />
            </label>
            <label className="block space-y-1 text-sm">
              <span className="text-[var(--taraqqub-ink-muted)]">مفتاح الوسيط</span>
              <input
                type="password"
                dir="ltr"
                value={token}
                onChange={(e) => setToken(e.target.value)}
                className="min-h-[42px] w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2 text-xs text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
              />
            </label>
          </div>
        )}

        <div className="space-y-2 pt-1">
          <button
            type="button"
            onClick={() => onSaveConnectionSettings(handle, bridge, token)}
            className="min-h-[46px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)] transition-opacity hover:opacity-95"
          >
            حفظ الإعدادات
          </button>
          <button
            type="button"
            onClick={onSignOut}
            className="min-h-[44px] w-full rounded-[4px] border border-[var(--taraqqub-border)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
          >
            تسجيل الخروج / تبديل الحساب
          </button>
        </div>
      </SettingsSection>

      <SettingsSection
        title="الخصوصية"
        summary="البيانات وإدارة الحساب"
        icon={<Lock className="h-5 w-5" />}
        expanded={expanded === 'privacy'}
        onToggle={() => toggle('privacy')}
      >
        <p className="text-sm text-[var(--taraqqub-ink-muted)]">
          بيانات الحساب والإجابات لا تظهر في وضع العرض. تُحفظ بيانات هذه النسخة محلياً في متصفحك.
        </p>
        <button
          type="button"
          onClick={() => setOpenLegal(LegalDocKey.PRIVACY)}
          className="text-sm font-medium text-[var(--taraqqub-primary)] hover:underline"
        >
          كيف نعالج البيانات؟
        </button>
        <button
          type="button"
          disabled={isDeletingData}
          onClick={() => setConfirmDelete(true)}
          className="mt-1 min-h-[44px] w-full rounded-[4px] border border-[var(--taraqqub-danger)]/45 px-4 py-2 text-sm font-medium text-[var(--taraqqub-danger)] transition-colors hover:bg-[var(--taraqqub-danger)]/10 disabled:opacity-50"
        >
          {isDeletingData ? 'جارٍ حذف البيانات…' : 'حذف حسابي وبياناتي'}
        </button>
      </SettingsSection>

      {developerTools && (
        <SettingsSection
          title="أدوات المطور"
          summary="اختبارات محلية خاصة"
          icon={<FlaskConical className="h-5 w-5" />}
          expanded={expanded === 'developer_tools'}
          onToggle={() => toggle('developer_tools')}
        >
          <p className="text-xs leading-5 text-[var(--taraqqub-ink-muted)]">
            توليد تعليقات محلية تجريبية لاختبار سرعة المطابقة وشاشة العرض دون بث فعلي.
          </p>
          <button
            type="button"
            onClick={onStartCalmSimulation}
            className="min-h-[46px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)] transition-opacity hover:opacity-95"
          >
            محاكاة محلية
          </button>
          <button
            type="button"
            onClick={onStartBurstSimulation}
            className="min-h-[44px] w-full rounded-[4px] border border-[var(--taraqqub-border)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
          >
            اختبار الضغط (~45 تعليق/ثانية)
          </button>
        </SettingsSection>
      )}

      <SettingsSection
        title="الدعم الفني"
        summary="حلول وإرسال ملاحظات"
        icon={<Bolt className="h-5 w-5" />}
        expanded={expanded === 'support'}
        onToggle={() => toggle('support')}
      >
        <SupportCenter userId={profile.userId} />
      </SettingsSection>

      <SettingsSection
        title="تواصل مع المبدع"
        summary="ربيع العراقي · TikTok"
        icon={<AtSign className="h-5 w-5" />}
        expanded={expanded === 'contact'}
        onToggle={() => toggle('contact')}
      >
        <div className="flex items-center gap-3">
          <img
            src="/assets/brand/dev_rabiee.jpg"
            alt="صورة المطور"
            className="h-14 w-14 shrink-0 rounded-full object-cover ring-1 ring-[var(--taraqqub-divider)]"
          />
          <div className="min-w-0 flex-1">
            <div className="text-base font-semibold text-[var(--taraqqub-ink)]">ربيع العراقي</div>
            <div className="text-xs text-[var(--taraqqub-ink-muted)]">الصفحة الرسمية للتواصل</div>
          </div>
        </div>
        <a
          href={DEFAULT_DEV_TIKTOK_URL}
          target="_blank"
          rel="noopener noreferrer"
          className="flex min-h-[44px] w-full items-center justify-center gap-1.5 rounded-[4px] border border-[var(--taraqqub-border)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
        >
          <ExternalLink className="h-4 w-4" />
          فتح صفحة TikTok
        </a>
      </SettingsSection>

      <SettingsSection
        title="الوثائق القانونية"
        summary="الاتفاقية والخصوصية والحقوق"
        icon={<History className="h-5 w-5" />}
        expanded={expanded === 'legal'}
        onToggle={() => toggle('legal')}
      >
        <div className="divide-y divide-[var(--taraqqub-divider)]">
          {LEGAL_DOCUMENTS.map((doc) => (
            <button
              key={doc.key}
              type="button"
              onClick={() => setOpenLegal(doc.key)}
              className="flex min-h-[44px] w-full items-center justify-start py-2 text-sm font-medium text-[var(--taraqqub-primary)] hover:underline"
            >
              {doc.title}
            </button>
          ))}
        </div>
      </SettingsSection>

      <Modal
        open={confirmDelete}
        title="حذف الحساب نهائياً؟"
        onClose={() => setConfirmDelete(false)}
        actions={
          <>
            <button
              type="button"
              onClick={() => setConfirmDelete(false)}
              className="rounded-[4px] px-4 py-2 text-sm font-medium text-[var(--taraqqub-ink-muted)] hover:bg-[var(--taraqqub-surface-alt)]"
            >
              إلغاء
            </button>
            <button
              type="button"
              onClick={() => {
                setConfirmDelete(false);
                onDeleteAllData();
              }}
              className="rounded-[4px] bg-[var(--taraqqub-danger)] px-4 py-2 text-sm font-semibold text-white hover:opacity-95"
            >
              حذف الحساب
            </button>
          </>
        }
      >
        <p className="text-sm leading-6 text-[var(--taraqqub-ink-muted)]">
          سيُحذف الحساب والإجابات والسجل والبيانات المرتبطة به من هذا المتصفح. لا يمكن التراجع.
        </p>
      </Modal>

      <LegalDocumentModal docKey={openLegal} onClose={() => setOpenLegal(null)} />
    </div>
  );
};

interface SettingsSectionProps {
  title: string;
  summary: string;
  icon: React.ReactNode;
  expanded: boolean;
  onToggle: () => void;
  children: React.ReactNode;
}

const SettingsSection: React.FC<SettingsSectionProps> = ({
  title,
  summary,
  icon,
  expanded,
  onToggle,
  children,
}) => (
  <section
    className={`border-b border-[var(--taraqqub-divider)] transition-colors duration-200 ${
      expanded ? 'bg-[var(--taraqqub-surface)]' : 'bg-transparent'
    }`}
  >
    <button
      type="button"
      onClick={onToggle}
      aria-expanded={expanded}
      className="flex min-h-[70px] w-full items-center gap-3 px-2.5 py-2.5 text-right transition-colors hover:bg-[var(--taraqqub-surface-alt)]/50"
    >
      <span
        className={`shrink-0 ${
          expanded ? 'text-[var(--taraqqub-primary)]' : 'text-[var(--taraqqub-ink-muted)]'
        }`}
      >
        {icon}
      </span>
      <div className="min-w-0 flex-1">
        <div className="text-base font-medium text-[var(--taraqqub-ink)]">{title}</div>
        <div className="truncate text-xs text-[var(--taraqqub-ink-muted)]">{summary}</div>
      </div>
      <span className="shrink-0 text-[var(--taraqqub-ink-muted)]">
        {expanded ? <ChevronUp className="h-5 w-5" /> : <ChevronDown className="h-5 w-5" />}
      </span>
    </button>
    {expanded && <div className="animate-fade-in space-y-3 px-3 pb-4 pt-1">{children}</div>}
  </section>
);

interface SettingsToggleProps {
  label: string;
  detail?: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
}

const SettingsToggle: React.FC<SettingsToggleProps> = ({ label, detail, checked, onChange }) => (
  <label className="flex min-h-[52px] cursor-pointer items-center justify-between gap-3 border-b border-[var(--taraqqub-divider)]/70 py-2 last:border-b-0">
    <div className="min-w-0 flex-1">
      <div className="text-sm font-medium text-[var(--taraqqub-ink)]">{label}</div>
      {detail && <div className="text-xs text-[var(--taraqqub-ink-muted)]">{detail}</div>}
    </div>
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      className={`relative h-6 w-11 shrink-0 rounded-full transition-colors ${
        checked ? 'bg-[var(--taraqqub-primary)]' : 'bg-[var(--taraqqub-border)]'
      }`}
    >
      <span
        className={`absolute top-0.5 h-5 w-5 rounded-full bg-white shadow-sm transition-transform ${
          checked ? 'left-0.5' : 'right-0.5'
        }`}
      />
    </button>
  </label>
);

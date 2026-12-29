import React, { useState } from 'react';
import { DEFAULT_DEV_TIKTOK_URL, type AuthUser } from '../types/taraqqub';
import { sanitizeTikTokUsername, validateAndNormalizeGmail } from '../domain/arabicNormalizer';
import { BrandMark } from '../components/BrandMark';
import { BroadcastBackdrop } from '../components/BroadcastBackdrop';

interface AuthScreenProps {
  onAuthSuccess: (user: AuthUser) => void;
}

export const AuthScreen: React.FC<AuthScreenProps> = ({ onAuthSuccess }) => {
  const [emailMode, setEmailMode] = useState(false);
  const [passwordMode, setPasswordMode] = useState(false);
  const [tiktokMode, setTiktokMode] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);

  const [email, setEmail] = useState('');
  const [codeSent, setCodeSent] = useState(false);
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [creating, setCreating] = useState(false);
  const [tiktokHandle, setTiktokHandle] = useState('');

  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const gmailValid = validateAndNormalizeGmail(email);

  const signInGoogleLocal = () => {
    setError(null);
    onAuthSuccess({
      uid: 'local_google_host',
      displayName: 'مضيف ترقب',
      email: 'creator@gmail.com',
      provider: 'google',
      verified: true,
    });
  };

  const submitTikTokLocal = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = sanitizeTikTokUsername(tiktokHandle);
    if (clean.length < 2) {
      setError('أدخل اسم حساب TikTok صحيحاً');
      return;
    }
    setError(null);
    onAuthSuccess({
      uid: `local_tt_${clean.toLowerCase()}`,
      displayName: clean,
      email: '',
      provider: 'tiktok',
      verified: true,
    });
  };

  const submitGmailCode = () => {
    if (!gmailValid.ok) {
      setError(gmailValid.error);
      return;
    }
    if (!codeSent) {
      setCodeSent(true);
      setError(null);
      setNotice('هذه نسخة ويب محلية — أدخل أي 6 أرقام للمتابعة في الجلسة المحلية.');
      return;
    }
    if (code.length !== 6) {
      setError('أدخل رمز التحقق المكون من 6 أرقام');
      return;
    }
    onAuthSuccess({
      uid: `local_gmail_${gmailValid.value.replace(/[^a-z0-9]/g, '_')}`,
      displayName: gmailValid.value.split('@')[0],
      email: gmailValid.value,
      provider: 'gmail_code',
      verified: true,
    });
  };

  const submitPassword = () => {
    if (!gmailValid.ok) {
      setError(gmailValid.error);
      return;
    }
    if (creating && password.length < 8) {
      setError('كلمة المرور ثمانية أحرف على الأقل');
      return;
    }
    if (creating && password !== confirmPassword) {
      setError('كلمتا المرور غير متطابقتين');
      return;
    }
    if (!creating && password.length < 1) {
      setError('أدخل كلمة المرور');
      return;
    }
    setError(null);
    onAuthSuccess({
      uid: `local_pwd_${gmailValid.value.replace(/[^a-z0-9]/g, '_')}`,
      displayName: gmailValid.value.split('@')[0],
      email: gmailValid.value,
      provider: 'gmail_password',
      verified: true,
    });
  };

  const openMode = (mode: 'tiktok' | 'email' | 'password') => {
    setError(null);
    setNotice(null);
    setCodeSent(false);
    setCode('');
    setPassword('');
    setConfirmPassword('');
    setTiktokMode(mode === 'tiktok' ? !tiktokMode : false);
    setEmailMode(mode === 'email' ? !emailMode : false);
    setPasswordMode(mode === 'password' ? !passwordMode : false);
  };

  return (
    <div className="min-h-screen bg-[var(--taraqqub-bg)] px-4 py-8 sm:px-6">
      <div className="mx-auto flex w-full max-w-md flex-col gap-4">
        <BroadcastBackdrop className="rounded-[4px] px-6 py-8 text-center">
          <div className="flex flex-col items-center gap-3">
            <BrandMark size={92} />
            <h1 className="font-brand text-4xl font-bold text-[#FFF6E7]">ترقّب</h1>
            <p className="text-sm text-[#C2D0D7]">أدر مسابقات بثك</p>
          </div>
        </BroadcastBackdrop>

        <button
          type="button"
          onClick={signInGoogleLocal}
          className="mt-2 min-h-[54px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-3 text-sm font-semibold text-[var(--taraqqub-on-primary)] transition-opacity hover:opacity-95"
        >
          الدخول بحساب Google
        </button>

        <button
          type="button"
          onClick={() => openMode('tiktok')}
          className="min-h-[50px] w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-4 py-2.5 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
        >
          تسجيل الدخول بواسطة TikTok
        </button>

        {tiktokMode && (
          <form onSubmit={submitTikTokLocal} className="animate-fade-in space-y-3 border-b border-[var(--taraqqub-divider)] pb-4">
            <label className="block space-y-1.5 text-sm">
              <span className="text-[var(--taraqqub-ink-muted)]">اسم حساب TikTok</span>
              <input
                type="text"
                dir="ltr"
                value={tiktokHandle}
                onChange={(e) => setTiktokHandle(e.target.value.slice(0, 32))}
                placeholder="rabieealiraqi"
                className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
              />
            </label>
            <button
              type="submit"
              className="min-h-[46px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-on-primary)]"
            >
              متابعة بحساب TikTok
            </button>
          </form>
        )}

        <button
          type="button"
          onClick={() => openMode('email')}
          className="min-h-[50px] w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-4 py-2.5 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
        >
          الدخول برمز Gmail
        </button>

        {emailMode && (
          <div className="animate-fade-in space-y-3 border-b border-[var(--taraqqub-divider)] pb-4">
            <label className="block space-y-1.5 text-sm">
              <span className="text-[var(--taraqqub-ink-muted)]">بريد Gmail</span>
              <input
                type="email"
                dir="ltr"
                disabled={codeSent}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="name@gmail.com"
                className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)] disabled:opacity-60"
              />
            </label>
            {codeSent && (
              <label className="block space-y-1.5 text-sm">
                <span className="text-[var(--taraqqub-ink-muted)]">رمز التحقق</span>
                <input
                  type="text"
                  dir="ltr"
                  inputMode="numeric"
                  value={code}
                  onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder="000000"
                  className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] tabular-nums outline-none focus:border-[var(--taraqqub-primary)]"
                />
              </label>
            )}
            <button
              type="button"
              disabled={!email.trim() || (codeSent && code.length !== 6)}
              onClick={submitGmailCode}
              className="min-h-[46px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-on-primary)] disabled:opacity-45"
            >
              {codeSent ? 'تأكيد الرمز' : 'إرسال الرمز'}
            </button>
            {codeSent && (
              <button
                type="button"
                onClick={() => {
                  setCodeSent(false);
                  setCode('');
                }}
                className="w-full py-1.5 text-xs font-medium text-[var(--taraqqub-primary)]"
              >
                إعادة طلب الرمز
              </button>
            )}
          </div>
        )}

        <button
          type="button"
          onClick={() => openMode('password')}
          className="min-h-[50px] w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-4 py-2.5 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
        >
          البريد وكلمة المرور
        </button>

        {passwordMode && (
          <div className="animate-fade-in space-y-3 border-b border-[var(--taraqqub-divider)] pb-4">
            <label className="block space-y-1.5 text-sm">
              <span className="text-[var(--taraqqub-ink-muted)]">بريد Gmail</span>
              <input
                type="email"
                dir="ltr"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="name@gmail.com"
                className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
              />
            </label>
            <label className="block space-y-1.5 text-sm">
              <span className="text-[var(--taraqqub-ink-muted)]">كلمة المرور</span>
              <input
                type="password"
                dir="ltr"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
              />
            </label>
            {creating && (
              <label className="block space-y-1.5 text-sm">
                <span className="text-[var(--taraqqub-ink-muted)]">تأكيد كلمة المرور</span>
                <input
                  type="password"
                  dir="ltr"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  className="w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2.5 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
                />
                <span className="text-xs text-[var(--taraqqub-ink-muted)]">
                  {confirmPassword && confirmPassword !== password
                    ? 'كلمتا المرور غير متطابقتين'
                    : 'ثمانية أحرف على الأقل'}
                </span>
              </label>
            )}
            <button
              type="button"
              onClick={submitPassword}
              disabled={!gmailValid.ok || (creating ? password.length < 8 || password !== confirmPassword : password.length < 1)}
              className="min-h-[46px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-medium text-[var(--taraqqub-on-primary)] disabled:opacity-45"
            >
              {creating ? 'إنشاء حساب' : 'تسجيل الدخول'}
            </button>
            <button
              type="button"
              onClick={() => {
                setCreating(!creating);
                setError(null);
              }}
              className="w-full py-1.5 text-xs font-medium text-[var(--taraqqub-primary)]"
            >
              {creating ? 'لدي حساب بالفعل' : 'إنشاء حساب جديد'}
            </button>
          </div>
        )}

        <p className="text-center text-xs leading-5 text-[var(--taraqqub-ink-subtle)]">
          تُحفظ الجلسة والإجابات والسجل محلياً في متصفحك. ربط خوادم Firebase وOAuth متاح عند تهيئة الخلفية.
        </p>

        {notice && <p className="text-center text-sm text-[var(--taraqqub-primary)]">{notice}</p>}
        {error && <p className="text-center text-sm text-[var(--taraqqub-danger)]">{error}</p>}

        <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

        <button
          type="button"
          onClick={() => setHelpOpen(!helpOpen)}
          className="min-h-[40px] w-full text-sm font-medium text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]/50 rounded-[4px]"
        >
          {helpOpen ? 'إخفاء المساعدة' : 'مساعدة في تسجيل الدخول'}
        </button>

        {helpOpen && (
          <div className="animate-fade-in space-y-2.5 text-sm leading-6 text-[var(--taraqqub-ink-muted)]">
            <p>
              جرّب Google إذا تعذر رمز Gmail، وتأكد من إدخال اسم المستخدم الصحيح عند الدخول بحساب TikTok.
            </p>
            <p>إذا استمر الخطأ، تواصل عبر صفحة الدعم. لا تشارك كلمة مرورك أو رمزك.</p>
            <a
              href={DEFAULT_DEV_TIKTOK_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="flex min-h-[44px] w-full items-center justify-center rounded-[4px] border border-[var(--taraqqub-border)] text-sm font-medium text-[var(--taraqqub-ink)] hover:bg-[var(--taraqqub-surface-alt)]"
            >
              فتح قناة الدعم
            </a>
          </div>
        )}
      </div>
    </div>
  );
};

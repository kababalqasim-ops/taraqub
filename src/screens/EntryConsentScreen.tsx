import React, { useState } from 'react';
import { LEGAL_DOCUMENTS, LegalDocKey } from '../types/taraqqub';
import { BrandMark } from '../components/BrandMark';
import { BroadcastBackdrop } from '../components/BroadcastBackdrop';
import { LegalDocumentModal } from '../components/LegalDocumentModal';

interface EntryConsentScreenProps {
  onAccepted: () => void;
}

export const EntryConsentScreen: React.FC<EntryConsentScreenProps> = ({ onAccepted }) => {
  const [step, setStep] = useState<0 | 1>(0);
  const [accepted, setAccepted] = useState(false);
  const [adult, setAdult] = useState(false);
  const [warningRead, setWarningRead] = useState(false);
  const [openLegal, setOpenLegal] = useState<LegalDocKey | null>(null);

  return (
    <div className="min-h-screen bg-[var(--taraqqub-bg)] px-4 py-8 sm:px-6">
      <div className="mx-auto flex w-full max-w-lg flex-col gap-5">
        <BroadcastBackdrop className="rounded-[4px] px-6 py-7 text-center">
          <div className="flex flex-col items-center gap-3">
            <BrandMark size={80} />
            <h1 className="font-brand text-3xl font-bold text-[#FFF6E7]">مرحبًا بك في ترقّب</h1>
            <p className="text-sm text-[#C2D0D7]">تهيئة حسابك</p>
          </div>
        </BroadcastBackdrop>

        <div className="h-1 w-full overflow-hidden rounded-full bg-[var(--taraqqub-surface-alt)]">
          <div
            className="h-full bg-[var(--taraqqub-primary)] transition-all duration-300"
            style={{ width: step === 0 ? '50%' : '100%' }}
          />
        </div>

        <div className="animate-fade-in space-y-4">
          {step === 0 ? (
            <>
              <h2 className="text-xl font-semibold text-[var(--taraqqub-ink)]">اتفاقية الاستخدام والخصوصية</h2>
              <p className="text-sm leading-7 text-[var(--taraqqub-ink-muted)]">
                ترقّب أداة لإدارة مسابقات البث. استخدم حسابك فقط، واحترم حقوق المشاركين وسياسات TikTok. يحفظ التطبيق بيانات حسابك وإعداداتك وإجاباتك ونتائج الجولات. يمكنك حذف حسابك وبياناتك من الإعدادات. لا تُظهر شاشة المشاهدين البريد أو الإجابات الخاصة أو مفاتيح الاتصال.
              </p>

              <div className="divide-y divide-[var(--taraqqub-divider)] border-y border-[var(--taraqqub-divider)]">
                {LEGAL_DOCUMENTS.map((doc) => (
                  <button
                    key={doc.key}
                    type="button"
                    onClick={() => setOpenLegal(doc.key)}
                    className="flex min-h-[44px] w-full items-center justify-center py-2.5 text-sm font-medium text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]/50 transition-colors"
                  >
                    {doc.title}
                  </button>
                ))}
              </div>

              <label className="flex cursor-pointer items-start gap-3 py-1 text-sm leading-6 text-[var(--taraqqub-ink)]">
                <input
                  type="checkbox"
                  checked={accepted}
                  onChange={(e) => setAccepted(e.target.checked)}
                  className="mt-1 h-4 w-4 shrink-0 accent-[var(--taraqqub-primary)]"
                />
                <span>قرأت وأوافق على اتفاقية الاستخدام وسياسة الخصوصية وحقوق الملكية الفكرية</span>
              </label>

              <label className="flex cursor-pointer items-start gap-3 py-1 text-sm leading-6 text-[var(--taraqqub-ink)]">
                <input
                  type="checkbox"
                  checked={adult}
                  onChange={(e) => setAdult(e.target.checked)}
                  className="mt-1 h-4 w-4 shrink-0 accent-[var(--taraqqub-primary)]"
                />
                <span>أقر بأن عمري 18 عامًا أو أكثر</span>
              </label>

              <button
                type="button"
                disabled={!accepted || !adult}
                onClick={() => setStep(1)}
                className="min-h-[50px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2.5 text-sm font-semibold text-[var(--taraqqub-on-primary)] transition-opacity disabled:opacity-45"
              >
                متابعة
              </button>
            </>
          ) : (
            <>
              <h2 className="text-xl font-semibold text-[var(--taraqqub-ink)]">تنبيه مهم</h2>
              <p className="text-sm leading-7 text-[var(--taraqqub-ink-muted)]">
                التطبيق في المرحلة التجريبية. حرصًا على أمانك وخصوصيتك، ننصح باستخدام بريد Gmail ثانوي لا يحتوي على حساباتك أو ملفاتك الشخصية.
              </p>

              <label className="flex cursor-pointer items-center gap-3 py-1 text-sm text-[var(--taraqqub-ink)]">
                <input
                  type="checkbox"
                  checked={warningRead}
                  onChange={(e) => setWarningRead(e.target.checked)}
                  className="h-4 w-4 shrink-0 accent-[var(--taraqqub-primary)]"
                />
                <span>اطلعت على التنبيه</span>
              </label>

              <button
                type="button"
                disabled={!warningRead}
                onClick={onAccepted}
                className="min-h-[50px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2.5 text-sm font-semibold text-[var(--taraqqub-on-primary)] transition-opacity disabled:opacity-45"
              >
                متابعة إلى التطبيق
              </button>

              <button
                type="button"
                onClick={() => setStep(0)}
                className="min-h-[44px] w-full rounded-[4px] text-sm font-medium text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]"
              >
                رجوع
              </button>
            </>
          )}
        </div>
      </div>

      <LegalDocumentModal docKey={openLegal} onClose={() => setOpenLegal(null)} />
    </div>
  );
};

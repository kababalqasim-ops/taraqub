import React, { useState } from 'react';
import { Check, Copy, ExternalLink } from 'lucide-react';
import { DEFAULT_DEV_TIKTOK_URL } from '../types/taraqqub';
import { saveLocalSupportReport } from '../data/storage';

interface HelpTopicItem {
  key: string;
  label: string;
  advice: string;
}

const HELP_TOPICS: ReadonlyArray<HelpTopicItem> = [
  {
    key: 'LOGIN',
    label: 'تسجيل الدخول',
    advice:
      'تأكد من الاتصال واستعمال Gmail الصحيح. فعّل البريد من الرابط إذا استخدمت كلمة مرور، أو جرّب Google. لا ترسل كلمة المرور أو رمز التحقق.',
  },
  {
    key: 'FIREBASE',
    label: 'حفظ الإجابات أو الإعدادات',
    advice:
      'جرّب إعادة المحاولة لتجديد الجلسة. إذا استمر رفض الوصول، أرسل نوع الخطأ الظاهر فقط؛ لا تمسح بياناتك قبل مراجعة الدعم.',
  },
  {
    key: 'OWNERSHIP',
    label: 'توثيق TikTok',
    advice:
      'تأكد من اسم المستخدم لا اسم العرض، ثم اربط الحساب الرسمي أو ضع الرمز المؤقت في النبذة واضغط تحديث حالة التوثيق. لا ترسل الرمز للدعم.',
  },
  {
    key: 'CONNECTION',
    label: 'فحص البث والاتصال',
    advice:
      'افتح بثًا فعليًا من الحساب الموثق واطلب تعليقًا حقيقيًا. راجع الإنترنت وإذن إشعار البث. عند الانقطاع لا تعتمد نتائج الجولة قبل مراجعتها.',
  },
  {
    key: 'MATCHING',
    label: 'المطابقة وترتيب الفائزين',
    advice:
      'ضع كل صيغة مقبولة في سطر مستقل. راجع تكافؤ الفواصل والأرقام قبل بدء الجولة. لا تتغير القواعد أثناء الجولة. الترتيب مبني على التعليقات التي وصلت.',
  },
  {
    key: 'DISPLAY',
    label: 'العرض والصور',
    advice:
      'راجع إعداد صفحة العرض والخصوصية. إذا لم تظهر مشاركة الشاشة فعطّل منع التصوير فقط عند رغبتك في المشاركة. قلّل صور المشاركين عند ضعف الاتصال.',
  },
  {
    key: 'PRIVACY',
    label: 'الخصوصية وحذف الحساب',
    advice:
      'يمكنك حذف بيانات الحساب من قسم الخصوصية بعد إعادة المصادقة. للإبلاغ عن تسريب لا ترفق بيانات المتضررين أو رموز الدخول.',
  },
  {
    key: 'SECURITY',
    label: 'بلاغ أمني أو حقوق ملكية',
    advice:
      'صف المشكلة دون نشر أسرار أو صور بيانات الآخرين. اذكر خطوات إعادة ظهور الخطأ بصورة آمنة، أو اسم المادة محل المطالبة.',
  },
  {
    key: 'SUGGESTION',
    label: 'اقتراح أو تحسين',
    advice: 'صف ما ترغب بتغييره ولماذا، وكيف تتوقع أن يعمل.',
  },
  {
    key: 'OTHER',
    label: 'مشكلة أخرى',
    advice: 'صف الشاشة والخطوة التي حدثت عندها المشكلة، وما توقعت حدوثه وما حدث فعلاً.',
  },
];

interface SupportCenterProps {
  userId: string;
}

export const SupportCenter: React.FC<SupportCenterProps> = ({ userId }) => {
  const [topicKey, setTopicKey] = useState<string>(HELP_TOPICS[0].key);
  const [message, setMessage] = useState('');
  const [reference, setReference] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  const topic = HELP_TOPICS.find((t) => t.key === topicKey) ?? HELP_TOPICS[0];

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const submitted = message.trim();
    if (submitted.length < 10) return;
    const ref = saveLocalSupportReport(userId, topic.key, submitted);
    setReference(ref);
    setMessage('');
    setCopied(false);
  };

  const handleCopy = async () => {
    const text = `${topic.label}\n${message.trim()}`;
    try {
      await navigator.clipboard.writeText(text);
      setCopied(true);
    } catch {
      const textarea = document.createElement('textarea');
      textarea.value = text;
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      try {
        document.execCommand('copy');
        setCopied(true);
      } finally {
        document.body.removeChild(textarea);
      }
    }
  };

  return (
    <div className="space-y-3">
      <div className="space-y-1.5">
        <label htmlFor="support-topic" className="block text-sm font-semibold text-[var(--taraqqub-ink)]">
          اختر موضوع المساعدة
        </label>
        <select
          id="support-topic"
          value={topicKey}
          onChange={(e) => {
            setTopicKey(e.target.value);
            setReference(null);
            setCopied(false);
          }}
          className="min-h-[46px] w-full rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-bg)] px-3 py-2 text-sm text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
        >
          {HELP_TOPICS.map((item) => (
            <option key={item.key} value={item.key}>
              {item.label}
            </option>
          ))}
        </select>
      </div>

      <p className="text-sm leading-6 text-[var(--taraqqub-ink-muted)]">{topic.advice}</p>

      <div className="h-px w-full bg-[var(--taraqqub-divider)]" />

      <form onSubmit={handleSubmit} className="space-y-2.5">
        <h4 className="text-sm font-semibold text-[var(--taraqqub-ink)]">إرسال للمطور</h4>
        <div className="space-y-1">
          <textarea
            value={message}
            onChange={(e) => {
              setMessage(e.target.value.slice(0, 2000));
              setReference(null);
              setCopied(false);
            }}
            rows={4}
            placeholder="وصف المشكلة أو الاقتراح"
            className="w-full resize-y rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-bg)] px-3 py-2.5 text-sm leading-6 text-[var(--taraqqub-ink)] outline-none focus:border-[var(--taraqqub-primary)]"
          />
          <p className="text-xs text-[var(--taraqqub-ink-muted)] tabular-nums">
            {message.length}/2000 — لا ترسل كلمات المرور أو الرموز أو بيانات الآخرين.
          </p>
        </div>

        <p className="text-xs leading-5 text-[var(--taraqqub-ink-subtle)]">
          يُحفظ البلاغ محلياً في المتصفح مع رقم مرجعي (نسخة الويب المحلية بدون خادم خلفي). يمكنك نسخه وإرساله مباشرة عبر TikTok.
        </p>

        <button
          type="submit"
          disabled={message.trim().length < 10}
          className="min-h-[46px] w-full rounded-[4px] bg-[var(--taraqqub-primary)] px-4 py-2 text-sm font-semibold text-[var(--taraqqub-on-primary)] transition-opacity disabled:opacity-45"
        >
          حفظ البلاغ والحصول على رقم مرجعي
        </button>
      </form>

      {reference && (
        <p className="rounded-[4px] bg-[var(--taraqqub-primary-soft)] px-3 py-2 text-sm font-medium text-[var(--taraqqub-primary)] tabular-nums">
          تم حفظ البلاغ محلياً. الرقم المرجعي: {reference}
        </p>
      )}

      {message.trim().length > 0 && (
        <button
          type="button"
          onClick={handleCopy}
          className="flex min-h-[44px] w-full items-center justify-center gap-2 rounded-[4px] border border-[var(--taraqqub-border)] bg-[var(--taraqqub-surface)] px-3 py-2 text-sm font-medium text-[var(--taraqqub-ink)] transition-colors hover:bg-[var(--taraqqub-surface-alt)]"
        >
          {copied ? <Check className="h-4 w-4 text-[var(--taraqqub-primary)]" /> : <Copy className="h-4 w-4" />}
          {copied ? 'تم نسخ النص' : 'نسخ البلاغ للتواصل عبر TikTok'}
        </button>
      )}

      <a
        href={DEFAULT_DEV_TIKTOK_URL}
        target="_blank"
        rel="noopener noreferrer"
        className="flex min-h-[42px] w-full items-center justify-center gap-1.5 rounded-[4px] text-sm font-medium text-[var(--taraqqub-primary)] hover:bg-[var(--taraqqub-primary-soft)]/50"
      >
        <ExternalLink className="h-4 w-4" />
        فتح صفحة المبدع على TikTok
      </a>
    </div>
  );
};

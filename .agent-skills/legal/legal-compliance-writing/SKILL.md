---
name: legal-compliance-writing
description: Bilingual (Arabic/English) Legal & Compliance Writing skill covering Privacy Policy, Terms of Service, Cookie & Local Storage Policy, Contest & Giveaway Rules, Data Protection & User Rights, Legal Disclaimer, Digital Platform Compliance (Google Play & TikTok), User Agreements, Content & Community Guidelines, and Legal Document Review — grounded in actual codebase data audits and official Iraqi/MENA/international legal sources.
---

# Legal & Compliance Writing — ترقّب (TARAQUB)

> **تنبيه إلزامي / Mandatory Disclaimer:**  
> هذه المهارة أداة صياغة ومراجعة تقنية-تنظيمية فقط، **وليست استشارة قانونية ملزمة**. كل وثيقة تُنتجها يجب أن تخضع لمراجعة **محامٍ مرخّص مختص** في العراق والدول المستهدفة قبل النشر الرسمي.  
> *This skill is a drafting and compliance-audit tool, not legal advice. Every generated document must be reviewed by a licensed attorney before publication.*

---

## 1. Scope — المجالات العشرة المغطاة

1. **Privacy Policy Writing** — صياغة سياسة الخصوصية بناءً على التدقيق الفعلي للبيانات.
2. **Terms of Service** — شروط الخدمة ونطاق الأداة وحدود المسؤولية.
3. **Cookie Policy** — سياسة ملفات تعريف الارتباط والتخزين المحلي (`localStorage` / `cookies`).
4. **Contest & Giveaway Rules** — قواعد المسابقات والسحوبات ومسؤولية المبدع.
5. **Data Protection and User Rights** — حماية البيانات وحقوق الوصول والتصحيح والحذف والاعتراض.
6. **Legal Disclaimer** — إخلاء المسؤولية وحدود الدقة والانقطاع والخدمات الخارجية.
7. **Digital Platform Compliance** — الامتثال لسياسات **Google Play** و**TikTok**.
8. **User Agreements** — اتفاقيات المستخدم (الموافقة الصريحة، العمر 18+، المرحلة التجريبية، تحديث الإصدارات).
9. **Content and Community Guidelines** — إرشادات المحتوى والمجتمع والاستخدام المقبول والمحظور.
10. **Legal Document Review** — مراجعة الوثائق القانونية الحالية وكشف الفجوات بين النص والكود الفعلي.

---

## 2. Mandatory Pre-Drafting Workflow — سير العمل الإلزامي

قبل كتابة أو تعديل أي وثيقة قانونية، **نفّذ الخطوات بالترتيب**:

1. **افحص الكود الفعلي أولاً (Code-First Data Audit):**
   - اقرأ `references/taraqqub-data-audit.md`، ثم أعد فحص أي ملفات أُضيفت أو تغيّرت (`src/data/`, `src/screens/`, `src/types/`, `public/legal/`, `firestore.rules`, `functions/`).
   - ابحث فعلياً عن: `localStorage`, `sessionStorage`, `document.cookie`, `indexedDB`, `fetch`, `WebSocket`, `wss://`, SDKs إعلانية/تحليلية، أذونات الجهاز، ومفاتيح API.
   - **قاعدة صارمة:** إذا كان التطبيق يعمل حالياً بـ `localStorage` فقط ولا يستخدم Cookies أو Firebase النشط في واجهة الويب، **يجب** قول ذلك بوضوح. لا تنسخ ادعاءات عن تخزين سحابي أو تشفير غير موجود في النسخة المنشورة.

2. **حدّد المنصة والنسخة المستهدفة:**
   - **Web App (React/Vite/localStorage)** vs **Android App (Kotlin/Firebase)** vs **Backend (`functions/` + `firestore.rules`)**.
   - لا تخلط ممارسات نسخة بـ نسخة أخرى دون وسم صريح لكل منهما.

3. **تحقّق من الأطر القانونية وسياسات المنصات:**
   - اقرأ `references/official-sources.md` و`references/platform-and-jurisdiction-matrix.md`.
   - طبّق القوانين العراقية النافذة (الدستور العراقي 2005 المادة 17، قانون التوقيع الإلكتروني والمعاملات الإلكترونية رقم 78 لسنة 2012، القانون المدني رقم 40 لسنة 1951، قانون العقوبات رقم 111 لسنة 1969، قانون حماية المستهلك رقم 1 لسنة 2010) — **واذكر بصدق** عدم وجود قانون موحّد شامل لحماية البيانات الشخصية نافذ في العراق حالياً.
   - طبّق متطلبات الدول المستهدفة الأخرى عند الحاجة (السعودية PDPL، الإمارات 45/2021، الأردن 24/2023، مصر 151/2020، الاتحاد الأوروبي GDPR، كاليفورنيا CCPA/CPRA).
   - راعِ متطلبات **Google Play** (خصوصاً حذف الحساب داخل التطبيق وعبر رابط ويب عام، وسياسة بيانات المستخدم، وسياسة المسابقات والمقامرة) و**TikTok** (شروط الخدمة، إرشادات المجتمع، سياسات المطورين والترويج).

4. **اكتب بصيغة واضحة وثنائية اللغة (Arabic + English):**
   - العربية أولاً أو بنسختين متوازيتين متطابقتين في المعنى، دون مصطلحات قانونية مبهمة لا يفهمها المستخدم العادي.
   - ثبّت رقم الإصدار وتاريخ السريان واسم المطور والدولة وقناة التواصل الفعلية (لا تخترع بريداً إلكترونياً أو عنواناً غير موجود!).
   - ابدأ من القوالب الموجودة في `templates/` وخصّصها بناءً على الفحص الفعلي.

5. **نفّذ مراجعة الفجوات وعلامات المحامي (Legal Review Gate):**
   - استخدم `references/legal-review-checklist.md`.
   - أرفق قسماً صريحاً بعنوان **"مسائل تتطلب مراجعة محامٍ مختص قبل النشر / Items Requiring Licensed Legal Review"**.

---

## 3. Anti-Fabrication Rules — حظر الاختلاق

- ❌ **لا تخترع** بريداً للدعم أو مقراً أو سجلاً تجارياً أو رقم تسجيل علامة تجارية غير موجود في المستودع.
- ❌ **لا تدّعِ** وجود شهادة أمان (مثل ISO/SOC2) أو امتثال رسمي معتمد أو شراكة مع TikTok أو Google.
- ❌ **لا تعد** بوقت استجابة محدد للبلاغات أو بدقة مطلقة في توقيت التعليقات أو بانعدام المخاطر.
- ❌ **لا تخفِ** القيود التقنية (مثل حفظ مفتاح الوسيط في `localStorage` داخل نسخة الويب الحالية، أو عدم قدرة المتصفح على منع تصوير الشاشة).
- ❌ **لا تُعطّل** الحقوق القانونية الإلزامية للمستخدمين ببنود إعفاء مطلقة من المسؤولية.

---

## 4. Reference & Template Map — خريطة الملفات

| File | Purpose |
|---|---|
| `references/official-sources.md` | روابط ومصادر رسمية موثّقة (العراق، دول عربية، GDPR، Google Play، TikTok) |
| `references/taraqqub-data-audit.md` | تدقيق فعلي لممارسات البيانات في كود **ترقّب** الحالي مقارنةً بالوثائق السابقة وملفات Firebase |
| `references/platform-and-jurisdiction-matrix.md` | مصفوفة الامتثال لكل دولة ومنصة (Google Play & TikTok) |
| `references/legal-review-checklist.md` | قائمة تدقيق الوثائق القانونية وبنود مراجعة المحامي الإلزامية |
| `templates/privacy-policy-ar-en.md` | قالب سياسة الخصوصية (عربي / إنجليزي) |
| `templates/terms-of-service-ar-en.md` | قالب شروط الخدمة واتفاقية المستخدم وإخلاء المسؤولية (عربي / إنجليزي) |
| `templates/cookie-policy-ar-en.md` | قالب سياسة الكوكيز والتخزين المحلي (عربي / إنجليزي) |
| `templates/contest-rules-ar-en.md` | قالب قواعد المسابقات والسحوبات (عربي / إنجليزي) |
| `templates/data-rights-community-ar-en.md` | قالب حقوق المستخدم وحذف الحساب وإرشادات المجتمع (عربي / إنجليزي) |

---

## 5. Safe Usage Constraint

أثناء تثبيت أو استخدام هذه المهارة للمراجعة:
- لا تعدّل كود التطبيق (`src/`) أو ملفات `public/legal/` المنشورة إلا بطلب صريح من المالك بعد مراجعة المسودة.
- احفظ المسودات الجديدة في مسار مراجعة منفصل حتى يتم اعتمادها.

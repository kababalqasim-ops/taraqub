---
name: firebase-security-architecture
description: Strict security-by-design architecture guide for Firebase Authentication, Cloud Firestore Security Rules, Cloud Functions, Secrets, and App Check — tailored to multi-role Creator vs. Audience apps like Taraqqub.
---

# Firebase Security Architecture — هندسة أمان Firebase

## Official Sources — المصادر الرسمية
- **Firebase App Check:** <https://firebase.google.com/docs/app-check>
- **Cloud Firestore Security Rules:** <https://firebase.google.com/docs/firestore/security/get-started>
- **App Check Enforcement for Cloud Functions:** <https://firebase.google.com/docs/app-check/cloud-functions-enforcement>
- **Official Firebase Agent Skills (already installed locally):** `.agent-skills/firebase/`

---

## Architectural Design Standards — معايير التصميم الإلزامية

### 1. Default-Deny & Owner Isolation (Firestore)
- تبدأ جميع قواعد `firestore.rules` بقاعدة **رفض افتراضي (`allow read, write: if false;`)**.
- كل وثيقة تخص المنشئ (ملف شخصي، طابور إجابات، سجل جولات، بلاغات دعم) تُقيَّد بـ `request.auth != null && request.auth.uid == userId` + التحقق من حالة الحساب الموثّق (Gmail مُحقّق أو Custom Claim موثوق لـ TikTok).
- فرض **تحقق كامل على المخطط (Schema Validation)**: أنواع الحقول، الحدود القصوى للطول وحجم القوائم، منع الحقول غير المعروفة، ومنع تعديل حقول ثابتة مثل `userId` أو `createdAt`.
- **لا يُسمح** بكتابة بيانات حساسة (إجابات مخفية، مفاتيح API، بريد إلكتروني، بلاغات دعم) إلى أي مجموعة عامة مقروءة للجمهور.

### 2. Server-Side Authority (Cloud Functions)
- كل عملية حساسة تمر عبر **Cloud Functions** محمية بـ:
  - `enforceAppCheck: true`
  - التحقق الصارم من `request.auth` ومن عدم تعطيل الحساب أو إبطال الـ refresh tokens (`tokensValidAfterTime`).
  - حدود معدل (`Rate Limiting`) لكل حساب ولكل عنوان IP لمنع الإساءة والتخمين.
  - التحقق من صحة المدخلات بصرامة قبل أي قراءة أو كتابة.
- جميع مفاتيح API السرية (TikTok, SMTP, OTP HMAC, Euler Stream, Tik.Tools) تُحفظ في **Firebase Secrets / Secret Manager** فقط — وممنوع تماماً وجودها في تطبيق Android أو الويب أو مستودع Git.

### 3. Creator vs. Audience Separation
- **مسار المبدع (Private):** يتطلب جلسة مصادقة موثقة ويصل إلى طابور الإجابات وإعدادات الربط.
- **مسار الجمهور (Public Read-Only Projection):** يقرأ أو يعرض **الإسقاط العام فقط** (رقم الجولة، الحالة، ترتيب الفائزين، أسماء العرض وصورهم العامة عند تفعيلها، والتوقيت). لا تمر عبره الإجابات أو البريد أو الرموز أو المعرفات الداخلية.

### 4. Automated Rules Verification
- قبل أي نشر أو تعديل في `firestore.rules`، تُكتب وتُشغَّل اختبارات تلقائية على **Firebase Emulator** تغطي حالات السماح والرفض (وصول غير مصادق، وصول لمستخدم آخر، حقول محقونة، تجاوز حدود الحجم، تزوير ملكية البث).

### 5. Lifecycle & Data Deletion
- توفير مسار حذف حساب شامل يبدأ بإعادة مصادقة حديثة ويمسح وثائق الحساب والطابور والسجل وربط الملكية وبلاغات الدعم ضمن حدود الخادم.
- تطبيق مدد صلاحية (TTL) واضحة على رموز OTP وطلبات OAuth وسجلات حدود المحاولات وسجل الجولات.

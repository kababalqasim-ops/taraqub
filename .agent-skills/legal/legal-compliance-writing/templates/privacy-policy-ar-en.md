# سياسة الخصوصية — Privacy Policy (مسودة قابلة للمراجعة / Review Draft)

> **إصدار القالب / Template Version:** 4.0-draft  
> **تاريخ المراجعة / Last Reviewed:** `[YYYY-MM-DD]`  
> **المطور / Developer:** ربيع العراقي — العراق (`Rabiee Aliraqi — Iraq`)  
> **تنبيه:** هذه المسودة تحتاج إلى مراجعة محامٍ مختص قبل النشر. يجب حذف أو تعديل أي قسم بين `[ ]` لا ينطبق على النسخة المنشورة فعلياً.

---

## العربية

### 1. من نحن وطريقة التواصل
توضح هذه السياسة كيف يعالج تطبيق **ترقّب** البيانات. للتواصل بخصوص الخصوصية أو حذف الحساب:
- صفحة المطور الرسمية على TikTok: <https://www.tiktok.com/@rabieealiraqi>
- `[اختياري قبل النشر: أضف بريد دعم رسمي للخصوصية إن توفر — لا تخترع بريداً]`

لا ترسل كلمات مرور أو رموز تحقق أو مستندات حساسة في التعليقات أو الرسائل.

### 2. النسخة الحالية: كيف تُعالج بياناتك؟
يفرّق **ترقّب** بصراحة بين وضعي التشغيل التاليين:

- **أ) نسخة الويب المحلية (الحالة الحالية داخل كود `src/`):**
  - تعمل جلسات الدخول وحفظ الإعدادات وطابور الجولات (حتى 40 جولة) وسجل النتائج وبلاغات الدعم **محلياً داخل متصفحك (`localStorage`) فقط**.
  - لا يُرسل التطبيق بيانات تسجيل الدخول أو صيغ الإجابات الخاصة أو بلاغات الدعم إلى خادم تابع لنا في هذه النسخة.
  - يتم حفظ مفتاح الوسيط المخصص (`bridgeApiKey`) — إذا أدخلته بنفسك — داخل `localStorage` بنص غير مشفّر؛ لذا **لا تدخل مفتاحاً حساساً على جهاز مشترك أو غير موثوق**.
  - الصور التي تختارها لشعار البث أو الخلفية تُحفظ محلياً في `localStorage` كبيانات صورة (Data URL).

- **ب) النسخة السحابية / Android مع Firebase *(تُطبق فقط عند تفعيل خدمات Firebase فعلياً)*:**
  - تُستخدم خدمات Google/Firebase (`Authentication` و`Firestore` و`Cloud Functions` و`App Check`) للمصادقة وتخزين الملف الشخصي وطابور الإجابات وسجل النتائج وبلاغات الدعم.
  - قد تُعالج عناوين الشبكة (IP) مؤقتاً في `Cloud Functions` لتطبيق حدود المحاولات ومنع الإساءة.

### 3. البيانات أثناء البث المباشر والجهات الخارجية
- عند تشغيل البث الحي عبر المتصفح أو التطبيق، قد يتصل التطبيق عبر اتصال مشفّر (`wss://`) بـ `Euler Stream` أو `Tik.Tools` أو وسيط مخصص تختاره أنت، ويُرسل اسم حساب البث (وقد يُرسل مفتاح الوسيط للوجهة التي حددتها).
- أثناء الجولة، تُعالج تعليقات المشاهدين وأسماء العرض ومعرّفاتهم وصورهم العامة (إن فُعّل خيار عرض الصور) لمطابقة الإجابات ومنع التكرار وحساب الترتيب والوقت.
- عند تفعيل صور المشاركين، يحمّل الجهاز روابط الصور (`https://`) من مزودها الخارجي مباشرة.
- يخضع استخدام تلك الجهات الخارجية لسياسات خصوصيتها، وقد تتم المعالجة في دول خارج العراق.
- **لا يبيع التطبيق البيانات ولا يعرض إعلانات موجهة ولا يستخدم SDKs لتحليلات تسويقية في النسخة الحالية.**

### 4. الاحتفاظ بالبيانات وحذفها
- **سجل نتائج الجولات:** يُعرض ويُحفظ محلياً لمدة **30 دقيقة** فقط (يشمل ترتيب الفائز واسمه والوقت ونص التعليق المطابق).
- **الإعدادات وطابور الإجابات:** تبقى حتى تعدّلها أو تحذفها أو تمسح بيانات المتصفح/التطبيق.
- **بلاغات الدعم (نسخة الويب):** تُحفظ محلياً (حتى 20 بلاغاً) برقم مرجعي حتى تحذف الحساب أو بيانات المتصفح.
- **الحذف:** يمكنك حذف حسابك وبياناتك من داخل التطبيق (`الإعدادات → الخصوصية → حذف حسابي وبياناتي`). في النسخة السحابية، تتوفر أيضاً صفحة خارج التطبيق عبر `delete-account.html` أو التواصل عبر TikTok.

### 5. الأمان والقيود
نطبّق التحقق من الصيغ وعزل بيانات الحساب عن شاشة عرض الجمهور واستخدام اتصالات مشفّرة (`wss://` / `https://`). مع ذلك لا يوجد نظام رقمي خالٍ تماماً من المخاطر.

### 6. القاصرون وتحديثات السياسة
التطبيق مخصّص لمن بلغ **18 عاماً فأكثر**. عند إجراء تغييرات جوهرية، تُرفع نسخة الوثائق ويُطلب من المستخدم الاطلاع والموافقة قبل متابعة الاستخدام.

---

## English

### 1. Who We Are & Contact
This Privacy Policy explains how **Taraqqub** handles data. For privacy inquiries or account deletion requests:
- Official Developer TikTok Page: <https://www.tiktok.com/@rabieealiraqi>
- `[Optional before launch: add an official privacy email if available — do not fabricate]`

Never send passwords, verification codes, or sensitive documents in public comments or messages.

### 2. Current Build: How Your Data Is Processed
**Taraqqub** transparently distinguishes between its two operating modes:

- **A) Local Web Build (current `src/` implementation):**
  - Sign-in sessions, settings, answer queue (up to 40 rounds), round history, and support reports are stored **locally in your browser (`localStorage`) only**.
  - This web build does not send login credentials, private answer variants, or support reports to a developer-operated server.
  - If you manually enter a custom relay API key (`bridgeApiKey`), it is stored in plain text inside `localStorage`. **Do not enter sensitive keys on shared or untrusted devices.**
  - Custom broadcast logos and backgrounds are stored locally as Data URLs in `localStorage`.

- **B) Cloud / Android Build with Firebase *(applies only where Firebase services are actively enabled)*:**
  - Google/Firebase services (`Authentication`, `Firestore`, `Cloud Functions`, `App Check`) handle authentication, profile storage, answer queue, round history, and support reports.
  - Network IP addresses may be processed temporarily by `Cloud Functions` for rate limiting and abuse prevention.

### 3. Live Stream Data & Third Parties
- When connecting to a live stream, the app may open encrypted WebSocket connections (`wss://`) to `Euler Stream`, `Tik.Tools`, or custom `wss://` relays you enter, sending the broadcast handle (and your custom relay key to the specified destination if provided).
- During active rounds, viewer comments, display names, identifiers, and public avatars (when avatar display is enabled) are processed to match answers, prevent duplicates, and rank results by arrival time.
- When avatars are enabled, your device loads external `https://` image URLs directly from their host.
- Third-party providers operate under their own privacy policies and may process data outside Iraq.
- **Taraqqub does not sell personal data, does not run targeted advertising, and does not include marketing analytics SDKs in the current web build.**

### 4. Data Retention & Deletion
- **Round History:** Displayed and retained locally for **30 minutes** (including rank, username, elapsed time, and matched comment text).
- **Settings & Answer Queue:** Retained until modified, deleted, or browser/app storage is cleared.
- **Support Reports (Web Build):** Stored locally (up to 20 per user) with a reference ID until account deletion or storage clearing.
- **Deletion:** You can delete your account and app-managed data from `Settings → Privacy → Delete my account and data`. For cloud builds, external deletion instructions are published on `delete-account.html` and via TikTok.

### 5. Security & Limitations
We validate inputs, isolate account data from the public audience view, and require encrypted transport (`wss://` / `https://`). However, no digital system is risk-free.

### 6. Age Requirement & Policy Updates
This service is intended for users aged **18 and older**. Material updates increment the policy version and require review/acceptance before continued use.

---

### مسائل تحتاج مراجعة محامٍ قبل النشر / Attorney Review Required
- `[ ]` التحقق من نقل البيانات الدولي ومطابقة `Data Safety` في Google Play.
- `[ ]` حسم ما إذا كان يجب نقل `bridgeApiKey` إلى الخادم قبل الإتاحة العامة.
- `[ ]` تحديد ما إذا كانت هناك حاجة لبريد خصوصية رسمي إضافةً لحساب TikTok.

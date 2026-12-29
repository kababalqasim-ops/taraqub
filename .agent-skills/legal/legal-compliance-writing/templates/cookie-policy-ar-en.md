# سياسة ملفات تعريف الارتباط والتخزين المحلي — Cookie & Local Storage Policy

> **إصدار القالب / Template Version:** 4.0-draft  
> **تاريخ المراجعة / Last Reviewed:** `[YYYY-MM-DD]`  
> **ملاحظة تقنية مؤكدة من الكود:** تطبيق الويب الحالي **لا يضبط أي ملفات تعريف ارتباط (`document.cookie`)**.

---

## العربية

### 1. هل يستخدم ترقّب Cookies؟
**لا.** في نسخة الويب الحالية (`src/`), لا يضع التطبيق ملفات تعريف ارتباط إعلانية أو تحليلية أو تتبعية.

### 2. التخزين المحلي المستخدم فعلياً (`localStorage`)
يستخدم التطبيق تخزين المتصفح المحلي (`localStorage`) **فقط للوظائف الأساسية التي تطلبها أنت**:
- `taraqqub_consent_version`: تذكّر موافقتك على الوثائق القانونية.
- `taraqqub_appearance`: حفظ المظهر (فاتح / داكن / تلقائي).
- `taraqqub_active_user`: حفظ الجلسة المحلية المختارة.
- `taraqqub_guide_<uid>`: عدم إعادة عرض دليل الاستخدام بعد إتمامه.
- `taraqqub_profile_<uid>` و`taraqqub_queue_<uid>` و`taraqqub_prefs_<uid>`: حفظ إعداداتك وطابور الأسئلة والشعار/الخلفية وتفضيلات العرض (بما فيها مفتاح الوسيط إن أدخلته يدوياً).
- `taraqqub_rounds_<uid>`: سجل نتائج آخر **30 دقيقة** فقط.
- `taraqqub_support_<uid>`: بلاغات الدعم المحفوظة محلياً.

### 3. الجهات الخارجية
عند فتح روابط خارجية (مثل TikTok) أو تحميل صور المشاركين أو استخدام خدمات استضافة سحابية، قد تضع تلك الجهات ملفات تعريف ارتباط خاصة بها تخضع لسياساتها المستقلة.

### 4. كيفية التحكم والحذف
يمكنك حذف هذه البيانات في أي وقت من داخل التطبيق (`الإعدادات → الخصوصية → حذف حسابي وبياناتي`) أو عبر مسح بيانات الموقع من إعدادات متصفحك.

---

## English

### 1. Does Taraqqub Use Cookies?
**No.** In the current web build (`src/`), the application does not set advertising, analytics, or tracking cookies (`document.cookie` is unused).

### 2. Local Browser Storage Actually Used (`localStorage`)
The app uses browser `localStorage` **strictly for core functionality you request**:
- `taraqqub_consent_version`: remembers legal consent acceptance version.
- `taraqqub_appearance`: stores theme preference (light / dark / system).
- `taraqqub_active_user`: stores the active local session object.
- `taraqqub_guide_<uid>`: tracks whether the onboarding guide was completed.
- `taraqqub_profile_<uid>`, `taraqqub_queue_<uid>`, `taraqqub_prefs_<uid>`: stores profile settings, answer queue, display preferences, custom logo/background Data URLs, and optional custom relay API key.
- `taraqqub_rounds_<uid>`: stores recent round results for **30 minutes** only.
- `taraqqub_support_<uid>`: stores local support reports.

### 3. Third-Party Cookies
When you navigate to external links (e.g., TikTok), load external participant avatars, or access the app through third-party hosting providers, those services may set their own cookies governed by their respective policies.

### 4. How to Control or Delete Storage
You can delete all app-stored local data anytime via `Settings → Privacy → Delete my account and data`, or by clearing site data in your browser settings.

---

### مسائل تحتاج مراجعة محامٍ قبل النشر / Attorney Review Required
- `[ ]` إذا أُضيفت لاحقاً أي أداة تحليلات أو إعلانات أو Stripe/Firebase Hosting cookies، يجب تحديث هذه السياسة وإضافة شريط موافقة (Consent Banner) لمستخدمي الاتحاد الأوروبي والمملكة المتحدة.

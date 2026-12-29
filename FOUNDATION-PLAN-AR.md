# خطة التأسيس والقرارات المعمارية — ترقّب (TARAQUB)

> **الحالة:** مرحلة التأسيس والتوثيق فقط (قبل بدء تطوير نسخة Android الجديدة أو أي تعديلات برمجية).  
> **النطاق:** توثيق القرارات الهندسية والأمنية والاختبارية دون كتابة كود تطبيقي أو شاشات أو تثبيت حزم.

---

## 1. هوية المشروع وأهدافه

- **الاسم:** ترقّب (TARAQUB) — أداة عربية لإدارة مسابقات الإجابات في البث المباشر على TikTok، مع عزل تام بين لوحة تحكم المنشئ وشاشة عرض نتائج الجمهور.
- **المبدأ الحاكم:** **الأمان منذ التصميم (Security by Design)**، وضوح البنية، سهولة الصيانة، وقابلية التوسع، والالتزام الكامل باللغة العربية واتجاه `RTL`.

---

## 2. التقنيات والهندسة المعتمدة (تطبيق Android الأصلي)

| الطبقة | القرار المعماري المعتمد | السبب |
|---|---|---|
| **اللغة والواجهة** | **Kotlin + Jetpack Compose + Material 3** | معيار Android الرسمي الحديث، دعم أصيل لـ RTL، أداء عالٍ وقابلية اختبار وصيانة. |
| **البنية** | **Clean Layered Architecture (`ui/` · `domain/` · `data/`) + MVVM/UDF (`StateFlow<UiState>`)** | عزل منطق المطابقة والتطبيع العربي عن Android والواجهة لتسهيل الاختبار والتوسع. |
| **الهوية والتصميم** | نظام **نهر دجلة** (`DESIGN.md`) + `ReadexPro` للواجهة والأرقام + `YearOfTheCamel` للشعار | ثبات الهوية العربية وتباين لوني مرتفع مع احترام تقليل الحركة. |
| **الخدمات الخلفية** | **Firebase Authentication + Cloud Firestore + Cloud Functions v2 + App Check (Play Integrity)** | مصادقة موثقة، قواعد وصول افتراضية للرفض، وحماية الخادم والأسرار. |
| **الاتصال الحي وTikTok** | طبقة `Gateway` معزولة تفرض `wss://` و`https://` فقط، مع توثيق ملكية خادمي | حماية المفاتيح وتفادي SSRF والاتصال غير الآمن. |

*(ملاحظة بيئية: مساحة عمل Google AI Studio الحالية تحتوي على نسخة الويب المعاد كتابتها بـ React/TypeScript؛ وتُطبَّق قرارات Android أعلاه عند تطوير مستودع Android الأصلي، مع بقاء الفصل الصارم بين المنصتين.)*

---

## 3. نموذج الصلاحيات والعزل (Creator vs. Audience)

- **المنشئ (Creator — خاص ومصادق):** يصل فقط إلى حسابه، إعداداته، طابور الإجابات، أدوات الربط بالبث، وبلاغات الدعم.
- **الجمهور (Audience — عام للقراءة فقط):** يرى **إسقاطاً عاماً منقّى (`AudiencePresentation`)** يضم فقط: رقم الجولة، الحالة، اسم/شعار العرض المختار، ترتيب الفائزين، أسماء العرض وصورهم العامة (عند التفعيل)، والتوقيت. **ممنوع** وصول البريد أو صيغ الإجابات الخاصة أو مفاتيح API أو رسائل الدعم إلى هذه الواجهة.
- **سلطة الخادم (Server-Side Authority):** إثبات ملكية حساب البث، إدارة OTP/OAuth، فرض حدود المعدل، وحذف الحساب تُتحقَّق في **Cloud Functions** مع `enforceAppCheck: true` وفحص `tokensValidAfterTime` — لا يُعتمد على الواجهة وحدها أبداً.

---

## 4. حماية البيانات والأسرار والجلسات

1. **Firebase / Firestore:**
   - قاعدة رفض افتراضي (`allow read, write: if false;`).
   - التحقق من المالك (`request.auth.uid == userId`) والحساب الموثّق في كل قاعدة.
   - تحقق كامل على أنواع الحقول وأحجام القوائم والنصوص (Schema Validation).
2. **الأسرار والمفاتيح:**
   - جميع مفاتيح TikTok، SMTP، OTP HMAC، Euler Stream، Tik.Tools محفوظة في **Firebase Secrets** فقط.
   - منع إدراج أي مفتاح سري في كود التطبيق أو Git.
3. **التخزين المحلي في Android:**
   - التخزين المحمي مدعوم بـ **Android Keystore**، وعزل ملفات وذاكرة كل حساب حسب `uid`، واستبعاد البيانات الحساسة من النسخ الاحتياطي التلقائي (`backup_rules` / `data_extraction_rules`).
   - منع الاتصالات غير المشفرة (`cleartextTrafficPermitted="false"`).
4. **تقليل البيانات:**
   - سجل الجولات بمدة صلاحية **30 دقيقة**، وتوضيح صريح لأي نص تعليق محفوظ مؤقتاً، وتوفير حذف حساب شامل داخل التطبيق وخارجه.

---

## 5. منع التلاعب بالأسئلة والإجابات والنتائج والفائزين

- **تثبيت النسخة والقواعد:** عند بدء الجولة يُجمَّد السؤال (`itemInstanceId`) وقواعد المطابقة (التطبيع العربي، تكافؤ الأرقام والفواصل) ويُمنع تعديلها أثناء الجولة.
- **تسلسل الأحداث ونزاهتها:** صندوق أحداث محدود (`RoundEventInbox`) بتسلسل أحادي (monotonic sequence)، يرفض الأحداث المتأخرة أو المكررة أو ذات المصدر المفقود.
- **إبطال الجولة عند فقد السلامة:** إذا تغيّر السؤال أو انقطع المصدر أو تجاوز الصندوق سعته، تُوسَم الجولة بأنها غير صالحة ولا تُحفظ كنتيجة رسمية.
- **تمييز المحاكاة عن البث الحي:** لا تُخلط أدوات الاختبار والمحاكاة بنتائج البث الحقيقي وتُوسَم صراحةً.

---

## 6. حماية تكامل TikTok وواجهات API

- تطبيق **OWASP API Security Top 10 (2023)** (انظر `.agent-skills/security/api-backend-security/SKILL.md`).
- معاملة جميع بيانات TikTok والوسطاء الخارجيين كمدخلات غير موثوقة (فحص الأنواع والطول ورموز Unicode/Bidirectional/ZWJ).
- التحقق الصارم من عناوين `wss://` و`https://` لمنع **SSRF** وحظر العناوين الخاصة (`localhost`، `127.*`، `10.*`، `192.168.*`، `172.16-31.*`).
- تطبيق `Rate Limiting` لكل حساب ولكل IP وحدود `timeoutSeconds` و`maxInstances`.
- مراجعة قانونية إلزامية لتوافق وسطاء البث الخارجيين مع شروط TikTok الرسمية قبل النشر العام.

---

## 7. استراتيجية الاختبارات التلقائية (منذ المراحل الأولى)

| المستوى | ما يُختبر تلقائياً | المهارة المرجعية |
|---|---|---|
| **Unit Tests** | التطبيع العربي، محلل الإجابات، `LiveMatchEngine`، `RoundEventInbox`، حدود الحجم والوقت | `.agent-skills/testing/android-testing-setup/` & `property-based-testing/` |
| **Security Rules Tests** | قواعد `firestore.rules` عبر Firebase Emulator (سماح المالك، رفض الغير، حقن حقول، تجاوز حدود) | `.agent-skills/firebase/firebase-security-rules-auditor/` & `firebase-security-architecture/` |
| **Integration Tests** | Cloud Functions (OTP, OAuth, Rate Limit, App Check, Account Deletion) | `.agent-skills/security/api-backend-security/` |
| **UI & Privacy Tests** | عدم تسريب الإجابات/البريد في شاشة الجمهور + صحة اتجاه RTL وتباين الألوان | `.agent-skills/android/ui-ux-pro-max/` & `adaptive/` |
| **Pre-Release Security** | فحص أسرار، اعتماديات، `AndroidManifest`، وقواعد النسخ الاحتياطي وفق MASTG | `.agent-skills/security/owasp-masvs-mastg/` & `devsecops-security-testing/` |

---

## 8. حوكمة المكتبات والأداء والتوسع

- **لا مكتبات مهجورة أو مجهولة:** اعتماد المكتبات الرسمية من Google/AndroidX/JetBrains/Firebase أولاً، والتحقق من الصيانة النشطة والرخصة والثغرات قبل أي إضافة.
- **الأداء:** إبقاء `Main Thread` حراً عبر Kotlin Coroutines، حدود ذاكرة صارمة للصور وسجل الأحداث، تقليل إعادة التركيب في Compose (`jetpack-compose-performance`).
- **قابلية التوسع:** تصميم الوحدات (`domain`/`data`/`ui`) بواجهات واضحة تسمح بتبديل مزود البث الحي أو إضافة ميزات مستقبلية دون كسر محرك المطابقة أو قواعد الأمان.

---

## 9. المصادر الرسمية المعتمدة لهذه الخطة

- **OWASP MASVS / MASTG:** <https://mas.owasp.org/MASVS/> | <https://mas.owasp.org/MASTG/>
- **OWASP API Security Top 10 (2023):** <https://owasp.org/API-Security/editions/2023/en/0x00-introduction/>
- **OWASP DevSecOps Guideline / SAMM / ASVS:** <https://github.com/OWASP/DevSecOpsGuideline> | <https://github.com/owaspsamm/core> | <https://github.com/OWASP/ASVS>
- **Android Developer Security:** <https://developer.android.com/topic/security> | <https://developer.android.com/privacy-and-security/security-best-practices>
- **Firebase App Check & Firestore Rules:** <https://firebase.google.com/docs/app-check> | <https://firebase.google.com/docs/firestore/security/get-started> | <https://firebase.google.com/docs/app-check/cloud-functions-enforcement>
- **Legal & Compliance Sources:** `.agent-skills/legal/legal-compliance-writing/references/official-sources.md`

---

## 10. المراحل المقترحة قبل وبعد البرمجة

1. **المرحلة الحالية (مكتملة):** تجهيز المهارات، التعليمات المركزية (`HELIUM-INSTRUCTIONS.md`)، وخطة التأسيس (`FOUNDATION-PLAN-AR.md`).
2. **المرحلة التالية (بموافقة المالك):** مراجعة مخطط البيانات (`firestore.rules` وواجهات Cloud Functions) واعتماد العقود القانونية مع محامٍ مختص.
3. **مرحلة التنفيذ التدريجي:** بناء `domain` مع اختبارات الوحدة ← `data` والأمان واختبارات Rules ← `ui` (Compose/RTL) مع فصل المبدع والجمهور ← فحوصات ما قبل الإصدار.

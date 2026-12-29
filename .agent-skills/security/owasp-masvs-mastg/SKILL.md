---
name: owasp-masvs-mastg
description: Security-by-design reference and verification blueprint for Android (Kotlin / Jetpack Compose) grounded in the official OWASP MASVS and MASTG standards. Use during architecture design, pre-implementation planning, and verification milestone checks — without running audits on unbuilt code.
---

# OWASP MASVS / MASTG — معيار التحقق وأدلة اختبار أمان تطبيقات الجوال

## Official Sources — المصادر الرسمية
- **OWASP MAS Project Hub:** <https://mas.owasp.org>
- **OWASP MASVS (Mobile Application Security Verification Standard):** <https://mas.owasp.org/MASVS/> | GitHub: <https://github.com/OWASP/masvs>
- **OWASP MASTG (Mobile Application Security Testing Guide):** <https://mas.owasp.org/MASTG/> | GitHub: <https://github.com/OWASP/mastg>

---

## Core Design Principles — مبادئ التصميم لمشروع ترقّب (Android)

> طبّق هذه الضوابط **منذ مرحلة التصميم** عند بناء كل وحدة جديدة في تطبيق Android الأصلي (Kotlin + Jetpack Compose).

| مجال MASVS | متطلب التصميم الإلزامي في ترقّب | التحقق المستقبلي (MASTG) |
|---|---|---|
| **MASVS-STORAGE** | عدم تخزين الأسرار أو رموز الجلسة أو مفاتيح API كنص واضح. استخدام التخزين الآمن المدعوم بـ Android Keystore، واستبعاد البيانات الحساسة من النسخ الاحتياطي التلقائي (`backup_rules` / `data_extraction_rules`)، وعزل بيانات كل حساب محلياً. | فحص ملفات `SharedPreferences` وقاعدة البيانات والنسخ الاحتياطي وسجلات النظام (`Logcat`). |
| **MASVS-CRYPTO** | الاعتماد على خوارزميات قياسية حديثة ومكتبات النظام الرسمية فقط (Android Keystore / Tink عند الحاجة). ممنوع كتابة تشفير مخصص أو استخدام مفاتيح ثابتة داخل الكود. | التحقق من عدم وجود مفاتيح مضمّنة أو مولدات عشوائية ضعيفة. |
| **MASVS-AUTH** | تنفيذ المصادقة وإثبات الملكية عبر الخادم فقط (Firebase Auth + OAuth + custom claims + التحقق من إبطال الجلسة). فرض إعادة المصادقة قبل العمليات الحساسة (مثل حذف الحساب). | اختبار تجاوز المصادقة وتزوير المعرفات وانتهاء الصلاحية. |
| **MASVS-NETWORK** | فرض `HTTPS` و`WSS` حصراً مع حظر الاتصالات غير المشفرة (`cleartextTrafficPermitted="false"`). التحقق الصارم من العناوين لمنع SSRF والاتصال بشبكات داخلية (`localhost`/IPs خاصة). | اختبار رفض `http://` و`ws://` والعناوين الخاصة. |
| **MASVS-PLATFORM** | تقليل الأذونات لأدنى حد ضروري، عدم تصدير مكونات Android (`exported="false"`) إلا للضرورة القصوى، التحقق من جميع `Intent`، ودعم خيار حماية الشاشة (`FLAG_SECURE`) بوضوح. | مراجعة `AndroidManifest.xml` والأذونات والمكونات المصدّرة. |
| **MASVS-CODE** | التحقق الصارم من المدخلات وحدود الطول وعدد الكلمات، تفعيل R8/ProGuard في نسخ الإصدار، منع الاعتماديات المهجورة، وإزالة كود التصحيح (`debug`) من `release`. | فحص الاعتماديات واختبارات الوحدات لمدخلات مشوّهة وUnicode/Arabic edge cases. |
| **MASVS-RESILIENCE** | عدم اعتبار فحوص العميل (مثل `BuildConfig.DEBUG` أو إخفاء الأزرار) حماية كافية. دمج **Firebase App Check (Play Integrity)**، واعتبار الخادم مصدر الحقيقة للصلاحيات والملكية. | اختبار سلوك التطبيق عند فقدان App Check أو تعديل الطلبات. |
| **MASVS-PRIVACY** | تقليل البيانات المجموعة، فصل واجهة الجمهور العامة عن بيانات المبدع الخاصة، إيقاف أرشفة غير لازمة لتعليقات المشاهدين، وتوفير حذف حساب شامل وواضح. | مراجعة تدفق البيانات الفعلي ومطابقته مع سياسة الخصوصية وGoogle Play Data Safety. |

---

## When to Invoke — متى تُستدعى هذه المهارة؟
- عند تصميم وحدة تخزين، شبكة، مصادقة، أذونات، أو بناء شاشة جديدة في Android.
- قبل إصدار نسخة `release` لوضع خطة اختبارات الأمان (MASTG).
- **لا تُستبدل** بقواعد React/Web — مخصصة لـ Android الأصلي فقط.

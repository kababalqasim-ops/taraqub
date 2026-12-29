---
name: devsecops-security-testing
description: Shift-left DevSecOps and automated security testing blueprint grounded in OWASP DevSecOps Guideline, SAMM, and ASVS — defining quality gates, secret scanning, dependency governance, and testing strategy before coding begins.
---

# DevSecOps & Security Testing — الأمان المدمج في التطوير والاختبارات

## Official Sources — المصادر الرسمية
- **OWASP DevSecOps Guideline:** <https://github.com/OWASP/DevSecOpsGuideline>
- **OWASP SAMM (Software Assurance Maturity Model):** <https://github.com/owaspsamm/core>
- **OWASP ASVS (Application Security Verification Standard):** <https://github.com/OWASP/ASVS>
- **Related Local Skills:** `.agent-skills/security/semgrep/`, `.agent-skills/security/supply-chain-risk-auditor/`, `.agent-skills/testing/`

---

## Shift-Left Security Gates — بوابات الأمان منذ المراحل الأولى

| المرحلة | البوابة الإلزامية قبل الانتقال |
|---|---|
| **1. التصميم (Design)** | مراجعة نمذجة التهديدات (`security-threat-model`) وفصل صلاحيات المبدع والجمهور وتوثيق القرار في `FOUNDATION-PLAN-AR.md`. |
| **2. الاعتماديات (Dependencies)** | فحص أي مكتبة جديدة قبل إضافتها: صيانة نشطة، ترخيص متوافق، عدم وجود ثغرات معروفة، وعدم وجود بديل رسمي من AndroidX/Kotlin/Google. |
| **3. كتابة الكود (Build & Lint)** | فحص الأنواع (`tsc`/`ktlint`/Android Lint)، منع الأسرار الصلبة (Secret Scanning)، والتحقق من `R8`/إعدادات الأمان لنسخ الإصدار. |
| **4. الاختبارات الآلية (Testing)** | اختبارات **وحدة** لمحرك المطابقة والتطبيع العربي والأحداث، اختبارات **قواعد Firestore** عبر Emulator (حالات السماح والرفض)، اختبارات **تكامل** لـ Cloud Functions وOAuth/Rate limiting، واختبارات **واجهة RTL** لعدم كشف البيانات الخاصة في وضع الجمهور. |
| **5. قبل الإصدار (Pre-Release)** | مراجعة الفروقات الأمنية (`differential-review`)، فحص `AndroidManifest` وقواعد النسخ الاحتياطي، التحقق من توافق `Data Safety` والوثائق القانونية مع الكود الفعلي. |

---

## Secret & Config Governance
- جميع المفاتيح السرية تُدار عبر متغيرات بيئة الخادم / Firebase Secret Manager فقط.
- استخدام `.env.example` فارغ القيم للتوثيق فقط، ومنع رفع `.env` أو `keystore` أو `google-services` غير المصرح بنشره أو مفاتيح خاصة إلى Git.
- تشغيل فحص أسرار تلقائي قبل كل دمج أو إصدار.

## Non-Regression Rule
- أي ثغرة أو خطأ منطقي يُكتشف مستقبلاً **يجب** أن يُحوَّل إلى اختبار انحدار (Regression Test) يمنع عودته.

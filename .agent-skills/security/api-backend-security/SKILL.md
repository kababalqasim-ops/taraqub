---
name: api-backend-security
description: API and backend security blueprint grounded in OWASP API Security Top 10 (2023) — protecting TikTok OAuth, live comment relays (WSS), Cloud Functions, round integrity, and anti-tampering controls.
---

# API & Backend Security — أمان الواجهات والخادم

## Official Sources — المصادر الرسمية
- **OWASP API Security Top 10 (2023):** <https://owasp.org/API-Security/editions/2023/en/0x00-introduction/>
- **OWASP API Security Project:** <https://api.security.owasp.org/>
- **TikTok Developer Portal:** <https://developers.tiktok.com/>

---

## OWASP API Security Top 10 (2023) Mapped to Taraqqub

| # | الخطر | الضابط التصميمي في ترقّب |
|---|---|---|
| **API1** | Broken Object Level Authorization (BOLA) | التحقق في الخادم من ملكية `uid` لكل سؤال وطابور وجولة وملكية بث؛ منع الوصول بمعرّف مرسل من العميل فقط. |
| **API2** | Broken Authentication | التحقق من صحة التوكن وحالة الحساب غير المعطل و`tokensValidAfterTime`؛ استخدام HMAC/timing-safe comparison لرموز OTP، وحظر ربط حساب بث دون إثبات ملكية خادمي. |
| **API3** | Broken Object Property Level Authorization | قبول الحقول المصرّح بها فقط (Allow-list) ومنع الحقن الجماعي (Mass Assignment) مثل تعديل `verified` أو `role` أو `ownerId` من العميل. |
| **API4** | Unrestricted Resource Consumption | حدود معدل (`Rate Limiting`) لكل مستخدم ولكل IP، حدود لحجم القوائم (40 جولة، 10 صيغ، 200 فائز)، ومهلات زمنية (`timeoutSeconds`) وحد أقصى للنسخ (`maxInstances`). |
| **API5** | Broken Function Level Authorization | فصل دوال المبدع والعمليات الحساسة (حذف الحساب، إثبات الملكية، إرسال البلاغات) داخل endpoints خادمية موثقة ومحمية بـ App Check. |
| **API6** | Unrestricted Access to Sensitive Business Flows | حماية تدفقات OTP وطلبات OAuth والتحقق من النبذة ضد الاستنزاف والتخمين والإعادة (replay attacks) باستخدام challenge عشوائي وصلاحية قصيرة. |
| **API7** | Server-Side Request Forgery (SSRF) | التحقق الصارم من جميع عناوين `wss://` و`https://` الخارجية؛ رفض `localhost` و`127.0.0.1` وIPs الخاصة والمخططات غير الآمنة، واستخدام قائمة سماح عند الإمكان. |
| **API8** | Security Misconfiguration | عدم إرجاع stack traces أو تفاصيل داخلية في رسائل الخطأ؛ فرض HTTPS/WSS فقط؛ فصل إعدادات `debug` عن `release`. |
| **API9** | Improper Inventory Management | حصر وتوثيق جميع endpoints والوسطاء الخارجيين (TikTok, Euler Stream, Tik.Tools)، وإيقاف أي endpoint تجريبي قديم. |
| **API10** | Unsafe Consumption of APIs | معاملة جميع البيانات الواردة من TikTok والوسطاء الخارجيين كمدخلات **غير موثوقة**: التحقق من الأنواع والطول وUnicode (Bidirectional/ZWJ guards)، ومنع الحقن والتجاوزات. |

---

## Anti-Tampering for Questions, Answers & Winners
- يجب ربط كل جولة بمعرّف نسخة سؤال غير قابل للتعديل (`itemInstanceId`) وبصمة قواعد مطابقة ثابتة لحظة البدء.
- عند تغيّر المصدر أو فقدانه أو تجاوز سعة الصندوق، تُعلَّم الجولة **غير صالحة** ولا تُحفظ أو تُعلن كفوز رسمي.
- **مبدأ أساسي:** لا يُعتمد أبداً على حسابات الواجهة الأمامية وحدها لتحديد الصلاحيات أو ملكية البث أو سلامة النتائج الحساسة.

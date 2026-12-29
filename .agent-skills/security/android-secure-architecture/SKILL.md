---
name: android-secure-architecture
description: Secure-by-design architecture rules for native Android applications built with Kotlin and Jetpack Compose — covering clean layering, immutable state, Creator/Audience isolation, safe storage, networking, and anti-tampering boundaries.
---

# Android Secure Architecture — الهندسة الآمنة لتطبيق Android الأصلي

## Official Sources — المصادر الرسمية
- **Android Security Guidance:** <https://developer.android.com/topic/security>
- **Android Security Best Practices:** <https://developer.android.com/privacy-and-security/security-best-practices>
- **Official Android Skills (already installed locally):** `.agent-skills/android/` & `.agent-skills/security/android-permissions-security/` & `.agent-skills/security/android-intent-security/`

---

## Mandatory Architectural Layers — الطبقات المعمارية المعتمدة

1. **UI Layer (`ui/` — Jetpack Compose + Material 3 + RTL):**
   - دوال `@Composable` نقية بلا منطق عمل أو اتصال شبكي أو تخزين مباشر.
   - حالة واحدة غير قابلة للتغيير (`StateFlow<UiState>`) مع State Hoisting.
   - فصل كامل بين شاشات **المبدع** و**وضع الجمهور المعزول** باستخدام نماذج عرض منفصلة (`AudiencePresentation` كإسقاط عام فقط).

2. **Domain Layer (`domain/` — Kotlin نقي بدون اعتماد على Android):**
   - قواعد التطبيع العربي (`ArabicNormalizer`)، محلل الإجابات، محرك المطابقة الحتمي (`LiveMatchEngine`)، وصندوق الأحداث المحدود (`RoundEventInbox`).
   - ضمان **النزاهة ومنع التلاعب**: تثبيت قواعد المطابقة ونسخة السؤال (`itemInstanceId`) عند بدء الجولة، رفض التغيير أثناء الجولة، منع احتساب الفائز المكرر، ورفض الأحداث المتأخرة أو من مصدر مفقود.

3. **Data Layer (`data/`):**
   - مستودعات (`Repository`) تفصل Firebase والاتصال الحي والتخزين الآمن عن الواجهة.
   - بوابة الشبكة تفرض `HTTPS`/`WSS` وتتحقق من صحة العناوين (منع `localhost`/IPs خاصة/مخططات غير آمنة).
   - عزل البيانات المحلية حسب معرّف الحساب (`uid`) ومسح الذاكرة والحالة عند تسجيل الخروج أو تبديل الحساب.

4. **Security & Background Boundaries:**
   - استخدام Android Keystore للتخزين المحمي واستبعاد الأسرار من `backup_rules.xml` و`data_extraction_rules.xml`.
   - تفعيل **App Check** (`Play Integrity` في `release` و`Debug` في بيئة التطوير فقط).
   - عدم طلب أذونات لا يحتاجها التطبيق (تفضيل محدد الصور النظامي على أذونات قراءة كافة الملفات).
   - خدمات الخلفية (`Foreground Service`) محدودة بنشاط البث الذي يبدؤه المستخدم مع إشعار ظاهر وزر إيقاف فوري.
   - منع المكتبات المهجورة أو غير الموثوقة، وتوثيق أي اعتمادية جديدة قبل إضافتها.

5. **Scalability & Arabic/RTL First:**
   - دعم RTL افتراضياً (`LayoutDirection.Rtl`، `start/end`، أيقونات `AutoMirrored`).
   - تصميم خالي من الانسداد على `Main Thread` (استخدام Coroutines + Dispatchers مناسبة + حدود ذاكرة ثابتة للأحداث والصور).

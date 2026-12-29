# تعليمات تشغيل منظومة المهارات — ترقّب (TARAQUB)

هذا الملف هو المرجع المركزي لنموذج **Gemini Helium** داخل مشروع **ترقّب**.

> **ملاحظة بيئية مهمة:** بيئة **Google AI Studio** لا تحمّل محتويات مجلد `.agent-skills/` تلقائياً. لذلك، عند تنفيذ أي مهمة ضمن أحد المجالات أدناه، **يجب** قراءة ملف `SKILL.md` الخاص بالمهارة المطلوبة أولاً (وتشغيل سكربتات البحث المحلية عند الحاجة) قبل التخطيط أو كتابة الكود.

---

## 1. القواعد الإلزامية العامة

1. **الفصل الصارم بين Android وWeb (React):**
   - **لا تطبّق** قواعد Jetpack Compose أو Material 3 Android أو Kotlin أو `Modifier` أو `WindowInsets` على تطبيق الويب (React/Tailwind).
   - **لا تطبّق** قواعد React Hooks أو Tailwind CSS أو GSAP أو HTML/CSS/ARIA على كود Android (Kotlin/Compose).
   - المهارات المشتركة (**Firebase**، **Security**، **Testing**) تُقرأ بعناية ويُطبّق منها الجزء الموافق لمنصة المهمة الحالية فقط.
   - *تنبيه عن مساحة العمل الحالية:* نسخة هذا المشروع الحالية داخل Google AI Studio هي نسخة **React + Vite + TypeScript + Tailwind CSS v4** المعاد كتابتها من تطبيق Android الأصلي. مهارات `android/` جاهزة لطلبات Android/Compose أو عند العمل على مستودع Android.

2. **دعم اللغة العربية واتجاه RTL إلزامي في كل تصميم وواجهة:**
   - **الويب:** `lang="ar" dir="rtl"`، محاذاة منطقية (`ms-*`/`me-*`/`ps-*`/`pe-*`/`text-start`/`text-end`) بدلاً من اليمين/اليسار الثابت قدر الإمكان، `dir="ltr"` فقط للأسماء البرمجية و`@username` والروابط والأوقات الرقمية (`tabular-nums`).
   - **Android:** `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)`، استخدام `padding(start/end)` و`Arrangement`/`Alignment` منطقية، وعكس الأيقونات الاتجاهية (`AutoMirrored`).
   - **الهوية البصرية (نهر دجلة):** حافظ على ألوان وخطوط `DESIGN.md` (`ReadexPro` للواجهات والأرقام، و`YearOfTheCamel` لكلمة `ترقّب` فقط) ولا تستبدلها بدون طلب صريح.
   - عند البحث في `ui-ux-pro-max`، أضف `--rtl` (أو `--rtl=full` للنتائج الأكثر أماناً مع العربية) في استعلامات `style` و`product`.

3. **الالتزام بالسلامة:**
   - لا تكشف أسراراً أو مفاتيح في الكود الأمامي أو السجلات.
   - احترم تفضيل تقليل الحركة (`prefers-reduced-motion` على الويب / إعدادات الحركة على Android).
   - لا تستخدم مكتبات خارجية غير موجودة في المشروع دون إذن.

---

## 2. جدول استدعاء المهارات حسب المهمة

### أ) مهارات Android (Kotlin / Jetpack Compose فقط — لا تُطبَّق على React)
| المهمة | المهارة / المسار الذي يجب قراءته أولاً |
|---|---|
| تصميم واجهة واختيار أسلوب ونظام تصميم + قواعد Compose وRTL | `.agent-skills/android/ui-ux-pro-max/SKILL.md` + تشغيل `search.py ... --stack jetpack-compose --rtl` |
| تخطيطات متكيفة (شاشات متعددة/أجهزة لوحية) | `.agent-skills/android/adaptive/SKILL.md` |
| العرض من الحافة إلى الحافة وSystem Bars | `.agent-skills/android/edge-to-edge/SKILL.md` |
| التنقل الحديث (Navigation 3) | `.agent-skills/android/navigation-3/SKILL.md` |
| Material 3 (ترقية ومكونات ورموز M3) | `.agent-skills/android/compose-m2-to-m3-migration/SKILL.md` |
| تحسين أداء Jetpack Compose وإعادة الرسم | `.agent-skills/android/jetpack-compose-performance/SKILL.md` |
| تحويل XML Views إلى Jetpack Compose | `.agent-skills/android/migrate-xml-views-to-jetpack-compose/SKILL.md` |
| تحويل Java إلى Kotlin اصطلاحي | `.agent-skills/android/kotlin-tooling-java-to-kotlin/SKILL.md` |

### ب) مهارات الويب (React / Vite / Tailwind فقط — لا تُطبَّق على Android)
| المهمة | المهارة / المسار الذي يجب قراءته أولاً |
|---|---|
| تصميم واجهات أمامية مميزة | `.agent-skills/web/frontend-design/SKILL.md` |
| أفضل ممارسات وأداء React | `.agent-skills/web/react-best-practices/SKILL.md` |
| أنماط تركيب مكونات React | `.agent-skills/web/composition-patterns/SKILL.md` |
| مراجعة UI/UX وتصميم ويب حديث وتجاوب | `.agent-skills/web/web-design-guidelines/SKILL.md` |
| إمكانية الوصول (WCAG 2.2) | `.agent-skills/web/accessibility/SKILL.md` |
| أداء الويب العام | `.agent-skills/web/performance/SKILL.md` |
| مؤشرات Core Web Vitals | `.agent-skills/web/core-web-vitals/SKILL.md` |
| أفضل ممارسات الويب العامة | `.agent-skills/web/best-practices/SKILL.md` |
| استعلام نظام تصميم ويب مع RTL | `.agent-skills/android/ui-ux-pro-max/SKILL.md` + تشغيل `search.py ... --stack react --rtl` |

### ج) مهارات Firebase (مشتركة — راعِ المنصة المستهدفة)
| المهمة | المهارة / المسار الذي يجب قراءته أولاً |
|---|---|
| أساسيات وإعداد Firebase | `.agent-skills/firebase/firebase-basics/SKILL.md` |
| المصادقة (Firebase Auth) | `.agent-skills/firebase/firebase-auth-basics/SKILL.md` |
| قاعدة بيانات Cloud Firestore | `.agent-skills/firebase/firebase-firestore/SKILL.md` |
| إنشاء قواعد أمان Firestore | `.agent-skills/firebase/firestore-rules-creation/SKILL.md` |
| تدقيق قواعد أمان Firebase | `.agent-skills/firebase/firebase-security-rules-auditor/SKILL.md` |
| استضافة Firebase Hosting | `.agent-skills/firebase/firebase-hosting-basics/SKILL.md` |
| نقل Extensions إلى Cloud Functions | `.agent-skills/firebase/extension-to-functions-codebase/SKILL.md` |

### د) مهارات الأمان والتدقيق (مشتركة مع فصل مهارات Android)
| المهمة | المهارة / المسار الذي يجب قراءته أولاً |
|---|---|
| مراجعة أمان الكود (JS/TS/Python/Go) | `.agent-skills/security/security-best-practices/SKILL.md` |
| نمذجة التهديدات (Threat Modeling) | `.agent-skills/security/security-threat-model/SKILL.md` |
| بناء سياق التدقيق الأمني | `.agent-skills/security/audit-context-building/SKILL.md` |
| مراجعة أمنية للفروقات (Diff Review) | `.agent-skills/security/differential-review/SKILL.md` |
| اكتشاف الحواف الخطرة في API/الإعدادات | `.agent-skills/security/sharp-edges/SKILL.md` |
| التحليل الساكن باستخدام Semgrep | `.agent-skills/security/semgrep/SKILL.md` |
| تدقيق مخاطر سلسلة التوريد والاعتماديات | `.agent-skills/security/supply-chain-risk-auditor/SKILL.md` |
| فحص APK وتهيئة Firebase في Android | `.agent-skills/security/firebase-apk-scanner/SKILL.md` |
| أمان أذونات Android *(Android فقط)* | `.agent-skills/security/android-permissions-security/SKILL.md` |
| أمان Intents في Android *(Android فقط)* | `.agent-skills/security/android-intent-security/SKILL.md` |

### هـ) مهارات الاختبارات والجودة (QA)
| المهمة | المهارة / المسار الذي يجب قراءته أولاً |
|---|---|
| إعداد اختبارات Android *(Android فقط)* | `.agent-skills/testing/android-testing-setup/SKILL.md` |
| اختبارات الوحدة React/Vite بـ Vitest *(Web فقط)* | `.agent-skills/testing/vitest/SKILL.md` |
| اختبارات E2E للويب بـ Playwright *(Web فقط)* | `.agent-skills/testing/webapp-testing/SKILL.md` |
| الاختبارات المبنية على الخصائص (Property-Based) | `.agent-skills/testing/property-based-testing/SKILL.md` |
| إعادة إنتاج الأخطاء (Bug Reproduction) | `.agent-skills/testing/reproduce-bug/SKILL.md` |
| التحقق من صحة إصلاح الأخطاء | `.agent-skills/testing/validate-bug/SKILL.md` |
| صيد التراجعات (Regressions) | `.agent-skills/testing/hunt-regressions/SKILL.md` |
| تدقيق جودة الويب الشامل *(Web فقط)* | `.agent-skills/testing/web-quality-audit/SKILL.md` |

### و) مهارات الحركة والانتقالات (Web / React — لا تُطبَّق على Compose)
| المهمة | المهارة / المسار الذي يجب قراءته أولاً |
|---|---|
| أساسيات GSAP والحركات الدقيقة | `.agent-skills/motion/gsap-core/SKILL.md` |
| تسلسل الحركات (Timelines) | `.agent-skills/motion/gsap-timeline/SKILL.md` |
| الحركات المرتبطة بالتمرير | `.agent-skills/motion/gsap-scrolltrigger/SKILL.md` |
| إضافات GSAP (ومنها Flip وSVG) | `.agent-skills/motion/gsap-plugins/SKILL.md` |
| استخدام GSAP مع React (`useGSAP`) | `.agent-skills/motion/gsap-react/SKILL.md` |
| دوال GSAP المساعدة | `.agent-skills/motion/gsap-utils/SKILL.md` |
| أداء حركات GSAP | `.agent-skills/motion/gsap-performance/SKILL.md` |
| انتقالات الواجهة في React (`ViewTransition`) | `.agent-skills/motion/react-view-transitions/SKILL.md` |

### ز) مهارات الصياغة القانونية والامتثال (ثنائية اللغة عربي/إنجليزي)
| المهمة | المهارة / المسار الذي يجب قراءته أولاً |
|---|---|
| سياسة الخصوصية، شروط الخدمة، سياسة الكوكيز/التخزين المحلي، قواعد المسابقات، حقوق المستخدم وحذف الحساب، إخلاء المسؤولية، امتثال Google Play وTikTok، إرشادات المجتمع، ومراجعة الوثائق القانونية | `.agent-skills/legal/legal-compliance-writing/SKILL.md` (ثم `references/taraqqub-data-audit.md` و`references/official-sources.md` والقوالب في `templates/`) |

---

## 3. تشغيل محرك البحث المحلي في UI/UX Pro Max

تحتاج أداة البحث إلى `python3` فقط (بدون إنترنت أو مكتبات خارجية):

```bash
# نظام تصميم عربي مع قواعد Compose
python3 .agent-skills/android/ui-ux-pro-max/scripts/search.py "arabic live competition" --design-system -p "Taraqqub"
python3 .agent-skills/android/ui-ux-pro-max/scripts/search.py "hoist state" --stack jetpack-compose

# واجهة ويب عربية متوافقة مع RTL
python3 .agent-skills/android/ui-ux-pro-max/scripts/search.py "dashboard" --domain style --rtl=full
python3 .agent-skills/android/ui-ux-pro-max/scripts/search.py "dialog focus" --stack react
```

---

## 4. قوالب جاهزة للاستخدام في الطلبات المستقبلية

- **تطوير واجهة React (الويب):**
  > اقرأ `HELIUM-INSTRUCTIONS.md` ثم `.agent-skills/web/react-best-practices/SKILL.md` و`.agent-skills/web/accessibility/SKILL.md`، ونفّذ التعديل مع الالتزام التام بـ RTL وألوان `DESIGN.md`.

- **تدقيق أمان قواعد Firestore:**
  > اقرأ `.agent-skills/firebase/firebase-security-rules-auditor/SKILL.md` و`.agent-skills/security/security-threat-model/SKILL.md`، وراجع `firestore.rules` دون تعديل كود التطبيق.

- **تصميم شاشة Android (Jetpack Compose):**
  > اقرأ `HELIUM-INSTRUCTIONS.md` و`.agent-skills/android/ui-ux-pro-max/SKILL.md` مع تشغيل `--stack jetpack-compose --rtl` و`.agent-skills/android/adaptive/SKILL.md`، واكتب كود Compose متوافقاً مع RTL وMaterial 3.

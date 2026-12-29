# تقرير تثبيت منظومة المهارات — ترقّب (TARAQUB)

**التاريخ:** 2026-12-29  
**النطاق:** إضافة مهارات أصلية داخل `.agent-skills/` وإنشاء `HELIUM-INSTRUCTIONS.md` و`SKILLS-INSTALLATION-REPORT.md` فقط.

---

## 1. ملخص تنفيذي

- **إجمالي المهارات المثبّتة:** **50 مهارة** (1 مثبّتة مسبقاً: `ui-ux-pro-max` + 48 مهارة مستوردة من مستودعات رسمية + **1 مهارة قانونية/امتثال مخصصة وموثّقة بمصادر رسمية وتدقيق كود فعلي**).
- **إجمالي الحجم:** `7.2 MB` فقط داخل `.agent-skills/`.
- **تعديلات كود التطبيق أو الحزم أو إعدادات البناء:** **لا يوجد (صفر تعديلات)**.
- **حذف / نقل / استبدال ملفات موجودة:** **لا يوجد (صفر)**.
- **حالة التوافق مع Google AI Studio:** لا يحمّل Google AI Studio مجلد `.agent-skills/` تلقائياً، لذلك أُنشئ ملف `HELIUM-INSTRUCTIONS.md` في جذر المشروع ليكون المرجع المركزي للاستدعاء الصريح والفصل بين Android وReact مع فرض العربية وRTL.

---

## 2. المصادر الرسمية والموثوقة المستخدمة

| المستودع الرسمي | الإصدار (Commit) | الرخصة |
|---|---|---|
| [`nextlevelbuilder/ui-ux-pro-max-skill`](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) | `c5bf3c9` (v2.15.0) | MIT |
| [`android/skills`](https://github.com/android/skills) | `c3391a1` | Apache-2.0 (`LICENSE.txt`) |
| [`firebase/agent-skills`](https://github.com/firebase/agent-skills) | `0cda37b` | مرفقة (`LICENSE`) |
| [`anthropics/skills`](https://github.com/anthropics/skills) | `719bc4d` | حسب المستودع |
| [`vercel-labs/agent-skills`](https://github.com/vercel-labs/agent-skills) | `18e8440` | حسب المستودع |
| [`greensock/gsap-skills`](https://github.com/greensock/gsap-skills) | `aed9cfd` | مرفقة (`LICENSE`) |
| [`addyosmani/web-quality-skills`](https://github.com/addyosmani/web-quality-skills) | `afa8da9` | مرفقة (`LICENSE`) |
| [`trailofbits/skills`](https://github.com/trailofbits/skills) | `c8b8821` | مرفقة (`LICENSE`) |
| [`JetBrains/skills`](https://github.com/JetBrains/skills) *(يتضمن مهارات موثّقة من JetBrains وOpenAI وAnthony Fu)* | `3f53782` | حسب كل مهارة |

---

## 3. قائمة المهارات المثبّتة بالكامل

### أ) `.agent-skills/android/` — (8 مهارات)
| المهارة | المسار | عدد الملفات | المصدر |
|---|---|---:|---|
| UI/UX Pro Max *(مثبّتة مسبقاً)* | `.agent-skills/android/ui-ux-pro-max/` | 49 | `nextlevelbuilder/ui-ux-pro-max-skill` |
| Adaptive Layouts (Compose) | `.agent-skills/android/adaptive/` | 19 | `android/skills` → `jetpack-compose/adaptive` |
| Edge-to-Edge | `.agent-skills/android/edge-to-edge/` | 2 | `android/skills` → `system/edge-to-edge` |
| Navigation 3 | `.agent-skills/android/navigation-3/` | 40 | `android/skills` → `navigation/navigation-3` |
| Material 3 (Compose M2 → M3) | `.agent-skills/android/compose-m2-to-m3-migration/` | 10 | `android/skills` → `jetpack-compose/migration/compose-m2-to-m3-migration` |
| Jetpack Compose Performance | `.agent-skills/android/jetpack-compose-performance/` | 11 | `android/skills` → `jetpack-compose/jetpack-compose-performance` |
| Migrate XML Views to Compose | `.agent-skills/android/migrate-xml-views-to-jetpack-compose/` | 9 | `android/skills` → `jetpack-compose/migration/migrate-xml-views-to-jetpack-compose` |
| Java to Kotlin Tooling | `.agent-skills/android/kotlin-tooling-java-to-kotlin/` | 16 | `JetBrains/skills` → `kotlin-tooling-java-to-kotlin` |

### ب) `.agent-skills/web/` — (8 مهارات)
| المهارة | المسار | عدد الملفات | المصدر |
|---|---|---:|---|
| Frontend Design | `.agent-skills/web/frontend-design/` | 2 | `anthropics/skills` → `skills/frontend-design` |
| React Best Practices | `.agent-skills/web/react-best-practices/` | 76 | `vercel-labs/agent-skills` → `skills/react-best-practices` |
| React Composition Patterns | `.agent-skills/web/composition-patterns/` | 14 | `vercel-labs/agent-skills` → `skills/composition-patterns` |
| Web Design Guidelines | `.agent-skills/web/web-design-guidelines/` | 2 | `vercel-labs/agent-skills` → `skills/web-design-guidelines` |
| Accessibility (WCAG 2.2) | `.agent-skills/web/accessibility/` | 4 | `addyosmani/web-quality-skills` → `skills/accessibility` |
| Web Performance | `.agent-skills/web/performance/` | 4 | `addyosmani/web-quality-skills` → `skills/performance` |
| Core Web Vitals | `.agent-skills/web/core-web-vitals/` | 5 | `addyosmani/web-quality-skills` → `skills/core-web-vitals` |
| Web Best Practices | `.agent-skills/web/best-practices/` | 3 | `addyosmani/web-quality-skills` → `skills/best-practices` |

### ج) `.agent-skills/firebase/` — (7 مهارات)
| المهارة | المسار | عدد الملفات | المصدر |
|---|---|---:|---|
| Firebase Basics | `.agent-skills/firebase/firebase-basics/` | 21 | `firebase/agent-skills` → `skills/firebase-basics` |
| Firebase Auth Basics | `.agent-skills/firebase/firebase-auth-basics/` | 7 | `firebase/agent-skills` → `skills/firebase-auth-basics` |
| Cloud Firestore | `.agent-skills/firebase/firebase-firestore/` | 16 | `firebase/agent-skills` → `skills/firebase-firestore` |
| Firestore Rules Creation | `.agent-skills/firebase/firestore-rules-creation/` | 2 | `firebase/agent-skills` → `skills/firestore-rules-creation` |
| Firebase Security Rules Auditor | `.agent-skills/firebase/firebase-security-rules-auditor/` | 2 | `firebase/agent-skills` → `skills/firebase-security-rules-auditor` |
| Firebase Hosting Basics | `.agent-skills/firebase/firebase-hosting-basics/` | 4 | `firebase/agent-skills` → `skills/firebase-hosting-basics` |
| Extension to Functions Codebase | `.agent-skills/firebase/extension-to-functions-codebase/` | 5 | `firebase/agent-skills` → `skills/extension-to-functions-codebase` |

### د) `.agent-skills/security/` — (10 مهارات)
| المهارة | المسار | عدد الملفات | المصدر |
|---|---|---:|---|
| Security Best Practices | `.agent-skills/security/security-best-practices/` | 13 | `JetBrains/skills` (الأصل: OpenAI `openai/skills`) |
| Security Threat Model | `.agent-skills/security/security-threat-model/` | 5 | `JetBrains/skills` (الأصل: OpenAI `openai/skills`) |
| Android Permissions Security | `.agent-skills/security/android-permissions-security/` | 7 | `android/skills` → `security/android-permissions-security` |
| Android Intent Security | `.agent-skills/security/android-intent-security/` | 2 | `android/skills` → `security/android-intent-security` |
| Audit Context Building | `.agent-skills/security/audit-context-building/` | 7 | `trailofbits/skills` → `audit-context-building` |
| Differential Review | `.agent-skills/security/differential-review/` | 8 | `trailofbits/skills` → `differential-review` |
| Sharp Edges | `.agent-skills/security/sharp-edges/` | 20 | `trailofbits/skills` → `sharp-edges` |
| Semgrep Static Analysis | `.agent-skills/security/semgrep/` | 10 | `trailofbits/skills` → `static-analysis/semgrep` |
| Firebase APK Scanner | `.agent-skills/security/firebase-apk-scanner/` | 7 | `trailofbits/skills` → `firebase-apk-scanner` |
| Supply Chain Risk Auditor | `.agent-skills/security/supply-chain-risk-auditor/` | 14 | `trailofbits/skills` → `supply-chain-risk-auditor` |

### هـ) `.agent-skills/testing/` — (8 مهارات)
| المهارة | المسار | عدد الملفات | المصدر |
|---|---|---:|---|
| Android Testing Setup | `.agent-skills/testing/android-testing-setup/` | 6 | `android/skills` → `testing/testing-setup` |
| Vitest (React/Vite) | `.agent-skills/testing/vitest/` | 18 | `JetBrains/skills` (الأصل: Anthony Fu `antfu/skills`) |
| WebApp Testing (Playwright) | `.agent-skills/testing/webapp-testing/` | 6 | `anthropics/skills` → `skills/webapp-testing` |
| Property-Based Testing | `.agent-skills/testing/property-based-testing/` | 10 | `trailofbits/skills` → `property-based-testing` |
| Reproduce Bug | `.agent-skills/testing/reproduce-bug/` | 2 | `trailofbits/skills` → `patching-bugs/reproduce-bug` |
| Validate Bug | `.agent-skills/testing/validate-bug/` | 2 | `trailofbits/skills` → `patching-bugs/validate-bug` |
| Hunt Regressions | `.agent-skills/testing/hunt-regressions/` | 2 | `trailofbits/skills` → `regression-hunt/hunt-regressions` |
| Web Quality Audit | `.agent-skills/testing/web-quality-audit/` | 3 | `addyosmani/web-quality-skills` → `skills/web-quality-audit` |

### و) `.agent-skills/motion/` — (8 مهارات)
| المهارة | المسار | عدد الملفات | المصدر |
|---|---|---:|---|
| GSAP Core | `.agent-skills/motion/gsap-core/` | 2 | `greensock/gsap-skills` → `skills/gsap-core` |
| GSAP Timeline | `.agent-skills/motion/gsap-timeline/` | 2 | `greensock/gsap-skills` → `skills/gsap-timeline` |
| GSAP ScrollTrigger | `.agent-skills/motion/gsap-scrolltrigger/` | 2 | `greensock/gsap-skills` → `skills/gsap-scrolltrigger` |
| GSAP Plugins | `.agent-skills/motion/gsap-plugins/` | 2 | `greensock/gsap-skills` → `skills/gsap-plugins` |
| GSAP React (`useGSAP`) | `.agent-skills/motion/gsap-react/` | 2 | `greensock/gsap-skills` → `skills/gsap-react` |
| GSAP Utils | `.agent-skills/motion/gsap-utils/` | 2 | `greensock/gsap-skills` → `skills/gsap-utils` |
| GSAP Performance | `.agent-skills/motion/gsap-performance/` | 2 | `greensock/gsap-skills` → `skills/gsap-performance` |
| React View Transitions | `.agent-skills/motion/react-view-transitions/` | 9 | `vercel-labs/agent-skills` → `skills/react-view-transitions` |

### ز) `.agent-skills/legal/` — (1 مهارة شاملة بـ 10 ملفات)
| المهارة | المسار | عدد الملفات | المصدر |
|---|---|---:|---|
| Legal & Compliance Writing *(ثنائية اللغة AR/EN + تدقيق كود فعلي)* | `.agent-skills/legal/legal-compliance-writing/` | 10 | مبنية على مصادر رسمية موثّقة (العراق، PDPL/GDPR، Google Play، TikTok) + فحص فعلي لمستودع **ترقّب** (`references/taraqqub-data-audit.md`) |

---

## 4. المهارات التي تعذّر تثبيتها كمهارة رسمية مستقلة (أو دُمجت لتفادي التكرار)

التزاماً بالاعتماد على مصادر رسمية وموثوقة فقط وعدم اختلاق ملفات مهارات غير رسمية:

| البند المطلوب | الحالة | السبب والتغطية المتاحة |
|---|---|---|
| **Compose Animation** | غير متوفرة كمهارة رسمية مستقلة | لا يتضمن `android/skills` مهارة مخصصة لحركة Compose؛ توجد إرشادات حركة عامة ضمن `ui-ux-pro-max/data/motion.csv` وقواعد `jetpack-compose.csv`. |
| **Android Architecture (عامة)** | مدمجة / غير مستقلة | لا توجد مهارة مستقلة بهذا الاسم في `android/skills`؛ تم تغطية التنقل والتكيّف وبنية الحالة عبر `navigation-3` و`adaptive` و`ui-ux-pro-max/data/stacks/jetpack-compose.csv`. |
| **Material 3 Design (من الصفر)** | مدمجة | المتوفر رسمياً في `android/skills` هو `compose-m2-to-m3-migration`، وتم دمجه مع `ui-ux-pro-max` لتغطية أنماط M3. |
| **Kotlin Development (عامة)** | جزئية | المتاح من `JetBrains/skills` يركز على التحويل (`kotlin-tooling-java-to-kotlin`) ومهارات Spring Boot الخلفية. **استُبعدت** مهارات Spring Boot (`test-suite-builder` و`gradle-kotlin-dsl-doctor`) ومهارة `compose-ui-test-server` لأنها مخصصة لـ Compose Desktop وليست لـ Android. |
| **Cloud Functions (تطوير من الصفر)** | جزئية | المتوفر رسمياً في `firebase/agent-skills` هو `extension-to-functions-codebase` فقط (نقل Extensions إلى Functions) ولا توجد مهارة عامة لبناء Functions جديدة. |
| **API Security (مستقلة)** | مدمجة | لا توجد مهارة مستقلة بهذا الاسم في المستودعات الرسمية المفحوصة؛ تُغطى ضمن `security-best-practices` و`security-threat-model` و`sharp-edges` و`semgrep`. |
| **Authentication & Authorization (مستقلة)** | مدمجة لتجنب التكرار | مُغطاة بالكامل عبر `firebase-auth-basics` و`firebase-security-rules-auditor` و`security-best-practices`. |
| **Secrets Management (مستقلة)** | جزئية | لا توجد مهارة مستقلة لإدارة الأسرار في هذه المستودعات؛ يُغطّى الفحص والاعتماديات عبر `semgrep` و`supply-chain-risk-auditor` و`security-best-practices`. |
| **Responsive Design (مستقلة)** | مدمجة لتجنب التكرار | مُغطاة ضمن `web-design-guidelines` و`accessibility` و`ui-ux-pro-max`. |
| **Integration Testing (مستقلة)** | مدمجة | مُغطاة عبر `webapp-testing` (Playwright) و`android-testing-setup` و`vitest`. |
| **Micro Interactions (مستقلة)** | مدمجة | مُغطاة ضمن `gsap-core` و`gsap-react` و`react-view-transitions` و`ui-ux-pro-max/data/motion.csv`. |
| **SVG Animation (مستقلة)** | غير متوفرة كمهارة رسمية مستقلة | لا توجد مهارة مستقلة في المستودعات الرسمية المفحوصة؛ تغطي `gsap-plugins` بعض إضافات SVG ضمن GSAP (مثل DrawSVG/MorphSVG). |

---

## 5. طريقة استدعاء المهارات في الطلبات المستقبلية

راجع `HELIUM-INSTRUCTIONS.md` للجدول الكامل والقوالب الجاهزة. مثال مختصر:

- اذكر اسم أو مسار المهارة صراحةً في رسالتك، مثل: *"اقرأ `HELIUM-INSTRUCTIONS.md` ثم استخدم `.agent-skills/web/react-best-practices/SKILL.md` و`.agent-skills/web/accessibility/SKILL.md`"* .
- لمهارة التصميم `ui-ux-pro-max`: اطلب تشغيل `python3 .agent-skills/android/ui-ux-pro-max/scripts/search.py ...` مع `--rtl` وتحديد `--stack` المناسب (`jetpack-compose` أو `react`).

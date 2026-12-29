# موقع ترقّب الرسمي

المسار: `website/`. موقع عربي مستقل ومتجاوب، دون تعديل مشروع Android أو قواعد Firestore. الهدف هو نشره على النطاق `taraqubdev.vercel.app` بعد التأكد من ملكية مشروع Vercel.

## التشغيل والفحص محليًا

من جذر المشروع:

```cmd
python -m http.server 8787 --directory website
```

افتح `http://localhost:8787`. لفحص ملفات الموقع:

```cmd
python scripts/check_website.py
node --check website/site.js
node --check website/account.js
```

## تفعيل حسابات الموقع

الموقع يستخدم مصادقة Firebase في المشروع الحالي `gen-lang-client-0732975117` ولا يستخدم وظائف سحابية مدفوعة أو تسجيل الدخول عبر TikTok.

1. تحقق أولًا من وجود تطبيق Web مسجل:

```cmd
npx --no-install firebase-tools apps:list WEB --project gen-lang-client-0732975117
```

2. إن لم يوجد تطبيق Web مخصص لترقّب، أنشئه:

```cmd
npx --no-install firebase-tools apps:create WEB "Taraqub Web" --project gen-lang-client-0732975117
```

3. استبدل WEB_APP_ID في الأمر التالي بمعرف تطبيق الويب الحقيقي (يحتوي على :web: ولا يحتوي على :android:):

```cmd
npx --no-install firebase-tools apps:sdkconfig WEB WEB_APP_ID --project gen-lang-client-0732975117 --out website/firebase-js-config.json
```

4. من Firebase Console > Authentication > Settings > Authorized domains، أضف نطاق الموقع `taraqubdev.vercel.app` (دون https). أضف localhost فقط إن احتجت اختبار الدخول محليًا.
5. تأكد من تفعيل Google وEmail/Password في Authentication > Sign-in method. اختبر التسجيل والتحقق من البريد وإعادة تعيين كلمة المرور وتسجيل الخروج والدخول بحساب Android الموجود.

لا تضع بيانات حساب خدمة أو مفتاحًا سريًا في ملفات الموقع. ملف إعداد Web SDK العام مختلف عن بيانات حساب الخدمة. الموقع يعطّل المصادقة إن لم تتوفر الإعدادات الصحيحة.

## نشر الموقع

في مشروع Vercel الصحيح، اضبط Root Directory على `website`، واختر Framework Preset: Other، دون أوامر تثبيت أو بناء، ومجلد الإخراج `.`. تحقق من النطاق قبل نشر النسخة الإنتاجية. راجع الوثائق القانونية المضمّنة قبل النشر، ولا تعتبرها استشارة قانونية معتمدة.

صفحات قانونية: `/terms`، `/privacy`، `/copyright`، `/delete-account` (تعمل المسارات المختصرة مع إعداد Vercel، وتوجد كذلك ملفات HTML مباشرة).

## إضافة روابط تنزيل التطبيق

ملف `website/releases.json` يحتوي على مفاتيح github وuptodown وapkpure. القيمة null تعني أن النسخة غير منشورة. استبدلها فقط برابط الإصدار أو صفحة ترقّب الحقيقية على المتجر الموافق. تأكد من توقيع APK ومعرف الحزمة `com.aistudio.taraqqub.rkaqzv` قبل تفعيل أي رابط. لا توجد روابط تنزيل وهمية أو رابط Google Play.

## حدود النسخة الحالية

- لم يتم نشر الموقع على Vercel في هذه المرحلة.
- تسجيل الدخول الحقيقي يحتاج تكوين Web واختبار المصادقة بعد الربط.
- لا يتم جمع بيانات البث من الموقع. لوحة النتائج مثال توضيحي فقط.
- التواصل مع المطور عبر صفحة TikTok الرسمية، وليس تسجيل الدخول أو الربط مع TikTok.
- لا توجد روابط تنزيل فعالة حتى نشر التطبيق.

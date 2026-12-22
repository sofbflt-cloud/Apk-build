# PlayTube Android

تطبيق Android لمشروع PlayTube، مرتبط بخادم PHP الحالي عبر HTTPS. يحتوي المستودع على مشروع Kotlin/Android Studio وGitHub Actions لبناء APK تلقائيًا.

## المزايا
- إدخال رابط خادم PlayTube عند أول تشغيل.
- فتح المنصة داخل تطبيق Android مع دعم JavaScript وDOM Storage.
- تسجيل الدخول واستخدام صفحات المنصة الحالية.
- رفع الملفات من منتقي ملفات Android.
- تشغيل الفيديو بملء الشاشة.
- الرجوع وإعادة التحميل وتنزيل الملفات.
- حظر HTTP وشهادات TLS غير الموثوقة.

## البناء
المتطلبات: JDK 17، Android SDK 35، Gradle 8.9.

```bash
gradle --no-daemon assembleDebug
```

الناتج: `app/build/outputs/apk/debug/app-debug.apk`.

يمكن أيضًا تشغيل سير العمل **Android APK** من تبويب Actions، ثم تنزيل Artifact باسم `PlayTube-debug-apk`.

## إعداد التطبيق
ثبّت PlayTube PHP على خادم HTTPS مستقل، ثم افتح التطبيق وأدخل رابط الموقع. هذا المستودع يحتوي تطبيق Android فقط ولا يتضمن قاعدة البيانات أو ملفات الفيديو أو خادم PHP.

## توضيح مهم
هذه النسخة عميل Android مبني على WebView للاستفادة من صفحات وعمليات PlayTube الحالية. ليست إعادة كتابة Native مستقلة لكل واجهات API. بعض خصائص البث المباشر أو الكاميرا/الميكروفون قد تحتاج تكاملًا Native إضافيًا.

راجع تراخيص PlayTube والمكتبات الأصلية قبل إعادة التوزيع التجاري.

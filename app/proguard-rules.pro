# SC Player — قواعد R8 محافظة.
# الأولوية: التطبيق يشتغل زي ما هو (خصوصًا mpv بالـ reflection)، والحجم يقل من
# حذف الكود/الموارد غير المستخدمة وتقسيم المعماريات، مش من إعادة تسمية عدوانية.

# ---- libmpv: الوصول كله بالـ reflection (MpvEngine: Class.forName + getField("INSTANCE")
#      + استدعاء ميثودز بالاسم)، فأي إعادة تسمية/حذف هنا بيكسر التشغيل بصمت.
-keep class dev.jdtech.mpv.** { *; }
-keep class is.xyz.mpv.** { *; }
-dontwarn dev.jdtech.mpv.**
-dontwarn is.xyz.mpv.**

# ---- Cast: اسم الكلاس مكتوب كنص في AndroidManifest (OPTIONS_PROVIDER_CLASS_NAME)
#      فالـ R8 مش هيعرف إنه مستخدم لو اتغيّر اسمه.
-keep class com.sc.player.cast.CastOptionsProvider { *; }
-keep class com.google.android.gms.cast.** { *; }
-keep class androidx.mediarouter.** { *; }
-dontwarn com.google.android.gms.cast.**
-dontwarn androidx.mediarouter.**

# ---- أسماء الـ enums بتاعتنا بتتخزّن في الإعدادات/الملفات (Kind.name في مفاتيح
#      catmode_/catorder_ وملفات seen_*.bin وأقسام القفل)، فلازم تفضل ثابتة بين الإصدارات.
-keep enum com.sc.player.** { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ---- ViewModel بيتبني بالـ reflection من مكتبة lifecycle.
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}

# ---- Compose: المكتبة جايبة قواعدها، وبنحافظ على أسماء كلاسات الـ runtime
#      عشان أي reflection داخلي (snapshot/rememberSaveable) ما يتكسرش.
-keepnames class androidx.compose.runtime.** { *; }
-keep class androidx.compose.runtime.snapshots.** { *; }
-dontwarn androidx.compose.**

# ---- OkHttp (القواعد الرسمية).
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.internal.publicsuffix.PublicSuffixDatabase
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# ---- Play Billing: واجهة الدفع بتتكلم مع خدمة خارجية، بنحافظ عليها كاملة.
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**

# ---- ZXing (توليد QR في PhoneAddPanel) + ماسح جوجل (GmsBarcodeScanning).
-keep class com.google.zxing.** { *; }
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.zxing.**
-dontwarn com.google.mlkit.**

# ---- Media3/ExoPlayer + Cast extension: قواعد المكتبة أساسية، وبنثبّت الـ cast.
-keep class androidx.media3.cast.** { *; }
-dontwarn androidx.media3.**

# ---- Coil (صور البوسترات): تثبيت كامل، أي حذف/إعادة تسمية هنا بيوقع
#      تحميل البوسترات بصمت ويفضل الـ placeholder بس.
-dontwarn coil.**
-keep class coil.** { *; }

# ---- Kotlin coroutines (قواعد رسمية للـ ServiceLoader/Dispatchers).
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# ---- Commons Compress (فك/ضغط في التحديثات والنسخ الاحتياطي).
-dontwarn org.apache.commons.compress.**
-keepnames class org.apache.commons.compress.** { *; }

# سمات لازمة للـ reflection والاستثناءات المقروءة في سجل الأخطاء.
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

-keep class okhttp3.dnsoverhttps.** { *; }

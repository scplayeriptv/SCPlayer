plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// رقم الـ Build من GitHub Actions (-PappVersionCode=run_number)؛ بيستخدمه التحديث داخل التطبيق
val buildNumber = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "com.sc.player"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.sc.player"
        minSdk = 24
        targetSdk = 34
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
        // libmpv ثقيلة: نكتفي بمعماريات الموبايل/التلفزيون الحقيقية
        buildConfigField("boolean", "PLAY", "false")
        // نظام التفعيل (تجربة 7 أيام + تفعيل بالـ MAC من لوحة التحكم):
        // القفل شغال بس في نسخة المتجر (play)؛ نسخة مصطفى الحالية عمرها ما تتقفل.
        // مربوط بمشروع Supabase «SC Player Activation» (anon key عام، الحماية
        // بـ RLS + دالة device_check؛ service_role ممنوع هنا نهائيًا).
        // الفحص بيشتغل دايمًا عشان الحالة تظهر، والقفل بس في نسخة المتجر (play).
        buildConfigField("boolean", "ACTIVATION_LOCK", "false")
        buildConfigField("String", "SUPABASE_URL", "\"https://gthaxnpwhemwatbqwtvs.supabase.co\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Imd0aGF4bnB3aGVtd2F0YnF3dHZzIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTgzOTQ4OTQsImV4cCI6MjExMzk3MDg5NH0.yS-l5QpsTESVJA3Uq7BAwC4Qy-moaRF37Uj4-gWREd0\"")
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // توقيع نسخة Google Play: بيتقري من متغيرات البيئة (من GitHub Secrets) ومش موجود في الكود
    val playKs = System.getenv("PLAY_KEYSTORE_FILE")
    if (playKs != null && file(playKs).exists()) {
        signingConfigs.create("play") {
            storeFile = file(playKs)
            storePassword = System.getenv("PLAY_STORE_PASSWORD")
            keyAlias = System.getenv("PLAY_KEY_ALIAS")
            keyPassword = System.getenv("PLAY_KEY_PASSWORD")
        }
    }

    // تقسيم حسب المعمارية: APK صغير لكل معمارية + نسخة universal.
    // الـ universal (SCPlayer.apk) بتفضل منشورة عشان الـ updater القديم عند
    // المستخدمين الحاليين يثبّت الانتقالة على أي جهاز، وبعدها الـ updater
    // الجديد بيختار نسخة المعمارية حسب Build.SUPPORTED_ABIS.
    // كل النسخ بنفس versionCode عشان منطق الباتشات يفضل بسيط ومتوافق.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    buildTypes {
        // النسخة المنشورة (GitHub Releases + التحديث داخل التطبيق):
        // R8 + تقليص موارد، وبنفس debug.keystore ونفس الحزمة com.sc.player
        // عشان التحديث يثبّت فوق النسخة الحالية من غير حذف بيانات.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("debug")
        }
        // نسخة Google Play: دفع عن طريق Play Billing، من غير تحديث ذاتي ولا إذن تثبيت APK
        create("play") {
            initWith(getByName("release"))
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("boolean", "PLAY", "true")
            buildConfigField("boolean", "ACTIVATION_LOCK", "true")
            // توقيع Play بس لو المفتاح موجود في البيئة؛ غير كده النسخة غير موقعة
            // (مش بنوقّع نسخة Play بمفتاح debug بالغلط)
            signingConfig = signingConfigs.findByName("play")
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// اللوجو القديم sc_logo.png ونسخة sc_logo.webp لسه موجودين في الريبو
// (الـ update.zip ما بيحذفش ملفات) وبيعملوا Duplicate resources لأنهم نفس
// الاسم بامتدادين. اللوجو الحالي sc_logo_seal. في AGP 8.5.2 الـ
// AndroidSourceDirectorySet ما عندوش exclude في Kotlin DSL، فالحل المضمون:
// مهمة حذف تشتغل قبل مهام دمج الموارد (merge*Resources) كاعتماد صريح،
// فالملفين يتمسحوا من نسخة البناء قبل ما الدمج يقرا مدخلاته أصلًا.
val deleteLegacyLogos by tasks.registering(Delete::class) {
    delete(
        fileTree("src/main/res") {
            include("**/sc_logo.png", "**/sc_logo.webp")
        },
    )
}
tasks.matching { it.name.startsWith("merge") && it.name.contains("Resources") }
    .configureEach { dependsOn(deleteLegacyLogos) }

dependencies {
    implementation("org.apache.commons:commons-compress:1.26.2")
    implementation("com.android.billingclient:billing:7.1.1")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("dev.jdtech.mpv:libmpv:0.5.1")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-cast:1.4.1")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}

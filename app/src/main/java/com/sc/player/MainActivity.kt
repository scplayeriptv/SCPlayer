package com.sc.player

import com.sc.player.data.LocaleHelper
import android.content.Context
import android.content.res.Configuration
import com.sc.player.ui.player.PipState
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.content.Intent
import com.sc.player.data.Channel
import com.sc.player.data.DeepLink
import com.sc.player.data.WatchNext
import com.sc.player.ui.AppNav
import com.sc.player.ui.theme.SCPlayerTheme

class MainActivity : ComponentActivity() {
    /** كنا في PiP ولسه ما رجعناش ملء الشاشة. */
    private var wasInPip = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ملء الشاشة دائمًا بالعرض: من غير أشرطة سودا ولا إعادة إنشاء عند التكبير/التصغير
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        hideSystemBars()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        com.sc.player.ui.theme.ThemeState.current = com.sc.player.ui.theme.AppTheme.byId(com.sc.player.data.UserPrefs(this).theme())
        installImageLoader()
        com.sc.player.data.Premium.init(this)
        readDeepLink(intent)
        setContent {
            SCPlayerTheme { AppNav() }
        }
    }

    /** تحميل صور أسرع: كاش ذاكرة + قرص كبير، تجاهل no-cache بتاع سيرفرات الصور، اتصالات متوازية، وظهور بنعومة. */
    private fun installImageLoader() {
        // مسح كاش الصور مرة واحدة مع إصلاح DoH عشان أي فشل قديم ما يفضلش محفوظ
        val prefs = getSharedPreferences("image_cache_fix", MODE_PRIVATE)
        if (!prefs.getBoolean("proxy_v1", false)) {
            java.io.File(cacheDir, "image_cache").deleteRecursively()
            prefs.edit().putBoolean("proxy_v1", true).apply()
        }
        val client = okhttp3.OkHttpClient.Builder()
            .dns(com.sc.player.data.DohDns)
            // سيرفرات صور كتير (بوسترات Xtream/TMDB) بترفض UA الافتراضي بتاع okhttp بـ 403،
            // فبنبعت UA مشغّل معروف، ولو اترفض نعيد مرة بـ UA تاني قبل ما نستسلم للـ placeholder.
            .addInterceptor { chain ->
                // بعض سيرفرات الصور عندها حماية hotlink وبتطلب Referer من نفس الهوست.
                val origin = chain.request().url.let { "${it.scheme}://${it.host}/" }
                val uas = listOf(
                    "VLC/3.0.18 LibVLC/3.0.18",
                    "IPTVSmartersPro",
                    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36",
                )
                var resp: okhttp3.Response? = null
                for ((i, ua) in uas.withIndex()) {
                    resp?.close()
                    resp = chain.proceed(
                        chain.request().newBuilder()
                            .header("User-Agent", ua)
                            .header("Accept", "image/avif,image/webp,image/png,image/jpeg,*/*")
                            .header("Referer", origin)
                            .build(),
                    )
                    if (resp.code != 403 && resp.code != 404) break
                    if (i == uas.lastIndex) break
                }
                resp!!
            }
            .dispatcher(okhttp3.Dispatcher().apply { maxRequests = 48; maxRequestsPerHost = 16 })
            .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        coil.Coil.setImageLoader(
            coil.ImageLoader.Builder(this)
                .okHttpClient(client)
                .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(0.25).build() }
                .diskCache {
                    coil.disk.DiskCache.Builder()
                        .directory(java.io.File(cacheDir, "image_cache"))
                        .maxSizeBytes(300L * 1024 * 1024)
                        .build()
                }
                .respectCacheHeaders(false)
                .allowRgb565(true)
                .crossfade(220)
                .build(),
        )
    }

    /** ملء شاشة غامر: إخفاء شريطي الحالة والتنقل، والسحب من الطرف يظهرهما مؤقتًا. */
    private fun hideSystemBars() {
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        wasInPip = false
        hideSystemBars()
    }

    override fun onStop() {
        super.onStop()
        // لسه في PiP: النافذة الصغيرة شغالة، ما نوقفش حاجة.
        if (isInPictureInPictureMode) return
        val pipClosed = wasInPip
        wasInPip = false
        if (pipClosed) {
            // المستخدم قفل نافذة PiP: التشغيل والصوت يقفوا نهائيًا،
            // وما يرجعوش لوحدهم لما يفتح التطبيق تاني.
            com.sc.player.data.SharedPlayer.suppressAutoPlay = true
            com.sc.player.data.SharedPlayer.stop()
            com.sc.player.service.PlaybackService.stop(this)
        } else if (!com.sc.player.data.UserPrefs(this).backgroundPlay()) {
            // خرج من التطبيق من غير ما يفعّل التشغيل في الخلفية بنفسه:
            // الصوت يقف وما يفضلش شغال وراه.
            com.sc.player.data.SharedPlayer.pauseOnly()
            com.sc.player.service.PlaybackService.stop(this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readDeepLink(intent)
    }

    private fun readDeepLink(i: Intent?) {
        val url = i?.getStringExtra(WatchNext.EXTRA_URL) ?: return
        i.removeExtra(WatchNext.EXTRA_URL)
        DeepLink.item.value = Channel(i.getStringExtra(WatchNext.EXTRA_NAME).orEmpty(), url, "", i.getStringExtra(WatchNext.EXTRA_LOGO), null)
    }

    // خروج المستخدم (زر الهوم) أثناء المشغّل → صورة داخل صورة
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PipState.playerActive && PipState.autoEnter) PipState.enter(this)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipState.inPip.value = isInPictureInPictureMode
        if (isInPictureInPictureMode) wasInPip = true
    }
}

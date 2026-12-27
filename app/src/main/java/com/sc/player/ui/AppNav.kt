package com.sc.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sc.player.data.Activation
import com.sc.player.data.PlayQueue
import com.sc.player.data.PlaylistRepository
import com.sc.player.data.UserPrefs
import com.sc.player.ui.activation.LockScreen
import com.sc.player.ui.add.AddPlaylistScreen
import com.sc.player.ui.downloads.DownloadsScreen
import com.sc.player.ui.guide.GuideScreen
import com.sc.player.ui.home.HomeScreen
import com.sc.player.ui.multi.MultiViewScreen
import com.sc.player.ui.onboarding.OnboardingScreen
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.sc.player.ui.player.PlayerScreen
import com.sc.player.ui.playlists.PlaylistsScreen
import com.sc.player.ui.splash.SplashScreen
import com.sc.player.ui.welcome.WelcomeScreen
import com.sc.player.ui.home.AboutScreen
import com.sc.player.ui.home.SettingsScreen
import com.sc.player.ui.update.UpdatePrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * علم على مستوى العملية: الداخلة تتعرض مرة واحدة بس في الـ cold start.
 * طول ما العملية عايشة، الرجوع من الخلفية أو إعادة إنشاء الـ Activity
 * (قفل الشاشة من الـ recents من غير قتل العملية، تبديل تطبيق والرجوع،
 * إعادة إنشاء بسبب إعدادات) يرجع على طول من غير داخلة.
 * العملية لو اتقتلت فعلًا (قفل كامل) العلم بيتصفّر والداخلة تتعرض تاني.
 */
private object SplashProcessState {
    var shown: Boolean = false
}

@Composable
fun AppNav() {
    val ctx = LocalContext.current
    val nav = rememberNavController()
    val prefs = remember { UserPrefs(ctx) }

    // نظام التفعيل: تحقق عند التشغيل + استلام playlist العميل من اللوحة.
    // القفل شغال بس في نسخة المتجر (ACTIVATION_LOCK) وبعد توصيل Supabase؛
    // نسخة مصطفى الحالية ما تتقفلش أبدًا.
    // فحص التحديث التلقائي عالميًا من أول شاشة (ترحيب/قفل/رئيسية):
    // قبل كده كان جوه HomeScreen بس، فاللي من غير قائمة محفوظة محبوس
    // في شاشة الترحيب ومش بيوصله إشعار تحديث أبدًا.
    UpdatePrompt()
    var activationChecked by remember { mutableStateOf(!Activation.lockEnabled) }
    LaunchedEffect(Unit) {
        Activation.check(ctx) { activationChecked = true }
    }
    if (activationChecked && Activation.locked) {
        LockScreen(onRetry = { Activation.check(ctx) })
        return
    }

    /** يفتح الرئيسية لقائمة معيّنة ويصفّر الـ back stack (الرجوع منها بيقفل التطبيق). */
    fun openHome(id: String) {
        prefs.setActive(id)
        nav.navigate("home/$id") { popUpTo(nav.graph.id) { inclusive = true } }
    }

    fun afterIntro() {
        val all = PlaylistRepository(ctx.applicationContext).playlists()
        val target = all.firstOrNull { it.id == prefs.activePlaylist() } ?: all.firstOrNull()
        if (target == null) {
            // مفيش قائمة محفوظة: شاشة ترحيب احترافية (بيانات الجهاز + اختيارات
            // الإضافة)، مش فورم إضافة فاضي. اللي عنده قائمة يدخل عليها مباشرة.
            nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } }
        } else {
            openHome(target.id)
        }
    }

    // وجهة البداية: الداخلة في الـ cold start بس. لو اتعرضت خلاص في نفس
    // العملية (رجوع من الخلفية / Activity اتعاد إنشاؤها) نبدأ من الشاشة
    // الحقيقية على طول من غير ما نعدي على الداخلة ولا حتى لحظة.
    val startDestination = remember {
        if (!SplashProcessState.shown) {
            "splash"
        } else {
            val all = PlaylistRepository(ctx.applicationContext).playlists()
            val target = all.firstOrNull { it.id == prefs.activePlaylist() } ?: all.firstOrNull()
            if (target == null) "welcome" else "home/${target.id}"
        }
    }

    NavHost(
        nav,
        startDestination = startDestination,
        // انتقالات ناعمة: انزلاق خفيف + تلاشي + تكبير بسيط جدًا (خفيفة على التلفزيون)
        enterTransition = {
            if (initialState.destination.route == "splash") fadeIn(tween(400))
            else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300, easing = FastOutSlowInEasing), initialOffset = { it / 8 }) +
                fadeIn(tween(300)) + scaleIn(tween(300, easing = FastOutSlowInEasing), initialScale = 0.985f)
        },
        exitTransition = {
            if (initialState.destination.route == "splash") fadeOut(tween(250))
            else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(240, easing = FastOutSlowInEasing), targetOffset = { it / 14 }) +
                fadeOut(tween(200)) + scaleOut(tween(240, easing = FastOutSlowInEasing), targetScale = 0.99f)
        },
        popEnterTransition = {
            slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300, easing = FastOutSlowInEasing), initialOffset = { it / 14 }) +
                fadeIn(tween(300)) + scaleIn(tween(300, easing = FastOutSlowInEasing), initialScale = 0.99f)
        },
        popExitTransition = {
            slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(240, easing = FastOutSlowInEasing), targetOffset = { it / 8 }) +
                fadeOut(tween(200)) + scaleOut(tween(240, easing = FastOutSlowInEasing), targetScale = 0.985f)
        },
    ) {
        composable("splash") {
            // القرار يتحسب مرة واحدة لدخول الشاشة ده: إعادة التركيب أثناء
            // العرض ما تقطعش الداخلة، وإعادة إنشاء الـ Activity بعدها تتخطاها.
            val showSplash = remember {
                val first = !SplashProcessState.shown
                if (first) SplashProcessState.shown = true
                first
            }
            if (!showSplash) {
                // حماية إضافية: لو وصلنا هنا رغم العلم (حالة تنقّل محفوظة
                // قديمة مثلًا) نعدي فورًا من غير ما نعرض الداخلة تاني.
                LaunchedEffect(Unit) { afterIntro() }
            } else {
                // أول فتح: من الداخلة لشاشة الترحيب مباشرة (أو الرئيسية لو
                // فيه قائمة محفوظة) — من غير صفحات تعريف وسيطة.
                SplashScreen(onFinish = { afterIntro() })
            }
        }
        composable("onboarding") {
            OnboardingScreen(onDone = {
                prefs.setOnboarded()
                afterIntro()
            })
        }
        composable("welcome") {
            WelcomeScreen(
                onAddXtream = { nav.navigate("add/1") },
                onAddM3u = { nav.navigate("add/0") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("add") {
            AddPlaylistScreen(
                onDone = { id -> openHome(id) },
                onBack = if (nav.previousBackStackEntry != null) ({ nav.popBackStack() }) else null,
            )
        }
        composable(
            "add/{tab}",
            arguments = listOf(navArgument("tab") { type = NavType.IntType }),
        ) { entry ->
            AddPlaylistScreen(
                onDone = { id -> openHome(id) },
                onBack = { nav.popBackStack() },
                initialTab = entry.arguments?.getInt("tab") ?: 1,
            )
        }
        composable("playlists") {
            PlaylistsScreen(
                activeId = prefs.activePlaylist(),
                onOpen = { id -> openHome(id) },
                onAdd = { nav.navigate("add") },
                onBack = { nav.popBackStack() },
                onEmpty = { nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } } },
            )
        }
        composable("home/{id}") { entry ->
            HomeScreen(
                playlistId = entry.arguments?.getString("id").orEmpty(),
                onPlay = { list, i ->
                    PlayQueue.list = list
                    nav.navigate("player/$i")
                },
                onPlaylists = { nav.navigate("playlists") },
                onGuide = { list ->
                    PlayQueue.list = list
                    nav.navigate("guide")
                },
                onMulti = { list ->
                    PlayQueue.list = list
                    nav.navigate("multi")
                },
                onDownloads = { nav.navigate("downloads") },
            )
        }
        // إعدادات مستقلة من غير قائمة محفوظة (من شاشة الترحيب): نفس شاشة
        // الإعدادات بقيم فارغة آمنة + زر رجوع واضح، فمفيش شاشة تحبس حد.
        composable("settings") {
            Box(Modifier.fillMaxSize()) {
                SettingsScreen(
                    playlistId = prefs.activePlaylist().orEmpty(),
                    groups = emptyList(),
                    checkable = emptyList(),
                    onParentalChanged = {},
                    onProfileChanged = {},
                    onCleanupChanged = {},
                    onPlaylists = { nav.navigate("playlists") },
                    onTool = {},
                    onAbout = { nav.navigate("about") },
                    onResetUserData = { prefs.clearUserData() },
                )
                BackChip(Modifier.align(Alignment.TopStart)) { nav.popBackStack() }
            }
        }
        composable("about") {
            Box(Modifier.fillMaxSize()) {
                AboutScreen()
                BackChip(Modifier.align(Alignment.TopStart)) { nav.popBackStack() }
            }
        }
        composable("downloads") {
            DownloadsScreen(onPlay = { nav.navigate("player/0") }, onBack = { nav.popBackStack() })
        }
        composable("multi") {
            MultiViewScreen(
                onFullscreen = { i -> nav.navigate("player/$i") },
                onBack = { nav.popBackStack() },
            )
        }
        composable("guide") {
            GuideScreen(
                onPlay = { i -> nav.navigate("player/$i") },
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            "player/{index}",
            arguments = listOf(navArgument("index") { type = NavType.IntType }),
        ) { entry ->
            PlayerScreen(
                startIndex = entry.arguments?.getInt("index") ?: 0,
                onBack = { nav.popBackStack() },
            )
        }
    }
}


/** زر رجوع دهبي واضح فوق الشاشات المستقلة (إعدادات/حول) — مخرج دائم. */
@Composable
private fun BackChip(modifier: Modifier = Modifier, onBack: () -> Unit) {
    val gold = Color(0xFFFFD36B)
    Box(
        modifier.padding(14.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF1B150C).copy(alpha = 0.92f))
            .border(1.dp, gold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onBack)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text("‹ رجوع", color = gold, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

package com.sc.player.ui.home

import androidx.annotation.StringRes
import com.sc.player.R
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.data.Channel
import com.sc.player.data.isSeriesEntry
import com.sc.player.data.Kind
import com.sc.player.data.PlaylistRepository
import com.sc.player.data.ParentalSession
import com.sc.player.data.UserPrefs
import com.sc.player.data.epg.EpgRepository
import com.sc.player.data.kind
import com.sc.player.ui.theme.BrandBrush
import com.sc.player.ui.theme.Cyan
import com.sc.player.ui.theme.GlassBorder
import com.sc.player.ui.theme.Ink
import com.sc.player.ui.theme.Panel
import com.sc.player.ui.theme.SCLogo
import com.sc.player.ui.theme.ScreenBackground
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted
import com.sc.player.ui.update.UpdatePrompt

enum class Dest(@StringRes val labelRes: Int, val glyph: String) {
    Home(R.string.nav_home, "🏠"),
    LiveTv(R.string.nav_live_tv, "📺"),
    Movies(R.string.nav_movies, "🎬"),
    Series(R.string.nav_series, "🎞"),
    Radio(R.string.nav_radio, "📻"),
    Search(R.string.nav_search, "🔍"),
    CatchUp(R.string.nav_catch_up, "⏪"),
    Playlist(R.string.nav_playlist, "📋"),
    Settings(R.string.nav_settings, "⚙️"),
    Account(R.string.set_sec_account, "👤"),
    About(R.string.nav_about, "ℹ️"),
}

internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** الشاشة الرئيسية: شريط جانبي (شاشات كبيرة/TV) أو شريط سفلي (موبايل) + المحتوى. */
@Composable
fun HomeScreen(
    playlistId: String,
    onPlay: (List<Channel>, Int) -> Unit,
    onPlaylists: () -> Unit,
    onGuide: (List<Channel>) -> Unit,
    onMulti: (List<Channel>) -> Unit,
    onDownloads: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val repo = remember { PlaylistRepository(ctx.applicationContext) }
    val prefs = remember { UserPrefs(ctx) }
    val epg = remember { EpgRepository(ctx.applicationContext) }
    var epgTick by remember { mutableIntStateOf(0) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var reloading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val playlistName = remember(playlistId) { repo.playlists().firstOrNull { it.id == playlistId }?.name.orEmpty() }
    val loaded by produceState<List<Channel>?>(null, playlistId, reloadKey) { value = repo.channels(playlistId) }

    // دليل البرامج بيتحمّل في الخلفية، والواجهة بتتحدّث لما يخلص
    LaunchedEffect(playlistId) {
        val p = repo.playlists().firstOrNull { it.id == playlistId } ?: return@LaunchedEffect
        if (epg.load(p)) epgTick++
    }

    // الإضافة السريعة: القنوات المباشرة دخلت علطول، والأفلام والمسلسلات بتتحمّل هنا في الخلفية
    LaunchedEffect(playlistId) {
        if (repo.isPartial(playlistId)) {
            android.widget.Toast.makeText(ctx, ctx.getString(R.string.bg_filling), android.widget.Toast.LENGTH_SHORT).show()
            if (repo.refresh(playlistId).isSuccess) reloadKey++
        }
    }

    // القائمة المحفوظة من قبل إصلاح البوسترات ممكن تكون بحقول صورة فاضية،
    // والتحديث لوحده مش بيغيّر البيانات المعروضة. لو أغلب الأفلام/المسلسلات
    // من غير صورة، نعيد تحميل القائمة تلقائيًا مرة واحدة في الخلفية.
    LaunchedEffect(playlistId, loaded) {
        val list = loaded ?: return@LaunchedEffect
        if (prefs.posterRefreshDone(playlistId)) return@LaunchedEffect
        val vod = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            list.filter { it.kind() == Kind.Movies || it.kind() == Kind.Series }
        }
        if (vod.size < 20) return@LaunchedEffect
        val withLogo = vod.count { !it.logo.isNullOrBlank() }
        if (withLogo * 2 >= vod.size) {
            prefs.markPosterRefreshDone(playlistId)
            return@LaunchedEffect
        }
        // العلم يتحط بعد النجاح بس، عشان لو إعادة التحميل فشلت تتعاد المرة الجاية
        if (repo.refresh(playlistId, fast = true).isSuccess) {
            reloadKey++
            if (repo.isSeriesPending(playlistId)) {
                if (repo.refreshSeries(playlistId).isSuccess) reloadKey++
            }
            prefs.markPosterRefreshDone(playlistId)
        }
    }

    ScreenBackground {
        UpdatePrompt()
        val channels = loaded
        if (channels == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.loading_channels), color = TextMuted, fontSize = 16.sp)
            }
        } else {
            Shell(
                playlistId = playlistId,
                playlistName = playlistName,
                channels = channels,
                epgTick = epgTick,
                prefs = prefs,
                reloading = reloading,
                onReload = {
                    if (!reloading) {
                        reloading = true
                        ReloadProgress.stage = 0
                        ReloadProgress.counts = listOf(0, 0, 0)
                        scope.launch {
                            val r = repo.refresh(playlistId, fast = true)
                            if (r.isSuccess) {
                                val list = repo.channels(playlistId)
                                val byKind = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    list.groupingBy { it.kind() }.eachCount()
                                }
                                ReloadProgress.counts = listOf(
                                    byKind[Kind.Live] ?: 0, byKind[Kind.Movies] ?: 0, byKind[Kind.Series] ?: 0,
                                )
                                ReloadProgress.stage = 4
                                val pl = repo.playlists().firstOrNull { it.id == playlistId }
                                if (pl != null && runCatching { epg.load(pl, force = true) }.getOrDefault(false)) epgTick++
                                ReloadProgress.stage = 5
                            }
                            reloadKey++
                            reloading = false
                            val msg = r.fold(
                                { ctx.getString(R.string.reload_done, it) },
                                { ctx.getString(R.string.reload_failed, it.message ?: it.javaClass.simpleName) },
                            )
                            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
                            // المسلسلات بتتحدّث لوحدها في الخلفية من غير ما تعطّل حاجة
                            if (r.isSuccess && repo.isSeriesPending(playlistId)) {
                                if (repo.refreshSeries(playlistId).isSuccess) reloadKey++
                            }
                        }
                    }
                },
                onPlay = onPlay,
                onPlaylists = onPlaylists,
                onGuide = onGuide,
                onMulti = onMulti,
                onDownloads = onDownloads,
            )
        }
    }
}

@Composable
private fun Shell(
    playlistId: String,
    playlistName: String,
    channels: List<Channel>,
    epgTick: Int,
    prefs: UserPrefs,
    reloading: Boolean,
    onReload: () -> Unit,
    onPlay: (List<Channel>, Int) -> Unit,
    onPlaylists: () -> Unit,
    onGuide: (List<Channel>) -> Unit,
    onMulti: (List<Channel>) -> Unit,
    onDownloads: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val cfg = LocalConfiguration.current
    val wide = cfg.screenWidthDp >= 720 || cfg.screenWidthDp > cfg.screenHeightDp
    var destName by rememberSaveable { mutableStateOf(Dest.Home.name) }
    val dest = Dest.valueOf(destName)
    var favs by remember { mutableStateOf(prefs.favorites()) }
    var recentUrls by remember { mutableStateOf(prefs.recents()) }

    var lockedGroups by remember { mutableStateOf(prefs.lockedGroups()) }
    var lockedSections by remember { mutableStateOf(prefs.lockedSections()) }
    var sectionPinFor by remember { mutableStateOf<Dest?>(null) }
    var sectionPinError by remember { mutableStateOf<String?>(null) }
    var pendingGuide by remember { mutableStateOf(false) }
    var pendingMulti by remember { mutableStateOf(false) }
    var hiddenGroups by remember { mutableStateOf(prefs.hiddenGroups()) }
    var dedupe by remember { mutableStateOf(prefs.dedupe()) }
    var deadUrls by remember { mutableStateOf(prefs.deadUrls()) }
    var hideDead by remember { mutableStateOf(prefs.hideDead()) }
    var unlocked by remember { mutableStateOf(ParentalSession.unlocked) }

    // البروفايلات: مفضلة وسجل منفصلين لكل بروفايل، وبروفايل الأطفال بيفضل مخفي عنه التصنيفات المقفولة
    var profile by remember { mutableStateOf(prefs.activeProfile()) }
    var needPick by remember { mutableStateOf(prefs.profiles().size > 1 && !com.sc.player.data.ProfileSession.chosen) }
    var showSwitcher by remember { mutableStateOf(false) }
    var pinForProfile by remember { mutableStateOf<com.sc.player.data.Profile?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var settingsPinOk by remember { mutableStateOf(false) }
    var settingsPin by remember { mutableStateOf(false) }
    val kids = profile.kids
    fun refreshProfile() {
        profile = prefs.activeProfile()
        favs = prefs.favorites()
        recentUrls = prefs.recents()
        settingsPinOk = false
    }
    fun applyProfile(p: com.sc.player.data.Profile) {
        prefs.setActiveProfile(p.id)
        com.sc.player.data.ProfileSession.chosen = true
        refreshProfile()
        needPick = false
        showSwitcher = false
        if (destName == Dest.Settings.name) destName = Dest.Home.name
    }
    fun pickProfile(p: com.sc.player.data.Profile) {
        // الخروج من بروفايل الأطفال محتاج PIN لو متحدد
        if (p.id != profile.id && profile.kids && prefs.hasPin()) {
            pinError = null
            pinForProfile = p
        } else {
            applyProfile(p)
        }
    }

    val visible = remember(channels, lockedGroups, unlocked, kids, hiddenGroups, dedupe, deadUrls, hideDead) {
        var l = if ((unlocked && !kids) || lockedGroups.isEmpty()) channels else channels.filter { it.group !in lockedGroups }
        if (hiddenGroups.isNotEmpty()) l = l.filter { it.group !in hiddenGroups }
        if (hideDead && deadUrls.isNotEmpty()) l = l.filter { it.url !in deadUrls }
        if (dedupe) {
            val seenUrl = HashSet<String>()
            val seenKey = HashSet<String>()
            l = l.filter {
                val a = seenUrl.add(it.url)
                val b = seenKey.add(it.name.trim().lowercase() + "|" + it.group)
                a && b
            }
        }
        l
    }
    val liveAll = remember(channels) { channels.filter { it.kind() == Kind.Live } }
    val allGroups = remember(channels) { channels.map { it.group }.distinct().sorted() }

    // قسم مقفول ولسه ما اتفتحش بالـ PIN: محتواه ما يظهرش في البحث ولا الرئيسية ولا القوائم،
    // لكن عدّاد البوابة بيضل العدد الحقيقي الكامل
    val sectionLocked = prefs.hasPin() && !unlocked && lockedSections.isNotEmpty()
    val contentVisible = remember(visible, sectionLocked, lockedSections) {
        if (!sectionLocked) visible else visible.filter { it.kind().name !in lockedSections }
    }
    val byKind = remember(contentVisible) { contentVisible.groupBy { it.kind() } }
    val counts = remember(visible) {
        val grouped = visible.groupBy { it.kind() }
        Kind.values().associateWith { grouped[it]?.size ?: 0 }
    }
    val byUrl = remember(contentVisible) { contentVisible.associateBy { it.url } }
    val recents = remember(byUrl, recentUrls) { recentUrls.mapNotNull { byUrl[it] } }
    // صف «أكمل المشاهدة» في الرئيسية: اللي لسه في نص المشاهدة فعلًا من PositionStore
    // (أحدث الأول، بالتقدم الحقيقي)؛ لو مفيش تاريخ الصف بيختفي خالص
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val quick = remember(byUrl, resumeTick, destName, sectionLocked, lockedSections, lockedGroups, unlocked) {
        com.sc.player.data.PositionStore(ctx).entries().mapNotNull { entry ->
            val ch = byUrl[entry.url] ?: entry.toChannel() ?: return@mapNotNull null
            // محتوى قسم/تصنيف مقفول ما يبانش في الصف قبل فتح القفل
            if (sectionLocked && ch.kind().name in lockedSections) null
            else if (!unlocked && lockedGroups.isNotEmpty() && ch.group in lockedGroups) null
            else ch
        }.take(18)
    }

    var openSeries by remember { mutableStateOf<Channel?>(null) }
    var openDetails by remember { mutableStateOf<Pair<List<Channel>, Int>?>(null) }

    fun play(list: List<Channel>, i: Int) {
        // عنصر مسلسل (مش حلقة) → نفتح شاشة المواسم بدل التشغيل
        if (isSeriesEntry(list[i].url)) {
            openSeries = list[i]
            return
        }
        prefs.addRecent(list[i].url)
        onPlay(list, i)
    }

    // تشغيل عنصر جاي من صف Continue Watching بتاع Android TV
    val deep = com.sc.player.data.DeepLink.item.value
    LaunchedEffect(deep, needPick) {
        if (deep != null && !needPick) {
            com.sc.player.data.DeepLink.item.value = null
            // عنصر من قسم مقفول (صف Watch Next في التلفزيون) ما يتخطاش الـ PIN
            if (sectionLocked && deep.kind().name in lockedSections) {
                sectionPinError = null
                sectionPinFor = when (deep.kind()) {
                    Kind.Movies -> Dest.Movies
                    Kind.Series -> Dest.Series
                    else -> Dest.LiveTv
                }
            } else {
                play(listOf(deep), 0)
            }
        }
    }

    fun sectionOf(d: Dest): String? = when (d) {
        Dest.LiveTv -> Kind.Live.name
        Dest.Movies -> Kind.Movies.name
        Dest.Series -> Kind.Series.name
        else -> null
    }

    fun go(d: Dest) {
        openSeries = null
        openDetails = null
        val section = sectionOf(d)
        if (section != null && sectionLocked && section in lockedSections) {
            sectionPinError = null
            pendingGuide = false
            pendingMulti = false
            sectionPinFor = d
            return
        }
        if (d == Dest.Settings && kids && prefs.hasPin() && !settingsPinOk) {
            pinError = null
            settingsPin = true
            return
        }
        if (d == Dest.Playlist) onPlaylists() else destName = d.name
    }

    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
    }

    LaunchedEffect(needPick) {
        if (!needPick && !com.sc.player.data.AutoPlaySession.handled) {
            com.sc.player.data.AutoPlaySession.handled = true
            if (prefs.autoPlay() && recents.isNotEmpty()) play(recents, 0)
        }
    }

    BackHandler(enabled = dest != Dest.Home) { destName = Dest.Home.name }
    BackHandler(enabled = openSeries != null) { openSeries = null }
    BackHandler(enabled = openDetails != null) { openDetails = null }

    // من القوائم/البحث: الفيلم يفتح تفاصيله، والباقي يتشغّل (المسلسل بيفتح شاشته من play)
    fun openItem(list: List<Channel>, i: Int) {
        val ch = list[i]
        if (!isSeriesEntry(ch.url) && ch.kind() == Kind.Movies) openDetails = list to i else play(list, i)
    }

    val content: @Composable () -> Unit = content@{
        openDetails?.let { (list, i) ->
            MovieDetailsScreen(
                list = list,
                index = i,
                fav = list[i].url in favs,
                onToggleFav = { favs = prefs.toggleFavorite(list[i].url) },
                onBack = { openDetails = null },
                onPlay = { play(list, i) },
                onOpenOther = { j -> openDetails = list to j },
            )
            return@content
        }
        openSeries?.let { entry ->
            SeriesScreen(entry, onBack = { openSeries = null }, onPlay = { l, i -> play(l, i) })
            return@content
        }
        when (dest) {
            Dest.Home -> Launcher(
                playlistId = playlistId,
                playlistName = playlistName,
                counts = counts,
                recents = recents,
                quick = quick,
                favs = favs,
                epgTick = epgTick,
                wide = wide,
                reloading = reloading,
                version = version,
                onOpen = { go(it) },
                onGuide = {
                    if (sectionLocked && Kind.Live.name in lockedSections) {
                        sectionPinError = null; pendingGuide = true; pendingMulti = false; sectionPinFor = Dest.LiveTv
                    } else onGuide(byKind[Kind.Live]?.takeIf { it.isNotEmpty() } ?: contentVisible)
                },
                onMulti = {
                    if (sectionLocked && Kind.Live.name in lockedSections) {
                        sectionPinError = null; pendingMulti = true; pendingGuide = false; sectionPinFor = Dest.LiveTv
                    } else onMulti(byKind[Kind.Live]?.takeIf { it.isNotEmpty() } ?: contentVisible)
                },
                onDownloads = onDownloads,
                onReload = onReload,
                onExit = { ctx.findActivity()?.finish() },
                onPlayRecent = { play(recents, it) },
                onPlayQuick = { play(quick, it) },
                onToggleFav = { favs = prefs.toggleFavorite(it) },
                profile = profile,
                onProfile = { showSwitcher = true },
            )
            Dest.LiveTv, Dest.Movies, Dest.Series, Dest.Radio -> {
                val kind = when (dest) {
                    Dest.Movies -> Kind.Movies
                    Dest.Series -> Kind.Series
                    Dest.Radio -> Kind.Radio
                    else -> Kind.Live
                }
                ContentScreen(
                    kind = kind,
                    items = byKind[kind].orEmpty(),
                    favs = favs,
                    epgTick = epgTick,
                    wide = wide,
                    onToggleFav = { favs = prefs.toggleFavorite(it) },
                    onPlay = { list, i -> openItem(list, i) },
                    onGuide = onGuide,
                    onNav = if (wide && dest != Dest.Radio) ({ d: Dest -> go(d) }) else null,
                )
            }
            Dest.Search -> SearchScreen(
                items = contentVisible,
                favs = favs,
                epgTick = epgTick,
                onToggleFav = { favs = prefs.toggleFavorite(it) },
                onPlay = { list, i -> openItem(list, i) },
            )
            Dest.CatchUp -> ComingSoonScreen(stringResource(R.string.nav_catch_up), stringResource(R.string.catch_up_note))
            Dest.Playlist -> Unit
            Dest.Settings -> SettingsScreen(
                playlistId = playlistId,
                groups = allGroups,
                checkable = liveAll,
                onParentalChanged = {
                    lockedGroups = prefs.lockedGroups()
                    lockedSections = prefs.lockedSections()
                    unlocked = ParentalSession.unlocked
                },
                onPlaylists = onPlaylists,
                onTool = { tool ->
                    when (tool) {
                        "radio" -> destName = Dest.Radio.name
                        "search" -> destName = Dest.Search.name
                        "guide" -> if (sectionLocked && Kind.Live.name in lockedSections) {
                            sectionPinError = null; pendingGuide = true; pendingMulti = false; sectionPinFor = Dest.LiveTv
                        } else onGuide(byKind[Kind.Live]?.takeIf { it.isNotEmpty() } ?: contentVisible)
                        "multi" -> if (sectionLocked && Kind.Live.name in lockedSections) {
                            sectionPinError = null; pendingMulti = true; pendingGuide = false; sectionPinFor = Dest.LiveTv
                        } else onMulti(byKind[Kind.Live]?.takeIf { it.isNotEmpty() } ?: contentVisible)
                    }
                },
                onProfileChanged = { refreshProfile() },
                onCleanupChanged = {
                    hiddenGroups = prefs.hiddenGroups()
                    dedupe = prefs.dedupe()
                    deadUrls = prefs.deadUrls()
                    hideDead = prefs.hideDead()
                },
                onAbout = { destName = Dest.About.name },
                onResetUserData = {
                    prefs.clearUserData()
                    favs = prefs.favorites()
                    recentUrls = prefs.recents()
                },
            )
            Dest.About -> AboutScreen()
            Dest.Account -> com.sc.player.ui.activation.AccountScreen(playlistId)
        }
    }

    // انتقال ناعم بين الشاشات: ظهور تدريجي + انزلاق خفيف من غير تركيب شاشتين في نفس الوقت
    val enterAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
    val enterShift = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(destName, openSeries, openDetails) {
        enterAlpha.snapTo(0f)
        enterShift.snapTo(26f)
        kotlinx.coroutines.coroutineScope {
            launch { enterAlpha.animateTo(1f, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
            launch { enterShift.animateTo(0f, androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
        }
    }
    val animatedContent: @Composable () -> Unit = {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = enterAlpha.value
                translationY = enterShift.value
            },
        ) { content() }
    }

    androidx.activity.compose.BackHandler(enabled = showSwitcher && !needPick) { showSwitcher = false }

    if (needPick || showSwitcher) {
        ProfilePickerScreen(
            profiles = prefs.profiles(),
            activeId = profile.id,
            onPick = { pickProfile(it) },
            onCancel = if (showSwitcher && !needPick) ({ showSwitcher = false }) else null,
        )
    } else if (dest == Dest.Home) {
        // الرئيسية = مشغّل بمربعات، من غير شريط تنقّل
        Box(Modifier.fillMaxSize()) { animatedContent() }
    } else if (wide && (dest == Dest.LiveTv || dest == Dest.Movies || dest == Dest.Series)) {
        // شاشات القوائم ليها شريط تنقّل علوي خاص (جوه ContentScreen)
        Box(Modifier.fillMaxSize()) { animatedContent() }
    } else if (wide) {
        Row(Modifier.fillMaxSize()) {
            Sidebar(dest, compact = cfg.screenHeightDp < 480, onSelect = { go(it) }, onExit = { ctx.findActivity()?.finish() })
            Box(Modifier.weight(1f).fillMaxHeight()) { animatedContent() }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) { animatedContent() }
            BottomBar(dest, onSelect = { go(it) })
        }
    }

    LaunchedEffect(unlocked, pendingGuide, pendingMulti) {
        if (unlocked && pendingGuide) {
            pendingGuide = false
            onGuide(byKind[Kind.Live]?.takeIf { it.isNotEmpty() } ?: contentVisible)
        } else if (unlocked && pendingMulti) {
            pendingMulti = false
            onMulti(byKind[Kind.Live]?.takeIf { it.isNotEmpty() } ?: contentVisible)
        }
    }
    sectionPinFor?.let { target ->
        PinDialog(
            title = stringResource(R.string.pin_locked_section, stringResource(target.labelRes)),
            error = sectionPinError,
            onDismiss = {
                // إلغاء = رجوع للرئيسية دايمًا، من غير ما ندخل القسم المقفول
                sectionPinFor = null
                pendingGuide = false
                pendingMulti = false
                destName = Dest.Home.name
            },
        ) { pin ->
            if (prefs.checkPin(pin)) {
                sectionPinFor = null
                ParentalSession.unlocked = true
                unlocked = true
                // الدليل/المتعدد بيتنفذوا بعد إعادة التركيب (القوائم بتتفتح بعد فك القفل)
                if (!pendingGuide && !pendingMulti) destName = target.name
            } else {
                sectionPinError = ctx.getString(R.string.pin_wrong)
            }
        }
    }
    pinForProfile?.let { target ->
        PinDialog(
            title = stringResource(R.string.profile_pin_leave),
            error = pinError,
            onDismiss = { pinForProfile = null },
        ) { pin ->
            if (prefs.checkPin(pin)) {
                pinForProfile = null
                applyProfile(target)
            } else {
                pinError = ctx.getString(R.string.pin_wrong)
            }
        }
    }
    if (settingsPin) {
        PinDialog(
            title = stringResource(R.string.profile_pin_settings),
            error = pinError,
            onDismiss = { settingsPin = false },
        ) { pin ->
            if (prefs.checkPin(pin)) {
                settingsPin = false
                settingsPinOk = true
                destName = Dest.Settings.name
            } else {
                pinError = ctx.getString(R.string.pin_wrong)
            }
        }
    }
}

private val sidebarItems = listOf(
    Dest.Home, Dest.Account, Dest.Settings,
)

@Composable
private fun Sidebar(current: Dest, compact: Boolean, onSelect: (Dest) -> Unit, onExit: () -> Unit) {
    if (compact) {
        // موبايل بالعرض: شريط أيقونات ضيق عشان المحتوى ياخد المساحة
        Column(
            Modifier
                .width(64.dp)
                .fillMaxHeight()
                .background(Panel.copy(alpha = 0.85f))
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            sidebarItems.forEach { d -> RailItem(railIcon(d), d == current) { onSelect(d) } }
            RailItem(Icons.AutoMirrored.Filled.ExitToApp, false, danger = true, onClick = onExit)
        }
        return
    }
    Column(
        Modifier
            .width(240.dp)
            .fillMaxHeight()
            .background(Panel.copy(alpha = 0.85f))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SCLogo(44.dp)
            Column {
                Text("SC Player", color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.tagline), color = TextMuted, fontSize = 11.sp)
            }
        }
        sidebarItems.forEach { d -> SidebarItem(d.glyph, stringResource(d.labelRes), d == current) { onSelect(d) } }
        Box(Modifier.height(10.dp))
        SidebarItem("🚪", stringResource(R.string.nav_exit), false, onClick = onExit)
    }
}

private fun railIcon(d: Dest): androidx.compose.ui.graphics.vector.ImageVector = when (d) {
    Dest.Home -> Icons.Filled.Home
    Dest.Settings -> Icons.Filled.Settings
    Dest.Account -> Icons.Filled.AccountCircle
    else -> Icons.Filled.Info
}

@Composable
private fun RailItem(icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val accent = if (danger) Color(0xFFF87171) else Cyan
    Box(
        Modifier
            .size(46.dp)
            .onFocusChanged { focused = it.isFocused }
            .then(if (selected) Modifier.shadow(14.dp, shape, ambientColor = accent, spotColor = accent) else Modifier)
            .clip(shape)
            .then(
                if (selected) Modifier.background(BrandBrush)
                else Modifier.background(if (danger) Color(0x22F87171) else Color(0x14FFFFFF)),
            )
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else if (selected) Color.Transparent else GlassBorder, shape)
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(icon, contentDescription = null, tint = if (danger && !selected) accent else Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SidebarItem(glyph: String, label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .then(if (selected) Modifier.background(BrandBrush) else Modifier)
            .border(if (focused) 2.dp else 1.dp, if (focused) Cyan else if (selected) Color.Transparent else GlassBorder, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(glyph, fontSize = 18.sp)
        Text(
            label,
            color = if (selected) Ink else TextMain,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

private val bottomItems = listOf(Dest.Home, Dest.LiveTv, Dest.Playlist, Dest.Account, Dest.Settings)

@Composable
private fun BottomBar(current: Dest, onSelect: (Dest) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Panel).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        bottomItems.forEach { d ->
            // About/Movies/... بتتفتح من الرئيسية والإعدادات، فبنعلّم أقرب تبويب
            val active = d == current || (d == Dest.Settings && current == Dest.About) ||
                (d == Dest.LiveTv && current in listOf(Dest.Movies, Dest.Series, Dest.Radio))
            Column(
                Modifier
                    .weight(1f)
                    .clickable(role = Role.Tab) { onSelect(d) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(d.glyph, fontSize = 20.sp)
                Text(stringResource(d.labelRes), color = if (active) Cyan else TextMuted, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

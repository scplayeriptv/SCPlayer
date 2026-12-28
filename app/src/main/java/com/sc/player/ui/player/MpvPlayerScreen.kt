package com.sc.player.ui.player

import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.SkipNext
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sc.player.R
import com.sc.player.data.MpvEngine
import com.sc.player.data.PlayQueue
import com.sc.player.data.PositionStore
import com.sc.player.data.UserPrefs
import com.sc.player.ui.theme.BackButton
import com.sc.player.ui.theme.BrandBrush
import com.sc.player.ui.theme.Ink
import com.sc.player.ui.theme.Cyan
import com.sc.player.ui.theme.Glass
import com.sc.player.ui.theme.GlassBorder
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted
import kotlinx.coroutines.delay

private tailrec fun Context.activityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activityOrNull()
    else -> null
}

private fun fmt(sec: Double): String {
    val s = sec.toLong().coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%02d:%02d".format(m, r)
}

/**
 * مشغّل mpv البديل (اختياري من الإعدادات). لو mpv مش متاح أو فشل في التهيئة بيستدعي onFail
 * وPlayerScreen يكمل بـ ExoPlayer. تحكم أساسي: تشغيل/إيقاف، سابق/تالي، تقديم/تأخير للأفلام.
 */
@Composable
fun MpvPlayerScreen(startIndex: Int, onBack: () -> Unit, onFail: () -> Unit) {
    val queue = PlayQueue.list
    if (queue.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val ctx = LocalContext.current
    val view = LocalView.current
    val positions = remember { PositionStore(ctx) }
    val engine = remember { MpvEngine(ctx) }
    var index by rememberSaveable { mutableIntStateOf(startIndex.coerceIn(0, queue.lastIndex)) }
    val channel = queue[index.coerceIn(0, queue.lastIndex)]
    // أي قناة بتتشغّل (حتى لو بالتقليب جوه المشغّل) تتسجّل كآخر قناة، علشان المعاينة ترجع لها
    val recentCtx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(channel.url) { com.sc.player.data.UserPrefs(recentCtx).addRecent(channel.url) }

    var started by remember { mutableStateOf<Boolean?>(null) }
    var surfaceReady by remember { mutableStateOf(false) }
    var holder by remember { mutableStateOf<SurfaceHolder?>(null) }
    var controls by remember { mutableStateOf(true) }
    var touch by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var pos by remember { mutableFloatStateOf(0f) }
    var dur by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var loadedAt by remember { mutableStateOf(0L) }
    var attempt by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val prefs = remember { UserPrefs(ctx) }
    var aspect by remember { mutableIntStateOf(prefs.aspectMode().coerceIn(0, 8)) }
    var askQuality by remember { mutableStateOf(false) }
    var askRecord by remember { mutableStateOf(false) }
    val isVod = dur >= 60f // البث المباشر بيرجّع مدة صغيرة (نافذة HLS) — مش فيلم

    // تخطي المقدمة بذكاء لكل فيلم/مسلسل (نفس منطق ExoPlayer): نهاية مقدمة كل محتوى
    // بتتعلّم وتتحفظ، وأول مرة اختيار مدة وظبط ±10 ثواني بعد القفز.
    val introSec = remember { prefs.introSkip() }
    var introDone by remember(channel.url) { mutableStateOf(false) }
    var introAdjust by remember(channel.url) { mutableStateOf(false) }
    var introMenu by remember(channel.url) { mutableStateOf(false) }
    var introAdjustTick by remember(channel.url) { mutableIntStateOf(0) }
    var learnedEnd by remember(channel.url) { mutableStateOf(prefs.introEndFor(channel)) }
    val introTarget = (learnedEnd ?: (introSec * 1000L)) / 1000f
    val introVisible = introSec > 0 && !introDone && isVod &&
        pos in 1f..600f && pos < introTarget + 120f
    fun seekIntroTo(targetSec: Float) {
        val target = if (dur > 10f) targetSec.coerceIn(0f, dur - 5f) else targetSec.coerceAtLeast(0f)
        engine.seekAbs(target.toDouble())
        pos = target
        learnedEnd = (target * 1000).toLong()
        prefs.saveIntroEnd(channel, (target * 1000).toLong())
        introDone = true
        introMenu = false
        introAdjust = true
        introAdjustTick++
        touch++
    }
    fun skipIntro() {
        seekIntroTo(if (pos < introTarget - 2f) introTarget else pos + 30f)
    }
    LaunchedEffect(introAdjust, introAdjustTick) {
        if (introAdjust) { delay(8_000); introAdjust = false }
    }

    fun saveNow() {
        if (started != true || dur < 60f) return
        positions.save(channel.url, (pos * 1000).toLong(), (dur * 1000).toLong(), channel.name, channel.logo, channel.group)
    }

    // ملء الشاشة + بالعرض + الشاشة منوّرة
    DisposableEffect(Unit) {
        val activity = ctx.activityOrNull()
        val window = activity?.window
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        com.sc.player.ui.ScreenOn.acquire(window)
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            com.sc.player.ui.ScreenOn.release(window)
        }
    }

    val exitChannel by androidx.compose.runtime.rememberUpdatedState(channel)
    val exitPaused by androidx.compose.runtime.rememberUpdatedState(paused)
    DisposableEffect(Unit) {
        val ok = engine.start(UserPrefs(ctx).hardwareDecoding())
        started = ok
        if (ok) holder?.let { engine.attach(it.surface) }
        onDispose {
            saveNow()
            // mpv بيتمسح عند الرجوع: المعاينة تحمل نفس القناة فورًا من غير مهلة،
            // وبنفس حالة التشغيل/الإيقاف اللي سابها عليها.
            com.sc.player.data.SharedPlayer.returnUrl = exitChannel.url
            com.sc.player.data.SharedPlayer.userPaused = exitPaused
            engine.detach()
            engine.destroy()
        }
    }
    LaunchedEffect(started) {
        if (started == false) {
            Toast.makeText(ctx, ctx.getString(R.string.mpv_unavailable), Toast.LENGTH_LONG).show()
            onFail()
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }

    // تحميل الملف لما mpv والسطح يجهزوا، وعند تغيير القناة
    LaunchedEffect(index, started, surfaceReady) {
        if (started == true && surfaceReady) {
            saveNow()
            error = false
            buffering = true
            pos = 0f
            dur = 0f
            attempt = 0
            val resume = positions.resumeAt(channel.url)
            engine.setString("start", if (resume != null) (resume / 1000).toString() else "0")
            engine.setBool("pause", false)
            engine.load(channel.url)
            loadedAt = System.currentTimeMillis()
        }
    }

    // سحب الحالة كل نص ثانية
    LaunchedEffect(started) {
        if (started != true) return@LaunchedEffect
        while (true) {
            delay(500)
            if (!surfaceReady) continue
            val d = engine.double("duration")
            dur = (d ?: 0.0).toFloat()
            val p = engine.double("time-pos")
            if (p != null && !dragging) pos = p.toFloat()
            paused = engine.bool("pause") ?: false
            buffering = (engine.bool("paused-for-cache") ?: false) || (p == null && !error)
            val idle = engine.bool("idle-active") ?: false
            val sinceLoad = System.currentTimeMillis() - loadedAt
            if (idle && p == null && sinceLoad > 4000 && loadedAt > 0) {
                if (attempt < 3) {
                    attempt++
                    engine.load(channel.url)
                    loadedAt = System.currentTimeMillis()
                } else {
                    error = true
                    buffering = false
                }
            }
            if (engine.bool("eof-reached") == true && dur >= 60f && index < queue.lastIndex) index++
            if (dur > 0f && (System.currentTimeMillis() / 1000) % 15L == 0L) saveNow()
        }
    }

    LaunchedEffect(controls, touch, paused) {
        if (controls && !paused && !error) {
            delay(4000)
            controls = false
        }
    }

    // بنغيّر بس الخصائص اللي اتغيرت فعلًا (من غير إعادة ضبط الكل كل مرة)، علشان mpv ميعملش إعادة بناء للفيديو ويقف
    val appliedAspect = remember { HashMap<String, String>() }
    fun applyAspect(mode: Int) {
        if (started != true) return
        val want = mapOf(
            "keepaspect" to if (mode == 1) "no" else "yes",
            "panscan" to if (mode == 2) "1.0" else "0",
            "video-aspect-override" to when (mode) { 3 -> "16:9"; 4 -> "4:3"; 5 -> "21:9"; else -> "-1" },
            "video-zoom" to when (mode) { 6 -> "0.3219"; 7 -> "0.585"; 8 -> "0.807"; else -> "0" },
        )
        for ((k, v) in want) {
            if (appliedAspect[k] != v) {
                engine.setString(k, v)
                appliedAspect[k] = v
            }
        }
    }
    LaunchedEffect(aspect, started, surfaceReady) { if (surfaceReady) applyAspect(aspect) }
    val aspectLabels = listOf(
        stringResource(R.string.aspect_fit), stringResource(R.string.aspect_stretch), stringResource(R.string.aspect_zoom),
        "16:9", "4:3", "21:9", "125%", "150%", "175%",
    )

    fun next() { if (index < queue.lastIndex) index++ }
    fun prev() { if (index > 0) index-- }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                touch++
                when (e.key) {
                    Key.DirectionCenter, Key.Enter, Key.MediaPlayPause, Key.Spacebar -> {
                        if (introVisible && !controls && e.key != Key.MediaPlayPause) {
                            skipIntro()
                        } else if (controls || e.key == Key.MediaPlayPause) {
                            engine.setBool("pause", !paused)
                        } else {
                            controls = true
                        }
                        true
                    }
                    Key.MediaPlay -> { engine.setBool("pause", false); true }
                    Key.MediaPause -> { engine.setBool("pause", true); true }
                    Key.DirectionRight -> { if (isVod) engine.seekRel(10.0) else controls = true; true }
                    Key.DirectionLeft -> { if (isVod) engine.seekRel(-10.0) else controls = true; true }
                    Key.DirectionUp, Key.MediaNext, Key.ChannelUp -> { next(); true }
                    Key.DirectionDown, Key.MediaPrevious, Key.ChannelDown -> { prev(); true }
                    else -> false
                }
            }
            .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                controls = !controls
                touch++
            },
    ) {
        AndroidView(
            factory = { c ->
                SurfaceView(c).also { sv ->
                    sv.holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(h: SurfaceHolder) {
                            holder = h
                            if (engine.ready) {
                                engine.attach(h.surface)
                                engine.setString("vo", "gpu")
                            }
                            surfaceReady = true
                        }

                        override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, hh: Int) {
                            if (engine.ready) engine.setString("android-surface-size", "${w}x$hh")
                        }

                        override fun surfaceDestroyed(h: SurfaceHolder) {
                            surfaceReady = false
                            holder = null
                            if (engine.ready) {
                                engine.setString("vo", "null")
                                engine.detach()
                            }
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (buffering && !error) {
            CircularProgressIndicator(color = Cyan, modifier = Modifier.align(Alignment.Center).size(40.dp))
        }
        if (error) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.player_error), color = TextMain, fontSize = 15.sp)
                MpvPill(stringResource(R.string.engine_exo)) { onFail() }
            }
        }

        if (askQuality) {
            com.sc.player.ui.downloads.QualityDialog(
                onPick = { h ->
                    askQuality = false
                    val added = com.sc.player.data.Downloads.enqueue(ctx, channel.name, channel.url, channel.logo, 0, 0, h)
                    android.widget.Toast.makeText(ctx, if (added) R.string.dl_added else R.string.dl_exists, android.widget.Toast.LENGTH_SHORT).show()
                },
                onClose = { askQuality = false },
            )
        }
        if (askRecord) {
            com.sc.player.ui.downloads.RecordDialog(
                onPick = { m ->
                    askRecord = false
                    com.sc.player.data.Downloads.enqueue(ctx, channel.name, channel.url, channel.logo, 1, m)
                    android.widget.Toast.makeText(ctx, R.string.dl_added, android.widget.Toast.LENGTH_SHORT).show()
                },
                onClose = { askRecord = false },
            )
        }

        if (introVisible || introAdjust) {
            Column(
                Modifier.align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = if (controls) 150.dp else 36.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (introMenu && introVisible) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 45, 60, 85, 90, 120, 150).forEach { sec ->
                            MpvPill(stringResource(R.string.set_intro_sec, sec)) { seekIntroTo(sec.toFloat()) }
                        }
                    }
                }
                if (introAdjust) {
                    Row(
                        Modifier.clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xCC000000))
                            .border(1.dp, GlassBorder, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MpvPill("-10") { seekIntroTo(pos - 10f) }
                        Text(stringResource(R.string.player_intro_adjust), color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        MpvPill("+10") { seekIntroTo(pos + 10f) }
                        MpvGoldPill(stringResource(R.string.player_intro_done)) { introAdjust = false }
                    }
                } else if (introVisible) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        MpvPill(if (introMenu) "✕" else "▾") { introMenu = !introMenu; touch++ }
                        MpvGoldPill(
                            if (learnedEnd != null) stringResource(R.string.player_skip_intro_plain)
                            else stringResource(R.string.player_skip_intro, introSec),
                        ) { skipIntro() }
                    }
                }
            }
        }

        if (controls) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BackButton(onBack)
                Text(channel.name, color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                MpvPill("⛶ " + aspectLabels[aspect.coerceIn(0, 8)]) {
                    aspect = (aspect + 1) % 9
                    prefs.setAspectMode(aspect)
                    touch++
                }
                if (isVod) MpvPill((if (!com.sc.player.data.Premium.active) "🔒 " else "") + stringResource(R.string.dl_download_movie)) { askQuality = true }
                else if (channel.url.startsWith("http")) MpvPill(if (com.sc.player.data.Premium.active) "⏺" else "🔒") { askRecord = true }
                MpvPill(stringResource(R.string.engine_exo)) { onFail() }
                Text("mpv", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isVod) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(fmt(pos.toDouble()), color = TextMuted, fontSize = 12.sp)
                        Slider(
                            value = pos.coerceIn(0f, dur),
                            onValueChange = { pos = it; dragging = true; touch++ },
                            onValueChangeFinished = { engine.seekAbs(pos.toDouble()); dragging = false },
                            valueRange = 0f..dur,
                            modifier = Modifier.weight(1f),
                        )
                        Text(fmt(dur.toDouble()), color = TextMuted, fontSize = 12.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    MpvIcon(androidx.compose.material.icons.Icons.Filled.SkipPrevious) { prev() }
                    Box(Modifier.size(12.dp))
                    MpvIcon(androidx.compose.material.icons.Icons.Filled.Replay10) { engine.seekRel(-10.0); touch++ }
                    Box(Modifier.size(12.dp))
                    MpvIcon(if (paused) androidx.compose.material.icons.Icons.Filled.PlayArrow else androidx.compose.material.icons.Icons.Filled.Pause, big = true) { engine.setBool("pause", !paused) }
                    Box(Modifier.size(12.dp))
                    MpvIcon(androidx.compose.material.icons.Icons.Filled.Forward10) { engine.seekRel(10.0); touch++ }
                    Box(Modifier.size(12.dp))
                    MpvIcon(androidx.compose.material.icons.Icons.Filled.SkipNext) { next() }
                }
            }
            }
        }
    }
}

@Composable
private fun MpvPill(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = TextMain,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(CircleShape)
            .background(Glass)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

@Composable
private fun MpvIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, big: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(if (big) 64.dp else 48.dp)
            .clip(CircleShape)
            .background(if (big) androidx.compose.ui.graphics.Color(0x40FFFFFF) else androidx.compose.ui.graphics.Color(0x66000000))
            .border(if (big) 2.dp else 1.dp, androidx.compose.ui.graphics.Color(if (big) 0xB3FFFFFF else 0x40FFFFFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(icon, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(if (big) 34.dp else 24.dp))
    }
}

@Composable
private fun MpvGoldPill(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Ink,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(CircleShape)
            .background(BrandBrush)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
    )
}

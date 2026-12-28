package com.sc.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.sc.player.ui.theme.Cyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * مشغّل معاينة صغير جوه قائمة Live: بيشغّل القناة المحددة بعد نص ثانية تقريبًا من آخر تغيير،
 * وبيتقفل ويتحرر لما الشاشة تتساب. الضغط عليه بينفّذ onTap (فتح ملء الشاشة).
 */
@OptIn(UnstableApi::class)
@Composable
internal fun MiniPlayer(url: String?, modifier: Modifier = Modifier, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // المعاينة شغّالة: الشاشة متقفلش لوحدها
    DisposableEffect(url != null) {
        if (url == null) return@DisposableEffect onDispose { }
        var c: android.content.Context = ctx
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        val win = (c as? android.app.Activity)?.window
        com.sc.player.ui.ScreenOn.acquire(win)
        onDispose { com.sc.player.ui.ScreenOn.release(win) }
    }
    var ratio by remember { mutableFloatStateOf(16f / 9f) }
    var buffering by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val triedHls = remember { booleanArrayOf(false) }
    val retries = remember { intArrayOf(0) }
    val player = remember { com.sc.player.data.SharedPlayer.get(ctx) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) failed = false
            }

            override fun onPlayerError(error: PlaybackException) {
                val uri = player.currentMediaItem?.localConfiguration?.uri
                val unknownFormat = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                    error.cause is androidx.media3.exoplayer.source.UnrecognizedInputFormatException
                if (unknownFormat && !triedHls[0] && uri != null) {
                    // نفس أسلوب المشغّل الكامل: ملف بدون امتداد واضح → جرّب كـ HLS
                    triedHls[0] = true
                    player.setMediaItem(MediaItem.Builder().setUri(uri).setMediaId(uri.toString()).setMimeType(MimeTypes.APPLICATION_M3U8).build())
                    player.prepare()
                    player.playWhenReady = true
                } else if (retries[0] < 2 && uri != null) {
                    retries[0]++
                    player.setMediaItem(MediaItem.Builder().setUri(uri).setMediaId(uri.toString()).build())
                    player.prepare()
                    player.playWhenReady = true
                } else {
                    failed = true
                    buffering = false
                }
            }
        }
        player.addListener(l)
        onDispose {
            player.removeListener(l)
            // التكبير لملء الشاشة: نفس البث يكمل من غير ما يقف.
            // الخروج من المعاينة لأي حتة تانية: نوقف الصوت.
            if (!com.sc.player.data.SharedPlayer.handoff) com.sc.player.data.SharedPlayer.stop()
        }
    }
    LaunchedEffect(url) {
        failed = false
        triedHls[0] = false
        retries[0] = 0
        if (url == null) {
            // null لحظي أثناء الرجوع من ملء الشاشة (القائمة لسه بترجع قناتها):
            // ما نوقفش البث أبدًا هنا، وإلا المعاينة تتجمد وتعيد التحميل من الصفر.
            // الإيقاف الحقيقي بيحصل في onDispose لما نسيب الشاشة فعلًا.
            return@LaunchedEffect
        }
        // راجعين من ملء الشاشة لنفس القناة: البث شغّال أصلًا، نكمل فورًا
        // من غير setMediaItem/prepare فمفيش تجميد ولا إعادة تحميل.
        if (com.sc.player.data.SharedPlayer.isLoaded(url)) {
            buffering = player.playbackState == Player.STATE_BUFFERING
            // حالة التشغيل تتزامن: لو وقّف بنفسه في ملء الشاشة المعاينة تفضل واقفة.
            if (!com.sc.player.data.SharedPlayer.suppressAutoPlay &&
                !com.sc.player.data.SharedPlayer.userPaused
            ) player.playWhenReady = true
            com.sc.player.data.SharedPlayer.suppressAutoPlay = false
            if (com.sc.player.data.SharedPlayer.returnUrl == url) {
                com.sc.player.data.SharedPlayer.returnUrl = null
            }
            return@LaunchedEffect
        }
        // قناة جديدة بالاختيار: مهلة قصيرة عشان التقليب السريع ما يحمّلش كل قناة.
        // لكن الرجوع من ملء الشاشة (mpv مثلًا والمشغّل اتدمر) من غير مهلة خالص.
        val returning = com.sc.player.data.SharedPlayer.returnUrl == url
        if (returning) com.sc.player.data.SharedPlayer.returnUrl = null
        if (!returning) delay(600)
        // اختيار قناة جديدة = تشغيل؛ الرجوع واقف من ملء الشاشة = يفضل واقف.
        val stayPaused = returning && com.sc.player.data.SharedPlayer.userPaused
        if (!stayPaused) com.sc.player.data.SharedPlayer.userPaused = false
        com.sc.player.data.SharedPlayer.loadedUrl = url
        player.setMediaItem(MediaItem.Builder().setUri(url).setMediaId(url).build())
        player.prepare()
        // بث اتوقف قصدًا (قفل PiP/مؤقّت نوم): المعاينة ما ترجعش تشغّله لوحدها.
        val suppressed = com.sc.player.data.SharedPlayer.suppressAutoPlay &&
            com.sc.player.data.SharedPlayer.suppressUrl == url
        player.playWhenReady = !suppressed && !stayPaused
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val suppressed = com.sc.player.data.SharedPlayer.suppressAutoPlay &&
            com.sc.player.data.SharedPlayer.suppressUrl == url
        if (url != null && !failed && !suppressed &&
            !com.sc.player.data.SharedPlayer.userPaused &&
            player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED
        ) player.play()
    }

    BoxWithConstraints(
        modifier.background(Color.Black).clickable { com.sc.player.data.SharedPlayer.suppressAutoPlay = false; com.sc.player.data.SharedPlayer.suppressUrl = null; com.sc.player.data.SharedPlayer.handoff = true; onTap(); scope.launch { delay(800); com.sc.player.data.SharedPlayer.handoff = false } },
        contentAlignment = Alignment.Center,
    ) {
        val boxRatio = maxWidth / maxHeight
        val w = if (boxRatio > ratio) maxHeight * ratio else maxWidth
        val h = if (boxRatio > ratio) maxHeight else maxWidth / ratio
        AndroidView(
            factory = { c -> com.sc.player.data.SharedPlayer.textureView(c) },
            modifier = Modifier.size(w, h),
        )
        if (buffering) CircularProgressIndicator(color = Cyan, modifier = Modifier.size(28.dp))
        if (failed) Text("⚠", color = Color(0xFFFFB74D), fontSize = 28.sp)
    }
}

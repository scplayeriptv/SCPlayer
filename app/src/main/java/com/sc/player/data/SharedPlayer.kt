package com.sc.player.data

import android.content.Context
import android.view.TextureView
import android.view.ViewGroup
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory

/**
 * مشغّل ExoPlayer واحد مشترك بين المعاينة الصغيرة والمشغّل ملء الشاشة.
 * التكبير والتصغير بينقلوا نفس الـ TextureView ونفس البث الجاري من غير
 * setMediaItem/prepare من جديد، فمفيش تجميد ثانية ولا إعادة تحميل.
 */
@UnstableApi
object SharedPlayer {
    private var instance: ExoPlayer? = null
    private var texture: TextureView? = null

    /** رابط البث المحمّل حاليًا في المشغّل المشترك. */
    @Volatile var loadedUrl: String? = null

    /** true أثناء الانتقال من المعاينة لملء الشاشة (ما توقفش البث). */
    @Volatile var handoff: Boolean = false

    /** مؤقّت النوم قفل المشغّل: المعاينة ما ترجعش تشغّل لوحدها. */
    @Volatile var suppressAutoPlay: Boolean = false

    /** رابط آخر بث اتوقف قصدًا (قفل PiP مثلًا): المعاينة ما ترجعش تشغّله لوحدها. */
    @Volatile var suppressUrl: String? = null

    /** المستخدم وقّف بنفسه في ملء الشاشة: المعاينة ترجع واقفة زي ما سابها. */
    @Volatile var userPaused: Boolean = false

    /** آخر قناة كنا فيها ملء الشاشة: المعاينة ترجع لها فورًا من غير مهلة اختيار. */
    @Volatile var returnUrl: String? = null

    private var boundTexture: TextureView? = null

    fun get(ctx: Context): ExoPlayer {
        instance?.let { return it }
        val app = ctx.applicationContext
        val prefs = UserPrefs(app)
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("SCPlayer/0.1 (Android)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        val hw = prefs.hardwareDecoding()
        val selector = MediaCodecSelector { mime, secure, tunneling ->
            val all = MediaCodecUtil.getDecoderInfos(mime, secure, tunneling)
            if (hw) all else all.sortedBy { if (it.softwareOnly) 0 else 1 }
        }
        val renderers = DefaultRenderersFactory(app)
            .setMediaCodecSelector(selector)
            .setEnableDecoderFallback(true)
        val loadControl = when (prefs.bufferMode()) {
            0 -> DefaultLoadControl.Builder().setBufferDurationsMs(3_000, 12_000, 500, 1_500)
            2 -> DefaultLoadControl.Builder().setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
            else -> DefaultLoadControl.Builder().setBufferDurationsMs(15_000, 50_000, 1_000, 2_500)
        }.setPrioritizeTimeOverSizeThresholds(true).build()
        val extractors = DefaultExtractorsFactory()
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
            )
            .setConstantBitrateSeekingEnabled(true)
        return ExoPlayer.Builder(app, renderers)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(androidx.media3.common.C.WAKE_MODE_NETWORK)
            .setMediaSourceFactory(DefaultMediaSourceFactory(app, extractors).setDataSourceFactory(http))
            .build()
            .also { instance = it }
    }

    /** نفس سطح الفيديو بيتنقل بين المعاينة وملء الشاشة من غير ما يتدمّر. */
    fun textureView(ctx: Context): TextureView {
        val view = texture ?: TextureView(ctx.applicationContext).also { texture = it }
        (view.parent as? ViewGroup)?.removeView(view)
        // نفس السطح مربوط أصلًا: إعادة الربط بتمسح الفريم وبتجمّد الصورة لحظة الرجوع.
        // مستمع السطح اللي ExoPlayer سجّله بيربط تاني لوحده لما الـ TextureView يتركّب.
        if (boundTexture !== view) {
            get(ctx).setVideoTextureView(view)
            boundTexture = view
        }
        return view
    }

    /** البث ده محمّل وشغّال/بيحمّل فعلًا؟ ساعتها ما نعيدش تحميله. */
    fun isLoaded(url: String): Boolean {
        val p = instance ?: return false
        return loadedUrl == url &&
            p.currentMediaItem?.mediaId == url &&
            p.playbackState != Player.STATE_IDLE &&
            p.playbackState != Player.STATE_ENDED
    }

    /** إيقاف مؤقت بس (الخروج من التطبيق): الصوت يقف والبث يفضل جاهز للرجوع. */
    fun pauseOnly() {
        instance?.let {
            it.playWhenReady = false
            it.pause()
        }
    }

    /** إيقاف نهائي: الصوت يقف فورًا وما يكملش في الخلفية. */
    fun stop() {
        suppressUrl = loadedUrl
        // الإيقاف النهائي بينهي الجلسة: دخول القائمة بعد كده يدويًا يشغّل
        // القناة المسترجعة، مش يفضل واقف بإيقاف قديم من جلسة فاتت.
        userPaused = false
        instance?.let {
            it.playWhenReady = false
            it.pause()
            it.stop()
        }
        loadedUrl = null
    }
}

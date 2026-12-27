package com.sc.player.ui.splash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.sc.player.R
import kotlinx.coroutines.delay

/**
 * الداخلة هي المعاينة المعتمدة بالحرف: 24 إطار WebP مستخرجة من
 * splash-preview.mp4 اللي مصطفى وافق عليها (ختم كبير يتكوّن، حلقة دهبية
 * تترسم وتلف، لمعة على SC، اسم SC Player باين)، بتتعرض بالتتابع
 * 100ms للإطار = 2.4 ثانية، وبعدها انتقال ناعم للرئيسية.
 * Cold start بس: الشاشة startDestination والرجوع من الخلفية ما بيعيدش
 * إنشاء الـ Activity فمفيش إعادة.
 */
private val FRAME_RES = intArrayOf(
    R.drawable.splash_f01, R.drawable.splash_f02, R.drawable.splash_f03,
    R.drawable.splash_f04, R.drawable.splash_f05, R.drawable.splash_f06,
    R.drawable.splash_f07, R.drawable.splash_f08, R.drawable.splash_f09,
    R.drawable.splash_f10, R.drawable.splash_f11, R.drawable.splash_f12,
    R.drawable.splash_f13, R.drawable.splash_f14, R.drawable.splash_f15,
    R.drawable.splash_f16, R.drawable.splash_f17, R.drawable.splash_f18,
    R.drawable.splash_f19, R.drawable.splash_f20, R.drawable.splash_f21,
    R.drawable.splash_f22, R.drawable.splash_f23, R.drawable.splash_f24,
)

@Composable
fun SplashScreen(onFinish: () -> Unit) {
    val ctx = LocalContext.current
    // فك الإطارات مرة واحدة؛ كل إطار 960×540 WebP خفيف
    val frames = remember {
        FRAME_RES.map { res ->
            android.graphics.BitmapFactory.decodeResource(ctx.resources, res)?.asImageBitmap()
        }
    }
    var index by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        for (i in frames.indices) {
            index = i
            delay(100)
        }
        delay(250)
        onFinish()
    }

    // الإطار نفسه (16:9) بيتصغّر ويتوسّط على أسود بدل ملء الشاشة والقص:
    // الختم يبقى حوالي 45% من ارتفاع الشاشة واسم SC Player باين تحته كامل.
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF030303))) {
        val bitmap = frames.getOrNull(index) ?: frames.lastOrNull()
        if (bitmap != null) {
            val landscape = maxWidth > maxHeight
            val frameH = if (landscape) maxHeight * 0.84f else (maxWidth * 0.94f) * 9f / 16f
            val frameW = if (landscape) frameH * 16f / 9f else maxWidth * 0.94f
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "SC Player",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.width(frameW).height(frameH),
                )
            }
        }
    }
}

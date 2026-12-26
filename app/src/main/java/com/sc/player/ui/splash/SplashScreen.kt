package com.sc.player.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.ui.theme.SCLogo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private const val SPLASH_MS = 1700L
private val Gold = Color(0xFFD4AF37)
private val GoldLight = Color(0xFFF3D27A)
private val GoldDeep = Color(0xFF9A7418)

/**
 * مقدمة افتتاحية فخمة (cold start بس — الشاشة دي startDestination، والرجوع من الخلفية
 * ما بيعيدش إنشاء الـ Activity فمفيش إعادة).
 *
 * الأنيميشن في اللوجو نفسه: الختم يتكوّن تدريجيًا من القلب لبرّه (كشف دائري)،
 * الحلقة الذهبية تلف وتترسم لحد ما تكتمل حوالين الختم، لمعة تعدّي على SC،
 * والتوهّج ينبض من قلب اللوجو. بعدها اسم SC Player بحروف ذهبية.
 */
@Composable
fun SplashScreen(onFinish: () -> Unit) {
    val form = remember { Animatable(0f) }      // تكوّن الختم + رسم الحلقة
    val glow = remember { Animatable(0f) }      // نبض التوهّج من القلب
    val shine = remember { Animatable(0f) }     // اللمعة على SC
    val word = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { form.animateTo(1f, tween(1150, easing = FastOutSlowInEasing)) }
        launch {
            // نبضتين توهّج من قلب اللوجو أثناء التكوّن
            glow.animateTo(1f, tween(1700, easing = LinearEasing))
        }
        launch {
            delay(750)
            shine.animateTo(1f, tween(600, easing = LinearEasing))
        }
        launch {
            delay(600)
            word.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1000)
            tagline.animateTo(1f, tween(400))
        }
        delay(SPLASH_MS)
        onFinish()
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color(0xFF050505))
                val center = Offset(size.width / 2, size.height * 0.42f)
                // هالة خفيفة ورا الختم بتتنفس مع نبض القلب
                val pulse = (0.5f + 0.5f * sin(glow.value * 2f * PI.toFloat() * 2f - PI.toFloat() / 2f))
                drawCircle(
                    Brush.radialGradient(
                        listOf(
                            Gold.copy(alpha = (0.16f + 0.14f * pulse) * form.value),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.62f,
                    ),
                    radius = size.minDimension * 0.62f,
                    center = center,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(176.dp)
                    .graphicsLayer {
                        // الختم يستقر من دوران بسيط وهو بيتكوّن
                        rotationZ = -10f * (1f - form.value)
                        val s = 0.86f + 0.14f * form.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .drawWithContent {
                        val center = Offset(size.width / 2, size.height / 2)
                        val radius = size.minDimension / 2
                        val f = form.value

                        // 1) الختم يتكوّن من القلب لبرّه: كشف دائري متّسع
                        val reveal = radius * (0.08f + 0.92f * f)
                        val revealPath = Path().apply {
                            addOval(Rect(center.x - reveal, center.y - reveal, center.x + reveal, center.y + reveal))
                        }
                        clipPath(revealPath) {
                            this@drawWithContent.drawContent()

                            // 2) توهّج ينبض من قلب اللوجو نفسه
                            val pulse = (0.5f + 0.5f * sin(glow.value * 2f * PI.toFloat() * 2f - PI.toFloat() / 2f))
                            drawCircle(
                                Brush.radialGradient(
                                    listOf(
                                        GoldLight.copy(alpha = 0.34f * pulse * f),
                                        Gold.copy(alpha = 0.12f * pulse * f),
                                        Color.Transparent,
                                    ),
                                    center = center,
                                    radius = radius * (0.45f + 0.35f * pulse),
                                ),
                                radius = radius,
                                center = center,
                                blendMode = BlendMode.Screen,
                            )

                            // 3) لمعة قطرية تعدّي على SC
                            val w = size.width
                            val x = -w * 0.45f + (w * 1.9f) * shine.value
                            if (shine.value in 0.001f..0.999f) {
                                drawRect(
                                    Brush.linearGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.55f),
                                            GoldLight.copy(alpha = 0.35f),
                                            Color.Transparent,
                                        ),
                                        start = Offset(x - w * 0.20f, 0f),
                                        end = Offset(x + w * 0.20f, size.height * 0.4f),
                                    ),
                                    blendMode = BlendMode.Screen,
                                )
                            }
                        }

                        // 4) الحلقة الذهبية تلف وتترسم لحد ما تكتمل حوالين الختم
                        val ringInset = 3f
                        val ringSize = Size(size.width - ringInset * 2, size.height - ringInset * 2)
                        val ringTopLeft = Offset(ringInset, ringInset)
                        // مسار خافت للحلقة قبل اكتمالها
                        drawArc(
                            color = GoldDeep.copy(alpha = 0.35f * f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = ringTopLeft,
                            size = ringSize,
                            style = Stroke(width = 3f),
                        )
                        // القوس الذهبي المرسوم: يبدأ من فوق ويلف مع التكوّن
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(GoldDeep, GoldLight, Gold, GoldLight, GoldDeep),
                                center = center,
                            ),
                            startAngle = -90f - 140f * (1f - f),
                            sweepAngle = 360f * f,
                            useCenter = false,
                            topLeft = ringTopLeft,
                            size = ringSize,
                            style = Stroke(width = 4.5f, cap = StrokeCap.Round),
                        )
                        // حلقة داخلية أرفع بتلف عكسها وتكتمل بعدها
                        val inner = ((f - 0.25f) / 0.75f).coerceIn(0f, 1f)
                        if (inner > 0f) {
                            val inset2 = 11f
                            drawArc(
                                color = GoldLight.copy(alpha = 0.8f * inner),
                                startAngle = 90f + 120f * (1f - inner),
                                sweepAngle = -360f * inner,
                                useCenter = false,
                                topLeft = Offset(inset2, inset2),
                                size = Size(size.width - inset2 * 2, size.height - inset2 * 2),
                                style = Stroke(width = 2f, cap = StrokeCap.Round),
                            )
                        }
                        // نقطة نور على رأس القوس وهو بيترسم
                        if (f in 0.01f..0.99f) {
                            val ang = Math.toRadians((-90f - 140f * (1f - f) + 360f * f).toDouble())
                            val head = Offset(
                                center.x + (radius - ringInset) * kotlin.math.cos(ang).toFloat(),
                                center.y + (radius - ringInset) * kotlin.math.sin(ang).toFloat(),
                            )
                            drawCircle(GoldLight.copy(alpha = 0.9f), radius = 5f, center = head)
                            drawCircle(Gold.copy(alpha = 0.35f), radius = 11f, center = head)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { SCLogo(176.dp) }
            Spacer(Modifier.height(26.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier.graphicsLayer {
                        alpha = word.value
                        translationY = 24f * (1f - word.value)
                    },
                    horizontalArrangement = Arrangement.Center,
                ) {
                    "SC Player".forEachIndexed { i, ch ->
                        if (ch == ' ') {
                            Spacer(Modifier.width(14.dp))
                        } else {
                            Text(
                                ch.toString(),
                                color = androidx.compose.ui.graphics.lerp(GoldLight, GoldDeep, i / 8f),
                                fontSize = 52.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "IPTV PLAYER",
                color = Gold.copy(alpha = 0.75f),
                fontSize = 13.sp,
                letterSpacing = 6.sp,
                modifier = Modifier.graphicsLayer { alpha = tagline.value },
            )
        }
    }
}

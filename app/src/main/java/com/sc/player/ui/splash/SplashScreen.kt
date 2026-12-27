package com.sc.player.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val Gold = Color(0xFFD4AF37)
private val GoldLight = Color(0xFFF3D27A)
private val GoldDeep = Color(0xFF9A7418)

/**
 * الداخلة زي معاينة الفيديو المعتمدة بالحرف: شاشة سودا، ختم كبير في النص
 * يتكوّن من القلب، حلقة دهبية سميكة تترسم وتلف حواليه بنقطة نور على راسها،
 * لمعة تعدي على SC، توهج، واسم SC Player دهبي كبير تحت الختم وIPTV PLAYER
 * تحته، ويفضلوا باينين لحد نهاية الداخلة (2.6 ثانية).
 *
 * التخطيط متجاوب: حجم الختم والخط محسوبين من أصغر بعد للشاشة، ففي
 * اللاندسكيب (ارتفاع قليل) كل حاجة بتفضل جوه الشاشة ومفيش حاجة بتتقطع.
 * Cold start بس: الشاشة startDestination والرجوع من الخلفية ما بيعيدش
 * إنشاء الـ Activity فمفيش إعادة.
 */
@Composable
fun SplashScreen(onFinish: () -> Unit) {
    val form = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val shine = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { form.animateTo(1f, tween(1700, easing = FastOutSlowInEasing)) }
        launch { glow.animateTo(1f, tween(2600, easing = LinearEasing)) }
        launch { delay(1150); shine.animateTo(1f, tween(650, easing = LinearEasing)) }
        launch { delay(1000); word.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
        delay(2600)
        onFinish()
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0xFF030303)),
        contentAlignment = Alignment.Center,
    ) {
        // الختم 52% من الارتفاع في اللاندسكيب، وبحد أقصى 300dp في البورتريه/التلفزيون
        val sealDp = min(min(maxHeight.value * 0.52f, maxWidth.value * 0.62f), 300f).dp
        val ringBoxDp = sealDp * 1.14f
        val nameSp = (sealDp.value * 0.24f).coerceIn(30f, 58f).sp
        val tagSp = (sealDp.value * 0.062f).coerceIn(10f, 15f).sp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(ringBoxDp)
                    .drawBehind {
                        val center = Offset(size.width / 2, size.height / 2)
                        val pulse = 0.5f + 0.5f * sin(glow.value * 4f * PI.toFloat() - PI.toFloat() / 2f)
                        drawCircle(
                            Brush.radialGradient(
                                listOf(
                                    Gold.copy(alpha = (0.20f + 0.16f * pulse) * form.value),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = size.minDimension * 0.72f,
                            ),
                            radius = size.minDimension * 0.72f,
                            center = center,
                        )
                    }
                    .drawWithContent {
                        drawContent()
                        val center = Offset(size.width / 2, size.height / 2)
                        val radius = size.minDimension / 2 - 6f
                        val f = form.value
                        // حلقة دهبية سميكة تترسم وتلف حوالين الختم من فوق
                        drawArc(
                            color = GoldDeep.copy(alpha = 0.30f * f),
                            startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2, radius * 2),
                            style = Stroke(width = 10f),
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(GoldDeep, GoldLight, Gold, GoldLight, GoldDeep),
                                center = center,
                            ),
                            startAngle = -90f, sweepAngle = 360f * f, useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2, radius * 2),
                            style = Stroke(width = 10f, cap = StrokeCap.Round),
                        )
                        // نقطة نور على راس الحلقة وهي بتترسم
                        if (f in 0.01f..0.99f) {
                            val ang = Math.toRadians((-90f + 360f * f).toDouble())
                            val head = Offset(
                                center.x + radius * cos(ang).toFloat(),
                                center.y + radius * sin(ang).toFloat(),
                            )
                            drawCircle(Gold.copy(alpha = 0.35f), radius = 16f, center = head)
                            drawCircle(GoldLight, radius = 7f, center = head)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(sealDp)
                        .graphicsLayer {
                            val s = 0.55f + 0.45f * form.value
                            scaleX = s; scaleY = s
                            alpha = 0.25f + 0.75f * form.value
                        }
                        .clip(CircleShape)
                        .drawWithContent {
                            val center = Offset(size.width / 2, size.height / 2)
                            val radius = size.minDimension / 2
                            val reveal = radius * (0.10f + 0.90f * form.value)
                            val path = Path().apply {
                                addOval(Rect(center.x - reveal, center.y - reveal, center.x + reveal, center.y + reveal))
                            }
                            clipPath(path) {
                                this@drawWithContent.drawContent()
                                // لمعة تعدي على SC
                                val w = size.width
                                val x = -w * 0.45f + w * 1.9f * shine.value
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
                        },
                    contentAlignment = Alignment.Center,
                ) { SCLogo(sealDp) }
            }
            Spacer(Modifier.height(sealDp * 0.09f))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    "SC Player",
                    color = GoldLight,
                    fontSize = nameSp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = word.value
                        translationY = 18f * (1f - word.value)
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "I P T V   P L A Y E R",
                color = Gold.copy(alpha = 0.85f),
                fontSize = tagSp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.graphicsLayer { alpha = word.value },
            )
        }
    }
}

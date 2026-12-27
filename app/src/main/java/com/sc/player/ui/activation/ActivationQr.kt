package com.sc.player.ui.activation

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.sc.player.data.Activation
import com.sc.player.ui.theme.TextMuted

private val QrGold = Color(0xFFFFD36B)

/**
 * QR موقع التفعيل: بيولّد QR من Activation.ACTIVATE_URL.
 * لحد ما الموقع يتنشر والرابط يتحط، بيظهر مكان محجوز أنيق
 * مكتوب «QR موقع التفعيل» وتحته «موقع التفعيل قريبًا» من غير ما يكسر الشكل.
 * أول ما الرابط يتحط في الثابت، الـ QR واسم الموقع تحته يشتغلوا على طول.
 */
@Composable
fun ActivationQr(size: Dp = 92.dp, modifier: Modifier = Modifier, english: Boolean = false) {
    val url = Activation.ACTIVATE_URL.trim()
    val bmp = remember(url) { if (url.isBlank()) null else runCatching { makeQr(url) }.getOrNull() }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.widthIn(max = size + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (bmp != null) {
            Box(
                Modifier.size(size).clip(shape).background(Color.White).padding(7.dp),
            ) {
                Image(
                    bitmap = bmp, contentDescription = if (english) "Activation QR" else "QR موقع التفعيل",
                    modifier = Modifier.fillMaxSize(), filterQuality = FilterQuality.None,
                )
            }
        } else {
            // مكان محجوز بشكل QR احترافي: إطار دهبي ونمط مربعات مرسوم
            Box(
                Modifier.size(size).clip(shape)
                    .background(Color(0xFF100D07))
                    .border(1.5.dp, QrGold.copy(alpha = 0.8f), shape)
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val n = 9
                    val cell = this.size.width / n
                    val gold = QrGold.copy(alpha = 0.85f)
                    val faint = QrGold.copy(alpha = 0.28f)
                    for (y in 0 until n) for (x in 0 until n) {
                        val corner = (x < 3 && y < 3) || (x >= n - 3 && y < 3) || (x < 3 && y >= n - 3)
                        val on = corner || ((x * 7 + y * 13 + x * y) % 3 == 0)
                        if (on) drawRect(
                            if (corner) gold else faint,
                            topLeft = Offset(x * cell + 1f, y * cell + 1f),
                            size = Size(cell - 2f, cell - 2f),
                        )
                    }
                }
            }
        }
        Text(
            if (url.isBlank()) (if (english) "Activation QR — Coming Soon" else "QR موقع التفعيل — قريبًا")
            else url.removePrefix("https://").removePrefix("http://").trimEnd('/'),
            color = if (url.isBlank()) TextMuted else QrGold,
            fontSize = if (size < 60.dp) 9.sp else 11.sp, lineHeight = if (size < 60.dp) 11.sp else 14.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun makeQr(text: String): ImageBitmap {
    val m = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.CHARACTER_SET to "UTF-8"),
    )
    val w = m.width
    val h = m.height
    val px = IntArray(w * h) { if (m[it % w, it / w]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    bmp.setPixels(px, 0, w, 0, 0, w, h)
    return bmp.asImageBitmap()
}

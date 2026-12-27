package com.sc.player.ui.activation

import android.graphics.Bitmap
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
fun ActivationQr(size: Dp = 92.dp, modifier: Modifier = Modifier) {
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
                    bitmap = bmp, contentDescription = "QR موقع التفعيل",
                    modifier = Modifier.fillMaxSize(), filterQuality = FilterQuality.None,
                )
            }
        } else {
            Box(
                Modifier.size(size).clip(shape)
                    .background(QrGold.copy(alpha = 0.08f))
                    .border(1.dp, QrGold.copy(alpha = 0.55f), shape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("▦", color = QrGold, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text(
                        "QR موقع التفعيل",
                        color = QrGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center, maxLines = 2,
                    )
                }
            }
        }
        Text(
            if (url.isBlank()) "موقع التفعيل قريبًا"
            else url.removePrefix("https://").removePrefix("http://").trimEnd('/'),
            color = if (url.isBlank()) TextMuted else QrGold,
            fontSize = 11.sp, fontWeight = FontWeight.Bold,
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

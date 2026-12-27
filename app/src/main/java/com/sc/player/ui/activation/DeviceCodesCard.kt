package com.sc.player.ui.activation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.data.Activation
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted

private val Gold = Color(0xFFFFD36B)

/**
 * كارت بيانات تفعيل الجهاز: MAC + PIN بخط واضح ونسخ لكل واحد.
 * التفعيل عبر موقع/لوحة التحكم، فمفيش زر واتساب.
 */
@Composable
fun DeviceCodesCard(modifier: Modifier = Modifier, compact: Boolean = false) {
    val ctx = LocalContext.current
    val mac = remember { Activation.mac(ctx) }
    val pin = remember { Activation.deviceKey(ctx) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Color(0xFF17130C))
            .border(1.dp, Gold.copy(alpha = 0.45f), shape)
            .padding(horizontal = 14.dp, vertical = if (compact) 7.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
        Text(
            "بيانات الجهاز",
            color = Gold, fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.ExtraBold, lineHeight = if (compact) 19.sp else 21.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        CodeRow("MAC Device", mac, compact) { copy(ctx, "MAC", mac) }
        CodeRow("PIN Device", pin, compact) { copy(ctx, "PIN", pin) }
    }
}

/** صف واحد: عنوان ثابت + قيمة + نسخ، من غير تداخل. */
@Composable
private fun CodeRow(label: String, value: String, compact: Boolean = false, onCopy: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (compact) 36.dp else 46.dp).clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 12.dp, vertical = if (compact) 5.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            label, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(if (compact) 76.dp else 84.dp),
        )
        Text(
            value, color = TextMain, fontSize = if (compact) 14.sp else 15.sp, fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace, lineHeight = if (compact) 19.sp else 22.sp,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.16f))
                .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(50))
                .clickable(onClick = onCopy)
                .padding(horizontal = 14.dp, vertical = if (compact) 4.dp else 7.dp),
        ) { Text("نسخ", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

private fun copy(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(ctx, "تم نسخ $label", Toast.LENGTH_SHORT).show()
}

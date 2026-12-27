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
fun DeviceCodesCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val mac = remember { Activation.mac(ctx) }
    val pin = remember { Activation.deviceKey(ctx) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Color(0xFF17130C))
            .border(1.dp, Gold.copy(alpha = 0.45f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "بيانات تفعيل الجهاز",
            color = Gold, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 21.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        CodeRow("MAC الجهاز", mac) { copy(ctx, "MAC", mac) }
        CodeRow("PIN / Device Key", pin) { copy(ctx, "PIN", pin) }
        Text(
            "التفعيل من موقع/لوحة التحكم باستخدام البيانات دي",
            color = TextMuted, fontSize = 13.sp, lineHeight = 17.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** صف واحد: عنوان ثابت + قيمة + نسخ، من غير تداخل. */
@Composable
private fun CodeRow(label: String, value: String, onCopy: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            label, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(96.dp),
        )
        Text(
            value, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace, lineHeight = 22.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.16f))
                .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(50))
                .clickable(onClick = onCopy)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) { Text("نسخ", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

private fun copy(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(ctx, "تم نسخ $label", Toast.LENGTH_SHORT).show()
}

package com.sc.player.ui.activation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.data.Activation
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted

private val Gold = Color(0xFFFFD36B)
private val Gold2 = Color(0xFFFF9F1C)

/**
 * كارت بيانات تفعيل الجهاز: MAC + PIN (Device Key) بخط كبير ونسخ لكل واحد
 * وواتساب/مشاركة. القيم من Activation نفسها اللي نظام التفعيل بيستخدمها
 * (MAC = Premium.deviceCode، وPIN = Device Key الثابت المحفوظ)، فمطابقة دايمًا.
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
            color = Gold, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        CodeRow("MAC الجهاز", mac) { copy(ctx, "MAC", mac) }
        CodeRow("PIN / Device Key", pin) { copy(ctx, "PIN", pin) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Gold, Gold2)))
                    .clickable {
                        val text = "تفعيل SC Player\nMAC: $mac\nPIN: $pin"
                        runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/2${Activation.WHATSAPP}?text=${Uri.encode(text)}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("إرسال واتساب", color = Color(0xFF3A2400), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold) }
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Gold.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .clickable {
                        val text = "تفعيل SC Player\nMAC: $mac\nPIN: $pin"
                        runCatching {
                            ctx.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                                    "مشاركة بيانات التفعيل",
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("مشاركة", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun CodeRow(label: String, value: String, onCopy: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                value, color = TextMain, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace, maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.16f))
                    .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .clickable(onClick = onCopy)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) { Text("نسخ", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

private fun copy(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(ctx, "تم نسخ $label", Toast.LENGTH_SHORT).show()
}

package com.sc.player.ui.activation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.data.Activation
import com.sc.player.ui.theme.SCLogo

private val Gold = Color(0xFFD4AF37)
private val Charcoal = Color(0xFF0B0B0F)

/**
 * شاشة قفل انتهاء التجربة/الاشتراك: تعرض MAC + Device Key للعميل
 * عشان يبعتهم لمصطفى واتساب ويفعّله من لوحة التحكم.
 */
@Composable
fun LockScreen(onRetry: () -> Unit) {
    val ctx = LocalContext.current
    val mac = remember { Activation.mac(ctx) }
    val key = remember { Activation.deviceKey(ctx) }
    val blocked = Activation.state == Activation.State.BLOCKED

    Box(
        Modifier.fillMaxSize().background(Charcoal).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SCLogo(110.dp)
            Spacer(Modifier.height(16.dp))
            Text("SC Player", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                if (blocked) "تم إيقاف هذا الجهاز" else "انتهت فترة التجربة المجانية",
                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "للتفعيل ابعت الـ MAC والـ Device Key على واتساب ${Activation.WHATSAPP}",
                color = Color(0xFFB8B2A7), fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            CodeBox("MAC الجهاز", mac)
            Spacer(Modifier.height(10.dp))
            CodeBox("Device Key", key)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        val text = "تفعيل SC Player\nMAC: $mac\nDevice Key: $key"
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://wa.me/2${Activation.WHATSAPP}?text=${Uri.encode(text)}"),
                        )
                        runCatching { ctx.startActivity(intent) }
                            .onFailure { Toast.makeText(ctx, "واتساب غير متاح", Toast.LENGTH_SHORT).show() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("تفعيل عبر واتساب", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("SC Player", "MAC: $mac\nDevice Key: $key"))
                        Toast.makeText(ctx, "تم النسخ", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(14.dp),
                ) { Text("نسخ البيانات", color = Gold) }
                OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(14.dp)) {
                    Text(if (Activation.checking) "جاري التحقق…" else "تحققت، جرّب تاني", color = Gold)
                }
            }
        }
    }
}

@Composable
private fun CodeBox(label: String, value: String) {
    Column(
        Modifier
            .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .background(Color(0xFF15151C), RoundedCornerShape(14.dp))
            .padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = Color(0xFFB8B2A7), fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

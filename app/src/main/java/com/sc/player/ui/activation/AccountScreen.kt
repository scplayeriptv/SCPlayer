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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.sc.player.data.PlaylistRepository
import com.sc.player.ui.theme.SCLogo
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Gold = Color(0xFFFFD36B)
private val Gold2 = Color(0xFFFF9F1C)

/**
 * شاشة «حسابي / Account» زي Pablo: بيانات الحساب والتفعيل في مكان واحد.
 * كل البيانات حقيقية من نظام التفعيل (Activation) والقائمة الحالية.
 */
@Composable
fun AccountScreen(playlistId: String) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SCLogo(72.dp)
        Text("حسابي", color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Text("Account", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        AccountCard(playlistId, Modifier.widthIn(max = 620.dp).fillMaxWidth())
    }
}

/** كارت بيانات الحساب، بيستخدم في شاشة حسابي وفي الإعدادات ← الحساب. */
@Composable
fun AccountCard(playlistId: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Activation.check(ctx) }
    val mac = remember { Activation.mac(ctx) }
    val pin = remember { Activation.deviceKey(ctx) }
    val activeCode = remember { Activation.activeCode(ctx) }
    val playlistName = remember(playlistId) {
        PlaylistRepository(ctx.applicationContext).playlists()
            .firstOrNull { it.id == playlistId }?.name.orEmpty().ifBlank { "—" }
    }
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
            .getOrNull().orEmpty().ifBlank { "—" }
    }
    val statusText = when (Activation.state) {
        Activation.State.TRIAL -> {
            val d = Activation.daysLeft()
            if (d >= 0) "تجربة مجانية — باقي $d يوم" else "تجربة مجانية"
        }
        Activation.State.ACTIVE -> when (Activation.plan) {
            "lifetime" -> "مفعّل — مدى الحياة"
            "year" -> "مفعّل — سنة"
            "month" -> "مفعّل — شهر"
            else -> "مفعّل"
        }
        Activation.State.EXPIRED -> "منتهي — يحتاج تفعيل"
        Activation.State.BLOCKED -> "موقوف"
        Activation.State.OFFLINE -> "غير متصل — آخر حالة محفوظة"
        Activation.State.UNKNOWN ->
            if (Activation.lockEnabled) "جاري التحقق…" else "تجربة مجانية — 7 أيام"
    }
    val expireText = when {
        Activation.plan == "lifetime" && Activation.state == Activation.State.ACTIVE -> "مدى الحياة"
        Activation.expiresAt > 0L -> {
            val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(Activation.expiresAt))
            val d = Activation.daysLeft()
            if (d >= 0) "$date — باقي $d يوم" else date
        }
        else -> "—"
    }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape).background(Color(0xFF17130C))
            .border(1.dp, Gold.copy(alpha = 0.45f), shape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "بيانات الحساب — Account Info", color = Gold, fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        InfoRow("كود التفعيل — Active Code", activeCode, mono = true) { copy(ctx, "Active Code", activeCode) }
        InfoRow("حالة الاشتراك", statusText)
        InfoRow("تاريخ الانتهاء — Expire Date", expireText)
        InfoRow("MAC Address", mac, mono = true) { copy(ctx, "MAC", mac) }
        InfoRow("PIN / Device Key", pin, mono = true) { copy(ctx, "PIN", pin) }
        InfoRow("القائمة الحالية", playlistName)
        InfoRow("إصدار التطبيق — Version", version)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Gold, Gold2)))
                    .clickable {
                        val text = "تفعيل SC Player\nActive Code: $activeCode\nMAC: $mac\nPIN: $pin"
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
                    .clickable { Activation.check(ctx) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (Activation.checking) "جاري التحقق…" else "تحديث الحالة",
                    color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, mono: Boolean = false, onCopy: (() -> Unit)? = null) {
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
                value, color = TextMain, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                maxLines = 1, modifier = Modifier.weight(1f),
            )
            if (onCopy != null) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.16f))
                        .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) { Text("نسخ", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

private fun copy(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(ctx, "تم نسخ $label", Toast.LENGTH_SHORT).show()
}

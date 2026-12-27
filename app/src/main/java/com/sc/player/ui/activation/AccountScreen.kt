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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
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
private val Charcoal = Color(0xFF0B0B0F)
private val Panel = Color(0xFF17130C)

/**
 * شاشة «حسابي / Account»: خلفية فحمي نظيفة من غير خطوط قطرية،
 * كل البيانات في شاشة واحدة من غير scroll ومن غير تداخل.
 * التفعيل عبر موقع/لوحة التحكم، فمفيش زر واتساب.
 */
@Composable
fun AccountScreen(playlistId: String) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF14110A), Charcoal, Color(0xFF050506))),
        ).padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        val wide = maxWidth > maxHeight
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SCLogo(if (wide) 40.dp else 54.dp)
                Column {
                    Text("حسابي", color = TextMain, fontSize = if (wide) 21.sp else 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 25.sp)
                    Text("Account", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp)
                }
            }
            AccountCard(playlistId, Modifier.fillMaxWidth().weight(1f), fillHeight = true)
        }
    }
}

/** كارت بيانات الحساب: شبكة صفوف واضحة، بيستخدم في حسابي وفي الإعدادات ← الحساب. */
@Composable
fun AccountCard(playlistId: String, modifier: Modifier = Modifier, fillHeight: Boolean = false) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Activation.check(ctx) }
    val mac = remember { Activation.mac(ctx) }
    val pin = remember { Activation.deviceKey(ctx) }
    val playlistName = remember(playlistId) {
        PlaylistRepository(ctx.applicationContext).playlists()
            .firstOrNull { it.id == playlistId }?.name.orEmpty().ifBlank { "—" }
    }
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
            .getOrNull().orEmpty().ifBlank { "—" }
    }
    // تاريخ الانتهاء الفعلي: من السيرفر، أو بداية التجربة + 7 أيام (مش «—» أبدًا)
    val expiresAt = Activation.effectiveExpiresAt(ctx)
    val daysLeft = Activation.effectiveDaysLeft(ctx)
    val statusText = when (Activation.state) {
        Activation.State.ACTIVE -> when (Activation.plan) {
            "lifetime" -> "مفعّل — مدى الحياة"
            "year" -> "مفعّل — سنة"
            "month" -> "مفعّل — شهر"
            else -> "مفعّل"
        }
        Activation.State.EXPIRED -> "منتهي — يحتاج تفعيل"
        Activation.State.BLOCKED -> "موقوف"
        Activation.State.OFFLINE -> "غير متصل — آخر حالة محفوظة"
        else -> if (daysLeft >= 0) "تجربة مجانية — باقي $daysLeft يوم" else "تجربة مجانية — 7 أيام"
    }
    val expireText = when {
        Activation.state == Activation.State.ACTIVE && Activation.plan == "lifetime" -> "مدى الحياة"
        expiresAt > 0L -> {
            val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(expiresAt))
            if (daysLeft >= 0) "$date — باقي $daysLeft يوم" else date
        }
        else -> "—"
    }
    val deviceRows = listOf(
        AccountRowData("MAC Device", mac, true, "MAC"),
        AccountRowData("PIN Device", pin, true, "PIN"),
    )
    val customerRows = listOf(
        AccountRowData("حالة الاشتراك", statusText, false, null),
        AccountRowData("تاريخ الانتهاء — Expire Date", expireText, false, null),
        AccountRowData("القائمة الحالية", playlistName, false, null),
        AccountRowData("إصدار التطبيق — Version", version, false, null),
    )
    val shape = RoundedCornerShape(20.dp)
    BoxWithConstraints(
        modifier.clip(shape).background(Panel)
            .border(1.dp, Gold.copy(alpha = 0.45f), shape).padding(14.dp),
    ) {
        val twoCols = maxWidth > 560.dp
        // شاشة قصيرة (موبايل بالعرض): أحجام مضغوطة محسوبة عشان كل قيمة
        // وزر يبانوا كاملين — الصفوف ما بتتضغطش بـ weight أقل من محتواها
        val compact = fillHeight && maxHeight < 430.dp
        Column(
            if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            if (twoCols) {
                Row(
                    Modifier.fillMaxWidth().then(if (fillHeight) Modifier.weight(1f) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // قسم بيانات الجهاز
                    Column(
                        Modifier.weight(1f).then(if (fillHeight) Modifier.fillMaxHeight() else Modifier),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionTitle("بيانات الجهاز", compact)
                        deviceRows.forEach { r ->
                            InfoRow(r.label, r.value, r.mono, compact) {
                                r.copyLabel?.let { copy(ctx, it, r.value) }
                            }
                        }
                        Box(
                            Modifier.fillMaxWidth().then(if (fillHeight) Modifier.weight(2f) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) { ActivationQr(if (compact) 62.dp else 96.dp) }
                    }
                    // قسم حساب العميل
                    Column(
                        Modifier.weight(1f).then(if (fillHeight) Modifier.fillMaxHeight() else Modifier),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionTitle("حساب العميل", compact)
                        customerRows.forEach { r ->
                            InfoRow(r.label, r.value, r.mono, compact) {
                                r.copyLabel?.let { copy(ctx, it, r.value) }
                            }
                        }
                        if (fillHeight) Box(Modifier.weight(1f))
                    }
                }
            } else {
                SectionTitle("بيانات الجهاز", compact)
                deviceRows.forEach { r ->
                    InfoRow(r.label, r.value, r.mono, compact) {
                        r.copyLabel?.let { copy(ctx, it, r.value) }
                    }
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ActivationQr(if (compact) 62.dp else 84.dp)
                }
                SectionTitle("حساب العميل", compact)
                customerRows.forEach { r ->
                    InfoRow(r.label, r.value, r.mono, compact) {
                        r.copyLabel?.let { copy(ctx, it, r.value) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(if (compact) 40.dp else 46.dp).clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Gold, Gold2)))
                        .clickable {
                            copy(ctx, "بيانات التفعيل", "MAC Device: $mac\nPIN Device: $pin")
                        },
                    contentAlignment = Alignment.Center,
                ) { Text("نسخ بيانات التفعيل", color = Color(0xFF3A2400), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1) }
                Box(
                    Modifier.weight(1f).height(if (compact) 40.dp else 46.dp).clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Gold.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .clickable { Activation.check(ctx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (Activation.checking) "جاري التحقق…" else "تحديث الحالة",
                        color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** صف واحد: عنوان فوق وقيمة كاملة تحته + نسخ، من غير قص ولا تداخل. */
@Composable
private fun SectionTitle(text: String, compact: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(Gold.copy(alpha = 0.14f))
            .border(1.dp, Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.width(4.dp).height(if (compact) 15.dp else 18.dp)).clip(RoundedCornerShape(2.dp)).background(Gold))
        Text(text, color = Gold, fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.ExtraBold, lineHeight = if (compact) 19.sp else 21.sp, maxLines = 1)
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    mono: Boolean,
    compact: Boolean = false,
    onCopy: () -> Unit,
) {
    val hasCopy = label.startsWith("MAC") || label.startsWith("PIN")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 7.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label, color = TextMuted, fontSize = if (compact) 10.sp else 11.sp, fontWeight = FontWeight.Bold,
            lineHeight = if (compact) 13.sp else 14.sp, maxLines = 1,
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                value, color = TextMain, fontSize = if (compact) 14.sp else if (mono) 16.sp else 15.sp,
                fontWeight = FontWeight.ExtraBold, lineHeight = if (compact) 18.sp else 20.sp,
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f),
            )
            if (hasCopy) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.16f))
                        .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 6.dp),
                ) { Text("نسخ", color = Gold, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
    }
}

private fun copy(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(ctx, "تم نسخ $label", Toast.LENGTH_SHORT).show()
}

private data class AccountRowData(val label: String, val value: String, val mono: Boolean, val copyLabel: String?)

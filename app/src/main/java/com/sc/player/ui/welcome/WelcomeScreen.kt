package com.sc.player.ui.welcome

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.data.Activation
import com.sc.player.data.update.UpdateInfo
import com.sc.player.data.update.Updater
import com.sc.player.ui.activation.ActivationQr
import com.sc.player.ui.theme.SCLogo
import com.sc.player.ui.update.UpdateDialog
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

private val WelcomeGold = Color(0xFFFFD36B)
private val WelcomeGoldDeep = Color(0xFFFF9F1C)
private val WelcomeCream = Color(0xFFFFF6E0)
private val WelcomeMuted = Color(0xFFCBBFA3)
private val WelcomePanel = Color(0xFF14100A)
private val WelcomeCard = Color(0xFF1B150C)
private val WelcomeInk = Color(0xFF3A2400)
private val WelcomeGoldBrush = Brush.horizontalGradient(
    listOf(Color(0xFFB8860B), WelcomeGold, Color(0xFFFFF0B3), WelcomeGoldDeep),
)

/**
 * شاشة أول فتح مطابقة للموك اب المعتمد من مصطفى (2026-12-27):
 * لوحتان landscape — شمال: الختم الملكي كامل وكلمة SC Player بشكل احترافي
 * مميز وشعار «تجربة مشاهدة بلا حدود» والمنصات تحت؛ يمين: خطوات التفعيل
 * وMAC/PIN بخط كبير وQR واسم موقع التفعيل وزر التجربة المجانية.
 * النصوص عربية احترافية، من غير تداخل ولا قص، والهوية فحمي/دهبي ثابتة
 * مهما كان الثيم المختار. اللي عنده قائمة محفوظة ما بيشوفش الشاشة دي.
 */
@Composable
fun WelcomeScreen(
    onAddXtream: () -> Unit,
    onAddM3u: () -> Unit,
    onSettings: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // فحص تحديث يدوي من شاشة الترحيب نفسها: الشاشة دي ما تحبسش حد —
    // إعدادات وفحص تحديثات متاحين من أول فتح حتى من غير قائمة محفوظة.
    // (الفحص التلقائي عند الفتح شغال عالميًا في AppNav وبيعرض نفس النافذة.)
    var manualUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    fun checkUpdateNow() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val info = runCatching { Updater(ctx).check() }.getOrNull()
            checkingUpdate = false
            if (info != null) manualUpdate = info
            else Toast.makeText(ctx, "أنت على أحدث إصدار", Toast.LENGTH_SHORT).show()
        }
    }
    manualUpdate?.let { UpdateDialog(it, onDismiss = { manualUpdate = null }) }
    LaunchedEffect(Unit) { Activation.check(ctx) }
    val mac = remember { Activation.mac(ctx) }
    val pin = remember { Activation.deviceKey(ctx) }
    val activeCode = remember { Activation.activeCode(ctx) }
    val daysLeft = Activation.effectiveDaysLeft(ctx)
    val trialButton = when {
        Activation.state == Activation.State.ACTIVE -> "اشتراكك مفعّل — أضف قائمتك وابدأ"
        daysLeft in 0..7 -> "ابدأ التجربة المجانية 7 أيام — باقي $daysLeft يوم"
        else -> "ابدأ التجربة المجانية 7 أيام"
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                listOf(Color(0xFF241A0C), Color(0xFF0A0805), Color(0xFF050403)),
            ),
        ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth >= 640.dp
            val compact = maxHeight < 500.dp
            if (wide) {
                // ترتيب اللوحتين زي الموك اب بالظبط مهما كانت لغة الجهاز:
                // الهوية شمال ولوحة التفعيل يمين.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IdentityPanel(compact, Modifier.weight(1.3f).fillMaxHeight())
                        ActivationPanel(
                            mac, pin, activeCode, trialButton, compact,
                            onAddXtream, onAddM3u, onSettings, checkingUpdate, ::checkUpdateNow,
                            Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    IdentityPanel(compact = false, Modifier.fillMaxWidth().widthIn(max = 560.dp))
                    ActivationPanel(
                        mac, pin, activeCode, trialButton, compact = false,
                        onAddXtream, onAddM3u, onSettings, checkingUpdate, ::checkUpdateNow,
                        Modifier.fillMaxWidth().widthIn(max = 560.dp),
                    )
                }
            }
        }
        // أيقونة إعدادات واضحة في ركن الشاشة: مخرج دائم من شاشة الترحيب.
        var gearFocused by remember { mutableStateOf(false) }
        Box(
            Modifier.align(Alignment.TopEnd).padding(14.dp)
                .size(48.dp)
                .onFocusChanged { gearFocused = it.isFocused }
                .focusable()
                .clip(CircleShape)
                .background(WelcomeGold.copy(alpha = if (gearFocused) 0.30f else 0.14f))
                .border(
                    if (gearFocused) 2.dp else 1.dp,
                    WelcomeGold.copy(alpha = if (gearFocused) 1f else 0.6f),
                    CircleShape,
                )
                .clickable(role = Role.Button, onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Text("⚙", color = WelcomeGold, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** اللوحة الشمال: الختم الملكي كامل + SC Player مميزة + الشعار + المنصات. */
@Composable
private fun IdentityPanel(compact: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SCLogo(if (compact) 104.dp else 148.dp)
        Text(
            "SC Player",
            fontSize = if (compact) 34.sp else 44.sp,
            lineHeight = if (compact) 40.sp else 52.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Serif,
            letterSpacing = 5.sp,
            style = TextStyle(brush = WelcomeGoldBrush),
            maxLines = 1,
        )
        GoldDivider(Modifier.width(if (compact) 190.dp else 240.dp))
        Box(Modifier.height(if (compact) 6.dp else 10.dp))
        Text(
            "تجربة مشاهدة بلا حدود",
            color = WelcomeCream,
            fontSize = if (compact) 27.sp else 36.sp,
            lineHeight = if (compact) 34.sp else 46.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            "مشغّل وسائط احترافي لقائمتك الخاصة على كل أجهزتك",
            color = WelcomeMuted,
            fontSize = if (compact) 13.sp else 15.sp,
            lineHeight = if (compact) 18.sp else 22.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.widthIn(max = 430.dp),
        )
        Box(Modifier.height(if (compact) 10.dp else 18.dp))
        Text(
            "متوفر على:",
            color = WelcomeMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        )
        Box(Modifier.height(4.dp))
        Text(
            "SAMSUNG  |  LG webOS  |  Android TV  |  Google Play",
            color = WelcomeCream,
            fontSize = if (compact) 13.sp else 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.height(6.dp))
        Text(
            "SC Player مشغّل وسائط فقط، ولا يوفّر أي قنوات أو محتوى.",
            color = WelcomeMuted.copy(alpha = 0.8f), fontSize = 11.sp, lineHeight = 15.sp,
            textAlign = TextAlign.Center, maxLines = 1,
        )
    }
}

/** اللوحة اليمين: خطوات التفعيل + بيانات الجهاز + QR + زر التجربة. */
@Composable
private fun ActivationPanel(
    mac: String,
    pin: String,
    activeCode: String,
    trialButton: String,
    compact: Boolean,
    onAddXtream: () -> Unit,
    onAddM3u: () -> Unit,
    onSettings: () -> Unit,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.clip(shape).background(WelcomePanel.copy(alpha = 0.92f))
            .border(1.dp, WelcomeGold.copy(alpha = 0.6f), shape)
            .padding(horizontal = 20.dp, vertical = if (compact) 12.dp else 18.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "♛",
            color = WelcomeGold, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "للبدء في استخدام التطبيق",
            color = WelcomeCream,
            fontSize = if (compact) 21.sp else 25.sp,
            lineHeight = if (compact) 27.sp else 32.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
        GoldDivider(Modifier.width(150.dp).align(Alignment.CenterHorizontally))
        Box(Modifier.height(if (compact) 6.dp else 10.dp))
        StepRow("1", "ادخل موقع التفعيل", "◎", compact)
        StepRow("2", "سجّل ببيانات جهازك", "▣", compact)
        StepRow("3", "أضف قائمتك وابدأ المشاهدة", "☰", compact)
        Box(Modifier.height(if (compact) 8.dp else 12.dp))

        // كارت بيانات الجهاز: MAC وPIN بخط كبير ونسخ لكل واحد.
        val cardShape = RoundedCornerShape(16.dp)
        Column(
            Modifier.fillMaxWidth().clip(cardShape).background(WelcomeCard)
                .border(1.dp, WelcomeGold.copy(alpha = 0.45f), cardShape)
                .padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp),
        ) {
            DeviceRow("MAC Device", "ID", mac, compact) { copyText(ctx, "MAC", mac) }
            Box(Modifier.fillMaxWidth().height(1.dp).background(WelcomeGold.copy(alpha = 0.25f)))
            DeviceRow("PIN Device", "PIN", pin, compact) { copyText(ctx, "PIN", pin) }
        }
        Box(Modifier.height(if (compact) 8.dp else 12.dp))

        // QR موقع التفعيل واسم الموقع تحته + شرح المسح.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "امسح الرمز بكاميرا هاتفك لتفعيل التطبيق بسرعة وأمان",
                color = WelcomeMuted,
                fontSize = if (compact) 12.sp else 13.sp,
                lineHeight = if (compact) 17.sp else 19.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            ActivationQr(if (compact) 72.dp else 88.dp)
        }
        Box(Modifier.height(if (compact) 8.dp else 12.dp))

        GoldButton(trialButton, compact, onAddXtream)
        Box(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlineButton("إضافة Xtream", Modifier.weight(1f), onAddXtream)
            OutlineButton("إضافة M3U", Modifier.weight(1f), onAddM3u)
            OutlineButton("نسخ بياناتي", Modifier.weight(1f)) {
                copyText(ctx, "بيانات التفعيل", "Active Code: $activeCode\nMAC: $mac\nPIN: $pin")
            }
        }
        Box(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlineButton("⚙ الإعدادات", Modifier.weight(1f), onSettings)
            OutlineButton(
                if (checkingUpdate) "جاري الفحص…" else "فحص التحديثات",
                Modifier.weight(1f), onCheckUpdate,
            )
        }
    }
}

@Composable
private fun StepRow(number: String, text: String, glyph: String, compact: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = if (compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(glyph, color = WelcomeGold, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            text, color = WelcomeCream,
            fontSize = if (compact) 15.sp else 17.sp,
            lineHeight = if (compact) 20.sp else 23.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.size(if (compact) 30.dp else 34.dp).clip(CircleShape)
                .border(1.dp, WelcomeGold.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                number, color = WelcomeGold,
                fontSize = if (compact) 14.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
        }
    }
}

@Composable
private fun DeviceRow(
    label: String,
    glyph: String,
    value: String,
    compact: Boolean,
    onCopy: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(if (compact) 38.dp else 44.dp).clip(RoundedCornerShape(11.dp))
                .background(WelcomeGold.copy(alpha = 0.12f))
                .border(1.dp, WelcomeGold.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                glyph, color = WelcomeGold, fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, maxLines = 1,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                label, color = WelcomeMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                lineHeight = 14.sp, maxLines = 1,
            )
            Text(
                value, color = WelcomeCream,
                fontSize = if (compact) 19.sp else 22.sp,
                lineHeight = if (compact) 24.sp else 28.sp,
                fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(WelcomeGold.copy(alpha = 0.16f))
                .border(1.dp, WelcomeGold.copy(alpha = 0.55f), RoundedCornerShape(50))
                .clickable(role = Role.Button, onClick = onCopy)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text("نسخ", color = WelcomeGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun GoldButton(text: String, compact: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxWidth().height(if (compact) 46.dp else 54.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(WelcomeGold, WelcomeGoldDeep)))
            .border(
                if (focused) 2.dp else 0.dp,
                if (focused) WelcomeCream else Color.Transparent,
                RoundedCornerShape(50),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "▶  $text",
            color = WelcomeInk,
            fontSize = if (compact) 15.sp else 17.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OutlineButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier.height(40.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clip(RoundedCornerShape(50))
            .background(WelcomeGold.copy(alpha = if (focused) 0.22f else 0.08f))
            .border(
                if (focused) 2.dp else 1.dp,
                WelcomeGold.copy(alpha = if (focused) 1f else 0.5f),
                RoundedCornerShape(50),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = WelcomeGold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** خط دهبي رفيع بمعيّن في النص، زي فواصل الموك اب. */
@Composable
private fun GoldDivider(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(WelcomeGold.copy(alpha = 0.55f)))
        Text(
            " ◆ ", color = WelcomeGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        )
        Box(Modifier.weight(1f).height(1.dp).background(WelcomeGold.copy(alpha = 0.55f)))
    }
}

private fun copyText(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(ctx, "تم نسخ $label", Toast.LENGTH_SHORT).show()
}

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.data.Activation
import com.sc.player.ui.activation.ActivationQr
import com.sc.player.ui.theme.BrandBrush
import com.sc.player.ui.theme.SCLogo
import com.sc.player.ui.theme.ScreenBackground
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted

private val WelcomeGold = Color(0xFFFFD36B)
private val WelcomeGold2 = Color(0xFFFF9F1C)
private val WelcomePanel = Color(0xFF17130C)
private val WelcomePanelSoft = Color(0xFF100E12)

/**
 * أول تجربة فتح بمعيار شركة احترافية:
 * ختم ملكي + اسم SC Player، كارت بيانات الجهاز (MAC/PIN) ظاهر بوضوح
 * من أول لحظة بخط كبير ونسخ، واختيارات إضافة قائمة Xtream / M3U في كروت.
 * خلفية فحمي نظيفة من غير خطوط قطرية ومن غير فراغ.
 * العميل اللي عنده قائمة محفوظة ما بيشوفش الشاشة دي أصلًا (يدخل الرئيسية مباشرة).
 */
@Composable
fun WelcomeScreen(
    onAddXtream: () -> Unit,
    onAddM3u: () -> Unit,
) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Activation.check(ctx) }
    val mac = remember { Activation.mac(ctx) }
    val pin = remember { Activation.deviceKey(ctx) }
    val activeCode = remember { Activation.activeCode(ctx) }
    val daysLeft = Activation.effectiveDaysLeft(ctx)
    val trialText = when {
        Activation.state == Activation.State.ACTIVE -> "اشتراكك مفعّل — أضف قائمتك وابدأ المشاهدة"
        daysLeft in 0..7 -> "تجربة مجانية 7 أيام — باقي $daysLeft يوم"
        else -> "ابدأ بتجربة مجانية 7 أيام"
    }

    ScreenBackground {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth >= 640.dp
            if (wide) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // العمود الأول: الهوية + بيانات الجهاز
                    Column(
                        Modifier.weight(1.15f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SCLogo(104.dp)
                        Text(
                            "SC Player",
                            fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 46.sp,
                            style = TextStyle(brush = BrandBrush), maxLines = 1,
                        )
                        Text(
                            "أهلًا بيك في مشغّل الوسائط الاحترافي",
                            color = TextMuted, fontSize = 15.sp, lineHeight = 20.sp,
                            textAlign = TextAlign.Center, maxLines = 1,
                        )
                        Box(Modifier.height(14.dp))
                        DeviceCard(mac, pin, activeCode, Modifier.fillMaxWidth())
                        Box(Modifier.height(10.dp))
                        TrialPill(trialText)
                    }
                    // العمود الثاني: اختيارات البدء
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "ابدأ منين؟",
                            color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                            lineHeight = 30.sp, maxLines = 1,
                        )
                        Text(
                            "اختر طريقة إضافة قائمتك، أو ابعت بيانات جهازك للتفعيل.",
                            color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp,
                        )
                        Box(Modifier.height(14.dp))
                        ChoiceCard(
                            glyph = "Xt",
                            title = "إضافة قائمة Xtream",
                            subtitle = "عندي سيرفر واسم مستخدم وكلمة سر",
                            primary = true,
                            onClick = onAddXtream,
                        )
                        Box(Modifier.height(12.dp))
                        ChoiceCard(
                            glyph = "M3U",
                            title = "إضافة قائمة M3U",
                            subtitle = "عندي رابط قائمة تشغيل جاهز",
                            primary = false,
                            onClick = onAddM3u,
                        )
                        Box(Modifier.height(14.dp))
                        Text(
                            "SC Player مشغّل وسائط فقط، ولا يوفّر أي قنوات أو محتوى. " +
                                "أضف قائمتك الخاصة من مزوّد لديك الحق في استخدامه.",
                            color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp,
                        )
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SCLogo(96.dp)
                    Text(
                        "SC Player",
                        fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 42.sp,
                        style = TextStyle(brush = BrandBrush), maxLines = 1,
                    )
                    Text(
                        "أهلًا بيك في مشغّل الوسائط الاحترافي",
                        color = TextMuted, fontSize = 15.sp, lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                    DeviceCard(mac, pin, activeCode, Modifier.fillMaxWidth().widthIn(max = 560.dp))
                    TrialPill(trialText)
                    ChoiceCard(
                        glyph = "Xt",
                        title = "إضافة قائمة Xtream",
                        subtitle = "عندي سيرفر واسم مستخدم وكلمة سر",
                        primary = true,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                        onClick = onAddXtream,
                    )
                    ChoiceCard(
                        glyph = "M3U",
                        title = "إضافة قائمة M3U",
                        subtitle = "عندي رابط قائمة تشغيل جاهز",
                        primary = false,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                        onClick = onAddM3u,
                    )
                    Text(
                        "SC Player مشغّل وسائط فقط، ولا يوفّر أي قنوات أو محتوى. " +
                            "أضف قائمتك الخاصة من مزوّد لديك الحق في استخدامه.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                }
            }
        }
    }
}

/** كارت بيانات الجهاز: MAC وPIN ظاهرين من أول لحظة بخط كبير ونسخ لكل واحد. */
@Composable
private fun DeviceCard(mac: String, pin: String, activeCode: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape).background(WelcomePanel)
            .border(1.dp, WelcomeGold.copy(alpha = 0.55f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "بيانات جهازي — Device",
                color = WelcomeGold, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                lineHeight = 18.sp, maxLines = 1, modifier = Modifier.weight(1f),
            )
            Text(
                "ابعتها للتفعيل",
                color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceRow("MAC Device", mac) { copyText(ctx, "MAC", mac) }
                DeviceRow("PIN Device", pin) { copyText(ctx, "PIN", pin) }
            }
            ActivationQr(92.dp)
        }
        Box(
            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(WelcomeGold, WelcomeGold2)))
                .clickable(role = Role.Button) {
                    copyText(
                        ctx, "بيانات التفعيل",
                        "Active Code: $activeCode\nMAC: $mac\nPIN: $pin",
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "نسخ بيانات التفعيل كلها",
                color = Color(0xFF3A2400), fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
        }
    }
}

@Composable
private fun DeviceRow(label: String, value: String, onCopy: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                lineHeight = 14.sp, maxLines = 1,
            )
            Text(
                value, color = TextMain, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold,
                lineHeight = 26.sp, fontFamily = FontFamily.Monospace,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(WelcomeGold.copy(alpha = 0.16f))
                .border(1.dp, WelcomeGold.copy(alpha = 0.55f), RoundedCornerShape(50))
                .clickable(role = Role.Button, onClick = onCopy)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text("نسخ", color = WelcomeGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun TrialPill(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(WelcomeGold.copy(alpha = 0.12f))
            .border(1.dp, WelcomeGold.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(text, color = WelcomeGold, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ChoiceCard(
    glyph: String,
    title: String,
    subtitle: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clip(shape)
            .background(if (primary) WelcomePanel else WelcomePanelSoft)
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused || primary) WelcomeGold.copy(alpha = if (focused) 1f else 0.55f)
                else Color.White.copy(alpha = 0.14f),
                shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(54.dp).clip(CircleShape)
                .background(
                    if (primary) Brush.horizontalGradient(listOf(WelcomeGold, WelcomeGold2))
                    else Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.06f)),
                    ),
                )
                .border(1.dp, WelcomeGold.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                glyph,
                color = if (primary) Color(0xFF3A2400) else WelcomeGold,
                fontSize = if (glyph.length > 2) 14.sp else 17.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                lineHeight = 23.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text("‹", color = WelcomeGold, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun copyText(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(ctx, "تم نسخ $label", Toast.LENGTH_SHORT).show()
}

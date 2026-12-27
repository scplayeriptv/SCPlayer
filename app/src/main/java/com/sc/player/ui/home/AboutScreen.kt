package com.sc.player.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.R
import com.sc.player.ui.activation.DeviceCodesCard
import com.sc.player.ui.theme.BrandBrush
import com.sc.player.ui.theme.SCLogo
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted

private val AboutGold = Color(0xFFFFD36B)
private const val EMAIL = "SC.dev.eg@gmail.com"
private const val PRIVACY_URL = "https://scplayeriptv.github.io/privacy.html"

/**
 * «حول التطبيق» بمعيار المتاجر: خلفية فحمي نظيفة من غير خطوط قطرية،
 * ختم كامل ظاهر من غير قص، وكارت مركزي منظم فيه كل البيانات.
 */
@Composable
fun AboutScreen() {
    val ctx = LocalContext.current
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF14110A), Color(0xFF0B0B0F), Color(0xFF050506))),
        ).padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        val wide = maxWidth > maxHeight
        val compact = maxHeight < 480.dp
        val shape = RoundedCornerShape(20.dp)
        val infoCard: @Composable (Modifier) -> Unit = { mod ->
            Column(
                mod.clip(shape).background(Color(0xFF17130C))
                    .border(1.dp, AboutGold.copy(alpha = 0.45f), shape)
                    .padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
            ) {
                Text(
                    stringResource(R.string.about_body),
                    color = TextMuted, fontSize = if (compact) 11.sp else 14.sp,
                    lineHeight = if (compact) 15.sp else 21.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    maxLines = if (compact) 2 else 4, overflow = TextOverflow.Ellipsis,
                )
                AboutRow(stringResource(R.string.about_version, "").trim().trimEnd(':'), version.ifBlank { "—" }, compact)
                AboutRow(stringResource(R.string.about_developer), "SC Player", compact)
                AboutRow(stringResource(R.string.about_contact), EMAIL, compact) {
                    runCatching {
                        ctx.startActivity(
                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$EMAIL"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                AboutRow("سياسة الخصوصية", "Privacy Policy", compact) {
                    runCatching {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            }
        }
        if (wide) {
            // Landscape: كل المحتوى في شاشة واحدة من غير scroll
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.weight(0.85f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                ) {
                    SCLogo(if (compact) 84.dp else 140.dp)
                    Text(
                        "SC Player", fontSize = if (compact) 26.sp else 36.sp,
                        fontWeight = FontWeight.ExtraBold, lineHeight = if (compact) 32.sp else 40.sp,
                        style = TextStyle(brush = BrandBrush), maxLines = 1,
                    )
                    Text(
                        stringResource(R.string.tagline), color = TextMuted,
                        fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
                    )
                }
                Column(
                    Modifier.weight(1.15f),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp, Alignment.CenterVertically),
                ) {
                    infoCard(Modifier.fillMaxWidth())
                    DeviceCodesCard(Modifier.fillMaxWidth(), compact)
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) {
                SCLogo(96.dp)
                Text(
                    "SC Player", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp,
                    style = TextStyle(brush = BrandBrush), maxLines = 1,
                )
                Text(
                    stringResource(R.string.tagline), color = TextMuted, fontSize = 14.sp, lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                )
                infoCard(Modifier.fillMaxWidth())
                DeviceCodesCard(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String, compact: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (compact) 30.dp else 44.dp).clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = if (compact) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label, color = TextMuted, fontSize = if (compact) 12.sp else 13.sp, fontWeight = FontWeight.Bold,
            lineHeight = if (compact) 15.sp else 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(130.dp),
        )
        Text(
            value, color = if (onClick != null) AboutGold else TextMain,
            fontSize = if (compact) 13.sp else 15.sp, fontWeight = FontWeight.Bold, lineHeight = if (compact) 17.sp else 20.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun ComingSoonScreen(title: String, note: String) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF14110A), Color(0xFF0B0B0F), Color(0xFF050506))),
        ).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SCLogo(72.dp)
            Text(title, color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 34.sp, textAlign = TextAlign.Center)
            Text(stringResource(R.string.coming_soon), style = TextStyle(brush = BrandBrush), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(note, color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        }
    }
}

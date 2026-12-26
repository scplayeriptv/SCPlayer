package com.sc.player.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sc.player.R
import com.sc.player.data.Channel
import com.sc.player.data.Kind
import com.sc.player.data.PositionStore
import com.sc.player.data.Profile
import com.sc.player.data.kind
import com.sc.player.ui.theme.SCLogo
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.min

internal val PremiumGold = Color(0xFFEECD78)
private val PalaceGold = Color(0xFFC9A24B)
private val PalaceBg = Color(0xFF0A0A0C)
private val PalacePanel = Color(0xE6121216)
private val PalaceLine = Color(0x66C9A24B)

/** قوس إسلامي مدبب: جوانب مستقيمة ثم منحنيان يلتقيان في قمة مدببة. */
private val ArchShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = min(w, h) * 0.06f
    val shoulder = h * 0.30f
    moveTo(0f, h - r)
    quadraticBezierTo(0f, h, r, h)
    lineTo(w - r, h)
    quadraticBezierTo(w, h, w, h - r)
    lineTo(w, shoulder)
    quadraticBezierTo(w, h * 0.10f, w / 2f, 0f)
    quadraticBezierTo(0f, h * 0.10f, 0f, shoulder)
    close()
}

/**
 * الرئيسية باتجاه «قصر الصحراء» (اختيار مصطفى 2026-12-27):
 * فحمي + مشربية دهبي خافتة + قوس كبير لآخر محتوى + بوابات مقوسة للأقسام.
 */
@Composable
internal fun PremiumHome(
    playlistId: String,
    playlistName: String,
    counts: Map<Kind, Int>,
    recents: List<Channel>,
    quick: List<Channel>,
    favs: Set<String>,
    wide: Boolean,
    reloading: Boolean,
    onOpen: (Dest) -> Unit,
    onGuide: () -> Unit,
    onDownloads: () -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit,
    onPlayRecent: (Int) -> Unit,
    onPlayQuick: (Int) -> Unit,
    onToggleFav: (String) -> Unit,
    profile: Profile,
    onProfile: () -> Unit,
    onPro: () -> Unit,
) {
    val hero = recents.firstOrNull()
    // بوستر القوس/الخلفية من فيلم/مسلسل بس؛ لوجو قناة لايف ما ينفعش أبدًا
    val poster = hero?.takeIf {
        !it.logo.isNullOrBlank() && (it.kind() == Kind.Movies || it.kind() == Kind.Series)
    }?.logo
    Box(Modifier.fillMaxSize().background(PalaceBg)) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(Color(0xFF1C1810), PalaceBg, Color(0xFF050506)),
                ),
            ),
        )
        Mashrabiya(Modifier.fillMaxSize())
        if (poster != null) {
            AsyncImage(
                model = poster, contentDescription = null, contentScale = ContentScale.Crop,
                alpha = 0.16f, modifier = Modifier.fillMaxSize().blur(28.dp),
            )
            Box(Modifier.fillMaxSize().background(PalaceBg.copy(alpha = 0.55f)))
        }
        if (wide) {
            WidePalace(
                playlistId, playlistName, counts, hero, poster, quick, favs, reloading,
                onOpen, onGuide, onDownloads, onReload, onExit, onPlayRecent, onPlayQuick,
                onToggleFav, profile, onProfile, onPro,
            )
        } else {
            PortraitPalace(
                playlistId, playlistName, counts, hero, poster, quick, favs, reloading,
                onOpen, onGuide, onDownloads, onReload, onExit, onPlayRecent, onPlayQuick,
                onToggleFav, profile, onProfile, onPro,
            )
        }
    }
}

/** نقش مشربية خافت جدًا: شبكة معينات دهبي بشفافية قليلة، رسم واحد خفيف. */
@Composable
private fun Mashrabiya(modifier: Modifier) {
    Canvas(modifier) {
        val step = 64.dp.toPx()
        val gold = PalaceGold.copy(alpha = 0.055f)
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(gold, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 1f)
            drawLine(gold, Offset(x + size.height, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        // نجمة ثمانية صغيرة فوق القوس كنقطة زخرفية
        val c = Offset(size.width / 2f, 54.dp.toPx())
        val r = 9.dp.toPx()
        val star = Path()
        for (i in 0 until 16) {
            val ang = Math.PI * i / 8.0 - Math.PI / 2
            val rad = if (i % 2 == 0) r else r * 0.45f
            val px = c.x + (rad * kotlin.math.cos(ang)).toFloat()
            val py = c.y + (rad * kotlin.math.sin(ang)).toFloat()
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        drawPath(star, PalaceGold.copy(alpha = 0.5f), style = Stroke(width = 1.2f))
    }
}

@Composable
private fun WidePalace(
    playlistId: String, playlistName: String, counts: Map<Kind, Int>, hero: Channel?,
    poster: String?, quick: List<Channel>, favs: Set<String>, reloading: Boolean,
    onOpen: (Dest) -> Unit, onGuide: () -> Unit, onDownloads: () -> Unit, onReload: () -> Unit,
    onExit: () -> Unit, onPlayRecent: (Int) -> Unit, onPlayQuick: (Int) -> Unit,
    onToggleFav: (String) -> Unit, profile: Profile, onProfile: () -> Unit, onPro: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 500.dp
        val mainH = if (compact) 228.dp else 372.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 18.dp else 30.dp, vertical = if (compact) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
        ) {
            // تنقل علوي نصي خفيف + براند + PRO
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PremiumBrand(compact)
                Spacer(Modifier.width(10.dp))
                NavText(stringResource(R.string.nav_home), active = true, compact = compact) {}
                NavText(stringResource(R.string.nav_live_tv), false, compact) { onOpen(Dest.LiveTv) }
                NavText(stringResource(R.string.nav_movies), false, compact) { onOpen(Dest.Movies) }
                NavText(stringResource(R.string.nav_series), false, compact) { onOpen(Dest.Series) }
                NavText(stringResource(R.string.nav_search), false, compact) { onOpen(Dest.Search) }
                Box(Modifier.weight(1f))
                com.sc.player.ui.premium.ProBadge()
            }
            // المسرح: نص يمين (RTL أول) + قوس كبير + بوابات أقسام
            Row(
                Modifier.fillMaxWidth().height(mainH),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeroText(
                    hero, favs, compact, playlistId, playlistName, profile, onProfile,
                    Modifier.weight(1.25f).fillMaxHeight(),
                    onPlay = { onPlayRecent(0) }, onToggleFav = onToggleFav, onLive = { onOpen(Dest.LiveTv) },
                )
                ArchPoster(poster, hero, Modifier.weight(0.85f).fillMaxHeight())
                Row(
                    Modifier.weight(1.45f).fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp),
                ) {
                    ArchPortal(stringResource(R.string.nav_live_tv), counts[Kind.Live], Icons.Filled.LiveTv, live = true, compact = compact, modifier = Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.LiveTv) }
                    ArchPortal(stringResource(R.string.nav_movies), counts[Kind.Movies], Icons.Filled.Movie, live = false, compact = compact, modifier = Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Movies) }
                    ArchPortal(stringResource(R.string.nav_series), counts[Kind.Series], Icons.Filled.VideoLibrary, live = false, compact = compact, modifier = Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Series) }
                }
            }
            HorizontalDivider(color = PalaceLine, thickness = 1.dp)
            BottomBar(reloading, compact, onGuide, onPro, onOpen, onDownloads, onReload, onExit)
            if (quick.isNotEmpty()) QuickRow(quick, onPlayQuick)
        }
    }
}

@Composable
private fun PortraitPalace(
    playlistId: String, playlistName: String, counts: Map<Kind, Int>, hero: Channel?,
    poster: String?, quick: List<Channel>, favs: Set<String>, reloading: Boolean,
    onOpen: (Dest) -> Unit, onGuide: () -> Unit, onDownloads: () -> Unit, onReload: () -> Unit,
    onExit: () -> Unit, onPlayRecent: (Int) -> Unit, onPlayQuick: (Int) -> Unit,
    onToggleFav: (String) -> Unit, profile: Profile, onProfile: () -> Unit, onPro: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            PremiumBrand(compact = false)
            com.sc.player.ui.premium.ProBadge()
        }
        TopPill(playlistId, stringResource(R.string.home_playlist, playlistName), profile, onProfile, Modifier.fillMaxWidth())
        ArchPoster(poster, hero, Modifier.fillMaxWidth(0.72f).height(330.dp).align(Alignment.CenterHorizontally))
        HeroText(
            hero, favs, compact = false, playlistId, playlistName, profile, onProfile,
            Modifier.fillMaxWidth(), showPill = false,
            onPlay = { onPlayRecent(0) }, onToggleFav = onToggleFav, onLive = { onOpen(Dest.LiveTv) },
        )
        Row(Modifier.fillMaxWidth().height(190.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ArchPortal(stringResource(R.string.nav_live_tv), counts[Kind.Live], Icons.Filled.LiveTv, true, false, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.LiveTv) }
            ArchPortal(stringResource(R.string.nav_movies), counts[Kind.Movies], Icons.Filled.Movie, false, false, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Movies) }
            ArchPortal(stringResource(R.string.nav_series), counts[Kind.Series], Icons.Filled.VideoLibrary, false, false, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Series) }
        }
        if (quick.isNotEmpty()) QuickRow(quick, onPlayQuick)
        HorizontalDivider(color = PalaceLine, thickness = 1.dp)
        BottomBar(reloading, compact = false, onGuide, onPro, onOpen, onDownloads, onReload, onExit)
    }
}

@Composable
private fun PremiumBrand(compact: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        SCLogo(if (compact) 32.dp else 40.dp)
        Column {
            Text(
                "SC Player", color = TextMain, fontSize = if (compact) 18.sp else 23.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
            )
            Text(
                "P R E M I U M", color = PremiumGold, fontSize = 8.sp,
                fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
            )
        }
    }
}

@Composable
private fun NavText(label: String, active: Boolean, compact: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .border(if (focused) 1.5.dp else 0.dp, if (focused) PremiumGold else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (compact) 9.dp else 13.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label, color = if (active || focused) TextMain else TextMuted,
            fontSize = if (compact) 13.sp else 15.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, softWrap = false,
        )
        Box(
            Modifier.padding(top = 3.dp).width(if (active) 22.dp else 0.dp).height(2.dp)
                .clip(RoundedCornerShape(1.dp)).background(PremiumGold),
        )
    }
}

@Composable
private fun HeroText(
    hero: Channel?, favs: Set<String>, compact: Boolean,
    playlistId: String, playlistName: String, profile: Profile, onProfile: () -> Unit,
    modifier: Modifier, showPill: Boolean = true,
    onPlay: () -> Unit, onToggleFav: (String) -> Unit, onLive: () -> Unit,
) {
    val ctx = LocalContext.current
    val progress = remember(hero?.url) { hero?.let { PositionStore(ctx).progress(it.url) } }
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFE12D41)))
            Text(
                if (hero != null) stringResource(R.string.continue_watching) else stringResource(R.string.tagline),
                color = PremiumGold, fontSize = if (compact) 12.sp else 15.sp,
                maxLines = 1, fontWeight = FontWeight.Bold,
            )
            Box(Modifier.width(36.dp).height(1.dp).background(PalaceLine))
        }
        Text(
            hero?.name ?: "SC Player",
            color = TextMain, fontSize = if (compact) 26.sp else 40.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            lineHeight = if (compact) 32.sp else 48.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (!hero?.group.isNullOrBlank()) {
            Text(hero!!.group, color = TextMuted, fontSize = if (compact) 13.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
        if (progress != null) {
            Row(Modifier.padding(top = if (compact) 8.dp else 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.width(if (compact) 150.dp else 240.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(PremiumGold))
                }
                Text("${(progress * 100).toInt()}%", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.padding(top = if (compact) 10.dp else 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(30.dp)
            Row(
                Modifier
                    .onFocusChanged { focused = it.isFocused }
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFE8C877), Color(0xFFB98A2E))))
                    .border(if (focused) 2.5.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
                    .clickable(role = Role.Button, onClick = if (hero != null) onPlay else onLive)
                    .padding(horizontal = if (compact) 20.dp else 28.dp, vertical = if (compact) 9.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color(0xFF1A1206), modifier = Modifier.size(22.dp))
                Text(stringResource(R.string.dl_play), color = Color(0xFF1A1206), fontSize = if (compact) 14.sp else 17.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.ExtraBold)
            }
            if (hero != null) {
                val fav = hero.url in favs
                var favFocused by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .size(if (compact) 40.dp else 48.dp)
                        .onFocusChanged { favFocused = it.isFocused }
                        .clip(CircleShape)
                        .background(PalacePanel)
                        .border(if (favFocused) 2.dp else 1.dp, if (favFocused) Color.White else PalaceLine, CircleShape)
                        .clickable(role = Role.Button) { onToggleFav(hero.url) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (fav) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = stringResource(R.string.favorites),
                        tint = PremiumGold, modifier = Modifier.size(23.dp),
                    )
                }
            }
        }
        if (showPill) {
            TopPill(
                playlistId, stringResource(R.string.home_playlist, playlistName), profile, onProfile,
                Modifier.padding(top = if (compact) 10.dp else 16.dp).widthIn(max = 460.dp),
            )
        }
    }
}

/** القوس الكبير: بوستر آخر فيلم/مسلسل، أو مشهد متدرج بالشعار لو آخر حاجة لايف. */
@Composable
private fun ArchPoster(poster: String?, hero: Channel?, modifier: Modifier) {
    Box(
        modifier
            .shadow(18.dp, ArchShape, ambientColor = PalaceGold.copy(alpha = 0.35f), spotColor = PalaceGold.copy(alpha = 0.35f))
            .clip(ArchShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1B2438), Color(0xFF0D0F16), Color(0xFF201606))))
            .border(1.5.dp, PalaceGold.copy(alpha = 0.75f), ArchShape),
        contentAlignment = Alignment.Center,
    ) {
        if (poster != null) {
            AsyncImage(model = poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xB3000000))),
                ),
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SCLogo(64.dp)
                Text(
                    "SC Player", color = PremiumGold, fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
                )
            }
        }
        // إطار داخلي رفيع زي زخرفة القوس في المرجع
        Box(Modifier.fillMaxSize().padding(7.dp).border(0.8.dp, PalaceGold.copy(alpha = 0.35f), ArchShape))
    }
}

/** بوابة قسم مقوسة طويلة بالعدد الحقيقي. */
@Composable
private fun ArchPortal(
    label: String, count: Int?, icon: ImageVector, live: Boolean, compact: Boolean,
    modifier: Modifier, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val fmt = remember { NumberFormat.getNumberInstance(Locale.US) }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .shadow(if (focused) 16.dp else 8.dp, ArchShape, ambientColor = PalaceGold.copy(alpha = 0.4f), spotColor = PalaceGold.copy(alpha = 0.4f))
            .clip(ArchShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF191712), PalacePanel, Color(0xFF0B0B0E))))
            .border(if (focused) 2.5.dp else 1.2.dp, if (focused) PremiumGold else PalaceLine, ArchShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = if (compact) 12.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(icon, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(if (compact) 22.dp else 28.dp))
                if (live) {
                    Row(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A0A10))
                            .border(0.8.dp, Color(0xFFE12D41).copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFE12D41)))
                        Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    label, color = TextMain, fontSize = if (compact) 15.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (count != null) {
                    Text(
                        fmt.format(count), color = PremiumGold, fontSize = if (compact) 16.sp else 21.sp,
                        fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Box(
                    Modifier.padding(top = 8.dp).size(if (compact) 26.dp else 32.dp)
                        .clip(CircleShape).border(1.dp, PalaceLine, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("‹", color = PremiumGold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** شريط سفلي بأيقونات خطية: الدليل + الأزرار الستة. */
@Composable
private fun BottomBar(
    reloading: Boolean, compact: Boolean, onGuide: () -> Unit, onPro: () -> Unit,
    onOpen: (Dest) -> Unit, onDownloads: () -> Unit, onReload: () -> Unit, onExit: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        BarItem(stringResource(R.string.guide), Icons.Filled.CalendarMonth, compact) { onGuide() }
        BarItem("Pro", Icons.Filled.WorkspacePremium, compact, gold = true) { onPro() }
        BarItem(stringResource(R.string.nav_settings), Icons.Filled.Settings, compact) { onOpen(Dest.Settings) }
        BarItem(stringResource(R.string.change_playlist), Icons.Filled.VideoLibrary, compact) { onOpen(Dest.Playlist) }
        BarItem(stringResource(R.string.dl_title), Icons.Filled.Download, compact) { onDownloads() }
        BarItem(
            if (reloading) stringResource(R.string.reloading) else stringResource(R.string.tile_reload),
            Icons.Filled.Refresh, compact,
        ) { if (!reloading) onReload() }
        BarItem(stringResource(R.string.nav_exit), Icons.AutoMirrored.Filled.ExitToApp, compact) { onExit() }
    }
}

@Composable
private fun BarItem(label: String, icon: ImageVector, compact: Boolean, gold: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color.White.copy(alpha = 0.07f) else Color.Transparent)
            .border(if (focused) 1.5.dp else 0.dp, if (focused) PremiumGold else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 5.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon, contentDescription = null,
            tint = if (gold || focused) PremiumGold else TextMuted,
            modifier = Modifier.size(if (compact) 19.dp else 23.dp),
        )
        Text(
            label, color = if (gold || focused) PremiumGold else TextMuted,
            fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun QuickRow(quick: List<Channel>, onPlayQuick: (Int) -> Unit) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(stringResource(R.string.continue_watching), color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        LazyRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(quick.take(18), key = { _, ch -> ch.url }) { i, ch ->
                var focused by remember { mutableStateOf(false) }
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier
                        .width(158.dp)
                        .onFocusChanged { focused = it.isFocused }
                        .clip(shape)
                        .background(PalacePanel)
                        .border(if (focused) 2.dp else 1.dp, if (focused) PremiumGold else PalaceLine, shape)
                        .clickable(role = Role.Button) { onPlayQuick(i) }
                        .padding(8.dp),
                ) {
                    Box(Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF16130C)), contentAlignment = Alignment.Center) {
                        if (!ch.logo.isNullOrBlank() && ch.kind() != Kind.Live) {
                            AsyncImage(model = ch.logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Filled.LiveTv, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(28.dp))
                        }
                    }
                    Text(ch.name, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
                }
            }
        }
    }
}

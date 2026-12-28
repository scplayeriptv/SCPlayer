package com.sc.player.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
    val ctx = LocalContext.current
    // شارة قفل على بوابة القسم المقفول (قبل فتحه بالـ PIN)
    val lockedSections = remember {
        val prefs = com.sc.player.data.UserPrefs(ctx)
        if (prefs.hasPin() && !com.sc.player.data.ParentalSession.unlocked) prefs.lockedSections() else emptySet()
    }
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
        // خلفية نظيفة من غير خطوط قطرية/مشربية (معيار شركة احترافية)
        if (poster != null) {
            AsyncImage(
                model = imageUrlCandidates(poster).firstOrNull(), contentDescription = null, contentScale = ContentScale.Crop,
                alpha = 0.16f, modifier = Modifier.fillMaxSize().blur(28.dp),
            )
            Box(Modifier.fillMaxSize().background(PalaceBg.copy(alpha = 0.55f)))
        }
        if (wide) {
            WidePalace(
                playlistId, playlistName, counts, hero, poster, quick, favs, reloading, lockedSections,
                onOpen, onGuide, onDownloads, onReload, onExit, onPlayRecent, onPlayQuick,
                onToggleFav, profile, onProfile, onPro,
            )
        } else {
            PortraitPalace(
                playlistId, playlistName, counts, hero, poster, quick, favs, reloading, lockedSections,
                onOpen, onGuide, onDownloads, onReload, onExit, onPlayRecent, onPlayQuick,
                onToggleFav, profile, onProfile, onPro,
            )
        }
    }
}

@Composable
private fun WidePalace(
    playlistId: String, playlistName: String, counts: Map<Kind, Int>, hero: Channel?,
    poster: String?, quick: List<Channel>, favs: Set<String>, reloading: Boolean,
    lockedSections: Set<String>,
    onOpen: (Dest) -> Unit, onGuide: () -> Unit, onDownloads: () -> Unit, onReload: () -> Unit,
    onExit: () -> Unit, onPlayRecent: (Int) -> Unit, onPlayQuick: (Int) -> Unit,
    onToggleFav: (String) -> Unit, profile: Profile, onProfile: () -> Unit, onPro: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 560.dp
        // شاشة واحدة كاملة من غير سكرول: ارتفاع البوابات بيتحسب من اللي
        // فاضل بعد الشريط العلوي وأكمل المشاهدة والشريط السفلي.
        // المسرح بياخد اللي فاضل بالظبط (weight) فمفيش فيض ولا تداخل مهما كان ارتفاع الشاشة
        Column(
            Modifier.fillMaxSize()
                .padding(horizontal = if (compact) 18.dp else 30.dp, vertical = if (compact) 5.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        ) {
            // تنقل علوي نصي خفيف + براند + PRO
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)) {
                PremiumBrand(compact)
                Spacer(Modifier.width(if (compact) 4.dp else 10.dp))
                NavText(stringResource(R.string.nav_home), active = true, compact = compact) {}
                NavText(stringResource(R.string.nav_live_tv), false, compact) { onOpen(Dest.LiveTv) }
                NavText(stringResource(R.string.nav_movies), false, compact) { onOpen(Dest.Movies) }
                NavText(stringResource(R.string.nav_series), false, compact) { onOpen(Dest.Series) }
                NavText(stringResource(R.string.nav_search), false, compact) { onOpen(Dest.Search) }
                // التاريخ في الفراغ جنب «بحث» مباشرة (طلب مصطفى) بخط واضح وسطر واحد من غير قص
                Spacer(Modifier.width(if (compact) 6.dp else 12.dp))
                ExpiryPill(playlistId, topBar = true)
                Box(Modifier.weight(1f))
                // البروفايل في الشريط العلوي، مش مزاحم أزرار كارت أكمل المشاهدة
                ProfileChip(profile, onProfile, Modifier.widthIn(max = if (compact) 112.dp else 140.dp))
            }
            // المسرح المتوازن: عمود جانبي (أكمل المشاهدة فوق + صفها تحته بنفس العرض)
            // قصاد بوابات الأقسام بكامل الارتفاع — مفيش فراغات ولا صف تايه على جنب
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp),
            ) {
                Column(
                    Modifier.weight(1.08f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
                ) {
                    HeroText(
                        hero, poster, favs, compact, playlistId, playlistName, profile, onProfile,
                        Modifier.fillMaxWidth().weight(1f),
                        onPlay = { onPlayRecent(0) }, onToggleFav = onToggleFav, onLive = { onOpen(Dest.LiveTv) },
                    )
                    ContinueRow(quick, compact, onPlayQuick, stretch = true)
                }
                Row(
                    Modifier.weight(2f).fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp),
                ) {
                    ArchPortal(stringResource(R.string.nav_live_tv), counts[Kind.Live], Icons.Filled.LiveTv, R.drawable.portal_live, live = true, compact = compact, locked = Kind.Live.name in lockedSections, modifier = Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.LiveTv) }
                    ArchPortal(stringResource(R.string.nav_movies), counts[Kind.Movies], Icons.Filled.Movie, R.drawable.portal_movies, live = false, compact = compact, locked = Kind.Movies.name in lockedSections, modifier = Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Movies) }
                    ArchPortal(stringResource(R.string.nav_series), counts[Kind.Series], Icons.Filled.VideoLibrary, R.drawable.portal_series, live = false, compact = compact, locked = Kind.Series.name in lockedSections, modifier = Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Series) }
                }
            }
            HorizontalDivider(color = PalaceLine, thickness = 1.dp)
            BottomBar(reloading, compact, onGuide, onPro, onOpen, onDownloads, onReload, onExit)
        }
    }
}

@Composable
private fun PortraitPalace(
    playlistId: String, playlistName: String, counts: Map<Kind, Int>, hero: Channel?,
    poster: String?, quick: List<Channel>, favs: Set<String>, reloading: Boolean,
    lockedSections: Set<String>,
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ProfileChip(profile, onProfile, Modifier.widthIn(max = 140.dp))
            ExpiryPill(playlistId, topBar = true)
        }
        HeroText(
            hero, poster, favs, compact = false, playlistId, playlistName, profile, onProfile,
            Modifier.fillMaxWidth(), showPill = false,
            onPlay = { onPlayRecent(0) }, onToggleFav = onToggleFav, onLive = { onOpen(Dest.LiveTv) },
        )
        Row(Modifier.fillMaxWidth().height(250.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ArchPortal(stringResource(R.string.nav_live_tv), counts[Kind.Live], Icons.Filled.LiveTv, R.drawable.portal_live, true, false, Kind.Live.name in lockedSections, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.LiveTv) }
            ArchPortal(stringResource(R.string.nav_movies), counts[Kind.Movies], Icons.Filled.Movie, R.drawable.portal_movies, false, false, Kind.Movies.name in lockedSections, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Movies) }
            ArchPortal(stringResource(R.string.nav_series), counts[Kind.Series], Icons.Filled.VideoLibrary, R.drawable.portal_series, false, false, Kind.Series.name in lockedSections, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Series) }
        }
        ContinueRow(quick, compact = false, onPlayQuick)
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
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else if (focused) 1.06f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "navScale")
    Column(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(10.dp))
            .border(if (focused) 1.5.dp else 0.dp, if (focused) PremiumGold else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (compact) 7.dp else 13.dp, vertical = 6.dp),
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
    hero: Channel?, poster: String?, favs: Set<String>, compact: Boolean,
    playlistId: String, playlistName: String, profile: Profile, onProfile: () -> Unit,
    modifier: Modifier, showPill: Boolean = true,
    onPlay: () -> Unit, onToggleFav: (String) -> Unit, onLive: () -> Unit,
) {
    val ctx = LocalContext.current
    val progress = remember(hero?.url) { hero?.let { PositionStore(ctx).progress(it.url) } }
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(20.dp)).background(PalacePanel)
            .border(1.dp, PalaceLine, RoundedCornerShape(20.dp)),
    ) {
    val bounded = maxHeight != androidx.compose.ui.unit.Dp.Infinity
    val tiny = bounded && maxHeight < 175.dp
    Box(Modifier.fillMaxWidth().then(if (bounded) Modifier.fillMaxHeight() else Modifier.height(252.dp))) {
        // صورة تملأ الكارت كله: بوستر فيلم/مسلسل، أو مشهد البث (مش لوجو قناة)
        if (poster != null) {
            AsyncImage(
                model = imageUrlCandidates(poster).firstOrNull(), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(R.drawable.portal_live), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
        // تعتيم متدرج: فوق خفيف للعنوان، وتحت تقيل عشان النص والزرار يبانوا
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0x8C000000), Color(0x26000000), Color(0x73000000), Color(0xF2000000)),
                ),
            ),
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 18.dp, vertical = if (tiny) 9.dp else if (compact) 12.dp else 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFE12D41)))
                Text(
                    if (hero != null) stringResource(R.string.continue_watching) else stringResource(R.string.tagline),
                    color = PremiumGold, fontSize = if (compact) 12.sp else 15.sp,
                    maxLines = 1, fontWeight = FontWeight.Bold,
                )
                if (showPill) Text(
                    stringResource(R.string.home_playlist, playlistName), color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Column {
                Text(
                    hero?.name ?: "SC Player",
                    color = TextMain, fontSize = if (tiny) 18.sp else if (compact) 21.sp else 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = if (tiny) 1 else 2, overflow = TextOverflow.Ellipsis,
                    lineHeight = if (tiny) 22.sp else if (compact) 26.sp else 38.sp,
                )
                if (!tiny && !hero?.group.isNullOrBlank()) {
                    Text(
                        hero!!.group, color = Color.White.copy(alpha = 0.8f),
                        fontSize = if (compact) 12.sp else 15.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
                    )
                }
                if (progress != null && progress in 0.02f..0.98f) {
                    Row(Modifier.fillMaxWidth().padding(top = if (tiny) 5.dp else if (compact) 7.dp else 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val shownProgress by animateFloatAsState(progress, tween(500), label = "heroProgress")
                        Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                            Box(Modifier.fillMaxWidth(shownProgress).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(PremiumGold))
                        }
                        Text("${(progress * 100).toInt()}%", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = if (tiny) 7.dp else if (compact) 9.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    var focused by remember { mutableStateOf(false) }
                    val shape = RoundedCornerShape(30.dp)
                    Row(
                        Modifier
                            .height(if (compact) 40.dp else 48.dp)
                            .widthIn(min = if (compact) 122.dp else 148.dp, max = if (compact) 150.dp else 180.dp)
                            .onFocusChanged { focused = it.isFocused }
                            .clip(shape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFFE8C877), Color(0xFFB98A2E))))
                            .border(if (focused) 2.5.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
                            .clickable(role = Role.Button, onClick = if (hero != null) onPlay else onLive)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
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
                                .background(Color(0xB312100A))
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
            }
        }
    }
    }
}

/** بوابة قسم مقوسة طويلة بالعدد الحقيقي. */
@Composable
private fun ArchPortal(
    label: String, count: Int?, icon: ImageVector, imageRes: Int, live: Boolean, compact: Boolean,
    locked: Boolean = false,
    modifier: Modifier, onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    // حركة خفيفة: تكبير ناعم + توهّج دهبي عند التركيز (ريموت) أو الضغط (لمس)
    val portalSpring = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
    val scale by animateFloatAsState(if (pressed) 0.97f else if (focused) 1.035f else 1f, portalSpring, label = "portalScale")
    val glow by animateDpAsState(if (focused || pressed) 26.dp else 8.dp, tween(220), label = "portalGlow")
    val glowAlpha by animateFloatAsState(if (focused || pressed) 0.85f else 0.35f, tween(220), label = "portalGlowAlpha")
    val borderW by animateDpAsState(if (focused) 2.5.dp else 1.6.dp, tween(180), label = "portalBorder")
    val fmt = remember { NumberFormat.getNumberInstance(Locale.US) }
    BoxWithConstraints(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(glow, ArchShape, ambientColor = PalaceGold.copy(alpha = glowAlpha), spotColor = PalaceGold.copy(alpha = glowAlpha))
            .clip(ArchShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF191712), PalacePanel, Color(0xFF0B0B0E))))
            .border(borderW, if (focused) PremiumGold else PalaceGold.copy(alpha = 0.8f), ArchShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // مشهد سينمائي مدمج يملأ البوابة + تعتيم تحت النصوص
        Image(
            painter = painterResource(imageRes), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0x66000000), Color.Transparent, Color(0x59000000), Color(0xE6000000)),
                ),
            ),
        )
        Box(Modifier.fillMaxSize().padding(6.dp).border(0.8.dp, PalaceGold.copy(alpha = 0.4f), ArchShape))
        val shortPortal = maxHeight < 175.dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = if (shortPortal) 8.dp else if (compact) 12.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    Modifier.size(if (shortPortal) 30.dp else if (compact) 38.dp else 48.dp).clip(CircleShape)
                        .background(Color(0xCC12100A)).border(1.dp, PalaceLine, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(if (shortPortal) 18.dp else if (compact) 23.dp else 29.dp))
                }
                if (locked) {
                    Row(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xCC241D10))
                            .border(0.8.dp, PalaceLine, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(11.dp))
                        Text("PIN", color = PremiumGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                    }
                }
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
                    label, color = TextMain, fontSize = if (shortPortal) 13.sp else if (compact) 15.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (count != null) {
                    Text(
                        fmt.format(count), color = PremiumGold, fontSize = if (shortPortal) 14.sp else if (compact) 16.sp else 21.sp,
                        fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                if (!shortPortal) Box(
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
    Row(
        Modifier.fillMaxWidth().height(if (compact) 54.dp else 64.dp)
            .clip(RoundedCornerShape(18.dp)).background(PalacePanel)
            .border(1.dp, PalaceLine, RoundedCornerShape(18.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
    ) {
        BarItem(stringResource(R.string.guide), Icons.Filled.CalendarMonth, compact) { onGuide() }
        BarItem("Pro", Icons.Filled.WorkspacePremium, compact, gold = true) { onPro() }
        BarItem("حسابي", Icons.Filled.AccountCircle, compact, gold = true) { onOpen(Dest.Account) }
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
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else if (focused) 1.1f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "barScale")
    Column(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color.White.copy(alpha = 0.07f) else Color.Transparent)
            .border(if (focused) 1.5.dp else 0.dp, if (focused) PremiumGold else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 12.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon, contentDescription = null,
            tint = if (gold || focused) PremiumGold else TextMuted,
            modifier = Modifier.size(if (compact) 18.dp else 22.dp),
        )
        Text(
            label, color = if (gold || focused) PremiumGold else TextMuted,
            fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/**
 * صف «أكمل المشاهدة» تحت البوابات: بوسترات آخر محتوى لسه في نص المشاهدة
 * بالتقدم الحقيقي من PositionStore، ودوسة واحدة بتكمّل من نفس الموضع.
 * لو مفيش تاريخ مشاهدة الصف بيختفي بسلاسة.
 */
@Composable
private fun ContinueRow(quick: List<Channel>, compact: Boolean, onPlayQuick: (Int) -> Unit, stretch: Boolean = false) {
    AnimatedVisibility(
        visible = quick.isNotEmpty(),
        enter = fadeIn(tween(300)) + expandVertically(tween(300)),
        exit = fadeOut(tween(200)) + shrinkVertically(tween(200)),
    ) {
        Column(Modifier.padding(top = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(22.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(PremiumGold))
                Text(
                    stringResource(R.string.continue_watching),
                    color = TextMain,
                    fontSize = if (compact) 14.sp else 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 8.dp)) {
                val shown = quick.take(18)
                // عناصر قليلة تتمدد على عرض العمود كله بدل ما تتكوم على جنب وتسيب فراغ
                val cardW = if (stretch && shown.size in 1..3) {
                    ((maxWidth - 12.dp * (shown.size - 1)) / shown.size).coerceIn(88.dp, 168.dp)
                } else if (compact) 88.dp else 118.dp
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(shown, key = { _, ch -> ch.url }) { i, ch ->
                        ContinueCard(ch, compact, cardW, Modifier.animateItem()) { onPlayQuick(i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueCard(ch: Channel, compact: Boolean, cardW: androidx.compose.ui.unit.Dp = if (compact) 88.dp else 118.dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    // تقدم حقيقي محفوظ؛ بيتحسب من جديد كل ما الصف يتركّب (بعد الرجوع من المشغّل)
    val progress = remember(ch.url) { PositionStore(ctx).progress(ch.url) }
    val shownProgress by animateFloatAsState(progress ?: 0f, tween(500), label = "continueProgress")
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else if (focused) 1.05f else 1f,
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "continueScale",
    )
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .width(cardW)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused) 18.dp else 5.dp, shape, ambientColor = PalaceGold.copy(alpha = 0.7f), spotColor = PalaceGold.copy(alpha = 0.7f))
            .clip(shape)
            .background(PalacePanel)
            .border(if (focused) 2.dp else 1.dp, if (focused) PremiumGold else PalaceLine, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier.fillMaxWidth().height(if (compact) (cardW * 0.46f).coerceIn(42.dp, 56.dp) else 118.dp)
                .background(Color(0xFF16130C)),
            contentAlignment = Alignment.Center,
        ) {
            if (!ch.logo.isNullOrBlank()) {
                val isPoster = ch.kind() == Kind.Movies || ch.kind() == Kind.Series
                AsyncImage(
                    model = imageUrlCandidates(ch.logo).firstOrNull(), contentDescription = ch.name,
                    contentScale = if (isPoster) ContentScale.Crop else ContentScale.Fit,
                    modifier = if (isPoster) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(10.dp),
                )
            } else {
                Icon(
                    if (ch.kind() == Kind.Series) Icons.Filled.VideoLibrary else Icons.Filled.Movie,
                    contentDescription = null, tint = PremiumGold, modifier = Modifier.size(30.dp),
                )
            }
            // زر تشغيل صغير فوق البوستر
            Box(
                Modifier.size(34.dp).clip(CircleShape)
                    .background(Color(0xB312100A))
                    .border(1.dp, PalaceLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(20.dp))
            }
            if (progress != null && progress in 0.02f..0.98f) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp)
                        .background(Color(0x99000000)),
                ) {
                    Box(Modifier.fillMaxWidth(shownProgress).fillMaxHeight().background(PremiumGold))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = if (compact) 5.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                ch.name, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            if (progress != null) {
                Text(
                    "${(progress * 100).toInt()}%",
                    color = PremiumGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

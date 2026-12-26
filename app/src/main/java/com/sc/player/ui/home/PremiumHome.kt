package com.sc.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sc.player.R
import com.sc.player.data.Channel
import com.sc.player.data.Kind
import com.sc.player.data.PositionStore
import com.sc.player.data.Profile
import com.sc.player.ui.theme.SCLogo
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted
import java.text.NumberFormat
import java.util.Locale

internal val PremiumGold = Color(0xFFEECD78)
private val GlassCard = Color(0xE60C1020)
private val GlassLine = Color(0x59FFFFFF)

/** الرئيسية بتصميم V7 Premium: خلفية سينمائية من آخر مشاهدة + كروت زجاجية ودهبي هادي. */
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
    Box(Modifier.fillMaxSize().background(Color(0xFF05070F))) {
        if (!hero?.logo.isNullOrBlank()) {
            AsyncImage(
                model = hero!!.logo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // تدرّجات سينمائية: غامق ناحية النص (بداية RTL) ومن تحت ناحية الكروت
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(listOf(Color.Transparent, Color(0x5905070F), Color(0xE605070F))),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x9905070F), Color.Transparent, Color(0xF205070F))),
            ),
        )
        if (wide) {
            WideHome(
                playlistId, playlistName, counts, hero, quick, favs, reloading,
                onOpen, onGuide, onDownloads, onReload, onExit, onPlayRecent, onPlayQuick,
                onToggleFav, profile, onProfile, onPro,
            )
        } else {
            PortraitHome(
                playlistId, playlistName, counts, hero, quick, favs, reloading,
                onOpen, onGuide, onDownloads, onReload, onExit, onPlayRecent, onPlayQuick,
                onToggleFav, profile, onProfile, onPro,
            )
        }
    }
}

@Composable
private fun WideHome(
    playlistId: String, playlistName: String, counts: Map<Kind, Int>, hero: Channel?,
    quick: List<Channel>, favs: Set<String>, reloading: Boolean,
    onOpen: (Dest) -> Unit, onGuide: () -> Unit, onDownloads: () -> Unit, onReload: () -> Unit,
    onExit: () -> Unit, onPlayRecent: (Int) -> Unit, onPlayQuick: (Int) -> Unit,
    onToggleFav: (String) -> Unit, profile: Profile, onProfile: () -> Unit, onPro: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 30.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PremiumBrand()
            NavPill(stringResource(R.string.nav_home), active = true) {}
            NavPill(stringResource(R.string.nav_live_tv), active = false) { onOpen(Dest.LiveTv) }
            NavPill(stringResource(R.string.nav_movies), active = false) { onOpen(Dest.Movies) }
            NavPill(stringResource(R.string.nav_series), active = false) { onOpen(Dest.Series) }
            NavPill(stringResource(R.string.nav_search), active = false) { onOpen(Dest.Search) }
            Box(Modifier.weight(1f))
            TopPill(playlistId, stringResource(R.string.home_playlist, playlistName), profile, onProfile)
            com.sc.player.ui.premium.ProBadge()
        }
        HeroBlock(hero, favs, big = true, modifier = Modifier.weight(1f).fillMaxWidth(), onPlay = { onPlayRecent(0) }, onToggleFav = onToggleFav, onLive = { onOpen(Dest.LiveTv) })
        if (quick.isNotEmpty()) {
            QuickRow(quick, onPlayQuick)
        }
        SectionRow(counts, onOpen, onGuide, Modifier.fillMaxWidth().height(126.dp).padding(top = 10.dp))
        ActionRow(reloading, onPro, onOpen, onDownloads, onReload, onExit, Modifier.fillMaxWidth().padding(top = 10.dp))
    }
}

@Composable
private fun PortraitHome(
    playlistId: String, playlistName: String, counts: Map<Kind, Int>, hero: Channel?,
    quick: List<Channel>, favs: Set<String>, reloading: Boolean,
    onOpen: (Dest) -> Unit, onGuide: () -> Unit, onDownloads: () -> Unit, onReload: () -> Unit,
    onExit: () -> Unit, onPlayRecent: (Int) -> Unit, onPlayQuick: (Int) -> Unit,
    onToggleFav: (String) -> Unit, profile: Profile, onProfile: () -> Unit, onPro: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            PremiumBrand()
            com.sc.player.ui.premium.ProBadge()
        }
        TopPill(playlistId, stringResource(R.string.home_playlist, playlistName), profile, onProfile, Modifier.fillMaxWidth())
        HeroBlock(hero, favs, big = false, modifier = Modifier.fillMaxWidth().height(300.dp), onPlay = { onPlayRecent(0) }, onToggleFav = onToggleFav, onLive = { onOpen(Dest.LiveTv) })
        if (quick.isNotEmpty()) QuickRow(quick, onPlayQuick)
        Row(Modifier.fillMaxWidth().height(124.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCard(stringResource(R.string.nav_live_tv), counts[Kind.Live], "LIVE", Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.LiveTv) }
            SectionCard(stringResource(R.string.nav_movies), counts[Kind.Movies], null, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Movies) }
        }
        Row(Modifier.fillMaxWidth().height(124.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCard(stringResource(R.string.nav_series), counts[Kind.Series], null, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Series) }
            SectionCard(stringResource(R.string.guide), null, null, Modifier.weight(1f).fillMaxHeight()) { onGuide() }
        }
        ActionRow(reloading, onPro, onOpen, onDownloads, onReload, onExit, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PremiumBrand() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SCLogo(42.dp)
        Column {
            // اسم SC Player يفضل LTR زي ما هو حتى في العربي
            Text("SC Player", color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("P R E M I U M", color = PremiumGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun NavPill(label: String, active: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (active) Color.White else Color.Transparent)
            .border(if (focused) 2.dp else 0.dp, if (focused) PremiumGold else Color.Transparent, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(label, color = if (active) Color(0xFF0A0E1A) else TextMuted, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun HeroBlock(
    hero: Channel?, favs: Set<String>, big: Boolean, modifier: Modifier,
    onPlay: () -> Unit, onToggleFav: (String) -> Unit, onLive: () -> Unit,
) {
    val ctx = LocalContext.current
    val progress = remember(hero?.url) { hero?.let { PositionStore(ctx).progress(it.url) } }
    Column(modifier, verticalArrangement = Arrangement.Bottom) {
        Text(
            if (hero != null) stringResource(R.string.continue_watching) else stringResource(R.string.tagline),
            color = PremiumGold, fontSize = if (big) 17.sp else 15.sp, fontWeight = FontWeight.Bold,
        )
        Text(
            hero?.name ?: "SC Player",
            color = TextMain, fontSize = if (big) 46.sp else 34.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = if (big) 54.sp else 40.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (!hero?.group.isNullOrBlank()) {
            Text(hero!!.group, color = TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
        if (progress != null) {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.width(if (big) 340.dp else 220.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.28f))) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Color(0xFFE12D41)))
                }
                Text("${(progress * 100).toInt()}%", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.padding(top = 18.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(32.dp)
            Row(
                Modifier
                    .onFocusChanged { focused = it.isFocused }
                    .clip(shape)
                    .background(Color.White)
                    .border(if (focused) 3.dp else 0.dp, if (focused) PremiumGold else Color.Transparent, shape)
                    .clickable(role = Role.Button, onClick = if (hero != null) onPlay else onLive)
                    .padding(horizontal = 30.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color(0xFF0A0E1A), modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.dl_play), color = Color(0xFF0A0E1A), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (hero != null) {
                val fav = hero.url in favs
                var favFocused by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .size(52.dp)
                        .onFocusChanged { favFocused = it.isFocused }
                        .clip(CircleShape)
                        .background(GlassCard)
                        .border(if (favFocused) 2.dp else 1.dp, if (favFocused) Color.White else PremiumGold.copy(alpha = 0.7f), CircleShape)
                        .clickable(role = Role.Button) { onToggleFav(hero.url) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (fav) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = stringResource(R.string.favorites),
                        tint = PremiumGold, modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickRow(quick: List<Channel>, onPlayQuick: (Int) -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(stringResource(R.string.continue_watching), color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        LazyRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(quick.take(18), key = { _, ch -> ch.url }) { i, ch ->
                var focused by remember { mutableStateOf(false) }
                val shape = RoundedCornerShape(18.dp)
                Column(
                    Modifier
                        .width(168.dp)
                        .onFocusChanged { focused = it.isFocused }
                        .clip(shape)
                        .background(GlassCard)
                        .border(if (focused) 2.dp else 1.dp, if (focused) PremiumGold else GlassLine, shape)
                        .clickable(role = Role.Button) { onPlayQuick(i) }
                        .padding(8.dp),
                ) {
                    Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF141A30)), contentAlignment = Alignment.Center) {
                        if (!ch.logo.isNullOrBlank()) {
                            AsyncImage(model = ch.logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Filled.Movie, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(30.dp))
                        }
                    }
                    Text(ch.name, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionRow(counts: Map<Kind, Int>, onOpen: (Dest) -> Unit, onGuide: () -> Unit, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionCard(stringResource(R.string.nav_live_tv), counts[Kind.Live], "LIVE", Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.LiveTv) }
        SectionCard(stringResource(R.string.nav_movies), counts[Kind.Movies], null, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Movies) }
        SectionCard(stringResource(R.string.nav_series), counts[Kind.Series], null, Modifier.weight(1f).fillMaxHeight()) { onOpen(Dest.Series) }
        SectionCard(stringResource(R.string.guide), null, null, Modifier.weight(1f).fillMaxHeight()) { onGuide() }
    }
}

@Composable
private fun SectionCard(label: String, count: Int?, tag: String?, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(26.dp)
    val fmt = remember { NumberFormat.getNumberInstance(Locale.US) }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(GlassCard)
            .border(if (focused) 2.5.dp else 1.dp, if (focused) PremiumGold else GlassLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 44.dp, height = 5.dp).clip(RoundedCornerShape(3.dp)).background(if (tag != null) Color(0xFFE12D41) else PremiumGold))
                if (tag != null) {
                    Text(
                        tag, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFE12D41)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Column {
                Text(label, color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (count != null) {
                    Text(fmt.format(count), color = TextMuted, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    reloading: Boolean, onPro: () -> Unit, onOpen: (Dest) -> Unit,
    onDownloads: () -> Unit, onReload: () -> Unit, onExit: () -> Unit, modifier: Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionPill("Pro", Icons.Filled.WorkspacePremium, gold = true, modifier = Modifier.weight(1f)) { onPro() }
        ActionPill(stringResource(R.string.nav_settings), Icons.Filled.Settings, modifier = Modifier.weight(1f)) { onOpen(Dest.Settings) }
        ActionPill(stringResource(R.string.change_playlist), Icons.Filled.VideoLibrary, modifier = Modifier.weight(1f)) { onOpen(Dest.Playlist) }
        ActionPill(stringResource(R.string.dl_title), Icons.Filled.Download, modifier = Modifier.weight(1f)) { onDownloads() }
        ActionPill(
            if (reloading) stringResource(R.string.reloading) else stringResource(R.string.tile_reload),
            Icons.Filled.Refresh, modifier = Modifier.weight(1f),
        ) { if (!reloading) onReload() }
        ActionPill(stringResource(R.string.nav_exit), Icons.AutoMirrored.Filled.ExitToApp, modifier = Modifier.weight(1f)) { onExit() }
    }
}

@Composable
private fun ActionPill(label: String, icon: ImageVector, gold: Boolean = false, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .height(74.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (gold) Color(0xFF2A1E05) else GlassCard)
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else if (gold) PremiumGold.copy(alpha = 0.8f) else GlassLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (gold) PremiumGold else TextMain, modifier = Modifier.size(24.dp))
        Text(
            label, color = if (gold) PremiumGold else TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp),
        )
    }
}

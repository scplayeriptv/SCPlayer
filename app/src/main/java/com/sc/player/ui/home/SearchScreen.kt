package com.sc.player.ui.home

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.R
import com.sc.player.data.Channel
import com.sc.player.data.Kind
import com.sc.player.data.kind
import com.sc.player.ui.theme.Cyan
import com.sc.player.ui.theme.Glass
import com.sc.player.ui.theme.GlassBorder
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** حد النتائج المعروضة لكل قسم — البحث بيوقف الجمع عند الحد ده. */
private const val MAX_PER_SECTION = 60

private class SearchResults(
    val live: List<Channel> = emptyList(),
    val movies: List<Channel> = emptyList(),
    val series: List<Channel> = emptyList(),
    val radio: List<Channel> = emptyList(),
    val truncated: Boolean = false,
) {
    val total: Int get() = live.size + movies.size + series.size + radio.size
    val isEmpty: Boolean get() = total == 0
}

/**
 * بحث فوري موحّد: من أول حرف، نتائج القنوات والأفلام والمسلسلات (والراديو)
 * مصنّفة في أقسام بالبوسترات. مرور واحد على القائمة الموجودة أصلًا في الذاكرة
 * من غير نسخها، وكل قسم محدود العدد، والفلترة في الخلفية مع debounce.
 * اللي بيبدأ بالحروف المكتوبة بيظهر قبل اللي بيحتويها في النص.
 */
@Composable
fun SearchScreen(
    items: List<Channel>,
    favs: Set<String>,
    epgTick: Int,
    onToggleFav: (String) -> Unit,
    onPlay: (List<Channel>, Int) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var debounced by remember { mutableStateOf(query) }
    val ctx = LocalContext.current
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!said.isNullOrBlank()) query = said.trim()
        }
    }
    val voicePrompt = stringResource(R.string.search_voice_prompt)
    val voiceNa = stringResource(R.string.search_voice_unavailable)
    LaunchedEffect(query) {
        if (query != debounced) {
            delay(180)
            debounced = query
        }
    }
    val searching = query.trim().isNotEmpty() && query != debounced
    val results by produceState(SearchResults(), items, debounced) {
        val q = debounced.trim()
        value = if (q.isEmpty()) SearchResults() else withContext(Dispatchers.Default) {
            // لكل قسم: اللي بيبدأ بالبحث الأول، وبعده اللي بيحتويه — بحد أقصى لكل قسم
            val starts = HashMap<Kind, MutableList<Channel>>()
            val contains = HashMap<Kind, MutableList<Channel>>()
            var truncated = false
            var scanned = 0
            for (ch in items) {
                if (++scanned % 4096 == 0) coroutineContext.ensureActive()
                val kind = ch.kind()
                val sList = starts.getOrPut(kind) { mutableListOf() }
                val cList = contains.getOrPut(kind) { mutableListOf() }
                if (sList.size >= MAX_PER_SECTION && cList.size >= MAX_PER_SECTION) {
                    // القسم ده شبعان: ما نفحصش الاسم أصلًا (أداء مع القوائم الضخمة)
                    if (Kind.entries.all {
                            (starts[it]?.size ?: 0) >= MAX_PER_SECTION &&
                                (contains[it]?.size ?: 0) >= MAX_PER_SECTION
                        }
                    ) {
                        truncated = true
                        break
                    }
                    continue
                }
                when {
                    ch.name.startsWith(q, ignoreCase = true) ->
                        if (sList.size < MAX_PER_SECTION) sList.add(ch) else truncated = true
                    ch.name.contains(q, ignoreCase = true) ->
                        if (cList.size < MAX_PER_SECTION) cList.add(ch) else truncated = true
                }
            }
            fun section(kind: Kind): List<Channel> =
                ((starts[kind].orEmpty()) + (contains[kind].orEmpty())).take(MAX_PER_SECTION)
            SearchResults(
                live = section(Kind.Live),
                movies = section(Kind.Movies),
                series = section(Kind.Series),
                radio = section(Kind.Radio),
                truncated = truncated,
            )
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScreenTitle(stringResource(R.string.nav_search))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_hint), color = TextMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextMuted) },
                singleLine = true,
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedVisibility(visible = searching, enter = fadeIn(), exit = fadeOut()) {
                            CircularProgressIndicator(color = Cyan, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = null, tint = TextMuted)
                            }
                        }
                        IconButton(onClick = {
                            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
                            }
                            try { voiceLauncher.launch(i) } catch (e: ActivityNotFoundException) {
                                Toast.makeText(ctx, voiceNa, Toast.LENGTH_SHORT).show()
                            } catch (e: SecurityException) {
                                Toast.makeText(ctx, voiceNa, Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("🎤", fontSize = 22.sp) }
                    }
                },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Cyan,
                    unfocusedBorderColor = GlassBorder,
                    focusedTextColor = TextMain,
                    unfocusedTextColor = TextMain,
                    cursorColor = Cyan,
                    focusedContainerColor = Glass,
                    unfocusedContainerColor = Glass,
                ),
            )
            if (debounced.trim().isNotEmpty() && !results.isEmpty) {
                Text(
                    stringResource(R.string.search_results_count, results.total) +
                        if (results.truncated) "+" else "",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (results.isEmpty) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        debounced.trim().isEmpty() -> stringResource(R.string.search_prompt)
                        searching -> stringResource(R.string.searching)
                        else -> stringResource(R.string.empty_nomatch)
                    },
                    color = TextMuted,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (results.live.isNotEmpty()) {
                    item(key = "h-live") {
                        SearchSectionHeader(Icons.Filled.LiveTv, stringResource(R.string.nav_live_tv), results.live.size)
                    }
                    itemsIndexed(results.live, key = { _, ch -> "live-${ch.url}" }) { i, ch ->
                        ChannelRow(
                            ch = ch,
                            now = epgNow(ch, epgTick),
                            fav = ch.url in favs,
                            live = true,
                            onFocus = {},
                            onToggleFav = { onToggleFav(ch.url) },
                            modifier = Modifier.animateItem(),
                        ) { onPlay(results.live, i) }
                    }
                }
                if (results.movies.isNotEmpty()) {
                    item(key = "h-movies") {
                        SearchSectionHeader(Icons.Filled.Movie, stringResource(R.string.nav_movies), results.movies.size)
                    }
                    item(key = "row-movies") {
                        PosterResultsRow(results.movies, favs, onToggleFav) { i -> onPlay(results.movies, i) }
                    }
                }
                if (results.series.isNotEmpty()) {
                    item(key = "h-series") {
                        SearchSectionHeader(Icons.Filled.VideoLibrary, stringResource(R.string.nav_series), results.series.size)
                    }
                    item(key = "row-series") {
                        PosterResultsRow(results.series, favs, onToggleFav) { i -> onPlay(results.series, i) }
                    }
                }
                if (results.radio.isNotEmpty()) {
                    item(key = "h-radio") {
                        SearchSectionHeader(Icons.Filled.Radio, stringResource(R.string.nav_radio), results.radio.size)
                    }
                    itemsIndexed(results.radio, key = { _, ch -> "radio-${ch.url}" }) { i, ch ->
                        ChannelRow(
                            ch = ch,
                            now = null,
                            fav = ch.url in favs,
                            live = false,
                            onFocus = {},
                            onToggleFav = { onToggleFav(ch.url) },
                            modifier = Modifier.animateItem(),
                        ) { onPlay(results.radio, i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(icon: ImageVector, title: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(20.dp))
        Text(title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(count.toString(), color = PremiumGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** صف بوسترات أفقي لنتائج الأفلام/المسلسلات. */
@Composable
private fun PosterResultsRow(
    list: List<Channel>,
    favs: Set<String>,
    onToggleFav: (String) -> Unit,
    onPlay: (Int) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(list, key = { _, ch -> ch.url }) { i, ch ->
            Box(Modifier.width(118.dp).animateItem()) {
                PosterCard(
                    ch = ch,
                    fav = ch.url in favs,
                    onFocus = {},
                    onToggleFav = { onToggleFav(ch.url) },
                ) { onPlay(i) }
            }
        }
    }
}

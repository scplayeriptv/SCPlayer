package com.sc.player.ui.home

import android.content.Context
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.Dp
import com.sc.player.ui.theme.Blue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import com.sc.player.ui.theme.BrandBrush
import com.sc.player.ui.theme.Glass
import com.sc.player.ui.theme.Ink
import com.sc.player.ui.theme.Violet
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.sc.player.data.epg.EpgRepository
import com.sc.player.data.PlaylistRepository
import com.sc.player.data.ParentalSession
import com.sc.player.data.UserPrefs
import com.sc.player.data.AccountInfo
import com.sc.player.data.NotXtreamPanelException
import com.sc.player.data.XtreamClient
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import com.sc.player.data.appLanguages
import com.sc.player.data.AppLanguage
import com.sc.player.data.LocaleHelper
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import com.sc.player.R
import androidx.compose.ui.res.stringResource
import com.sc.player.data.update.UpdateInfo
import com.sc.player.data.update.Updater
import com.sc.player.ui.theme.Cyan
import com.sc.player.ui.theme.GlassBorder
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted
import com.sc.player.ui.update.UpdateDialog
import com.sc.player.data.activityOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun cacheBytes(ctx: Context): Long {
    val images = ctx.imageLoader.diskCache?.size ?: 0L
    val updates = File(ctx.cacheDir, "updates").walkTopDown().filter { it.isFile }.sumOf { it.length() }
    return images + updates
}

private fun mb(bytes: Long): String = "%.1f MB".format(bytes / 1048576.0)

@Composable
fun SettingsScreen(
    playlistId: String,
    groups: List<String>,
    checkable: List<com.sc.player.data.Channel>,
    onParentalChanged: () -> Unit,
    onProfileChanged: () -> Unit,
    onCleanupChanged: () -> Unit,
    onPlaylists: () -> Unit,
    onTool: (String) -> Unit,
    onAbout: () -> Unit,
    onResetUserData: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openOutputStream(uri, "w")!!.use { it.write(com.sc.player.data.BackupManager.export(ctx).toByteArray()) }
                }.isSuccess
            }
            android.widget.Toast.makeText(ctx, if (ok) R.string.backup_done else R.string.backup_failed, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val restoreLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }
                    .mapCatching { com.sc.player.data.BackupManager.import(ctx, it).getOrThrow() }
            }
            if (res.isSuccess) {
                com.sc.player.ui.theme.ThemeState.current = com.sc.player.ui.theme.AppTheme.byId(com.sc.player.data.UserPrefs(ctx).theme())
                android.widget.Toast.makeText(ctx, R.string.restore_done, android.widget.Toast.LENGTH_LONG).show()
                ctx.activityOrNull()?.recreate()
            } else {
                android.widget.Toast.makeText(ctx, R.string.restore_failed, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    val updater = remember { Updater(ctx) }
    var cache by remember { mutableLongStateOf(0L) }
    var cacheLoaded by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var resetDone by remember { mutableStateOf(false) }
    var savedLang by remember { mutableStateOf(LocaleHelper.saved(ctx)) }
    var showLanguages by remember { mutableStateOf(false) }
    val prefs = remember { UserPrefs(ctx) }
    var showParental by remember { mutableStateOf(false) }
    var parentalTick by remember { mutableStateOf(0) }
    var showEpg by remember { mutableStateOf(false) }
    var showDiag by remember { mutableStateOf(false) }
    var dedupe by remember { mutableStateOf(prefs.dedupe()) }
    var hiddenSet by remember { mutableStateOf(prefs.hiddenGroups()) }
    var showHide by remember { mutableStateOf(false) }
    var showCheck by remember { mutableStateOf(false) }
    var hideDead by remember { mutableStateOf(prefs.hideDead()) }
    var deadCount by remember { mutableStateOf(prefs.deadUrls().size) }
    var epgUrl by remember { mutableStateOf(prefs.epgOverride(playlistId).orEmpty()) }

    LaunchedEffect(Unit) {
        cache = withContext(Dispatchers.IO) { cacheBytes(ctx) }
        cacheLoaded = true
    }

    var sectionName by rememberSaveable { mutableStateOf(Section.General.name) }
    var showSection by rememberSaveable { mutableStateOf(false) }
    var showPro by remember { mutableStateOf(false) }
    val section = Section.valueOf(sectionName)
    var autoPlay by remember { mutableStateOf(prefs.autoPlay()) }
    var hw by remember { mutableStateOf(prefs.hardwareDecoding()) }
    var bg by remember { mutableStateOf(prefs.backgroundPlay()) }
    var pip by remember { mutableStateOf(prefs.pip()) }
    var reconnect by remember { mutableStateOf(prefs.autoReconnect()) }
    var bufferMode by remember { mutableStateOf(prefs.bufferMode()) }
    var stats by remember { mutableStateOf(prefs.showStats()) }
    var introSkip by remember { mutableStateOf(prefs.introSkip()) }
    var engine by remember { mutableStateOf(prefs.playerEngine()) }
    var profilesTick by remember { mutableStateOf(0) }
    var editingProfile by remember { mutableStateOf<com.sc.player.data.Profile?>(null) }
    var addingProfile by remember { mutableStateOf(false) }
    // بيانات الحساب: null = بيتحمّل، Result = جاهز
    var account by remember { mutableStateOf<Result<AccountInfo>?>(null) }
    LaunchedEffect(section == Section.Account, playlistId) {
        if (section == Section.Account && account == null) {
            val url = PlaylistRepository(ctx.applicationContext).playlists().firstOrNull { it.id == playlistId }?.url.orEmpty()
            account = XtreamClient(ctx.applicationContext).accountInfo(url)
        }
    }
    val cfgS = LocalConfiguration.current
    val wide = cfgS.screenWidthDp >= 900 && cfgS.screenHeightDp >= 480
    val compactH = cfgS.screenHeightDp < 480
    var showTheme by remember { mutableStateOf(false) }

    // نفس أكشن فحص التحديثات الحقيقي، بيستخدمه كارت الشبكة وصف حول التطبيق.
    val doCheckUpdates: () -> Unit = {
        if (!checking) {
            checking = true
            scope.launch {
                val info = updater.check()
                checking = false
                if (info == null) {
                    updateStatus = ctx.getString(R.string.up_to_date, updater.currentVersionCode().toInt())
                } else {
                    updateStatus = ctx.getString(R.string.update_available_build, info.versionCode.toInt())
                    update = info
                }
            }
        }
    }
    // نفس أكشن مسح الكاش الحقيقي.
    val doClearCache: () -> Unit = {
        scope.launch {
            withContext(Dispatchers.IO) {
                ctx.imageLoader.diskCache?.clear()
                File(ctx.cacheDir, "updates").deleteRecursively()
            }
            ctx.imageLoader.memoryCache?.clear()
            cache = withContext(Dispatchers.IO) { cacheBytes(ctx) }
        }
    }

    val rows: @Composable () -> Unit = {
        val ac = sectionAccent(section)
        when (section) {
            Section.General -> {
                GroupLabel(stringResource(R.string.set_grp_appearance))
                SettingsCard {
                    SettingRow(
                        stringResource(R.string.set_language),
                        null,
                        value = appLanguages.firstOrNull { it.code == savedLang }?.nativeName ?: stringResource(R.string.set_language_system),
                        lead = Icons.Filled.Language,
                        accent = ac,
                    ) { showLanguages = true }
                    RowDivider()
                    ThemePicker(prefs)
                }
            }
            Section.Playback -> {
                GroupLabel(stringResource(R.string.set_grp_playback))
                SettingsCard {
                    ToggleRow(stringResource(R.string.set_auto_play), stringResource(R.string.set_auto_play_sub), autoPlay, Icons.Filled.PlayCircle, ac) {
                        autoPlay = it
                        prefs.setAutoPlay(it)
                    }
                    RowDivider()
                    ToggleRow(stringResource(R.string.set_bg_play), stringResource(R.string.set_bg_play_sub), bg, Icons.Filled.Headphones, ac) {
                        bg = it
                        prefs.setBackgroundPlay(it)
                    }
                    RowDivider()
                    ToggleRow(stringResource(R.string.set_pip), stringResource(R.string.set_pip_sub), pip, Icons.Filled.PictureInPicture, ac) {
                        pip = it
                        prefs.setPip(it)
                    }
                    RowDivider()
                    SettingRow(
                        stringResource(R.string.set_intro),
                        stringResource(R.string.set_intro_sub),
                        value = if (introSkip == 0) stringResource(R.string.set_intro_off) else stringResource(R.string.set_intro_sec, introSkip),
                        lead = Icons.Filled.SkipNext,
                        accent = ac,
                    ) {
                        val opts = listOf(0, 60, 85, 90, 120)
                        introSkip = opts[(opts.indexOf(introSkip).let { if (it < 0) 0 else it } + 1) % opts.size]
                        prefs.setIntroSkip(introSkip)
                    }
                }
                SettingsCard {
                    SettingRow(
                        stringResource(R.string.set_player_engine),
                        stringResource(R.string.set_player_engine_sub),
                        value = stringResource(if (engine == 1) R.string.engine_mpv else R.string.engine_exo),
                        lead = Icons.Filled.PlayCircle,
                        accent = ac,
                    ) {
                        engine = if (engine == 1) 0 else 1
                        prefs.setPlayerEngine(engine)
                    }
                }
                GroupLabel(stringResource(R.string.set_grp_performance))
                SettingsCard {
                    ToggleRow(stringResource(R.string.set_hw), stringResource(R.string.set_hw_sub), hw, Icons.Filled.Memory, ac) {
                        hw = it
                        prefs.setHardwareDecoding(it)
                    }
                    RowDivider()
                    ToggleRow(stringResource(R.string.set_reconnect), stringResource(R.string.set_reconnect_sub), reconnect, Icons.Filled.Sync, ac) {
                        reconnect = it
                        prefs.setAutoReconnect(it)
                    }
                    RowDivider()
                    SettingRow(
                        stringResource(R.string.set_buffer),
                        stringResource(R.string.set_buffer_sub),
                        value = stringResource(
                            when (bufferMode) {
                                0 -> R.string.buffer_low
                                2 -> R.string.buffer_high
                                else -> R.string.buffer_normal
                            },
                        ),
                        lead = Icons.Filled.Speed,
                        accent = ac,
                    ) {
                        bufferMode = (bufferMode + 1) % 3
                        prefs.setBufferMode(bufferMode)
                    }
                }
                GroupLabel(stringResource(R.string.set_grp_diag))
                SettingsCard {
                    ToggleRow(stringResource(R.string.set_stats), stringResource(R.string.set_stats_sub), stats, Icons.Filled.Equalizer, ac) {
                        stats = it
                        prefs.setShowStats(it)
                    }
                }
            }
            Section.Content -> {
                SettingsCard {
                    SettingRow(
                        stringResource(R.string.nav_playlist),
                        null,
                        value = stringResource(R.string.set_playlists_sub),
                        lead = Icons.Filled.VideoLibrary,
                        accent = ac,
                        onClick = onPlaylists,
                    )
                }
                Spacer(Modifier.height(12.dp))
                SettingsCard {
                    SettingRow(
                        stringResource(R.string.epg_title),
                        null,
                        value = if (epgUrl.isBlank()) stringResource(R.string.epg_auto) else epgUrl,
                        lead = Icons.Filled.DateRange,
                        accent = ac,
                    ) { showEpg = true }
                }
                Spacer(Modifier.height(12.dp))
                SettingsCard {
                    SettingRow(stringResource(R.string.diag_title), stringResource(R.string.diag_sub), value = null, lead = Icons.Filled.Build, accent = ac) { showDiag = true }
                }
                Spacer(Modifier.height(12.dp))
                GroupLabel(stringResource(R.string.set_sec_cleanup))
                SettingsCard {
                    ToggleRow(stringResource(R.string.set_dedupe), stringResource(R.string.set_dedupe_sub), dedupe, Icons.Filled.ContentCopy, ac) {
                        dedupe = it
                        prefs.setDedupe(it)
                        onCleanupChanged()
                    }
                    RowDivider()
                    SettingRow(
                        stringResource(R.string.set_hide_groups),
                        stringResource(R.string.set_hide_groups_sub),
                        stringResource(R.string.set_hidden_count, hiddenSet.size),
                        lead = Icons.Filled.VisibilityOff,
                        accent = ac,
                    ) { showHide = true }
                    RowDivider()
                    SettingRow(
                        stringResource(R.string.set_check),
                        stringResource(R.string.set_check_sub),
                        stringResource(R.string.set_dead_count, deadCount),
                        lead = Icons.Filled.Build,
                        accent = ac,
                    ) { showCheck = true }
                    RowDivider()
                    ToggleRow(stringResource(R.string.set_hide_dead), stringResource(R.string.set_hide_dead_sub), hideDead, Icons.Filled.Block, ac) {
                        hideDead = it
                        prefs.setHideDead(it)
                        onCleanupChanged()
                    }
                }
            }
            Section.Profiles -> {
                SettingsCard {
                    val all = profilesTick.let { prefs.profiles() }
                    val activeId = profilesTick.let { prefs.activeProfile().id }
                    all.forEach { p ->
                        SettingRow(
                            "${p.avatarEmoji()}  ${p.displayName()}",
                            if (p.kids) stringResource(R.string.profile_kids_badge) else null,
                            value = if (p.id == activeId) stringResource(R.string.profile_active) else null,
                            lead = Icons.Filled.Person,
                            accent = ac,
                        ) { editingProfile = p }
                        RowDivider()
                    }
                    if (all.size < com.sc.player.data.UserPrefs.MAX_PROFILES) {
                        SettingRow(stringResource(R.string.profile_add), null, value = null, lead = Icons.Filled.PersonAdd, accent = ac) { addingProfile = true }
                    } else {
                        Spacer(Modifier.height(2.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                SettingsCard {
                    SettingRow(
                        stringResource(R.string.parental_title),
                        null,
                        // parentalTick بس عشان السطر يتحدّث بعد أي تغيير
                        value = parentalTick.let {
                            val n = prefs.lockedGroups().size + prefs.lockedSections().size
                            when {
                                !prefs.hasPin() -> stringResource(R.string.parental_off)
                                ParentalSession.unlocked -> stringResource(R.string.parental_unlocked)
                                else -> stringResource(R.string.parental_on, n)
                            }
                        },
                        lead = Icons.Filled.Lock,
                        accent = ac,
                    ) { showParental = true }
                }
            }
            Section.Account -> {
                com.sc.player.ui.activation.AccountCard(playlistId, Modifier.padding(bottom = 12.dp))
                SettingsCard {
                val acc = account
                when {
                    acc == null -> InfoRow(stringResource(R.string.set_sec_account), stringResource(R.string.acc_loading))
                    acc?.isFailure == true -> InfoRow(
                        stringResource(R.string.set_sec_account),
                        if (acc?.exceptionOrNull() is NotXtreamPanelException) stringResource(R.string.acc_not_xtream)
                        else stringResource(R.string.acc_failed),
                    )
                    else -> {
                        val a = acc!!.getOrThrow()
                        InfoRow(stringResource(R.string.acc_status), a.status.ifBlank { "—" })
                        RowDivider()
                        val exp = a.expires
                        InfoRow(
                            stringResource(R.string.acc_expires),
                            if (exp == null) stringResource(R.string.acc_unlimited) else {
                                val ms = exp * 1000
                                val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(ms))
                                val days = ((ms - System.currentTimeMillis()) / 86_400_000L).toInt()
                                if (days < 0) "$date — " + stringResource(R.string.acc_expired)
                                else "$date — " + stringResource(R.string.acc_days_left, days)
                            },
                        )
                        RowDivider()
                        InfoRow(
                            stringResource(R.string.acc_connections),
                            "${a.activeConnections ?: "—"} / ${a.maxConnections ?: "—"}",
                        )
                        RowDivider()
                        InfoRow(
                            stringResource(R.string.acc_type),
                            stringResource(if (a.trial) R.string.acc_trial else R.string.acc_full),
                        )
                    }
                }
                }
            }
            Section.Data -> {
                GroupLabel(stringResource(R.string.set_grp_maintenance))
                SettingsCard {
                    SettingRow(
                        stringResource(R.string.set_clear_cache),
                        null,
                        value = if (cacheLoaded) mb(cache) else stringResource(R.string.calculating),
                        icon = Icons.Filled.Delete,
                        lead = Icons.Filled.Storage,
                        accent = ac,
                        onClick = doClearCache,
                    )
                    RowDivider()
                    SettingRow(stringResource(R.string.set_backup), stringResource(R.string.set_backup_sub), null, lead = Icons.Filled.Backup, accent = ac) {
                        backupLauncher.launch("scplayer-backup.json")
                    }
                    RowDivider()
                    SettingRow(stringResource(R.string.set_backup_restore), stringResource(R.string.set_backup_restore_sub), null, lead = Icons.Filled.Restore, accent = ac) {
                        restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }
                }
                GroupLabel(stringResource(R.string.set_grp_reset))
                SettingsCard {
                    SettingRow(
                        stringResource(R.string.set_reset),
                        null,
                        value = if (resetDone) stringResource(R.string.done) else stringResource(R.string.set_reset_sub),
                        lead = Icons.Filled.DeleteForever,
                        accent = ac,
                    ) {
                        com.sc.player.data.PositionStore(ctx).clear()
                        onResetUserData()
                        resetDone = true
                    }
                    RowDivider()
                    SettingRow(stringResource(R.string.set_restore), null, value = null, lead = Icons.Filled.RestartAlt, accent = ac) {
                        prefs.restoreDefaults()
                        autoPlay = prefs.autoPlay()
                        hw = prefs.hardwareDecoding()
                        bg = prefs.backgroundPlay()
                        pip = prefs.pip()
                        reconnect = prefs.autoReconnect()
                        bufferMode = prefs.bufferMode()
                        stats = prefs.showStats()
                        introSkip = prefs.introSkip()
                engine = prefs.playerEngine()
                    }
                }
            }
            Section.About -> SettingsCard {
                SettingRow(
                    stringResource(R.string.set_check_updates),
                    null,
                    value = if (checking) stringResource(R.string.checking)
                    else updateStatus ?: stringResource(R.string.installed_build, updater.currentVersionCode().toInt()),
                    icon = Icons.Filled.Refresh,
                    lead = Icons.Filled.Sync,
                    accent = ac,
                    onClick = doCheckUpdates,
                )
                RowDivider()
                SettingRow(
                    stringResource(R.string.nav_about),
                    null,
                    value = stringResource(R.string.set_about_sub),
                    lead = Icons.Filled.Info,
                    accent = ac,
                    onClick = onAbout,
                )
                RowDivider()
                com.sc.player.ui.activation.DeviceCodesCard(Modifier.padding(12.dp))
            }
        }
    }

    // شبكة كروت الإعدادات: عنوان بترس فوق، وكروت كبيرة أيقونة ملونة فوق واسم تحتها.
    // landscape 4 في الصف (16 كارت = 4 صفوف)، وكلها باينة في شاشة واحدة من غير سكرول ولا قص.
    val installedTxt = stringResource(R.string.installed_build, updater.currentVersionCode().toInt())
    val parentalValue = parentalTick.let {
        val n = prefs.lockedGroups().size + prefs.lockedSections().size
        when {
            !prefs.hasPin() -> stringResource(R.string.parental_off)
            ParentalSession.unlocked -> stringResource(R.string.parental_unlocked)
            else -> stringResource(R.string.parental_on, n)
        }
    }
    val gold = Color(0xFFEECD78)
    val tiles = listOf(
        TileData(Icons.Filled.AccountCircle, stringResource(R.string.set_tile_my_account), null, null, gold) {
            sectionName = Section.Account.name; showSection = true
        },
        TileData(
            Icons.Filled.WorkspacePremium, "Pro",
            stringResource(if (com.sc.player.data.Premium.active) R.string.pro_status_on else R.string.pro_status_off),
            com.sc.player.data.Premium.active, gold,
        ) { showPro = true },
        TileData(Icons.Filled.SwapHoriz, stringResource(R.string.set_tile_change_playlist), stringResource(R.string.set_playlists_sub), null, Color(0xFF38BDF8), onPlaylists),
        TileData(
            Icons.Filled.Language, stringResource(R.string.set_language),
            appLanguages.firstOrNull { it.code == savedLang }?.nativeName ?: stringResource(R.string.set_language_system),
            null, Color(0xFFFFA94D),
        ) { showLanguages = true },
        TileData(Icons.Filled.Lock, stringResource(R.string.parental_title), parentalValue, null, Color(0xFFFF6B6B)) {
            showParental = true
        },
        TileData(
            Icons.Filled.Sync, stringResource(R.string.set_check_updates),
            if (checking) stringResource(R.string.checking) else updateStatus ?: installedTxt,
            null, Color(0xFF34D399), doCheckUpdates,
        ),
        TileData(
            Icons.Filled.Delete, stringResource(R.string.set_clear_cache),
            if (cacheLoaded) mb(cache) else stringResource(R.string.calculating),
            null, Color(0xFFFBBF24), doClearCache,
        ),
        TileData(
            Icons.Filled.GridView, stringResource(R.string.set_tile_categories),
            stringResource(R.string.set_hidden_count, hiddenSet.size),
            null, Color(0xFFB388FF),
        ) { showHide = true },
        TileData(
            Icons.Filled.LiveTv, stringResource(R.string.set_tile_player),
            stringResource(if (engine == 1) R.string.engine_mpv else R.string.engine_exo),
            null, Color(0xFF60A5FA),
        ) { sectionName = Section.Playback.name; showSection = true },
        TileData(Icons.Filled.Palette, stringResource(R.string.set_tile_wallpaper), stringResource(R.string.set_theme), null, Color(0xFF2DD4BF)) {
            showTheme = true
        },
        TileData(
            Icons.Filled.PlayCircle, stringResource(R.string.set_auto_play),
            stringResource(if (autoPlay) R.string.set_tile_on else R.string.set_tile_off),
            autoPlay, Color(0xFFF59E0B),
        ) {
            autoPlay = !autoPlay
            prefs.setAutoPlay(autoPlay)
        },
        TileData(Icons.Filled.Info, stringResource(R.string.nav_about), installedTxt, null, Color(0xFF7DD3FC), onAbout),
        TileData(
            Icons.Filled.VideoLibrary, stringResource(R.string.set_sec_content),
            stringResource(R.string.set_dead_count, deadCount),
            null, Color(0xFFA78BFA),
        ) { sectionName = Section.Content.name; showSection = true },
        TileData(
            Icons.Filled.Person, stringResource(R.string.set_sec_profiles),
            profilesTick.let { prefs.activeProfile().displayName() },
            null, Color(0xFF5EEAD4),
        ) { sectionName = Section.Profiles.name; showSection = true },
        TileData(
            Icons.Filled.Speed, stringResource(R.string.set_tile_network),
            stringResource(
                when (bufferMode) {
                    0 -> R.string.buffer_low
                    2 -> R.string.buffer_high
                    else -> R.string.buffer_normal
                },
            ),
            null, Color(0xFFFB923C),
        ) { showDiag = true },
        TileData(
            Icons.Filled.Storage, stringResource(R.string.set_sec_data),
            if (cacheLoaded) mb(cache) else stringResource(R.string.calculating),
            null, gold,
        ) { sectionName = Section.Data.name; showSection = true },
    )
    val columns = if (cfgS.screenWidthDp >= 600) 4 else 3
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = if (columns == 4) 24.dp else 16.dp)
            .padding(top = if (compactH) 8.dp else 16.dp, bottom = if (compactH) 10.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(if (compactH) 8.dp else 12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Settings, null,
                tint = gold,
                modifier = Modifier.size(if (compactH) 26.dp else 34.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.nav_settings),
                color = TextMain,
                fontSize = if (compactH) 22.sp else 28.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        tiles.chunked(columns).forEach { rowTiles ->
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(if (compactH) 8.dp else 12.dp),
            ) {
                rowTiles.forEach { t ->
                    Box(Modifier.weight(1f).fillMaxHeight()) { SettingTile(t) }
                }
                repeat(columns - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    if (showSection) {
        Dialog(onDismissRequest = { showSection = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val shape = RoundedCornerShape(24.dp)
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(0.9f)
                    .heightIn(max = (cfgS.screenHeightDp - 32).dp)
                    .clip(shape)
                    .background(com.sc.player.ui.theme.Bg)
                    .border(1.dp, GlassBorder, shape)
                    .padding(16.dp),
            ) {
                Text(
                    stringResource(section.titleRes),
                    color = TextMain,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                Column(Modifier.verticalScroll(rememberScrollState())) { rows() }
            }
        }
    }
    if (showTheme) {
        Dialog(onDismissRequest = { showTheme = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val shape = RoundedCornerShape(24.dp)
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(0.9f)
                    .clip(shape)
                    .background(com.sc.player.ui.theme.Bg)
                    .border(1.dp, GlassBorder, shape)
                    .padding(16.dp),
            ) {
                Text(
                    stringResource(R.string.set_tile_wallpaper),
                    color = TextMain,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                SettingsCard { ThemePicker(prefs) }
            }
        }
    }

    if (showPro) com.sc.player.ui.premium.ProSheet { showPro = false }
    update?.let { UpdateDialog(it, onDismiss = { update = null }) }

    if (editingProfile != null || addingProfile) {
        ProfileEditDialog(
            prefs = prefs,
            initial = editingProfile,
            isActive = editingProfile?.id == prefs.activeProfile().id,
            onChanged = { profilesTick++; onProfileChanged() },
            onClose = { editingProfile = null; addingProfile = false },
        )
    }

    if (showParental) {
        ParentalFlow(
            prefs = prefs,
            groups = groups,
            onChanged = {
                parentalTick++
                onParentalChanged()
            },
            onClose = { showParental = false },
        )
    }

    if (showDiag) DiagnosticsDialog(playlistId, onClose = { showDiag = false })

    if (showEpg) {
        var text by remember { mutableStateOf(epgUrl) }
        val applyEpg: (String) -> Unit = { value ->
            val url = value.trim()
            prefs.setEpgOverride(playlistId, url.ifBlank { null })
            epgUrl = url
            showEpg = false
            scope.launch {
                val repo = EpgRepository(ctx.applicationContext)
                repo.clearCache(playlistId)
                PlaylistRepository(ctx.applicationContext).playlists()
                    .firstOrNull { it.id == playlistId }
                    ?.let { repo.load(it, force = true) }
            }
        }
        AlertDialog(
            onDismissRequest = { showEpg = false },
            title = { Text(stringResource(R.string.epg_title)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.epg_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            },
            confirmButton = { TextButton(onClick = { applyEpg(text) }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { applyEpg("") }) { Text(stringResource(R.string.clear)) } },
        )
    }

    if (showCheck) {
        ChannelCheckDialog(
            all = checkable,
            favs = prefs.favorites(),
            previousDead = prefs.deadUrls(),
            onDismiss = { showCheck = false },
            onFinished = { dead, hide ->
                prefs.setDeadUrls(dead)
                deadCount = dead.size
                if (hide) {
                    prefs.setHideDead(true)
                    hideDead = true
                }
                showCheck = false
                onCleanupChanged()
            },
        )
    }
    if (showHide) {
        HideGroupsDialog(
            groups = groups,
            hidden = hiddenSet,
            onDismiss = { showHide = false },
            onSave = {
                prefs.setHiddenGroups(it)
                hiddenSet = it
                showHide = false
                onCleanupChanged()
            },
        )
    }
    if (showLanguages) {
        val options = listOf<AppLanguage?>(null) + appLanguages
        AlertDialog(
            onDismissRequest = { showLanguages = false },
            title = { Text(stringResource(R.string.set_language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { lang ->
                        val label = lang?.nativeName ?: stringResource(R.string.set_language_system)
                        val chosen = lang?.code == savedLang
                        TextButton(
                            onClick = {
                                showLanguages = false
                                if (lang?.code != savedLang) {
                                    LocaleHelper.save(ctx, lang?.code)
                                    savedLang = lang?.code
                                    ctx.findActivity()?.recreate()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                (if (chosen) "✓  " else "") + label,
                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showLanguages = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private enum class Section(val titleRes: Int, val icon: ImageVector) {
    General(R.string.set_sec_general, Icons.Filled.Palette),
    Playback(R.string.set_sec_playback, Icons.Filled.PlayArrow),
    Content(R.string.set_sec_content, Icons.Filled.VideoLibrary),
    Profiles(R.string.set_sec_profiles, Icons.Filled.Person),
    Account(R.string.set_sec_account, Icons.Filled.AccountCircle),
    Data(R.string.set_sec_data, Icons.Filled.Storage),
    About(R.string.nav_about, Icons.Filled.Info),
}

@Composable
private fun sectionAccent(s: Section): Color = when (s.ordinal % 5) {
    0 -> Cyan
    1 -> Violet
    2 -> Blue
    3 -> Color(0xFFFFA94D)
    else -> Color(0xFFB388FF)
}

@Composable
private fun IconBadge(icon: ImageVector, accent: Color, size: Dp = 38.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 3.4f)).background(accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = accent, modifier = Modifier.size(size * 0.55f)) }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(shape)
            .background(Glass)
            .border(1.dp, GlassBorder, shape)
            .padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
private fun SectionItem(s: Section, selected: Boolean, accent: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (selected) BrandBrush else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
            .border(if (focused) 2.dp else 0.dp, if (focused) Cyan else Color.Transparent, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(s.icon, null, tint = if (selected) Ink else accent, modifier = Modifier.size(21.dp))
        Text(
            stringResource(s.titleRes),
            color = if (selected) Ink else TextMain,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun SectionChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Text(
        text,
        color = if (selected) Ink else TextMain,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) BrandBrush else Brush.linearGradient(listOf(Glass, Glass)))
            .border(1.dp, if (selected) Color.Transparent else GlassBorder, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(value, color = TextMuted, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1.4f))
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 62.dp, end = 14.dp).height(1.dp).background(GlassBorder))
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String?,
    value: String?,
    icon: ImageVector? = null,
    lead: ImageVector? = null,
    accent: Color = Cyan,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .border(if (focused) 2.dp else 0.dp, if (focused) Cyan else Color.Transparent, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // قيمة طويلة تنزل تحت العنوان بدل ما تضغطه
        val stacked = value != null && value.length > 18
        if (lead != null) IconBadge(lead, accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            subtitle?.let { Text(it, color = TextMuted, fontSize = 13.sp) }
            if (stacked) Text(value!!, color = TextMuted, fontSize = 13.sp)
        }
        if (!stacked) value?.let {
            Text(it, color = TextMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
        }
        if (icon != null) Icon(icon, null, tint = Cyan, modifier = Modifier.size(22.dp))
        else Text("›", color = TextMuted, fontSize = 24.sp)
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        color = Cyan,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 2.dp),
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, lead: ImageVector? = null, accent: Color = Cyan, onChange: (Boolean) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .border(if (focused) 2.dp else 0.dp, if (focused) Cyan else Color.Transparent, shape)
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (lead != null) IconBadge(lead, accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextMuted, fontSize = 13.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Violet,
                checkedThumbColor = Ink,
                uncheckedTrackColor = Glass,
                uncheckedThumbColor = TextMuted,
                uncheckedBorderColor = GlassBorder,
            ),
        )
    }
}

private class TileData(
    val icon: ImageVector,
    val title: String,
    val value: String?,
    val on: Boolean?,
    val accent: Color,
    val onClick: () -> Unit,
)

/** كارت في شبكة الإعدادات: أيقونة ملونة فوق، الاسم تحتها، وقيمة صغيرة — بهوية charcoal/gold. */
@Composable
private fun SettingTile(t: TileData) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    val gold = Color(0xFFEECD78)
    val compact = LocalConfiguration.current.screenHeightDp < 480
    Column(
        Modifier
            .fillMaxSize()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) Color(0xFF1E2129) else Color(0xFF14161C))
            .border(if (focused) 2.dp else 1.dp, if (focused) gold else gold.copy(alpha = 0.22f), shape)
            .clickable(role = Role.Button, onClick = t.onClick)
            .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(t.icon, null, tint = t.accent, modifier = Modifier.size(if (compact) 30.dp else 40.dp))
            if (t.on != null) {
                Box(
                    Modifier
                        .size(10.dp)
                        .background(if (t.on) Color(0xFF34D399) else Color.White.copy(alpha = 0.25f), androidx.compose.foundation.shape.CircleShape),
                )
            }
        }
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        Text(
            t.title,
            color = TextMain,
            fontSize = if (compact) 14.sp else 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        t.value?.let {
            Spacer(Modifier.height(2.dp))
            Text(
                it,
                color = TextMuted,
                fontSize = if (compact) 10.sp else 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

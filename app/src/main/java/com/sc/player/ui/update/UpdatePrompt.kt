package com.sc.player.ui.update

import com.sc.player.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.data.update.UpdateInfo
import com.sc.player.data.update.UpdateMode
import com.sc.player.data.update.UpdateManager
import com.sc.player.data.update.UpdateState
import com.sc.player.data.update.Updater
import com.sc.player.ui.theme.Cyan
import com.sc.player.ui.theme.GlassBorder
import com.sc.player.ui.theme.TextMuted

/** بيفحص التحديث مرة في كل تشغيل، ولو فيه نسخة أحدث بيعرض نافذة تحديث. */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current
    val updater = remember { Updater(ctx) }
    var info by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        if (!UpdateState.checked) {
            UpdateState.checked = true
            info = updater.check()
        }
    }

    val update = info ?: return
    UpdateDialog(update, onDismiss = { info = null })
}

/** نافذة التحديث: باتش صغير افتراضيًا، والكامل بزر صريح بس — مفيش fallback صامت. */
@Composable
fun UpdateDialog(update: UpdateInfo, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val updater = remember { Updater(ctx) }
    val state by UpdateManager.state.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }
    var patchFailed by remember { mutableStateOf(false) }
    var lastMode by remember { mutableStateOf<UpdateMode?>(null) }
    fun mb(b: Long) = "%.1f MB".format(b / 1048576.0)
    val downloading = state as? UpdateManager.State.Downloading

    LaunchedEffect(state) {
        val s = state
        if (s is UpdateManager.State.Ready) {
            UpdateManager.cancelReadyNotification(ctx)
            UpdateManager.reset()
            onDismiss()
            updater.install(s.file)
        } else if (s is UpdateManager.State.Failed) {
            // فشل الباتش لا ينزّل الكامل من نفسه: خطأ واضح + إعادة محاولة + زر كامل صريح.
            patchFailed = lastMode == UpdateMode.PATCH
            message = ctx.getString(if (patchFailed) R.string.update_patch_failed else R.string.download_failed)
            UpdateManager.reset()
        }
    }

    fun start(mode: UpdateMode) {
        message = null
        if (!updater.canInstall()) {
            updater.openInstallPermissionSettings()
            message = ctx.getString(R.string.allow_install)
        } else {
            lastMode = mode
            UpdateManager.start(ctx, update, mode)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_title)) },
        text = {
            Column {
                Text(stringResource(R.string.update_text, update.versionCode.toInt()))
                if (downloading == null) {
                    if (update.isDelta) {
                        Text(
                            stringResource(R.string.update_size_delta, mb(update.patchSize)),
                            color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                        )
                        if (update.transitionUrl != null) {
                            Text(
                                stringResource(R.string.update_transition_note, mb(update.transitionSize)),
                                color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.update_no_patch),
                            color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                        )
                        Text(
                            stringResource(R.string.update_size, mb(update.size)),
                            color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                downloading?.let { d ->
                    LinearProgressIndicator(
                        progress = { d.progress },
                        color = Cyan,
                        trackColor = GlassBorder,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                    Text(
                        if (d.total > 0) stringResource(R.string.downloading_size, (d.progress * 100).toInt(), mb(d.done), mb(d.total))
                        else stringResource(R.string.downloading, (d.progress * 100).toInt()),
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                message?.let { Text(it, color = Color(0xFFFCA5A5), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                // أزرار صريحة إضافية: الكامل/الانتقالة لا يبدأان إلا بدوسة واضحة هنا.
                if (downloading == null && update.isDelta && (patchFailed || update.transitionUrl != null)) {
                    if (patchFailed) {
                        TextButton(onClick = { start(UpdateMode.FULL) }) {
                            Text(stringResource(R.string.update_full_explicit, mb(update.size)))
                        }
                    } else if (update.transitionUrl != null) {
                        TextButton(onClick = { start(UpdateMode.TRANSITION) }) {
                            Text(stringResource(R.string.update_full_explicit, mb(update.transitionSize)))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = downloading == null,
                onClick = { start(if (update.isDelta) UpdateMode.PATCH else UpdateMode.FULL) },
            ) {
                Text(
                    when {
                        update.isDelta && patchFailed -> stringResource(R.string.update_retry_patch, mb(update.patchSize))
                        update.isDelta -> stringResource(R.string.update_now)
                        else -> stringResource(R.string.update_full_explicit, mb(update.size))
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(if (downloading != null) R.string.update_bg else R.string.later))
            }
        },
    )
}

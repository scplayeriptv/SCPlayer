package com.sc.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.sc.player.R
import com.sc.player.data.Kind
import com.sc.player.data.ParentalSession
import com.sc.player.data.UserPrefs
import com.sc.player.ui.theme.TextMain
import com.sc.player.ui.theme.TextMuted

private enum class Stage { Verify, SetNew, Confirm, Manage }

// هوية «قصر الصحراء» لنوافذ القفل: فحمي + دهبي
private val PinBg = Color(0xFF121014)
private val PinGold = Color(0xFFEECD78)
private val PinGoldDeep = Color(0xFFC9A24B)
private val PinLine = Color(0x66C9A24B)
private val PinKey = Color(0xFF1C1A20)

/**
 * مسار القفل الأبوي: إنشاء PIN (لو مفيش) أو إدخاله، وبعدها شاشة إدارة
 * الأقسام المقفولة (بث/أفلام/مسلسلات) والتصنيفات المقفولة.
 * onChanged بتتنادى كل ما حاجة اتغيّرت (أقسام/تصنيفات مقفولة / حالة الفتح).
 * الإلغاء في أي مرحلة بيقفل النافذة ويرجع زي ما كان — مفيش قفل بره التطبيق.
 */
@Composable
fun ParentalFlow(
    prefs: UserPrefs,
    groups: List<String>,
    onChanged: () -> Unit,
    onClose: () -> Unit,
) {
    var stage by remember { mutableStateOf(if (prefs.hasPin()) Stage.Verify else Stage.SetNew) }
    var firstPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(prefs.lockedGroups()) }
    var lockedSections by remember { mutableStateOf(prefs.lockedSections()) }
    var unlocked by remember { mutableStateOf(ParentalSession.unlocked) }
    val wrongPin = stringResource(R.string.pin_wrong)
    val mismatch = stringResource(R.string.pin_mismatch)

    when (stage) {
        Stage.Verify -> PinDialog(stringResource(R.string.pin_enter_title), error, onClose) { pin ->
            if (prefs.checkPin(pin)) {
                error = null
                stage = Stage.Manage
            } else {
                error = wrongPin
            }
        }
        Stage.SetNew -> PinDialog(stringResource(R.string.pin_set_title), error, onClose) { pin ->
            firstPin = pin
            error = null
            stage = Stage.Confirm
        }
        Stage.Confirm -> PinDialog(stringResource(R.string.pin_confirm_title), error, onClose) { pin ->
            if (pin == firstPin) {
                prefs.setPin(pin)
                error = null
                stage = Stage.Manage
                onChanged()
            } else {
                error = mismatch
                stage = Stage.SetNew
            }
        }
        Stage.Manage -> AlertDialog(
            onDismissRequest = onClose,
            containerColor = PinBg,
            titleContentColor = PinGold,
            textContentColor = TextMain,
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = PinGold, modifier = Modifier.size(22.dp))
                    Text(stringResource(R.string.parental_title), fontWeight = FontWeight.ExtraBold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        unlocked = !unlocked
                        ParentalSession.unlocked = unlocked
                        onChanged()
                    }) {
                        Text(
                            stringResource(if (unlocked) R.string.parental_lock_now else R.string.parental_unlock),
                            color = PinGold,
                        )
                    }
                    Row {
                        TextButton(onClick = { error = null; stage = Stage.SetNew }) {
                            Text(stringResource(R.string.parental_change_pin), color = PinGold)
                        }
                        TextButton(onClick = {
                            // إلغاء القفل خالص: بيمسح الرمز والأقسام والتصنيفات المقفولة
                            prefs.setPin(null)
                            lockedSections = emptySet()
                            locked = emptySet()
                            ParentalSession.unlocked = false
                            onChanged()
                            onClose()
                        }) { Text(stringResource(R.string.parental_remove_pin), color = Color(0xFFF87171)) }
                    }
                    // الأقسام المقفولة: الدخول لها بيطلب الـ PIN
                    Text(
                        stringResource(R.string.parental_locked_sections),
                        color = TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    SectionLockRow(Icons.Filled.LiveTv, stringResource(R.string.nav_live_tv), Kind.Live.name in lockedSections) { on ->
                        lockedSections = if (on) lockedSections + Kind.Live.name else lockedSections - Kind.Live.name
                        prefs.setLockedSections(lockedSections)
                        onChanged()
                    }
                    SectionLockRow(Icons.Filled.Movie, stringResource(R.string.nav_movies), Kind.Movies.name in lockedSections) { on ->
                        lockedSections = if (on) lockedSections + Kind.Movies.name else lockedSections - Kind.Movies.name
                        prefs.setLockedSections(lockedSections)
                        onChanged()
                    }
                    SectionLockRow(Icons.Filled.VideoLibrary, stringResource(R.string.nav_series), Kind.Series.name in lockedSections) { on ->
                        lockedSections = if (on) lockedSections + Kind.Series.name else lockedSections - Kind.Series.name
                        prefs.setLockedSections(lockedSections)
                        onChanged()
                    }
                    Text(
                        stringResource(R.string.parental_locked_cats),
                        color = TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    LazyColumn(Modifier.heightIn(max = 180.dp)) {
                        items(groups) { g ->
                            val on = g in locked
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        locked = if (on) locked - g else locked + g
                                        prefs.setLockedGroups(locked)
                                        onChanged()
                                    }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = on,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(checkedColor = PinGoldDeep, checkmarkColor = Color(0xFF1A1206)),
                                )
                                Text(g, color = TextMain, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onClose) { Text(stringResource(R.string.done), color = PinGold, fontWeight = FontWeight.Bold) }
            },
        )
    }
}

@Composable
private fun SectionLockRow(icon: ImageVector, label: String, on: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) Color(0xFF241D10) else Color.Transparent)
            .border(1.dp, if (on) PinLine else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch) { onToggle(!on) }
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (on) PinGold else TextMuted, modifier = Modifier.size(20.dp))
        Text(
            label,
            color = TextMain,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).padding(start = 10.dp),
        )
        if (on) Icon(Icons.Filled.Lock, contentDescription = null, tint = PinGold, modifier = Modifier.size(16.dp))
        Checkbox(
            checked = on,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = PinGoldDeep, checkmarkColor = Color(0xFF1A1206)),
        )
    }
}

/**
 * نافذة إدخال PIN بلوحة أرقام (ريموت TV + لمس) بهوية قصر الصحراء.
 * بتسلّم تلقائيًا عند الرقم الرابع، وزر الإلغاء ظاهر دايمًا كمخرج.
 */
@Composable
internal fun PinDialog(title: String, error: String?, onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    fun press(digit: String) {
        if (pin.length >= 4) return
        val next = pin + digit
        if (next.length == 4) {
            pin = ""
            onSubmit(next)
        } else {
            pin = next
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF1C1810), PinBg)))
                .border(1.2.dp, PinLine, shape)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(Color(0xFF241D10))
                    .border(1.dp, PinLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = PinGold, modifier = Modifier.size(26.dp))
            }
            Text(
                title,
                color = TextMain,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
            // نقاط الـ PIN: الممتلئة دهبي
            Row(
                Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                repeat(4) { i ->
                    Box(
                        Modifier.size(14.dp).clip(CircleShape)
                            .background(if (i < pin.length) PinGold else Color.Transparent)
                            .border(1.5.dp, if (i < pin.length) PinGold else PinLine, CircleShape),
                    )
                }
            }
            Box(Modifier.height(24.dp).padding(top = 6.dp), contentAlignment = Alignment.Center) {
                if (error != null) {
                    Text(error, color = Color(0xFFF87171), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
            // لوحة الأرقام: 1-9 ثم مسح/0/إلغاء
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { d -> PinKey(d) { press(d) } }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PinKeyIcon(Icons.AutoMirrored.Filled.Backspace, stringResource(R.string.pin_delete)) {
                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                    }
                    PinKey("0") { press("0") }
                    // مخرج دايمًا: إلغاء بيرجع من غير أي قفل
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.cancel),
                            color = TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PinKey(digit: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) 0.92f else if (focused) 1.08f else 1f,
        androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
        ),
        label = "pinKey",
    )
    Box(
        Modifier
            .size(64.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (focused) Color(0xFF2E2513) else PinKey)
            .border(if (focused) 2.dp else 1.dp, if (focused) PinGold else PinLine, CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(digit, color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PinKeyIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(if (focused) Color(0xFF2E2513) else PinKey)
            .border(if (focused) 2.dp else 1.dp, if (focused) PinGold else PinLine, CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = PinGold, modifier = Modifier.size(24.dp))
    }
}

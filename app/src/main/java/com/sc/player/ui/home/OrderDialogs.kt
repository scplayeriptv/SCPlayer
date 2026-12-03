package com.sc.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.player.R
import com.sc.player.ui.downloads.ChoiceCard
import com.sc.player.ui.downloads.SheetDialog

/** نافذة ترتيب: وضع الترتيب (اختياري) + قائمة بأزرار ▲ ▼ ⤒ لما الوضع "ترتيبي أنا". */
@Composable
internal fun ReorderDialog(
    title: String,
    showModes: Boolean,
    initialMode: Int,
    items: List<String>,
    labelOf: (String) -> String,
    onSave: (mode: Int, order: List<String>) -> Unit,
    onClose: () -> Unit,
) {
    var mode by remember { mutableIntStateOf(if (showModes) initialMode else 2) }
    val order = remember { mutableStateListOf<String>().also { it.addAll(items) } }
    SheetDialog(title, onClose) {
        if (showModes) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val labels = listOf(R.string.order_mode_server, R.string.order_mode_az, R.string.order_mode_custom)
                labels.forEachIndexed { i, r ->
                    ChoiceCard(stringResource(r), null, mode == i, Modifier.weight(1f)) { mode = i }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (mode == 2) {
            order.forEachIndexed { i, key ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x14FFFFFF)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        labelOf(key), color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    MoveBtn("⤒", i > 0) { order.add(0, order.removeAt(i)) }
                    MoveBtn("▲", i > 0) { order.add(i - 1, order.removeAt(i)) }
                    MoveBtn("▼", i < order.size - 1) { order.add(i + 1, order.removeAt(i)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        ChoiceCard(stringResource(R.string.order_save), null, true, Modifier.fillMaxWidth()) {
            onSave(mode, order.toList())
            onClose()
        }
    }
}

@Composable
private fun MoveBtn(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.widthIn(min = 44.dp).height(44.dp)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) Color.White else Color(0x55FFFFFF), fontSize = 18.sp)
    }
}

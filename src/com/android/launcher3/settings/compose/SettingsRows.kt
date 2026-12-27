/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.android.launcher3.R
import kotlin.math.roundToInt
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroOneChips
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSegments
import org.zeroone.support.expressive.ZeroOneSliderRow
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rowSummaryStyle

/** Up to this many short names stand next to each other; more of them wrap as chips. */
private const val MAX_SEGMENTS = 4

/** A group of a page, with what has no effect right now left out. Null when nothing is left. */
@Composable
fun GroupView(group: Group, prefs: PrefStore) {
    val choice = group.choice?.takeIf { it.shown }
    val rows = group.items.filter { it.shown }
    if (choice == null && rows.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        group.title?.let { SectionTitle(it) }
        if (choice != null) {
            PickView(choice, onPage = true)
            val note = group.note ?: choice.options.firstOrNull { it.value == choice.selected }?.note
            if (note != null) SectionNote(note)
        }
        if (rows.any { it is ShapeChoice }) {
            IconShapeTiles(prefs)
        } else if (rows.isNotEmpty()) {
            SegmentedColumn { rows.forEach { ItemView(it) } }
        }
        if (choice == null && group.note != null) SectionNote(group.note)
    }
}

@Composable
private fun PickView(pick: Pick, onPage: Boolean, modifier: Modifier = Modifier) {
    val ground = rememberGrounds().let { if (onPage) it.row else it.well }
    val toast = LocalZeroOneToast.current
    val options = pick.options.map { it.value to it.label }
    val select: (String) -> Unit = { value ->
        if (value != pick.selected) {
            val before = pick.selected
            pick.set(value)
            toast?.show("${pick.title}: ${options.first { it.first == value }.second}") { pick.set(before) }
        }
    }
    if (onPage && options.size <= MAX_SEGMENTS) {
        ZeroOneSegments(options, pick.selected, modifier, ground = ground, onSelect = select)
    } else {
        ZeroOneChips(options, pick.selected, modifier, ground = ground, onSelect = select)
    }
}

@Composable
private fun ItemView(item: Item) {
    when (item) {
        is Toggle -> ZeroOneSwitchRow(
            title = item.title,
            summary = item.summary,
            checked = item.on,
            enabled = item.enabled,
            onCheckedChange = item.set,
        )
        is Amount -> ZeroOneSliderRow(
            title = item.title,
            summary = item.summary,
            valueText = item.label,
            value = item.value.toFloat(),
            range = item.range.first.toFloat()..item.range.last.toFloat(),
            steps = (item.range.last - item.range.first) / item.step - 1,
            onChange = {
                // Counted from the lower end, so both ends of the range can be reached
                val steps = ((it - item.range.first) / item.step).roundToInt()
                val next = (item.range.first + steps * item.step).coerceIn(item.range)
                if (next != item.value) item.set(next)
            },
        )
        is Pick -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            if (!item.summary.isNullOrBlank()) {
                Text(item.summary, style = rowSummaryStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PickView(item, onPage = false, modifier = Modifier.padding(top = 10.dp))
        }
        is Tint -> TintRow(item)
        is Link -> ZeroOneRow(
            title = item.title,
            summary = item.summary,
            icon = item.icon,
            value = item.value,
            onClick = item.run,
        )
        is ShapeChoice -> Unit
    }
}

private val TINTS = intArrayOf(
    0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFF0000.toInt(), 0xFFFF9800.toInt(),
    0xFFFFEB3B.toInt(), 0xFF4CAF50.toInt(), 0xFF009688.toInt(), 0xFF2196F3.toInt(),
    0xFF3F51B5.toInt(), 0xFF9C27B0.toInt(), 0xFFE91E63.toInt(), 0xFF795548.toInt(),
)

private fun hexOf(color: Int): String = String.format("#%08X", color)

private fun colorOf(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 && digits.length != 8) return null
    val value = digits.toLongOrNull(16) ?: return null
    return (if (digits.length == 6) 0xFF000000 or value else value).toInt()
}

@Composable
private fun TintRow(item: Tint) {
    var open by rememberSaveable { mutableStateOf(false) }
    ZeroOneRow(
        title = item.title,
        summary = item.summary,
        trailing = { Swatch(item.color, 32.dp) },
        onClick = { open = true },
    )
    if (open) TintDialog(item) { open = false }
}

@Composable
private fun TintDialog(item: Tint, onClose: () -> Unit) {
    val toast = LocalZeroOneToast.current
    var color by remember { mutableIntStateOf(item.color) }
    var code by remember { mutableStateOf(hexOf(item.color)) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(item.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TINTS.toList().chunked(4).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        line.forEach { tint ->
                            Swatch(
                                tint, 48.dp, selected = tint == color,
                                modifier = Modifier
                                    .selectable(tint == color, role = Role.RadioButton) {
                                        color = tint
                                        code = hexOf(tint)
                                    }
                                    .semantics { contentDescription = hexOf(tint) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { text ->
                        code = text.take(9)
                        colorOf(code)?.let { color = it }
                    },
                    singleLine = true,
                    isError = colorOf(code) == null,
                    label = { Text(stringResource(R.string.zl_color_code)) },
                    leadingIcon = { Swatch(color, 24.dp) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = colorOf(code) != null,
                onClick = {
                    val before = item.color
                    item.set(color)
                    toast?.show(item.title) { item.set(before) }
                    onClose()
                },
            ) { Text(stringResource(R.string.zl_settings_apply)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun Swatch(color: Int, size: Dp, modifier: Modifier = Modifier, selected: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(size)
            .background(Color(color), CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) colors.primary else colors.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = if (ColorUtils.calculateLuminance(color) > 0.5) Color.Black else Color.White,
                modifier = Modifier.size(size / 2),
            )
        }
    }
}

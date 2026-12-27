/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.android.launcher3.R
import com.android.launcher3.shapes.ShapesProvider
import kotlinx.coroutines.delay
import org.zeroone.support.expressive.ZeroOneActionChip
import org.zeroone.support.expressive.ZeroOneChoice
import org.zeroone.support.expressive.ZeroOneChoiceGrid
import org.zeroone.support.expressive.rememberGrounds

/** The pref ThemeManager reads the icon shape from; "" keeps the system icon mask. */
const val ICON_SHAPE_KEY = "icon_shape_model"

private const val APPLY_DELAY_MS = 700L
/** Two rows; the other shapes come with a tap. */
private const val FIRST_SHAPES = 8

/** A Compose shape from a ShapesProvider path, which is drawn in a 100 x 100 box. */
private class PathShape(private val pathString: String) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = PathParser.createPathFromPathData(pathString)
        path.transform(android.graphics.Matrix().apply { setScale(size.width / 100f, size.height / 100f) })
        return Outline.Generic(path.asComposePath())
    }
}

/** The shape of [key], the circle for the system default or an unknown key. */
fun iconShapeForKey(key: String): Shape =
    ShapesProvider.iconShapes.firstOrNull { it.key == key }?.let { PathShape(it.pathString) } ?: CircleShape

/** The icon shapes as tiles. */
@Composable
fun IconShapeTiles(prefs: PrefStore) {
    val saved = prefs.text(ICON_SHAPE_KEY, "")
    // A new shape loads every icon of the launcher again, so a pick applies once the taps stop
    var picked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(picked) {
        val pick = picked ?: return@LaunchedEffect
        delay(APPLY_DELAY_MS)
        prefs.put(ICON_SHAPE_KEY, pick)
        picked = null
    }
    DisposableEffect(Unit) {
        // Left the page before the delay ran out
        onDispose { picked?.let { prefs.put(ICON_SHAPE_KEY, it) } }
    }
    val shapes = listOf(ZeroOneChoice("", stringResource(R.string.icon_pack_default_label))) +
        ShapesProvider.iconShapes.map { ZeroOneChoice(it.key, stringResource(it.titleId)) }
    val chosen = picked ?: saved
    var all by rememberSaveable { mutableStateOf(shapes.indexOfFirst { it.value == saved } >= FIRST_SHAPES) }
    val ground = rememberGrounds().row
    Column {
        ZeroOneChoiceGrid(
            choices = if (all) shapes else shapes.take(FIRST_SHAPES),
            selected = chosen,
            columns = 4,
            ground = ground,
            picture = { choice, ink ->
                val shape = remember(choice.value) { iconShapeForKey(choice.value) }
                Box(Modifier.size(38.dp).background(ink, shape))
            },
            onSelect = { picked = it },
        )
        if (!all && shapes.size > FIRST_SHAPES) {
            Spacer(Modifier.height(8.dp))
            ZeroOneActionChip(stringResource(R.string.zl_shapes_all), ground = ground) { all = true }
        }
    }
}

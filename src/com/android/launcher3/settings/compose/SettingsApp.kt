/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings.compose

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.allapps.DrawerTabs
import com.android.launcher3.settings.compose.data.LayoutBackup
import org.zeroone.support.expressive.FieldStatement
import org.zeroone.support.expressive.FieldTitle
import org.zeroone.support.expressive.LocalField
import org.zeroone.support.expressive.SEARCH_BAR_ROOM
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.ZeroOneActionChip
import org.zeroone.support.expressive.ZeroOneChip
import org.zeroone.support.expressive.ZeroOneFrame
import org.zeroone.support.expressive.ZeroOnePage
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.ZeroOneSearchBar
import org.zeroone.support.expressive.ZeroOneToggleChip
import org.zeroone.support.expressive.rememberGrounds

private const val NAME = "ZeroLauncher"
private const val FRONT = ""
/** Before the id of a drawer tab: its page. */
private const val TAB = "tab:"
private const val MOST_HITS = 30

private fun depthOf(route: String): Int = when {
    route == FRONT -> 0
    route.startsWith(TAB) -> 2
    else -> 1
}

private fun Context.activity(): Activity? {
    var context: Context? = this
    while (context != null) {
        if (context is Activity) return context
        context = (context as? ContextWrapper)?.baseContext
    }
    return null
}

/** What the page asks for before it does something that cannot be taken back. */
private enum class Ask { NOTHING, RESTORE, RESTART, NEW_TAB }

/** The settings of the launcher: the front with the drawn phone, and one page per part of it. */
@Composable
fun SettingsApp(rootKey: String?, onFinish: () -> Unit) {
    val context = LocalContext.current
    val env = remember { SettingsEnv(context) }
    val start = remember { Page.of(rootKey)?.name ?: FRONT }
    var route by rememberSaveable { mutableStateOf(start) }
    var scene by rememberSaveable { mutableStateOf(Page.sceneOf(rootKey)) }
    // Kept here, so it is still there after opening a result and coming back
    var query by rememberSaveable { mutableStateOf("") }
    var ask by rememberSaveable { mutableStateOf(Ask.NOTHING) }
    DisposableEffect(env) {
        env.prefs.start()
        onDispose { env.prefs.stop() }
    }
    LifecycleResumeEffect(env) {
        env.refresh()
        onPauseOrDispose {}
    }
    LaunchedEffect(route) { env.refresh() }

    val back: () -> Unit = {
        when {
            route.startsWith(TAB) -> route = Page.TABS.name
            // Opened from the launcher for this page alone, such as with a long press on a tab
            route == start && route != FRONT -> onFinish()
            route != FRONT -> route = FRONT
            query.isNotEmpty() -> query = ""
            else -> onFinish()
        }
    }
    BackHandler(onBack = back)

    val actions = remember(context) {
        PageActions(
            backUp = { context.activity()?.let { LayoutBackup.pickBackupFile(it) } },
            restore = { ask = Ask.RESTORE },
            restart = { ask = Ask.RESTART },
            addTab = { ask = Ask.NEW_TAB },
            openTab = { route = TAB + it },
        )
    }

    // The same springs the launcher moves with, so the sliders of Motion can be felt right here
    val bouncy = env.prefs.bool("pref_bouncy_animations", false)
    val speed = env.prefs.int("pref_bouncy_speed", 100) / 100f
    val slide = spring(
        dampingRatio = if (bouncy) {
            (1f - 0.3f * env.prefs.int("pref_bouncy_strength", 100) / 100f).coerceIn(0.4f, 1f)
        } else {
            Spring.DampingRatioNoBouncy
        },
        stiffness = Spring.StiffnessMediumLow * if (bouncy) speed * speed else 1f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            val way = if (depthOf(targetState) > depthOf(initialState)) 1 else -1
            (slideInHorizontally(slide) { way * it / 3 } + fadeIn())
                .togetherWith(slideOutHorizontally(slide) { -way * it / 3 } + fadeOut())
        },
        label = "settings",
    ) { shown ->
        val page = Page.entries.firstOrNull { it.name == shown }
        when {
            shown.startsWith(TAB) -> TabPage(shown.removePrefix(TAB), back)
            page == null -> Front(
                env = env,
                actions = actions,
                scene = scene,
                onScene = { scene = it },
                query = query,
                onQuery = { query = it },
                onOpen = { route = it.name },
                onBack = onFinish,
            )
            page == Page.HIDDEN -> HiddenAppsPage(back)
            else -> PageView(page, env, actions, back)
        }
    }

    when (ask) {
        Ask.NOTHING -> Unit
        Ask.RESTORE -> AskDialog(
            title = R.string.zl_misc_restore_dialog_title,
            text = R.string.zl_misc_restore_dialog_message,
            confirm = R.string.zl_misc_restore_dialog_pick,
            onDismiss = { ask = Ask.NOTHING },
        ) {
            ask = Ask.NOTHING
            context.activity()?.let { LayoutBackup.pickRestoreFile(it) }
        }
        Ask.RESTART -> AskDialog(
            title = R.string.zl_misc_restart_dialog_title,
            text = R.string.zl_restart_ask,
            confirm = R.string.pref_restart_title,
            onDismiss = { ask = Ask.NOTHING },
        ) {
            ask = Ask.NOTHING
            Utilities.restart()
        }
        Ask.NEW_TAB -> TabNameDialog(
            title = stringResource(R.string.zl_tabs_new),
            start = "",
            confirm = stringResource(R.string.widget_add_button_label),
            onDismiss = { ask = Ask.NOTHING },
        ) {
            ask = Ask.NOTHING
            route = TAB + DrawerTabs.addCustomTab(context, it).id
        }
    }
}

@Composable
private fun AskDialog(title: Int, text: Int, confirm: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = { Button(onClick = onConfirm) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun PageView(page: Page, env: SettingsEnv, actions: PageActions, onBack: () -> Unit) {
    ZeroOneFrame(key = page) {
        ZeroOnePage(
            title = stringResource(page.title),
            onBack = onBack,
            heroFlush = page.drawn,
            hero = {
                val scene = page.scene
                if (page.drawn && scene != null) {
                    LauncherStage(env, scene, page) {}
                } else {
                    FieldStatement(page.state(env), stringResource(page.about()))
                }
            },
        ) {
            val groups = page.groups(env, actions).filter { group ->
                group.choice?.shown == true || group.items.any { it.shown }
            }
            items(groups.size, key = { groups[it].title ?: "group$it" }) { GroupView(groups[it], env.prefs) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Front(
    env: SettingsEnv,
    actions: PageActions,
    scene: Scene,
    onScene: (Scene) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    onOpen: (Page) -> Unit,
    onBack: () -> Unit,
) {
    val list = rememberLazyListState()
    val searching = query.isNotBlank()
    LaunchedEffect(searching) { list.scrollToItem(0) }
    ZeroOneFrame(
        key = null,
        bottomBar = { ZeroOneSearchBar(query, onQuery, stringResource(R.string.zl_settings_search_hint)) },
        barWhileTyping = true,
    ) {
        ZeroOnePage(
            title = NAME,
            onBack = onBack,
            listState = list,
            bottomPadding = SEARCH_BAR_ROOM,
            heroFlush = !searching,
            hero = {
                if (searching) {
                    FieldTitle(stringResource(R.string.zl_settings_search_hint))
                } else {
                    Stage(env, scene, onScene, onOpen)
                }
            },
        ) {
            if (searching) {
                val hits = search(env, actions, query)
                if (hits.isEmpty()) {
                    item(key = "none") { NothingFound(query.trim(), onQuery) }
                } else {
                    item(key = "hits") {
                        Section(null) {
                            hits.forEach { hit ->
                                ZeroOneRow(
                                    title = hit.title,
                                    summary = if (hit.title == stringResource(hit.page.title)) hit.page.state(env)
                                    else stringResource(hit.page.title),
                                    icon = hit.page.icon,
                                    onClick = { onOpen(hit.page) },
                                )
                            }
                        }
                    }
                }
                return@ZeroOnePage
            }
            item(key = "scene") {
                PageRows(
                    stringResource(
                        when (scene) {
                            Scene.HOME -> R.string.zl_front_home
                            Scene.DRAWER -> R.string.zl_front_drawer
                            Scene.RECENTS -> R.string.zl_front_recents
                        },
                    ),
                    Page.entries.filter { it.scene == scene }, env, onOpen,
                )
            }
            item(key = "all") {
                PageRows(
                    stringResource(R.string.zl_front_everywhere), Page.entries.filter { it.scene == null }, env, onOpen,
                )
            }
            item(key = "quick") { QuickControls(env) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Stage(env: SettingsEnv, scene: Scene, onScene: (Scene) -> Unit, onOpen: (Page) -> Unit) {
    val field = LocalField.current
    FieldTitle(stringResource(R.string.zl_front_title))
    Spacer(Modifier.height(12.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            Scene.HOME to R.string.zl_scene_home,
            Scene.DRAWER to R.string.zl_settings_app_drawer,
            Scene.RECENTS to R.string.recents_category_title,
        ).forEach { (value, name) ->
            ZeroOneChip(
                label = stringResource(name),
                selected = value == scene,
                ground = (field?.content ?: Color.Gray).copy(alpha = 0.1f),
                accent = field?.content ?: Color.Gray,
                onAccent = field?.container ?: Color.White,
            ) { onScene(value) }
        }
    }
    Spacer(Modifier.height(14.dp))
    LauncherStage(env, scene, null, onOpen)
}

@Composable
private fun PageRows(title: String, pages: List<Page>, env: SettingsEnv, onOpen: (Page) -> Unit) {
    Section(title) {
        pages.forEach { page ->
            ZeroOneRow(
                title = stringResource(page.title),
                summary = page.state(env),
                icon = page.icon,
                onClick = { onOpen(page) },
            )
        }
    }
}

/** The four things that people switch most, without opening a page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickControls(env: SettingsEnv) {
    val row = rememberGrounds().row
    val prefs = env.prefs
    Column {
        SectionTitle(stringResource(R.string.zl_settings_quick_controls))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ZeroOneToggleChip(
                stringResource(R.string.settings_lock_layout_title), prefs.bool("pref_workspace_lock", false),
                icon = Icons.Rounded.Lock, ground = row,
            ) { prefs.put("pref_workspace_lock", it) }
            ZeroOneToggleChip(
                stringResource(R.string.zl_gesture_double_tap), prefs.bool("pref_sleep_gesture", true),
                icon = Icons.Rounded.TouchApp, ground = row,
            ) { prefs.put("pref_sleep_gesture", it) }
            ZeroOneToggleChip(
                stringResource(R.string.zl_settings_themed_icons), env.themedIcons,
                icon = Icons.Rounded.Palette, ground = row,
            ) { env.themedIcons = it }
            ZeroOneToggleChip(
                stringResource(R.string.zl_settings_dock_search), env.google && prefs.bool("pref_dock_search", true),
                enabled = env.google, icon = Icons.Rounded.Search, ground = row,
            ) { prefs.put("pref_dock_search", it) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NothingFound(query: String, onQuery: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(stringResource(R.string.zl_settings_search_no_match, query))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(R.string.zl_home_dock, R.string.icon_size_title, R.string.zl_misc_backup_word).forEach { word ->
                val text = stringResource(word)
                ZeroOneActionChip(text, ground = rememberGrounds().row) { onQuery(text) }
            }
        }
    }
}

private class Hit(val page: Page, val title: String, val rest: String)

/**
 * The settings that match every word of [query], the ones with the words in their title first.
 * They are read from the pages themselves, also those that have no effect right now.
 */
private fun search(env: SettingsEnv, actions: PageActions, query: String): List<Hit> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    val all = Page.entries.flatMap { page ->
        val name = env.text(page.title)
        listOf(Hit(page, name, page.state(env))) + page.groups(env, actions).flatMap { group ->
            (listOfNotNull(group.choice) + group.items).map {
                val options = (it as? Pick)?.options.orEmpty().joinToString(" ") { option -> option.label }
                Hit(page, it.title, listOfNotNull(it.summary, it.words, options, group.title, name).joinToString(" "))
            }
        }
    }
    return all
        .mapNotNull { hit ->
            val title = hit.title.lowercase()
            val rest = hit.rest.lowercase()
            if (words.any { it !in title && it !in rest }) return@mapNotNull null
            hit to words.count { it in title } * 2 + if (title.startsWith(words[0])) 1 else 0
        }
        .sortedByDescending { it.second }
        .map { it.first }
        .distinctBy { it.page to it.title }
        .take(MOST_HITS)
}

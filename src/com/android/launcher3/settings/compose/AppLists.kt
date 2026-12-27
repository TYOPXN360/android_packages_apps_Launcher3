/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings.compose

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.annotation.WorkerThread
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.launcher3.AppFilter
import com.android.launcher3.R
import com.android.launcher3.allapps.DrawerTabs
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.zeroone.support.expressive.FieldStatement
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.SEARCH_BAR_ROOM
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroOneActionChip
import org.zeroone.support.expressive.ZeroOneFrame
import org.zeroone.support.expressive.ZeroOnePage
import org.zeroone.support.expressive.ZeroOneSearchBar
import org.zeroone.support.expressive.ZeroOneSwitchRow
import org.zeroone.support.expressive.rememberGrounds

/** A launchable app, for the app lists of the settings. */
internal class LauncherAppEntry(
    val info: LauncherActivityInfo,
    val label: String,
    /** The name of the app's profile, null for the personal one. */
    val profile: String? = null,
) {
    val component: ComponentName = info.componentName
    /** Hidden apps and drawer tabs are stored by component, for every profile. */
    val key: String = component.flattenToShortString()
    /** One row per profile, for list keys. */
    val rowKey: String = key + "#" + info.user.hashCode()
}

/**
 * The launchable apps sorted by label: the personal profile's, then, with [allProfiles], those of
 * every other profile that is running (a work profile, an unlocked private space). Slow, so not
 * on the main thread.
 */
@WorkerThread
internal fun loadLauncherApps(context: Context, allProfiles: Boolean = false): List<LauncherAppEntry> {
    val launcherApps = context.getSystemService(LauncherApps::class.java)
    val userManager = context.getSystemService(UserManager::class.java)
    val collator = Collator.getInstance()
    val me = Process.myUserHandle()
    val users = ArrayList<UserHandle>()
    users.add(me)
    if (allProfiles) userManager.userProfiles.filterTo(users) { it != me }
    val apps = ArrayList<LauncherAppEntry>()
    for (user in users) {
        if (user != me && userManager.isQuietModeEnabled(user)) continue
        val profile = if (user == me) null else profileName(context, launcherApps, user)
        val section = ArrayList<LauncherAppEntry>()
        for (info in launcherApps.getActivityList(null, user)) {
            section.add(LauncherAppEntry(info, info.label.toString(), profile))
        }
        section.sortWith { a, b -> collator.compare(a.label, b.label) }
        apps.addAll(section)
    }
    return apps
}

private fun profileName(context: Context, launcherApps: LauncherApps, user: UserHandle): String {
    val type = try {
        launcherApps.getLauncherUserInfo(user)?.userType
    } catch (e: RuntimeException) {
        null
    }
    return context.getString(
        when (type) {
            UserManager.USER_TYPE_PROFILE_MANAGED -> R.string.zl_profile_work
            UserManager.USER_TYPE_PROFILE_PRIVATE -> R.string.zl_profile_private
            else -> R.string.zl_profile_other
        }
    )
}

@WorkerThread
internal fun appIconBitmap(info: LauncherActivityInfo, sizePx: Int): ImageBitmap {
    // Badged, so apps of a work profile carry its badge
    val drawable = info.getBadgedIcon(0)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(Canvas(bitmap))
    return bitmap.asImageBitmap()
}

/** The apps of [loadLauncherApps], loaded off the main thread; null until they are there. */
@Composable
internal fun rememberLauncherApps(allProfiles: Boolean = false): List<LauncherAppEntry>? {
    val context = LocalContext.current
    val apps by produceState<List<LauncherAppEntry>?>(null, allProfiles) {
        value = withContext(Dispatchers.IO) { loadLauncherApps(context, allProfiles) }
    }
    return apps
}

/** An app's icon, drawn off the main thread; null until it is there. */
@Composable
internal fun rememberAppIcon(app: LauncherAppEntry, sizePx: Int): ImageBitmap? {
    val icon by produceState<ImageBitmap?>(null, app.rowKey, sizePx) {
        value = withContext(Dispatchers.IO) {
            try {
                appIconBitmap(app.info, sizePx)
            } catch (e: RuntimeException) {
                null
            }
        }
    }
    return icon
}

/** This many apps are one item of a list: only the ones near the screen are loaded and drawn. */
private const val APPS_PER_ITEM = 12

@Composable
private fun AppSwitch(app: LauncherAppEntry, on: Boolean, onChange: (Boolean) -> Unit) {
    val icon = rememberAppIcon(app, with(LocalDensity.current) { 40.dp.roundToPx() })
    ZeroOneSwitchRow(
        title = app.label,
        checked = on,
        onCheckedChange = onChange,
        leading = {
            Box(Modifier.size(40.dp)) {
                if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(40.dp))
            }
        },
    )
}

/** Apps with a switch each, sorted into one group per profile. */
private fun LazyListScope.appSwitches(
    apps: List<LauncherAppEntry>?,
    query: String,
    isOn: (LauncherAppEntry) -> Boolean,
    onChange: (LauncherAppEntry, Boolean) -> Unit,
) {
    if (apps == null) {
        item(key = "loading") {
            Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }
    val words = query.trim()
    val found = if (words.isEmpty()) apps else apps.filter { it.label.contains(words, ignoreCase = true) }
    if (found.isEmpty()) {
        item(key = "none") { SectionNote(stringResource(R.string.zl_apps_none, words)) }
        return
    }
    found.groupBy { it.profile }.forEach { (profile, members) ->
        if (profile != null) item(key = "profile:$profile") { SectionTitle(profile) }
        val parts = members.chunked(APPS_PER_ITEM)
        items(parts.size, key = { "$profile#${parts[it].first().rowKey}" }) { i ->
            SegmentedColumn {
                parts[i].forEach { app -> AppSwitch(app, isOn(app)) { onChange(app, it) } }
            }
        }
    }
}

/** Apps hidden from the app drawer and its search. They stay where they are on the home screen. */
@Composable
fun HiddenAppsPage(onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    ZeroOneFrame(
        key = null,
        bottomBar = { ZeroOneSearchBar(query, { query = it }, stringResource(R.string.all_apps_search_bar_hint)) },
        barWhileTyping = true,
    ) {
        val context = LocalContext.current
        val toast = LocalZeroOneToast.current
        val apps = rememberLauncherApps(allProfiles = true)
        var hidden by remember { mutableStateOf(AppFilter.hiddenApps(context)) }
        // The model reloads once when the list closes, not for every switch
        val changed = remember { booleanArrayOf(false) }
        DisposableEffect(Unit) {
            onDispose { if (changed[0]) AppFilter.reloadForHiddenApps() }
        }
        fun set(app: LauncherAppEntry, hide: Boolean) {
            if (AppFilter.saveAppHidden(context, app.component, hide)) changed[0] = true
            hidden = AppFilter.hiddenApps(context)
        }
        ZeroOnePage(
            title = stringResource(R.string.zl_settings_hidden_apps),
            onBack = onBack,
            bottomPadding = SEARCH_BAR_ROOM,
            hero = {
                FieldStatement(
                    if (hidden.isEmpty()) stringResource(R.string.zl_hidden_none)
                    else stringResource(R.string.zl_hidden_count, hidden.size),
                    stringResource(R.string.zl_hidden_apps_header),
                )
            },
        ) {
            appSwitches(apps, query, { it.key in hidden }) { app, hide ->
                set(app, hide)
                toast?.show(
                    context.getString(if (hide) R.string.zl_app_hidden else R.string.zl_app_shown, app.label)
                ) { set(app, !hide) }
            }
        }
    }
}

/** One of the user's drawer tabs: its apps, and renaming, moving and deleting it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TabPage(tabId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val tab = remember(tabId) { DrawerTabs.findCustomTab(context, tabId) }
    if (tab == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var query by rememberSaveable { mutableStateOf("") }
    var name by remember { mutableStateOf(tab.name) }
    var members by remember { mutableStateOf(tab.apps) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    ZeroOneFrame(
        key = tabId,
        bottomBar = { ZeroOneSearchBar(query, { query = it }, stringResource(R.string.all_apps_search_bar_hint)) },
        barWhileTyping = true,
    ) {
        val toast = LocalZeroOneToast.current
        val moved = stringResource(R.string.zl_tab_moved)
        val apps = rememberLauncherApps()
        fun move(by: Int) {
            DrawerTabs.moveCustomTab(context, tabId, by)
            toast?.show(moved) { DrawerTabs.moveCustomTab(context, tabId, -by) }
        }
        ZeroOnePage(
            title = name,
            onBack = onBack,
            bottomPadding = SEARCH_BAR_ROOM,
            hero = {
                FieldStatement(
                    pluralStringResource(R.plurals.zl_tabs_app_count, members.size, members.size),
                    stringResource(R.string.zl_tab_about),
                )
            },
        ) {
            item(key = "actions") {
                val row = rememberGrounds().row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ZeroOneActionChip(
                        stringResource(R.string.home_screen_files_context_menu_rename_label),
                        icon = Icons.Rounded.Edit, ground = row,
                    ) { renaming = true }
                    ZeroOneActionChip(
                        stringResource(R.string.zl_tabs_move_left),
                        icon = Icons.AutoMirrored.Rounded.ArrowBack, ground = row,
                    ) { move(-1) }
                    ZeroOneActionChip(
                        stringResource(R.string.zl_tabs_move_right),
                        icon = Icons.AutoMirrored.Rounded.ArrowForward, ground = row,
                    ) { move(1) }
                    ZeroOneActionChip(
                        stringResource(R.string.zl_settings_delete), icon = Icons.Rounded.Delete, ground = row,
                    ) { deleting = true }
                }
            }
            appSwitches(apps, query, { it.key in members }) { app, inTab ->
                DrawerTabs.setAppInTab(context, tabId, app.component, inTab)
                members = DrawerTabs.findCustomTab(context, tabId)?.apps ?: emptySet()
            }
        }
    }
    if (renaming) {
        TabNameDialog(
            title = stringResource(R.string.zl_tabs_rename),
            start = name,
            confirm = stringResource(R.string.home_screen_files_context_menu_rename_label),
            onDismiss = { renaming = false },
        ) {
            renaming = false
            DrawerTabs.renameCustomTab(context, tabId, it)
            name = DrawerTabs.findCustomTab(context, tabId)?.name ?: it
        }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.zl_tabs_delete_title, name)) },
            text = { Text(stringResource(R.string.zl_tabs_delete_message)) },
            confirmButton = {
                Button(onClick = {
                    deleting = false
                    DrawerTabs.deleteCustomTab(context, tabId)
                    onBack()
                }) { Text(stringResource(R.string.zl_settings_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
fun TabNameDialog(title: String, start: String, confirm: String, onDismiss: () -> Unit, onName: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(MAX_TAB_NAME) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.zl_settings_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onName(name.trim()) }, enabled = name.isNotBlank()) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** DrawerTabs cuts longer names. */
private const val MAX_TAB_NAME = 40

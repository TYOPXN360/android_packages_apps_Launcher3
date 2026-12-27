/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings.compose

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.launcher3.AppFilter
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherFiles
import com.android.launcher3.Utilities
import com.android.launcher3.allapps.DrawerTabs
import com.android.launcher3.customization.IconDatabase
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.util.AppOpenStyle
import com.android.systemui.shared.system.BlurUtils

/*
 * The settings as data. A page is a list of groups, a group a list of items, and an item knows its
 * preference, its words and when it makes sense. The pages are drawn from this and the search reads
 * the same list, so a setting that is on a page is always found, too.
 */

/** Every launcher preference, as something Compose can watch. */
@Stable
class PrefStore(context: Context) {
    private val prefs = context.getSharedPreferences(
        LauncherFiles.SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE
    )
    private var changes by mutableIntStateOf(0)
    // The preferences only hold a listener weakly
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> changes++ }

    fun start() {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        changes++
    }

    fun stop() = prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun bool(key: String, default: Boolean): Boolean = changes.let { prefs.getBoolean(key, default) }

    fun int(key: String, default: Int): Int = changes.let { prefs.getInt(key, default) }

    fun text(key: String, default: String): String =
        changes.let { prefs.getString(key, default) ?: default }

    fun put(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()

    fun put(key: String, value: Int) = prefs.edit().putInt(key, value).apply()

    fun put(key: String, value: String) = prefs.edit().putString(key, value).apply()
}

/** What the pages need to know about the phone besides the preferences. */
@Stable
class SettingsEnv(val context: Context) {
    val prefs = PrefStore(context)

    /** Feed, dock search and Lens only work with Google installed as a system app. */
    val google: Boolean = Utilities.isGSAEnabled(context)
    val blur: Boolean = BlurUtils.supportsBlursOnWindows()
    val weather: Intent? = Intent(Intent.ACTION_MAIN)
        .setComponent(ComponentName(OMNIJAWS, "$OMNIJAWS.SettingsActivity"))
        .takeIf { context.packageManager.resolveActivity(it, 0)?.activityInfo?.exported == true }
    /** Device Personalization Services serves them. */
    val suggestions: Boolean = try {
        context.packageManager.getApplicationInfo(DPS, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private val themes = ThemeManager.INSTANCE.get(context)
    private var themed by mutableStateOf(themes.isMonoThemeEnabled)
    /** The same setting that Wallpaper & style flips. */
    var themedIcons: Boolean
        get() = themed
        set(value) {
            themed = value
            themes.isMonoThemeEnabled = value
        }

    /** The default digital assistant app; picked in the settings of the system. */
    var assistant by mutableStateOf<String?>(null)
        private set
    var grid by mutableStateOf("")
        private set
    var iconPack by mutableStateOf("")
        private set
    var hiddenApps by mutableIntStateOf(0)
        private set
    var tabs by mutableStateOf<List<DrawerTabs.CustomTab>>(emptyList())
        private set
    private var hubAppOpen by mutableIntStateOf(0)

    val iosDrawer: Boolean get() = prefs.text("pref_app_drawer_style", "normal") == "ios"

    /** The Hub sets the same animation for the whole system; its choice comes first. */
    var appOpenStyle: String
        get() = HUB_APP_OPEN.getOrNull(hubAppOpen)?.takeIf { hubAppOpen > 0 }
            ?: prefs.text(APP_OPEN, AppOpenStyle.DEFAULT)
        set(value) {
            prefs.put(APP_OPEN, value)
            hubAppOpen = HUB_APP_OPEN.indexOf(value).coerceAtLeast(0)
            runCatching {
                Settings.System.putInt(context.contentResolver, "zeroone_anim_app_open", hubAppOpen)
                Settings.System.putInt(context.contentResolver, "zeroone_anim_app_close", hubAppOpen)
            }
        }

    init {
        refresh()
    }

    /** What other screens may have changed in the meantime. */
    fun refresh() {
        themed = themes.isMonoThemeEnabled
        assistant = assistantName()
        grid = runCatching {
            LauncherAppState.getIDP(context).let { "${it.numColumns} × ${it.numRows}" }
        }.getOrDefault("")
        iconPack = IconDatabase.getGlobalLabel(context)
        hiddenApps = AppFilter.hiddenApps(context).size
        tabs = DrawerTabs.loadCustomTabs(context)
        hubAppOpen = runCatching {
            Settings.System.getInt(context.contentResolver, "zeroone_anim_app_open", 0)
        }.getOrDefault(0)
    }

    private fun assistantName(): String? {
        val component = Settings.Secure.getString(context.contentResolver, "assistant")
            ?.let(ComponentName::unflattenFromString) ?: return null
        val packages = context.packageManager
        return runCatching {
            packages.getApplicationInfo(component.packageName, 0).loadLabel(packages).toString()
        }.getOrNull()
    }

    fun text(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    /** Opens a screen of another app; a phone without it simply stays here. */
    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }
    }

    private companion object {
        const val OMNIJAWS = "org.omnirom.omnijaws"
        const val DPS = "com.google.android.as"
        const val APP_OPEN = "pref_app_open_style"
        val HUB_APP_OPEN = listOf(
            AppOpenStyle.DEFAULT, AppOpenStyle.COLOROS, AppOpenStyle.IOS, AppOpenStyle.HYPEROS, AppOpenStyle.ONEUI
        )
    }
}

/** One of the values a [Pick] can have. */
class Option(val value: String, val label: String, val note: String? = null, val icon: ImageVector? = null)

/**
 * @property shown false while the setting has no effect: it leaves its page, but search finds it
 * @property words what people would type for it that its title and summary do not say
 */
sealed class Item(
    val title: String,
    val summary: String?,
    val shown: Boolean,
    val words: String,
)

class Toggle(
    title: String, summary: String?, shown: Boolean, words: String,
    val on: Boolean, val enabled: Boolean, val set: (Boolean) -> Unit,
) : Item(title, summary, shown, words)

class Amount(
    title: String, summary: String?, shown: Boolean, words: String,
    val value: Int, val range: IntRange, val step: Int, val label: String, val set: (Int) -> Unit,
) : Item(title, summary, shown, words)

class Pick(
    title: String, summary: String?, shown: Boolean, words: String,
    val options: List<Option>, val selected: String, val set: (String) -> Unit,
) : Item(title, summary, shown, words)

class Tint(
    title: String, summary: String?, shown: Boolean, words: String,
    val color: Int, val set: (Int) -> Unit,
) : Item(title, summary, shown, words)

class Link(
    title: String, summary: String?, shown: Boolean, words: String,
    val icon: ImageVector, val value: String?, val run: () -> Unit,
) : Item(title, summary, shown, words)

/** The icon shapes, which are drawn and not named. */
class ShapeChoice(title: String, words: String) : Item(title, null, true, words)

/**
 * Items under one title. A [choice] is the group itself: its options lie on the page, right under
 * the title, and the note of the chosen one below them.
 */
class Group(val title: String?, val note: String?, val choice: Pick?, val items: List<Item>)

class PageScope(val env: SettingsEnv) {
    val groups = ArrayList<Group>()

    fun group(@StringRes title: Int?, note: String? = null, build: GroupScope.() -> Unit) {
        val items = GroupScope(env).apply(build).items
        if (items.isNotEmpty()) groups += Group(title?.let { env.text(it) }, note, null, items)
    }

    /** A setting that has a group to itself. */
    fun choice(
        @StringRes title: Int,
        options: List<Option>,
        selected: String,
        words: String = "",
        shown: Boolean = true,
        note: String? = null,
        set: (String) -> Unit,
    ) {
        val pick = Pick(env.text(title), null, shown, words, options, selected, set)
        groups += Group(env.text(title), note, pick, emptyList())
    }

    fun choice(
        key: String,
        default: String,
        @StringRes title: Int,
        options: List<Option>,
        words: String = "",
        shown: Boolean = true,
        note: String? = null,
    ) = choice(title, options, env.prefs.text(key, default), words, shown, note) { env.prefs.put(key, it) }

    fun shapes(@StringRes title: Int, words: String) {
        groups += Group(env.text(title), null, null, listOf(ShapeChoice(env.text(title), words)))
    }
}

class GroupScope(private val env: SettingsEnv) {
    val items = ArrayList<Item>()

    fun toggle(
        @StringRes title: Int,
        @StringRes summary: Int?,
        on: Boolean,
        shown: Boolean = true,
        enabled: Boolean = true,
        words: String = "",
        set: (Boolean) -> Unit,
    ) {
        items += Toggle(env.text(title), summary?.let { env.text(it) }, shown, words, on, enabled, set)
    }

    fun toggle(
        key: String,
        default: Boolean,
        @StringRes title: Int,
        @StringRes summary: Int? = null,
        shown: Boolean = true,
        enabled: Boolean = true,
        words: String = "",
    ) = toggle(title, summary, env.prefs.bool(key, default), shown, enabled, words) { env.prefs.put(key, it) }

    /** A toggle that needs the Google app: without it, it is off and says why. */
    fun googleToggle(
        key: String,
        default: Boolean,
        @StringRes title: Int,
        @StringRes summary: Int,
        words: String = "",
    ) = toggle(
        title, if (env.google) summary else com.android.launcher3.R.string.zl_needs_google,
        env.google && env.prefs.bool(key, default), true, env.google, words
    ) { env.prefs.put(key, it) }

    fun amount(
        key: String,
        default: Int,
        @StringRes title: Int,
        range: IntRange,
        step: Int = 5,
        @StringRes summary: Int? = null,
        shown: Boolean = true,
        words: String = "",
        label: (Int) -> String = { "$it%" },
    ) {
        val value = env.prefs.int(key, default)
        items += Amount(
            env.text(title), summary?.let { env.text(it) }, shown, words, value, range, step, label(value)
        ) { env.prefs.put(key, it) }
    }

    fun pick(
        key: String,
        default: String,
        @StringRes title: Int,
        options: List<Option>,
        summary: String? = null,
        shown: Boolean = true,
        words: String = "",
    ) {
        items += Pick(env.text(title), summary, shown, words, options, env.prefs.text(key, default)) {
            env.prefs.put(key, it)
        }
    }

    fun tint(
        key: String,
        default: Int,
        @StringRes title: Int,
        @StringRes summary: Int? = null,
        shown: Boolean = true,
        words: String = "",
    ) {
        items += Tint(env.text(title), summary?.let { env.text(it) }, shown, words, env.prefs.int(key, default)) {
            env.prefs.put(key, it)
        }
    }

    fun link(
        @StringRes title: Int,
        summary: String?,
        icon: ImageVector,
        value: String? = null,
        shown: Boolean = true,
        words: String = "",
        run: () -> Unit,
    ) = link(env.text(title), summary, icon, value, shown, words, run)

    fun link(
        title: String,
        summary: String?,
        icon: ImageVector,
        value: String? = null,
        shown: Boolean = true,
        words: String = "",
        run: () -> Unit,
    ) {
        items += Link(title, summary, shown, words, icon, value, run)
    }
}

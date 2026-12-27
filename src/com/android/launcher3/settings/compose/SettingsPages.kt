/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings.compose

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CallToAction
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.SmartButton
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.launcher3.R
import com.android.launcher3.icons.pack.IconPackSettingsActivity
import com.android.launcher3.qsb.QsbLayout
import com.android.launcher3.settings.SettingsActivity
import com.android.launcher3.touch.HomeGestureActions
import com.android.launcher3.util.AppOpenStyle
import com.android.launcher3.util.DockStyle
import com.android.launcher3.util.FolderStyle
import com.android.launcher3.util.PageTransitionEffect

/** What the drawn phone shows. */
enum class Scene { HOME, DRAWER, RECENTS }

/** Every page of the settings. Those of a [scene] belong to a part of the drawn phone. */
enum class Page(@StringRes val title: Int, val icon: ImageVector, val scene: Scene? = null) {
    GLANCE(R.string.show_quickspace_title, Icons.Rounded.Today, Scene.HOME),
    ICONS(R.string.zl_page_icons, Icons.Rounded.Apps, Scene.HOME),
    FOLDERS(R.string.zl_page_folders, Icons.Rounded.Folder, Scene.HOME),
    DOCK(R.string.zl_page_dock, Icons.Rounded.CallToAction, Scene.HOME),
    LAYOUT(R.string.zl_page_layout, Icons.Rounded.GridOn, Scene.HOME),
    WALLPAPER(R.string.zl_home_wallpaper, Icons.Rounded.Wallpaper, Scene.HOME),
    DRAWER(R.string.zl_page_drawer, Icons.Rounded.ViewAgenda, Scene.DRAWER),
    TABS(R.string.zl_settings_drawer_tabs, Icons.Rounded.Tab, Scene.DRAWER),
    DRAWER_LOOK(R.string.zl_page_drawer_look, Icons.Rounded.FormatSize, Scene.DRAWER),
    HIDDEN(R.string.zl_settings_hidden_apps, Icons.Rounded.VisibilityOff, Scene.DRAWER),
    RECENTS(R.string.zl_page_recents, Icons.Rounded.ViewCarousel, Scene.RECENTS),
    BUTTONS(R.string.zl_page_buttons, Icons.Rounded.SmartButton, Scene.RECENTS),
    GESTURES(R.string.zl_page_gestures, Icons.Rounded.TouchApp),
    MOTION(R.string.zl_page_motion, Icons.Rounded.Animation),
    EFFECTS(R.string.zl_page_effects, Icons.Rounded.BlurOn),
    CARE(R.string.zl_page_care, Icons.Rounded.SettingsBackupRestore);

    /** Whether a drawing on top shows what this page changes; the others start with a sentence. */
    val drawn: Boolean get() = scene != null && this != LAYOUT && this != WALLPAPER && this != HIDDEN

    companion object {
        /** The page of an old "root_key"; the ones that are a scene now have none. */
        fun of(rootKey: String?): Page? = when (rootKey?.lowercase()) {
            "icons", "theming" -> ICONS
            "hidden_apps" -> HIDDEN
            "drawer_tabs" -> TABS
            else -> null
        }

        fun sceneOf(rootKey: String?): Scene = when (rootKey?.lowercase()) {
            "app_drawer", "drawer" -> Scene.DRAWER
            "recents", "overview" -> Scene.RECENTS
            else -> Scene.HOME
        }
    }
}

/** What a page can start that is not a preference. */
class PageActions(
    val backUp: () -> Unit,
    val restore: () -> Unit,
    val restart: () -> Unit,
    val addTab: () -> Unit,
    val openTab: (String) -> Unit,
)

private fun SettingsEnv.option(value: String, @StringRes label: Int, @StringRes note: Int? = null) =
    Option(value, text(label), note?.let { text(it) })

private fun SettingsEnv.dockStyles() = listOf(
    option(DockStyle.DEFAULT, R.string.zl_home_dock_style_default, R.string.zl_home_dock_style_default_summary),
    option(DockStyle.GLASS, R.string.zl_home_dock_style_glass, R.string.zl_home_dock_style_glass_summary),
    option(DockStyle.BLUR, R.string.zl_home_dock_style_blur, R.string.zl_home_dock_style_blur_summary),
)

private fun SettingsEnv.folderStyles() = listOf(
    option(FolderStyle.DEFAULT, R.string.zl_home_folder_style_default, R.string.zl_home_folder_style_default_summary),
    option(FolderStyle.GLASS, R.string.zl_home_folder_style_glass, R.string.zl_home_folder_style_glass_summary),
    option(FolderStyle.BLUR, R.string.zl_home_folder_style_blur, R.string.zl_home_folder_style_blur_summary),
    option(FolderStyle.HYPER_OS, R.string.zl_home_folder_style_hyperos, R.string.zl_home_folder_style_hyperos_summary),
)

private fun SettingsEnv.drawerStyles() = listOf(
    option("normal", R.string.drawer_style_normal),
    option("fullscreen", R.string.drawer_style_legacy),
    option("horizontal_list", R.string.drawer_style_list),
    option("vertical", R.string.drawer_style_oneui),
    option("ios", R.string.drawer_style_ios),
)

private fun SettingsEnv.recentsStyles() = listOf(
    option("default", R.string.recents_style_default),
    option("stock", R.string.recents_style_stock),
    option("staple", R.string.recents_style_staple),
    option("ios", R.string.recents_style_ios),
    option("oxygen", R.string.recents_style_oxygen),
)

private fun SettingsEnv.motionStyles() = listOf(
    option("calm", R.string.zl_misc_motion_calm, R.string.zl_misc_motion_calm_summary),
    option("standard", R.string.zl_misc_motion_standard, R.string.zl_misc_motion_standard_summary),
    option("expressive", R.string.zl_misc_motion_expressive, R.string.zl_misc_motion_expressive_summary),
)

private fun SettingsEnv.openStyles() = listOf(
    option(AppOpenStyle.DEFAULT, R.string.zl_app_open_default),
    option(AppOpenStyle.COLOROS, R.string.zl_app_open_coloros),
    option(AppOpenStyle.IOS, R.string.zl_app_open_ios),
    option(AppOpenStyle.HYPEROS, R.string.zl_app_open_hyperos),
    option(AppOpenStyle.ONEUI, R.string.zl_app_open_oneui),
    option(AppOpenStyle.TURBO, R.string.zl_app_open_turbo),
)

private fun SettingsEnv.pageEffects() = listOf(
    option(PageTransitionEffect.DEFAULT, R.string.zl_page_effect_default),
    option(PageTransitionEffect.DEPTH, R.string.zl_page_effect_depth),
    option(PageTransitionEffect.CUBE_OUT, R.string.zl_page_effect_cube_out),
    option(PageTransitionEffect.CUBE_IN, R.string.zl_page_effect_cube_in),
    option(PageTransitionEffect.STACK, R.string.zl_page_effect_stack),
    option(PageTransitionEffect.ZOOM, R.string.zl_page_effect_zoom),
    option(PageTransitionEffect.ACCORDION, R.string.zl_page_effect_accordion),
    option(PageTransitionEffect.WINDMILL, R.string.zl_page_effect_windmill),
)

/** Actions of HomeGestureActions. The iOS drawer style has no app drawer to open. */
private fun SettingsEnv.gestureActions(withNone: Boolean): List<Option> = listOfNotNull(
    option(HomeGestureActions.NONE, R.string.zl_gesture_none).takeIf { withNone },
    option(HomeGestureActions.SLEEP, R.string.zl_gesture_sleep),
    option(HomeGestureActions.NOTIFICATIONS, R.string.zl_gesture_notifications),
    option(HomeGestureActions.QUICK_SETTINGS, R.string.zl_gesture_quick_settings),
    option(HomeGestureActions.APP_DRAWER, R.string.zl_gesture_app_drawer).takeIf { !iosDrawer },
    option(HomeGestureActions.RECENTS, R.string.zl_gesture_recents),
)

private fun List<Option>.labelOf(value: String): String = (firstOrNull { it.value == value } ?: first()).label

/** What the page is set to now, for its row and for the top of pages without a drawing. */
fun Page.state(env: SettingsEnv): String {
    val prefs = env.prefs
    fun on(key: String, default: Boolean) = prefs.bool(key, default)
    return when (this) {
        Page.GLANCE -> if (on("pref_quickspace", true)) env.text(R.string.zl_glance_state) else env.text(R.string.zl_off)
        Page.ICONS -> env.text(
            if (env.themedIcons) R.string.zl_icons_state_themed else R.string.zl_icons_state_own, env.iconPack
        )
        Page.FOLDERS -> env.folderStyles().labelOf(prefs.text("pref_folder_style", FolderStyle.DEFAULT))
        Page.DOCK -> env.text(
            if (env.google && on("pref_dock_search", true)) R.string.zl_dock_state_search else R.string.zl_dock_state,
            env.dockStyles().labelOf(prefs.text("pref_dock_style", DockStyle.DEFAULT))
        )
        Page.LAYOUT -> env.text(
            if (on("pref_workspace_lock", false)) R.string.zl_layout_state_locked else R.string.zl_layout_state, env.grid
        )
        Page.WALLPAPER -> env.text(
            if (on("pref_allow_wallpaper_scrolling", false)) R.string.zl_wallpaper_moves else R.string.zl_wallpaper_still
        )
        Page.DRAWER -> env.drawerStyles().labelOf(prefs.text("pref_app_drawer_style", "normal"))
        Page.TABS -> env.text(if (on("pref_drawer_tabs", false) && !env.iosDrawer) R.string.zl_on else R.string.zl_off)
        Page.DRAWER_LOOK -> env.text(
            if (on("pref_drawer_show_labels", true)) R.string.zl_labels_on else R.string.zl_labels_off
        )
        Page.HIDDEN ->
            if (env.hiddenApps == 0) env.text(R.string.zl_hidden_none)
            else env.text(R.string.zl_hidden_count, env.hiddenApps)
        Page.RECENTS -> env.recentsStyles().labelOf(prefs.text("pref_recents_style", "default"))
        Page.BUTTONS -> env.recentsButtons().joinToString(", ").ifEmpty { env.text(R.string.zl_buttons_none) }
        Page.GESTURES ->
            if (on("pref_sleep_gesture", true)) {
                env.text(
                    R.string.zl_gestures_state,
                    env.gestureActions(false).labelOf(prefs.text("pref_double_tap_action", HomeGestureActions.SLEEP))
                )
            } else {
                env.text(R.string.zl_gestures_state_off)
            }
        Page.MOTION -> env.motionStyles().labelOf(prefs.text("pref_motion_style", "standard"))
        Page.EFFECTS -> env.text(
            if (on("pref_realtime_home_blur", false)) R.string.zl_effects_live else R.string.zl_effects_still
        )
        Page.CARE -> env.text(R.string.zl_care_state)
    }
}

/** The buttons under the cards of Recents, as they are called there. */
fun SettingsEnv.recentsButtons(): List<String> = listOfNotNull(
    text(R.string.action_screenshot).takeIf { prefs.bool("pref_recents_screenshot", true) },
    text(R.string.recents_select_title).takeIf { prefs.bool("pref_recents_select", true) },
    text(R.string.recents_lens_title).takeIf { google && prefs.bool("pref_recents_lens", true) },
    text(R.string.recents_clear_all).takeIf { prefs.bool("pref_recents_clear_all", true) },
)

/** What a page without a drawing says under its state. */
@StringRes
fun Page.about(): Int = when (this) {
    Page.LAYOUT -> R.string.zl_about_layout
    Page.WALLPAPER -> R.string.zl_about_wallpaper
    Page.HIDDEN -> R.string.zl_hidden_apps_header
    Page.GESTURES -> R.string.zl_about_gestures
    Page.MOTION -> R.string.zl_about_motion
    Page.EFFECTS -> R.string.zl_about_effects
    else -> R.string.zl_about_care
}

/** The groups of a page. [Page.HIDDEN] is a list of apps and has none. */
fun Page.groups(env: SettingsEnv, actions: PageActions): List<Group> =
    PageScope(env).apply {
        when (this@groups) {
            Page.GLANCE -> glance()
            Page.ICONS -> icons()
            Page.FOLDERS -> folders()
            Page.DOCK -> dock()
            Page.LAYOUT -> layout()
            Page.WALLPAPER -> wallpaper()
            Page.DRAWER -> drawer()
            Page.TABS -> tabs(actions)
            Page.DRAWER_LOOK -> drawerLook()
            Page.HIDDEN -> Unit
            Page.RECENTS -> recents()
            Page.BUTTONS -> buttons()
            Page.GESTURES -> gestures()
            Page.MOTION -> motion()
            Page.EFFECTS -> effects()
            Page.CARE -> care(actions)
        }
    }.groups

private fun PageScope.glance() {
    val on = env.prefs.bool("pref_quickspace", true)
    group(null) {
        toggle("pref_quickspace", true, R.string.show_quickspace_title, R.string.show_quickspace_summary,
            words = "quickspace widget date top")
    }
    group(R.string.zl_glance_shows) {
        toggle("pref_quickspace_google", true, R.string.zl_home_glance_google, R.string.zl_glance_google_note,
            shown = on, words = "smartspace pixel calendar events timers")
        toggle("pref_quickspace_clock", true, R.string.quickspace_clock_title, R.string.quickspace_clock_summary,
            shown = on, words = "time clock")
        toggle("pref_quickspace_np", true, R.string.quickspace_now_playing_title,
            R.string.quickspace_now_playing_summary, shown = on, words = "music song")
        toggle("pref_quickspace_psonality", true, R.string.quickspace_psa_title, R.string.quickspace_psa_summary,
            shown = on, words = "messages personality")
    }
    val weather = on && env.prefs.bool("pref_quickspace_weather", true)
    group(R.string.zl_glance_weather) {
        toggle("pref_quickspace_weather", true, R.string.quick_event_ambient_weather_title,
            R.string.quick_event_ambient_weather_summary, shown = on, words = "temperature")
        toggle("pref_quickspace_weather_text", true, R.string.quick_event_weather_text_title,
            R.string.quick_event_weather_text_summary, shown = weather, words = "condition cloudy rain")
        toggle("pref_quickspace_weather_city", false, R.string.quick_event_weather_city_title,
            R.string.quick_event_weather_city_summary, shown = weather, words = "location city")
        env.weather?.let { intent ->
            link(R.string.weather_settings_title, env.text(R.string.weather_settings_summary), Icons.Rounded.Cloud,
                shown = on, words = "provider service") { env.open(intent) }
        }
    }
    group(R.string.zl_glance_look) {
        toggle("pref_quickspace_alt", false, R.string.quickspace_alternate_style_title,
            R.string.quickspace_alternate_style_summary, shown = on, words = "extended large")
        tint("pref_quickspace_clock_color", 0xFFFF0000.toInt(), R.string.quickspace_clock_color_title,
            R.string.quickspace_clock_color_summary, shown = on && env.prefs.bool("pref_quickspace_clock", true),
            words = "colour color")
    }
}

private fun PageScope.icons() {
    val labels = env.prefs.bool("pref_desktop_show_labels", true)
    shapes(R.string.zl_icons_shape, "mask squircle circle rounded square teardrop")
    group(R.string.zl_icons_size_group) {
        amount("pref_custom_icon_size", 100, R.string.icon_size_title, 50..150, words = "scale bigger smaller")
        toggle("pref_desktop_show_labels", true, R.string.zl_home_icon_labels, R.string.zl_home_icon_labels_summary,
            words = "names text")
        amount("pref_custom_font_size", 100, R.string.zl_icons_label_size, 50..150, shown = labels,
            words = "text font scale")
        toggle("pref_label_pill_backdrop", false, R.string.zl_home_label_pill, R.string.zl_label_pill_note,
            shown = labels, words = "frosted backdrop readable")
    }
    group(R.string.zl_icons_style_group) {
        toggle(R.string.zl_settings_themed_icons, R.string.zl_icons_themed_summary, env.themedIcons,
            words = "material you monochrome monet") { env.themedIcons = it }
        toggle("pref_grayscale_icon_map_lawn", true, R.string.pref_grayscale_icon_map_lawn_title,
            R.string.zl_lawn_note, shown = env.themedIcons, words = "themed lawnicons")
        link(R.string.icon_pack_title, env.text(R.string.zl_icons_pack_summary), Icons.Rounded.Interests,
            env.iconPack, words = "theme") {
            env.open(Intent(env.context, IconPackSettingsActivity::class.java))
        }
        link(R.string.notification_dots_title, env.text(R.string.zl_icons_dots_summary),
            Icons.Rounded.Notifications, words = "badge") {
            val args = Bundle().apply {
                putString(SettingsActivity.EXTRA_FRAGMENT_HIGHLIGHT_KEY, "notification_badging")
            }
            env.open(Intent("android.settings.NOTIFICATION_SETTINGS").putExtra(":settings:show_fragment_args", args))
        }
    }
}

private fun PageScope.folders() {
    val style = env.prefs.text("pref_folder_style", FolderStyle.DEFAULT)
    val styled = FolderStyle.isStyled(style)
    choice("pref_folder_style", FolderStyle.DEFAULT, R.string.zl_home_folder_style, env.folderStyles(),
        words = "glass liquid blur ios 18 frosted hyperos")
    group(R.string.zl_folder_look) {
        if (env.blur) {
            amount("pref_folder_blur_intensity", FolderStyle.DEFAULT_BLUR_INTENSITY,
                R.string.zl_home_folder_blur_intensity, 0..FolderStyle.MAX_BLUR_INTENSITY, shown = styled,
                words = "frosted radius")
        }
        amount("pref_folder_opacity", FolderStyle.DEFAULT_OPACITY, R.string.background_opacity_title, 0..100,
            shown = styled, words = "folder transparency")
    }
}

private fun PageScope.dock() {
    val pill = DockStyle.isPill(env.prefs.text("pref_dock_style", DockStyle.DEFAULT))
    val search = env.google && env.prefs.bool("pref_dock_search", true)
    val toDrawer = env.prefs.bool(QsbLayout.PREF_DOCK_SEARCH_LAUNCHER, QsbLayout.PREF_DOCK_SEARCH_LAUNCHER_DEFAULT)
    choice("pref_dock_style", DockStyle.DEFAULT, R.string.zl_home_dock_style, env.dockStyles(),
        words = "glass liquid blur ios 18 floating pill search")
    group(R.string.zl_dock_search_group) {
        googleToggle("pref_dock_search", true, R.string.zl_home_dock_search, R.string.zl_dock_search_note, "qsb google")
        toggle(
            R.string.zl_home_search_opens_drawer,
            when {
                env.iosDrawer -> R.string.zl_home_search_opens_drawer_ios
                toDrawer -> R.string.zl_home_search_opens_drawer_on
                else -> R.string.zl_home_search_opens_drawer_off
            },
            toDrawer && !env.iosDrawer, shown = search, enabled = !env.iosDrawer, words = "qsb pixel google app",
        ) { env.prefs.put(QsbLayout.PREF_DOCK_SEARCH_LAUNCHER, it) }
        toggle("pref_dock_music_search", false, R.string.zl_home_music_search, R.string.zl_home_music_search_summary,
            shown = search && !pill, words = "shazam song sound")
        toggle("pref_dock_theme", false, R.string.dock_theme_title, R.string.dock_theme_summary,
            shown = search && !pill, words = "monochrome")
        amount("pref_qsb_outer_opacity", 50, R.string.zl_home_search_opacity, 0..100, shown = search && !pill,
            words = "transparency qsb")
        amount("pref_hotseat_qsb_space", 22, R.string.hotseat_qsb_space_title, 10..100, step = 2, shown = search,
            words = "qsb gap") { "$it" }
    }
    group(R.string.zl_home_dock) {
        if (env.blur) {
            amount("pref_dock_blur_intensity", DockStyle.DEFAULT_BLUR_INTENSITY, R.string.zl_home_dock_blur_intensity,
                0..DockStyle.MAX_BLUR_INTENSITY, shown = pill, words = "glass frosted radius")
        }
        amount("pref_dock_corner_radius", 100, R.string.zl_home_dock_corner_radius, 0..100, shown = pill,
            words = "round")
        toggle("pref_show_hotseat_bg", false, R.string.hotseat_bg_title, R.string.hotseat_bg_summary, shown = !pill,
            words = "hotseat panel")
        amount("pref_hotseat_opacity", 40, R.string.background_opacity_title, 0..100,
            shown = pill || env.prefs.bool("pref_show_hotseat_bg", false), words = "hotseat transparency")
    }
}

private fun PageScope.layout() {
    val ios = env.iosDrawer
    group(R.string.zl_layout_home) {
        link(R.string.zl_settings_metric_grid, env.text(R.string.zl_grid_note), Icons.Rounded.GridOn, env.grid,
            words = "columns rows size") {
            val picker = Intent(Intent.ACTION_SET_WALLPAPER)
            val name = env.text(R.string.wallpaper_picker_package)
            env.open(if (name.isEmpty()) picker else picker.setPackage(name))
        }
        toggle("pref_workspace_lock", false, R.string.zl_home_lock_layout, R.string.zl_home_lock_layout_summary,
            words = "freeze move widgets")
        toggle(
            R.string.auto_add_shortcuts_label,
            if (ios) R.string.auto_add_shortcuts_forced_ios_summary else R.string.auto_add_shortcuts_description,
            ios || env.prefs.bool("pref_add_icon_to_home", true), enabled = !ios, words = "new apps install",
        ) { env.prefs.put("pref_add_icon_to_home", it) }
        googleToggle("pref_enable_minus_one", true, R.string.zl_home_google_feed, R.string.zl_home_google_feed_summary,
            "discover news left")
        toggle("pref_auto_hide_dots", true, R.string.auto_hide_dots, R.string.auto_hide_dots_summary,
            words = "page indicator")
        toggle("pref_fixed_landscape_mode", false, R.string.landscape_mode_title, R.string.zl_home_landscape_summary,
            words = "rotation rotate fixed")
    }
    group(R.string.zl_layout_bar) {
        toggle("pref_show_statusbar", true, R.string.zl_home_status_bar, R.string.zl_home_status_bar_summary,
            words = "statusbar clock battery")
        toggle("pref_dark_status_bar", false, R.string.zl_home_dark_status_bar, R.string.zl_dark_bar_note,
            shown = env.prefs.bool("pref_show_statusbar", true), words = "light")
        toggle("pref_show_top_shadow", true, R.string.show_top_shadow, R.string.zl_top_shadow_note)
    }
}

private fun PageScope.wallpaper() {
    val scrolls = env.prefs.bool("pref_allow_wallpaper_scrolling", false)
    group(R.string.zl_wallpaper_change) {
        toggle("pref_wallpaper_carousel", true, R.string.wallpaper_carousel_title, R.string.wallpaper_carousel_summary,
            words = "rotate change")
        toggle("pref_wallpaper_carousel_lockscreen", true, R.string.wallpaper_carousel_lockscreen_title,
            R.string.wallpaper_carousel_lockscreen_summary,
            shown = env.prefs.bool("pref_wallpaper_carousel", true), words = "rotate change")
    }
    group(R.string.zl_wallpaper_movement) {
        toggle("pref_allow_wallpaper_scrolling", false, R.string.allow_wallpaper_scrolling,
            R.string.zl_wallpaper_scroll_note, words = "parallax")
        toggle("pref_short_parallax", false, R.string.short_parallax_title, R.string.zl_short_parallax_note,
            shown = scrolls, words = "scroll")
        toggle("pref_single_page_center", false, R.string.single_page_center_title,
            R.string.single_page_center_summary, shown = scrolls, words = "scroll")
        toggle("pref_allow_wallpaper_zooming", true, R.string.allow_wallpaper_zooming,
            R.string.zl_wallpaper_zoom_note, words = "zoom app open close depth")
    }
}

private fun PageScope.drawer() {
    val style = env.prefs.text("pref_app_drawer_style", "normal")
    val ios = style == "ios"
    val placement = env.prefs.text("pref_allapps_search_placement", "top")
    choice("pref_app_drawer_style", "normal", R.string.drawer_style_title, env.drawerStyles(),
        words = "layout list grid fullscreen ios oneui", note = env.text(R.string.zl_drawer_ios_note).takeIf { ios })
    choice("pref_allapps_search_placement", "top", R.string.zl_drawer_search_placement,
        listOf(
            env.option("top", R.string.zl_drawer_search_top, R.string.zl_drawer_search_top_summary),
            env.option("bottom", R.string.zl_drawer_search_bottom, R.string.zl_drawer_search_bottom_summary),
            env.option("hidden", R.string.drawer_search_location_hidden, R.string.zl_drawer_search_hidden_summary),
        ), words = "search bar", shown = !ios)
    choice("pref_app_drawer_sorting_mode", "alphabetical", R.string.zl_drawer_sorting,
        listOf(
            env.option("alphabetical", R.string.zl_drawer_sort_alpha, R.string.zl_drawer_sort_alpha_summary),
            env.option("install_date", R.string.zl_drawer_sort_install, R.string.zl_drawer_sort_install_summary),
            env.option("usage", R.string.zl_drawer_sort_usage, R.string.zl_drawer_sort_usage_summary),
        ), words = "sort order", shown = !ios)
    group(R.string.zl_drawer_use) {
        toggle("pref_drawer_open_keyboard", false, R.string.zl_drawer_open_keyboard,
            R.string.zl_drawer_open_keyboard_summary, shown = !ios && placement != "hidden", words = "search type")
        // The paged drawer does not scroll up and down, so it has no fast scroller
        toggle("pref_drawer_scrollbar", true, R.string.zl_drawer_scrollbar, R.string.zl_drawer_scrollbar_summary,
            shown = !ios && style != "vertical", words = "scroll letters")
    }
}

private fun PageScope.tabs(actions: PageActions) {
    val ios = env.iosDrawer
    val on = env.prefs.bool("pref_drawer_tabs", false) && !ios
    group(null) {
        toggle(R.string.zl_tabs_show, if (ios) R.string.zl_tabs_ios_note else R.string.zl_tabs_show_note, on,
            enabled = !ios, words = "drawer groups filter") { env.prefs.put("pref_drawer_tabs", it) }
        toggle("pref_drawer_tabs_auto", true, R.string.zl_tabs_category, R.string.zl_tabs_category_note, shown = on,
            words = "categories games social")
        // The preference is about a plain list, which is the opposite of folders at the top
        toggle(R.string.zl_drawer_auto_organize, R.string.zl_drawer_auto_organize_summary,
            !env.prefs.bool("pref_drawer_list", true), words = "categories folders") {
            env.prefs.put("pref_drawer_list", !it)
        }
    }
    group(R.string.zl_tabs_yours, env.text(R.string.zl_tabs_hint)) {
        env.tabs.forEach { tab ->
            link(
                tab.name,
                env.context.resources.getQuantityString(R.plurals.zl_tabs_app_count, tab.apps.size, tab.apps.size),
                Icons.Rounded.Tab, shown = !ios,
            ) { actions.openTab(tab.id) }
        }
        link(R.string.zl_tabs_add, env.text(R.string.zl_tabs_add_summary), Icons.Rounded.Add, shown = !ios,
            words = "custom new create") { actions.addTab() }
    }
}

private fun PageScope.drawerLook() {
    val labels = env.prefs.bool("pref_drawer_show_labels", true)
    val tinted = env.prefs.bool("pref_app_drawer_custom_color_enabled", false)
    // Unset, this follows the older all apps themed icons preference (see LauncherPrefs)
    val customized = env.prefs.bool("pref_allapps_themed_icons", true)
    group(R.string.zl_look_labels) {
        toggle("pref_drawer_show_labels", true, R.string.zl_drawer_labels, R.string.zl_drawer_labels_summary,
            words = "names")
        toggle("pref_enable_two_line_toggle", false, R.string.zl_drawer_two_line_labels,
            R.string.zl_drawer_two_line_labels_summary, shown = labels, words = "names wrap")
        toggle("pref_all_apps_dark_text", false, R.string.zl_drawer_dark_text, R.string.zl_dark_text_note,
            shown = labels, words = "colour black")
    }
    group(R.string.zl_look_background) {
        amount("pref_app_drawer_opacity", 100, R.string.background_opacity_title, 0..100,
            words = "drawer transparency")
        toggle("pref_app_drawer_custom_color_enabled", false, R.string.pref_app_drawer_custom_color_title,
            R.string.zl_custom_color_note, words = "colour color background")
        tint("pref_app_drawer_custom_color_light", -1, R.string.pref_app_drawer_custom_color_light_title,
            shown = tinted, words = "colour")
        tint("pref_app_drawer_custom_color_dark", -16777216, R.string.pref_app_drawer_custom_color_dark_title,
            shown = tinted, words = "colour")
    }
    group(R.string.zl_look_icons) {
        amount("pref_row_height", 100, R.string.zl_drawer_row_height, 75..150, words = "spacing")
        toggle("pref_allapps_icon_customization", customized, R.string.pref_icon_customization_title,
            R.string.pref_icon_customization_summary, words = "edit icon")
    }
}

private const val CIRCLE_TO_SEARCH = "Circle to Search"

private fun PageScope.recents() {
    val up = env.prefs.bool("pref_start_freeform_by_gesture", false)
    val corner = env.prefs.text("pref_corner_swipe_action", "cts")
    choice("pref_recents_style", "default", R.string.zl_recents_layout, env.recentsStyles(),
        words = "style carousel stock staple ios oxygen")
    group(R.string.zl_recents_swipes) {
        toggle("pref_start_freeform_by_gesture", false, R.string.overview_gesture_title,
            R.string.overview_gesture_summary, words = "freeform split screen window")
        pick("pref_overview_gesture_action", "freeform", R.string.zl_what_it_does,
            listOf(
                env.option("freeform", R.string.overview_gesture_action_freeform),
                env.option("split_screen", R.string.overview_gesture_action_split_screen),
            ), shown = up)
        amount("pref_start_freeform_progress", 20, R.string.overview_gesture_threshold_title, 10..50, shown = up,
            words = "freeform split screen")
        toggle("pref_swipe_down_to_lock", false, R.string.swipe_down_to_lock_title,
            R.string.zl_swipe_lock_note, words = "lock app")
    }
    group(R.string.zl_recents_edge) {
        items += Pick(
            env.text(R.string.zl_recents_corner_swipe),
            when {
                corner == "cts" -> null
                env.assistant != null -> env.text(R.string.zl_recents_assistant_overlay_summary, env.assistant!!)
                else -> env.text(R.string.zl_recents_assistant_none)
            },
            true, "assistant gemini corner circle to search lens",
            listOf(
                env.option("assistant", R.string.zl_recents_assistant_overlay),
                Option("cts", CIRCLE_TO_SEARCH),
            ),
            // "gemini" was a choice of a short lived build, it behaves as the assistant
            if (corner == "gemini") "assistant" else corner,
        ) { env.prefs.put("pref_corner_swipe_action", it) }
        link(R.string.zl_recents_assistant_app, env.text(R.string.zl_recents_assistant_app_summary),
            Icons.Rounded.Assistant, env.assistant, words = "gemini chatgpt claude default") {
            env.open(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        toggle("pref_lpnh_full_width", true, R.string.zl_recents_hold_nav, R.string.zl_recents_hold_nav_summary,
            words = "circle to search lens handle")
    }
    group(R.string.zl_recents_feel) {
        toggle("pref_recents_scroll_vibrate", true, R.string.zl_recents_scroll_haptic,
            R.string.zl_recents_scroll_haptic_summary, words = "vibrate")
        amount("pref_recents_opacity", 40, R.string.zl_recents_card_opacity, 0..100, words = "transparency")
    }
}

private fun PageScope.buttons() {
    val clear = env.prefs.bool("pref_recents_clear_all", true)
    group(R.string.zl_buttons_show) {
        toggle("pref_recents_screenshot", true, R.string.action_screenshot, R.string.zl_button_screenshot_note,
            words = "chip capture")
        toggle("pref_recents_select", true, R.string.recents_select_title, R.string.zl_button_select_note,
            words = "text copy chip")
        googleToggle("pref_recents_lens", true, R.string.recents_lens_title, R.string.zl_button_lens_note,
            "google lens chip")
        toggle("pref_recents_clear_all", true, R.string.recents_clear_all, R.string.zl_button_clear_note,
            words = "chip close apps")
        toggle("pref_recents_clear_all_preserve_active", false, R.string.zl_button_keep, R.string.zl_button_keep_note,
            shown = clear, words = "clear all active")
    }
    group(R.string.zl_buttons_memory) {
        toggle("pref_recents_meminfo", false, R.string.recents_meminfo_title, R.string.zl_recents_meminfo_summary,
            words = "ram")
        toggle("pref_recents_meminfo_zram", false, R.string.recents_meminfo_zram_title,
            R.string.zl_recents_zram_summary, shown = env.prefs.bool("pref_recents_meminfo", false), words = "swap")
    }
}

private fun PageScope.gestures() {
    val tap = env.prefs.bool("pref_sleep_gesture", true)
    group(R.string.zl_gestures_empty) {
        toggle("pref_sleep_gesture", true, R.string.zl_gesture_double_tap, R.string.zl_double_tap_note,
            words = "sleep lock screen off notifications quick settings drawer recents")
        pick("pref_double_tap_action", HomeGestureActions.SLEEP, R.string.zl_what_it_does,
            env.gestureActions(withNone = false), shown = tap)
        pick("pref_pinch_action", HomeGestureActions.NONE, R.string.zl_home_pinch_in,
            env.gestureActions(withNone = true),
            words = "gesture zoom sleep notifications quick settings drawer recents")
    }
    group(R.string.zl_gestures_vibration) {
        toggle("pref_sleep_gesture_haptic", true, R.string.zl_home_double_tap_haptic,
            R.string.zl_home_double_tap_haptic_summary, shown = tap, words = "haptic")
        toggle("pref_icon_tap_haptic", true, R.string.zl_home_icon_tap_haptic,
            R.string.zl_home_icon_tap_haptic_summary, words = "vibrate haptic")
        toggle("pref_drawer_open_haptic", true, R.string.zl_drawer_open_haptic_title,
            R.string.zl_drawer_open_haptic_summary, words = "vibrate haptic all apps swipe")
    }
}

private fun PageScope.motion() {
    val bouncy = env.prefs.bool("pref_bouncy_animations", false)
    choice("pref_motion_style", "standard", R.string.zl_misc_motion, env.motionStyles(),
        words = "animation spring style")
    choice(R.string.zl_home_app_open_style, env.openStyles(), env.appOpenStyle,
        words = "app launch opening closing coloros oxygenos ios hyperos oneui turbo spring",
        note = env.text(R.string.zl_app_open_note)) { env.appOpenStyle = it }
    choice("pref_page_transition_effect", PageTransitionEffect.DEFAULT, R.string.zl_home_page_transition,
        env.pageEffects(), words = "swipe pages cube depth stack zoom accordion windmill")
    group(R.string.zl_motion_fine) {
        amount("pref_motion_response", 100, R.string.zl_misc_response, 50..200, step = 10,
            summary = R.string.zl_response_note, words = "animation speed")
        toggle("pref_bouncy_animations", false, R.string.zl_misc_bouncy, R.string.zl_misc_bouncy_summary,
            words = "overscroll spring")
        amount("pref_bouncy_strength", 100, R.string.zl_misc_bounce_strength, 25..200, shown = bouncy,
            words = "overscroll spring")
        amount("pref_bouncy_speed", 100, R.string.zl_misc_animation_speed, 50..200, step = 10, shown = bouncy,
            words = "bounce")
    }
}

private fun PageScope.effects() {
    if (env.blur) {
        group(R.string.zl_effects_blur) {
            amount("pref_blur_depth", 60, R.string.zl_misc_blur_radius, 0..175, words = "blur depth") { "$it" }
            toggle(
                R.string.zl_live_blur,
                if (env.prefs.bool("pref_realtime_home_blur", false)) R.string.zl_live_blur_on
                else R.string.zl_live_blur_off,
                env.prefs.bool("pref_realtime_home_blur", false),
                words = "real time surfaceflinger dock folder search gpu",
            ) { env.prefs.put("pref_realtime_home_blur", it) }
        }
    }
    group(R.string.zl_misc_transparency) {
        // One scale on top of every opacity the launcher has, so its surfaces never drift apart
        amount("pref_surface_translucency", 100, R.string.zl_misc_translucency, 0..150,
            summary = R.string.zl_translucency_note, words = "transparent opacity") {
            when (it) {
                0 -> env.text(R.string.zl_misc_translucency_solid)
                100 -> env.text(R.string.icon_pack_default_label)
                else -> "$it%"
            }
        }
    }
}

private fun PageScope.care(actions: PageActions) {
    group(R.string.zl_care_layout) {
        link(R.string.zl_misc_backup, env.text(R.string.zl_misc_backup_summary), Icons.Rounded.Save,
            words = "export save") { actions.backUp() }
        link(R.string.zl_misc_restore, env.text(R.string.zl_misc_restore_summary), Icons.Rounded.Restore,
            words = "import load") { actions.restore() }
        link(R.string.zl_misc_restart, env.text(R.string.zl_restart_note), Icons.Rounded.Refresh,
            words = "reload reboot") { actions.restart() }
    }
    group(R.string.zl_care_screen) {
        toggle("pref_navbar_burn_in_protection", true, R.string.zl_misc_burn_in, R.string.zl_burn_in_note,
            words = "oled pill")
        amount("pref_navbar_burn_in_interval", 60, R.string.zl_misc_burn_in_interval, 15..300, step = 15,
            shown = env.prefs.bool("pref_navbar_burn_in_protection", true), words = "burn-in oled") {
            env.text(R.string.zl_seconds, it)
        }
    }
    if (env.suggestions) {
        group(R.string.suggestion_pref_screen_title) {
            link(R.string.suggestion_pref_screen_title, env.text(R.string.suggestion_pref_screen_desc),
                Icons.Rounded.Lightbulb, words = "predictions suggested apps") {
                env.open(Intent("android.settings.ACTION_CONTENT_SUGGESTIONS_SETTINGS"))
            }
        }
    }
}

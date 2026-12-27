/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings.compose

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.SessionCommitReceiver
import com.android.launcher3.allapps.AppDrawerStyle
import com.android.launcher3.settings.compose.data.LayoutBackup
import org.zeroone.support.expressive.ZeroOneExpressiveTheme

/**
 * The settings of the launcher. They share their look and their parts with Settings and the other
 * ZeroOne apps, see ZeroOneExpressiveUI in vendor/support.
 */
class ZeroSettingsActivity : ComponentActivity() {

    // Same side effects the legacy Settings* fragments ran on preference changes.
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == LauncherPrefs.APP_DRAWER_STYLE.sharedPrefKey &&
                AppDrawerStyle.isIos(AppDrawerStyle.get(this))) {
            // The iOS drawer only lives on the home screen, so new apps must land there.
            prefs.edit().putBoolean(SessionCommitReceiver.ADD_ICON_PREFERENCE_KEY, true).apply()
        }
        when (key) {
            in RESTART_KEYS ->
                LauncherAppState.INSTANCE.executeIfCreated { it.setNeedsRestart() }
            LauncherPrefs.DRAWER_LIST.sharedPrefKey ->
                try {
                    LauncherAppState.getInstance(this).model.rebindCallbacks("drawerListChanged")
                } catch (_: Exception) {
                    LauncherAppState.INSTANCE.executeIfCreated { it.setNeedsRestart() }
                }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        LauncherPrefs.getPrefs(this).registerOnSharedPreferenceChangeListener(prefListener)

        setContent {
            ZeroOneExpressiveTheme {
                SettingsApp(rootKey = intent?.getStringExtra("root_key"), onFinish = ::finish)
            }
        }
    }

    @Deprecated("The file pickers of LayoutBackup use startActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!LayoutBackup.onActivityResult(this, requestCode, resultCode, data)) {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        LauncherPrefs.getPrefs(this).unregisterOnSharedPreferenceChangeListener(prefListener)
    }

    private companion object {
        val RESTART_KEYS = setOf(
            // SettingsHomescreen
            LauncherPrefs.SHOW_HOTSEAT_BG,
            LauncherPrefs.DOCK_STYLE,
            LauncherPrefs.DOCK_BLUR_INTENSITY,
            LauncherPrefs.DOCK_CORNER_RADIUS,
            LauncherPrefs.LABEL_PILL_BACKDROP,
            LauncherPrefs.HOTSEAT_OPACITY,
            LauncherPrefs.FOLDER_STYLE,
            LauncherPrefs.FOLDER_BLUR_INTENSITY,
            LauncherPrefs.FOLDER_OPACITY,
            LauncherPrefs.DOCK_SEARCH,
            LauncherPrefs.DOCK_THEME,
            LauncherPrefs.DOCK_MUSIC_SEARCH,
            LauncherPrefs.HOTSEAT_QSB_SPACE,
            LauncherPrefs.SHOW_STATUS_BAR,
            LauncherPrefs.SHORT_PARALLAX,
            LauncherPrefs.SINGLE_PAGE_CENTER,
            LauncherPrefs.DARK_STATUS_BAR,
            LauncherPrefs.SHOW_QUICKSPACE,
            LauncherPrefs.SHOW_QUICKSPACE_ALT,
            LauncherPrefs.SHOW_QUICKSPACE_CLOCK,
            LauncherPrefs.QUICKSPACE_CLOCK_COLOR,
            LauncherPrefs.SHOW_QUICKSPACE_PSONALITY,
            LauncherPrefs.SHOW_QUICKSPACE_NOWPLAYING,
            LauncherPrefs.SHOW_QUICKSPACE_GOOGLE,
            LauncherPrefs.SHOW_QUICKSPACE_WEATHER,
            LauncherPrefs.SHOW_QUICKSPACE_WEATHER_CITY,
            LauncherPrefs.SHOW_QUICKSPACE_WEATHER_TEXT,
            LauncherPrefs.AUTO_HIDE_DOTS,
            // SettingsAppDrawer
            LauncherPrefs.ALL_APPS_SEARCH_PLACEMENT,
            LauncherPrefs.DRAWER_SCROLLBAR,
            LauncherPrefs.DRAWER_SEARCH,
            LauncherPrefs.ALL_APPS_DARK_TEXT,
            LauncherPrefs.APP_DRAWER_STYLE,
            LauncherPrefs.APP_DRAWER_SORT_MODE,
            LauncherPrefs.APP_DRAWER_CUSTOM_COLOR_ENABLED,
            LauncherPrefs.APP_DRAWER_CUSTOM_COLOR_LIGHT,
            LauncherPrefs.APP_DRAWER_CUSTOM_COLOR_DARK,
            // SettingsRecents
            LauncherPrefs.RECENTS_MEMINFO,
            // SettingsMisc
            LauncherPrefs.BLUR_DEPTH,
            // Edge effects and the page scroller are created with the views. The motion style and
            // response live there too, because the page snap duration is baked into the scroller
            // when the workspace is constructed; everything else that reads them does so live.
            LauncherPrefs.MOTION_STYLE,
            LauncherPrefs.MOTION_RESPONSE,
            LauncherPrefs.BOUNCY_ANIMATIONS,
            LauncherPrefs.BOUNCY_STRENGTH,
            LauncherPrefs.BOUNCY_SPEED,
        ).map { it.sharedPrefKey }.toSet()
    }
}

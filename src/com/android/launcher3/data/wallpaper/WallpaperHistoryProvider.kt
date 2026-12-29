/*
 * Copyright (C) 2026 ZeroOne OS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher3.data.wallpaper

import android.app.WallpaperManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.android.launcher3.data.wallpaper.service.WallpaperService
import java.io.File
import java.io.FileNotFoundException

/**
 * Lets Wallpaper & style read the wallpapers of the carousel in the home screen menu, so that both
 * show the same list. Read only; the manifest limits it to holders of READ_WALLPAPER_INTERNAL,
 * because the images can be personal photos.
 *
 * - `content://<package>.wallpaper_history/wallpapers` lists them, in the order of the carousel
 * - `content://<package>.wallpaper_history/wallpapers/<key>` is the image of one of them
 */
class WallpaperHistoryProvider : ContentProvider() {

    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val context = context ?: return null
        if (uri.pathSegments != listOf(PATH_WALLPAPERS)) return null

        // The carousel keeps its last image while a live wallpaper is in use.
        val hasLiveWallpaper = WallpaperManager.getInstance(context).wallpaperInfo != null
        val cursor = MatrixCursor(arrayOf(COLUMN_KEY, COLUMN_IS_CURRENT))
        topWallpapers(context).forEach {
            val isCurrent = it.rank == 0 && !hasLiveWallpaper
            cursor.addRow(arrayOf<Any>(it.historyKey, if (isCurrent) 1 else 0))
        }
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val context = context ?: return null
        if (mode != "r") throw SecurityException("The wallpaper history is read only")

        // Only files that are in the history: never build a path from the uri.
        val segments = uri.pathSegments
        val wallpaper =
            if (segments.size == 2 && segments[0] == PATH_WALLPAPERS) {
                topWallpapers(context).firstOrNull { it.historyKey == segments[1] }
            } else {
                null
            }
        return ParcelFileDescriptor.open(
            File(wallpaper?.imagePath ?: throw FileNotFoundException("No such wallpaper: $uri")),
            ParcelFileDescriptor.MODE_READ_ONLY,
        )
    }

    /** The files are named .jpg, but WallpaperService writes PNG. */
    override fun getType(uri: Uri): String? =
        if (uri.pathSegments.size == 2) "image/png" else null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    private fun topWallpapers(context: Context) =
        WallpaperService.INSTANCE.get(context).getTopWallpapersBlocking()

    companion object {
        private const val PATH_WALLPAPERS = "wallpapers"
        private const val COLUMN_KEY = "key"
        private const val COLUMN_IS_CURRENT = "is_current"

        /** Identifies a wallpaper outside of the launcher: the same image has the same key. */
        val Wallpaper.historyKey: String
            get() = File(imagePath).name

        /** Tells Wallpaper & style that the list has changed. */
        fun notifyChange(context: Context) {
            val uri =
                Uri.Builder()
                    .scheme("content")
                    .authority("${context.packageName}.wallpaper_history")
                    .appendPath(PATH_WALLPAPERS)
                    .build()
            context.contentResolver.notifyChange(uri, null)
        }
    }
}

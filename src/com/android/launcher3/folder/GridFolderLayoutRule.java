/*
 * Copyright (C) 2025-2026 AxionOS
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

package com.android.launcher3.folder;

/** Many small icons: three by three in a square folder, more along the longer side of others. */
public class GridFolderLayoutRule extends ClippedFolderIconLayoutRule {

    /** Icons along the shorter side, unless the folder is more cells wide than that. */
    private static final int GRID_SIZE = 3;
    /** What the icons along the shorter side take of it together. */
    private static final float ICONS_RATIO = 0.84f;

    private int mColumns = GRID_SIZE;
    private int mRows = GRID_SIZE;
    private int mWidth;
    private int mHeight;

    private static int countAlong(int span, int otherSpan) {
        int shorter = Math.max(1, Math.min(span, otherSpan));
        return Math.max(GRID_SIZE, shorter) * Math.max(1, span) / shorter;
    }

    /** How many places a folder of this many cells has. */
    public static int maxItems(int spanX, int spanY) {
        return countAlong(spanX, spanY) * countAlong(spanY, spanX);
    }

    public void setGrid(int spanX, int spanY, int width, int height) {
        mColumns = countAlong(spanX, spanY);
        mRows = countAlong(spanY, spanX);
        mWidth = width;
        mHeight = height;
    }

    @Override
    public PreviewItemDrawingParams computePreviewItemDrawingParams(int index, int curNumItems,
            PreviewItemDrawingParams params) {
        float width = mWidth > 0 ? mWidth : mAvailableSpace;
        float height = mHeight > 0 ? mHeight : mAvailableSpace;
        float totalScale = scaleForItem(curNumItems, 0);
        float iconSizeScaled = mIconSize * totalScale;
        float spacingX = (width - mColumns * iconSizeScaled) / (mColumns + 1);
        float spacingY = (height - mRows * iconSizeScaled) / (mRows + 1);

        // What has no place of its own goes to the last one
        int place = Math.min(index, mColumns * mRows - 1);
        int row = place / mColumns;
        int col = place % mColumns;

        if (mIsRtl) {
            col = mColumns - 1 - col;
        }

        float transX = spacingX + col * (iconSizeScaled + spacingX);
        float transY = spacingY + row * (iconSizeScaled + spacingY);

        if (params == null) {
            params = new PreviewItemDrawingParams(transX, transY, totalScale);
        } else {
            params.update(transX, transY, totalScale);
        }
        return params;
    }

    @Override
    public PreviewItemDrawingParams computeSpringAnimationItemParams(int index, int numItemsInPage,
            int page, int numFolderColumns, PreviewItemDrawingParams params) {
        int place = page == 0 ? index : mColumns * mRows - 1;
        return computePreviewItemDrawingParams(place, numItemsInPage, params);
    }

    @Override
    public float scaleForItem(int numItems, int page) {
        return ICONS_RATIO / Math.min(mColumns, mRows) * mBaselineIconScale;
    }

    @Override
    public float getIconSize() {
        return mIconSize;
    }
}

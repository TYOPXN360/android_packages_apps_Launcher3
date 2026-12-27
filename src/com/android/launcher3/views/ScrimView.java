/*
 * Copyright (C) 2018 The Android Open Source Project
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
package com.android.launcher3.views;

import static com.android.launcher3.util.SystemUiController.UI_STATE_SCRIM_VIEW;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Px;
import androidx.core.graphics.ColorUtils;

import com.android.launcher3.Insettable;
import com.android.launcher3.R;
import com.android.launcher3.util.SystemUiController;
import com.android.launcher3.util.Themes;

import java.util.ArrayList;

/**
 * Simple scrim which draws a flat color
 */
public class ScrimView extends View implements Insettable {
    /** Up to this luminance white has a contrast of 4.5:1 or more, above it black has. */
    private static final double DARK_LUMINANCE = 0.183;
    /** A scrim fainter than this leaves the system bars to what is behind it. */
    private static final float MIN_ALPHA_FOR_SYSTEM_BARS = 0.1f;
    /** What a wallpaper is taken for: only its hint is known here. */
    private static final int BRIGHT_WALLPAPER = 0xFFE6E6E6;
    private static final int OTHER_WALLPAPER = 0xFF404040;

    private final ArrayList<Runnable> mOpaquenessListeners = new ArrayList<>(1);
    private final int mWallpaperColor;
    private SystemUiController mSystemUiController;
    private ScrimDrawingController mDrawingController;
    private int mBackgroundColor;
    private boolean mIsVisible = true;
    private boolean mLastDispatchedOpaqueness;
    private float mHeaderScale = 1f;

    public ScrimView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mWallpaperColor = Themes.getAttrBoolean(context, R.attr.isWorkspaceDarkText)
                ? BRIGHT_WALLPAPER : OTHER_WALLPAPER;
        setFocusable(false);
    }

    @Override
    public void setInsets(Rect insets) {}

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    @Override
    protected boolean onSetAlpha(int alpha) {
        updateSysUiColors();
        dispatchVisibilityListenersIfNeeded();
        return super.onSetAlpha(alpha);
    }

    @Override
    public void setBackgroundColor(int color) {
        mBackgroundColor = color;
        updateSysUiColors();
        dispatchVisibilityListenersIfNeeded();
        super.setBackgroundColor(color);
    }

    public int getBackgroundColor() {
        return mBackgroundColor;
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        mIsVisible = isVisible;
        dispatchVisibilityListenersIfNeeded();
    }

    public boolean isFullyOpaque() {
        return mIsVisible && getAlpha() == 1 && Color.alpha(mBackgroundColor) == 255;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mDrawingController != null) {
            mDrawingController.drawOnScrimWithScale(canvas, mHeaderScale);
        }
    }

    /** Set scrim header's scale and bottom offset. */
    public void setScrimHeaderScale(float scale) {
        boolean hasChanged = mHeaderScale != scale;
        mHeaderScale = scale;
        if (hasChanged) {
            invalidate();
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateSysUiColors();
    }

    private void updateSysUiColors() {
        final float alpha = getAlpha() * Color.alpha(mBackgroundColor) / 255f;
        if (getVisibility() != VISIBLE || alpha < MIN_ALPHA_FOR_SYSTEM_BARS) {
            getSystemUiController().updateUiState(UI_STATE_SCRIM_VIEW, 0);
            return;
        }
        // The scrim can have any color and opacity, so what counts is how it looks in the end
        int ground = blend(mBackgroundColor, alpha, mWallpaperColor);
        if (mDrawingController != null) {
            final int layer = mDrawingController.getColorBelowStatusBar();
            // It slides in while the scrim fades in
            ground = blend(layer, alpha * Color.alpha(layer) / 255f, ground);
        }
        getSystemUiController().updateUiState(UI_STATE_SCRIM_VIEW,
                ColorUtils.calculateLuminance(ground) > DARK_LUMINANCE);
    }

    private static int blend(int color, float alpha, int ground) {
        return ColorUtils.compositeColors(
                ColorUtils.setAlphaComponent(color, Math.round(alpha * 255)), ground);
    }

    private void dispatchVisibilityListenersIfNeeded() {
        boolean fullyOpaque = isFullyOpaque();
        if (mLastDispatchedOpaqueness == fullyOpaque) {
            return;
        }
        mLastDispatchedOpaqueness = fullyOpaque;
        for (int i = 0; i < mOpaquenessListeners.size(); i++) {
            mOpaquenessListeners.get(i).run();
        }
    }

    private SystemUiController getSystemUiController() {
        if (mSystemUiController == null) {
            mSystemUiController =
                    ActivityContext.lookupContext(getContext()).getSystemUiController();
        }
        return mSystemUiController;
    }

    /**
     * Sets drawing controller. Invalidates ScrimView if drawerController has changed.
     */
    public void setDrawingController(ScrimDrawingController drawingController) {
        if (mDrawingController != drawingController) {
            mDrawingController = drawingController;
            updateSysUiColors();
            invalidate();
        }
    }

    /**
     * Registers a listener to be notified of whether the scrim is occluding other UI elements.
     * @see #isFullyOpaque()
     */
    public void addOpaquenessListener(@NonNull Runnable listener) {
        mOpaquenessListeners.add(listener);
    }

    /**
     * Removes previously registered listener.
     * @see #addOpaquenessListener(Runnable)
     */
    public void removeOpaquenessListener(@NonNull Runnable listener) {
        mOpaquenessListeners.remove(listener);
    }

    /**
     * A Utility interface allowing for other surfaces to draw on ScrimView
     */
    public interface ScrimDrawingController {

        /** The color it draws below the status bar, transparent when it stays clear of it. */
        @ColorInt
        default int getColorBelowStatusBar() {
            return Color.TRANSPARENT;
        }

        /** Draw scrim view on canvas with scale. */
        default void drawOnScrimWithScale(Canvas canvas, float scale) {
            drawOnScrimWithScaleAndBottomOffset(canvas, scale, 0);
        }

        /** Draw scrim view on canvas with bottomOffset. */
        default void drawOnScrimWithBottomOffset(Canvas canvas, @Px int bottomOffsetPx) {
            drawOnScrimWithScaleAndBottomOffset(canvas, 1f, bottomOffsetPx);
        }

        /** Draw scrim view on canvas with scale and bottomOffset. */
        void drawOnScrimWithScaleAndBottomOffset(
                Canvas canvas, float scale, @Px int bottomOffsetPx);
    }
}

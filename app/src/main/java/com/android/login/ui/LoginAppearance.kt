/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.login.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.window.core.layout.WindowSizeClass
import com.android.compose.layout.ContainerConfig
import com.android.compose.layout.ContainerLayout
import com.android.compose.windowsizeclass.AdditionalHeightBreakpoints
import com.android.compose.windowsizeclass.LocalWindowSizeClass
import com.android.internal.graphics.ColorUtils
import com.android.systemui.common.shared.colors.BlurPanelColors

private object LoginContentContainerConstants {
    const val SIZE_PERCENTAGE = 0.72f
    val MIN_LONG_EDGE = 1280.dp
    val MAX_LONG_EDGE = 1440.dp
    val MIN_SHORT_EDGE = 720.dp
    val MAX_SHORT_EDGE = 810.dp
}

/**
 * Determines whether the login screen should be displayed in a containerized UI.
 *
 * This decision is based on the current window size. Containerization is typically enabled for
 * larger screens.
 *
 * @return `ContainerLayout.HORIZONTAL` (or `ContainerLayout.VERTICAL`) if the UI should be
 *   containerized horizontally (or vertically), or `null` if the UI should not be containerized.
 */
@Composable
fun calculateContainerLayout(): ContainerLayout? {
    val windowSizeClass = LocalWindowSizeClass.current
    return when {
        windowSizeClass.isAtLeastBreakpoint(
            WindowSizeClass.WIDTH_DP_EXTRA_LARGE_LOWER_BOUND,
            WindowSizeClass.HEIGHT_DP_EXPANDED_LOWER_BOUND,
        ) -> ContainerLayout.HORIZONTAL
        windowSizeClass.isAtLeastBreakpoint(
            WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
            AdditionalHeightBreakpoints.HEIGHT_DP_EXTRA_LARGE_LOWER_BOUND,
        ) -> ContainerLayout.VERTICAL
        else -> null
    }
}

/**
 * Provides the configuration parameters for the container UI.
 *
 * This function retrieves size constraints (percentage, min, max) to define how the container
 * should be dimensioned.
 *
 * @return A [ContainerConfig] object with the defined size parameters.
 */
fun contentContainerConfig(): ContainerConfig {
    with(LoginContentContainerConstants) {
        return ContainerConfig(
            SIZE_PERCENTAGE,
            MIN_LONG_EDGE,
            MIN_SHORT_EDGE,
            MAX_LONG_EDGE,
            MAX_SHORT_EDGE,
        )
    }
}

/**
 * Adjusts the status bar appearance (light/dark icons) to contrast with the background.
 *
 * Current implementation is a temporary solution until proper detection of status bar background
 * area color is implemented.
 *
 * This Composable effect monitors [isContainerized] and the system theme [isDarkTheme]. When
 * containerized, the status bar icons are set to be light (dark theme appearance) to be visible
 * over potential wallpaper backgrounds. Otherwise, the status bar appearance follows the system's
 * theme.
 *
 * @param isContainerized Whether the UI is currently in a containerized mode.
 * @param isDarkTheme Whether the system is currently in dark theme. Defaults to
 *   [isSystemInDarkTheme()].
 *
 * TODO(b/448819204): Remove this function once b/365120736 is implemented.
 */
@Composable
fun AdaptStatusBarThemeToBackground(
    isContainerized: Boolean,
    isDarkTheme: Boolean = isSystemInDarkTheme(),
) {
    val shouldStatusBarUseDarkTheme = shouldStatusBarUseDarkTheme(isContainerized, isDarkTheme)
    val view = LocalView.current
    // Ensure that the status bar color is consistent with the theme on any recomposition.
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                !shouldStatusBarUseDarkTheme
        }
    }
}

private fun shouldStatusBarUseDarkTheme(isContainerized: Boolean, isDarkTheme: Boolean) =
    if (isContainerized) {
        true
    } else {
        isDarkTheme
    }

/**
 * [calculateScrimColor] calculates the color of the scrim layer which is used as background on top
 * of the blurred wallpaper. The color calculation simulates the effect of having 3 different
 * semi-transparent layers in themed colors stacked on top of each other similar to how it's done in
 * [com.android.systemui.shade.ui.ShadeColors].
 *
 * If blur is not supported, it uses the fallback shade panel color.
 */
@Composable
fun calculateScrimColor(isBlurSupported: Boolean): Color {
    val context = LocalContext.current
    if (isBlurSupported) {
        val shadePanelScrim = context.getColor(com.android.internal.R.color.shade_panel_scrim)
        val finalColor =
            ColorUtils.compositeColors(BlurPanelColors.panelColor(context, true), shadePanelScrim)
        return Color(finalColor)
    } else {
        return Color(BlurPanelColors.panelColor(context, false))
    }
}

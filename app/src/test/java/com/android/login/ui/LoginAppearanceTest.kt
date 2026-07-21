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

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.core.layout.WindowSizeClass
import com.android.compose.layout.ContainerLayout
import com.android.compose.windowsizeclass.AdditionalHeightBreakpoints
import com.android.compose.windowsizeclass.LocalWindowSizeClass
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginAppearanceTest {

    @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun calculateContainerLayoutWithContext(
        windowSizeClass: WindowSizeClass
    ): ContainerLayout? {
        var result: ContainerLayout? = null
        composeTestRule.setContent {
            CompositionLocalProvider(LocalWindowSizeClass provides windowSizeClass) {
                result = calculateContainerLayout()
            }
        }
        composeTestRule.waitForIdle()
        return result
    }

    @Test
    fun calculateContainerLayout_largeWidthMediumHeight_returnsNull() {
        val laptopScreenSize =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND,
                WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
            )
        assertThat(calculateContainerLayoutWithContext(laptopScreenSize)).isNull()
    }

    @Test
    fun calculateContainerLayout_extraLargeWidthExpandedHeight_returnsHorizontal() {
        val externalScreenSize =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_EXTRA_LARGE_LOWER_BOUND,
                WindowSizeClass.HEIGHT_DP_EXPANDED_LOWER_BOUND,
            )
        assertThat(calculateContainerLayoutWithContext(externalScreenSize))
            .isEqualTo(ContainerLayout.HORIZONTAL)
    }

    @Test
    fun calculateContainerLayout_expandedWidthExtraLargeHeight_returnsVertical() {
        val verticalScreenSize =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
                AdditionalHeightBreakpoints.HEIGHT_DP_EXTRA_LARGE_LOWER_BOUND,
            )
        assertThat(calculateContainerLayoutWithContext(verticalScreenSize))
            .isEqualTo(ContainerLayout.VERTICAL)
    }

    @Test
    fun calculateContainerLayout_bothDimensionsExtraLarge_returnsHorizontal() {
        val bothExtraLargeScreenSize =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_EXTRA_LARGE_LOWER_BOUND,
                AdditionalHeightBreakpoints.HEIGHT_DP_EXTRA_LARGE_LOWER_BOUND,
            )
        assertThat(calculateContainerLayoutWithContext(bothExtraLargeScreenSize))
            .isEqualTo(ContainerLayout.HORIZONTAL)
    }

    @Test
    fun calculateContainerLayout_extraLargeWidthMediumHeight_returnsNull() {
        val lowHeightScreenSize =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_EXTRA_LARGE_LOWER_BOUND,
                WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND - 1,
            )
        assertThat(calculateContainerLayoutWithContext(lowHeightScreenSize)).isNull()
    }

    @Test
    fun calculateContainerLayout_expandedWidthMediumHeight_returnsNull() {
        val tabletLandscapeScreenSize =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
                WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
            )
        assertThat(calculateContainerLayoutWithContext(tabletLandscapeScreenSize)).isNull()
    }

    private fun assertStatusBarAppearanceIsLight(isLight: Boolean) {
        composeTestRule.activityRule.scenario.onActivity { activity ->
            val window = activity.window
            val view = window.decorView
            val insetsController = WindowCompat.getInsetsController(window, view)
            assertThat(insetsController.isAppearanceLightStatusBars).isEqualTo(isLight)
        }
    }

    private fun resetStatusBarAppearanceIsLight(isLight: Boolean) {
        composeTestRule.activityRule.scenario.onActivity { activity ->
            val window = activity.window
            val view = window.decorView
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = isLight
        }
    }

    @Test
    fun adaptStatusBarTheme_containerizedAndDarkTheme_appearanceIsDark() {
        composeTestRule.setContent {
            AdaptStatusBarThemeToBackground(isContainerized = true, isDarkTheme = true)
        }
        composeTestRule.waitForIdle()

        assertStatusBarAppearanceIsLight(false)
    }

    @Test
    fun adaptStatusBarTheme_containerizedAndLightTheme_appearanceIsDark() {
        composeTestRule.setContent {
            AdaptStatusBarThemeToBackground(isContainerized = true, isDarkTheme = false)
        }
        composeTestRule.waitForIdle()

        assertStatusBarAppearanceIsLight(false)
    }

    @Test
    fun adaptStatusBarTheme_notContainerizedAndDarkTheme_appearanceIsDark() {
        composeTestRule.setContent {
            AdaptStatusBarThemeToBackground(isContainerized = false, isDarkTheme = true)
        }
        composeTestRule.waitForIdle()

        assertStatusBarAppearanceIsLight(false)
    }

    @Test
    fun adaptStatusBarTheme_notContainerizedAndLightTheme_appearanceIsLight() {
        composeTestRule.setContent {
            AdaptStatusBarThemeToBackground(isContainerized = false, isDarkTheme = false)
        }
        composeTestRule.waitForIdle()

        assertStatusBarAppearanceIsLight(true)
    }

    @Test
    fun adaptStatusBarTheme_reappliesAppearance() {
        // Both screen sizes defined here should lead to a containerized layout
        val containerizedScreenSize1 =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND,
                WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
            )
        val containerizedScreenSize2 =
            WindowSizeClass(
                WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
                AdditionalHeightBreakpoints.HEIGHT_DP_EXTRA_LARGE_LOWER_BOUND,
            )
        var windowSizeClass by mutableStateOf(containerizedScreenSize1)

        // GIVEN that the status bar appearance has been applied once
        composeTestRule.setContent {
            CompositionLocalProvider(LocalWindowSizeClass provides windowSizeClass) {
                val isContainerized = calculateContainerLayout() != null
                AdaptStatusBarThemeToBackground(
                    isContainerized = isContainerized,
                    isDarkTheme = true,
                )
            }
        }
        composeTestRule.waitForIdle()
        assertStatusBarAppearanceIsLight(false)

        // AND that the status bar appearance has been subsequently reset externally
        resetStatusBarAppearanceIsLight(true)
        assertStatusBarAppearanceIsLight(true)

        // WHEN recomposition is triggered (e.g. by a window class change)
        windowSizeClass = containerizedScreenSize2
        composeTestRule.waitForIdle()

        // THEN expect that the status bar appearance is re-applied.
        assertStatusBarAppearanceIsLight(false)
    }

    @Test
    fun calculateScrimColor_blurSupported_returnsSemiTransparentColor() {
        var calculatedColor = Color.Transparent
        composeTestRule.setContent { calculatedColor = calculateScrimColor(isBlurSupported = true) }
        composeTestRule.waitForIdle()

        // Should be semi-transparent when blur is supported.
        assertThat(calculatedColor.alpha).isLessThan(1f)
    }

    @Test
    fun calculateScrimColor_blurNotSupported_returnsOpaqueColor() {
        var calculatedColor = Color.Transparent
        composeTestRule.setContent {
            calculatedColor = calculateScrimColor(isBlurSupported = false)
        }
        composeTestRule.waitForIdle()

        // Should be fully opaque when blur is not supported.
        assertThat(calculatedColor.alpha).isEqualTo(1f)
    }
}

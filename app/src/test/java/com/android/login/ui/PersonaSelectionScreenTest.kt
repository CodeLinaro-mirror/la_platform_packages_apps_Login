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

import android.content.Context
import android.content.ContextWrapper
import android.view.Display
import android.view.Display.DEFAULT_DISPLAY
import android.view.DisplayAdjustments
import android.view.DisplayInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.login.testutils.ui.BasePersonaSelectionScreenTest
import com.android.login.testutils.ui.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.runner.RunWith

/** Test suite for the [PersonaSelectionScreen]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class PersonaSelectionScreenTest : BasePersonaSelectionScreenTest() {

    override val appContext: Context = ApplicationProvider.getApplicationContext()

    @get:Rule override val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val mainDispatcherRule = MainDispatcherRule(testDispatcher)

    override fun setupPersonaSelectionScreen() {
        val contextWithDisplay =
            object : ContextWrapper(appContext) {
                override fun getDisplay(): Display {
                    return Display(null, DEFAULT_DISPLAY, DisplayInfo(), DisplayAdjustments())
                }
            }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalContext provides contextWithDisplay) {
                PersonaSelectionScreen(
                    viewModel = viewModel,
                    accessibilityViewModel = accessibilityViewModel,
                )
            }
        }
    }
}

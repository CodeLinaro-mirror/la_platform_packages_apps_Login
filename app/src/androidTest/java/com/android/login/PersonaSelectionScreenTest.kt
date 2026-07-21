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

package com.android.login

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.compose.theme.PlatformTheme
import com.android.login.testutils.ui.BasePersonaSelectionScreenTest
import com.android.login.ui.PersonaSelectionScreen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.runner.RunWith

/** On-device test suite for the [PersonaSelectionScreen]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class PersonaSelectionScreenTest : BasePersonaSelectionScreenTest() {

    override val appContext = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule override val composeTestRule = createEmptyComposeRule()

    override fun setupPersonaSelectionScreen() {
        ActivityScenario.launch(LoginLauncherActivity::class.java).onActivity { activity ->
            activity.setContent {
                PlatformTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
                        PersonaSelectionScreen(
                            viewModel = viewModel,
                            accessibilityViewModel = accessibilityViewModel,
                        )
                    }
                }
            }
        }
    }
}

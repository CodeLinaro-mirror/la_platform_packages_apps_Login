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

package com.android.login.ui.views

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import com.android.login.domain.PersonaSelectionScreenInteractor
import com.android.login.testutils.data.FakeUserRepository
import com.android.login.ui.viewmodel.ClickDebouncer
import com.android.login.ui.viewmodel.ClickableIdentifier
import com.android.login.ui.viewmodel.PersonaPodViewModel
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import platform.test.runner.parameterized.ParameterizedAndroidJunit4
import platform.test.runner.parameterized.Parameters

@RunWith(ParameterizedAndroidJunit4::class)
@ExperimentalCoroutinesApi
class PersonaPodSelectorTest(private val personaPodSize: PersonaPodSize) {
    companion object {
        @Parameters(name = "{0}")
        @JvmStatic
        fun getSizes(): List<PersonaPodSize> = listOf(PersonaPodSize.LARGE, PersonaPodSize.SMALL)
    }

    @get:Rule val composeTestRule = createComposeRule()

    private val userRepository = FakeUserRepository()
    private var testDispatcher = UnconfinedTestDispatcher()
    private var testScope = TestScope(testDispatcher)
    private val personaSelectionScreenInteractor =
        PersonaSelectionScreenInteractor(userRepository, testScope.backgroundScope)
    private val clickDebouncer = ClickDebouncer<ClickableIdentifier>(TimeSource.Monotonic)

    @Test
    fun preferredSizeOfPersonaPod_matchesPersonaPodSize() {
        val testTag = "personaPod"

        composeTestRule.setContent {
            PersonaPod(
                viewModel =
                    PersonaPodViewModel(
                        userId = 10,
                        name = "test",
                        personaSelectionScreenInteractor = personaSelectionScreenInteractor,
                        clickDebouncer = clickDebouncer,
                        onPersonaSelected = {},
                    ),
                personaPodSize,
                Modifier.testTag(testTag),
            )
        }

        val calculatedSize = preferredSizeOfPersonaPod(personaPodSize)

        composeTestRule.onNode(hasTestTag(testTag)).assertWidthIsEqualTo(calculatedSize.width)
        composeTestRule.onNode(hasTestTag(testTag)).assertHeightIsEqualTo(calculatedSize.height)
    }
}

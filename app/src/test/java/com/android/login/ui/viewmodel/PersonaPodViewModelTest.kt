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

package com.android.login.ui.viewmodel

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.login.domain.PersonaSelectionScreenInteractor
import com.android.login.testutils.data.FakeUserRepository
import com.google.common.truth.Truth.assertThat
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/** Test suite for [PersonaPodViewModel]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class PersonaPodViewModelTest {
    private val userRepository = FakeUserRepository()
    private var testDispatcher = UnconfinedTestDispatcher()
    private var testScope = TestScope(testDispatcher)
    private val personaSelectionScreenInteractor =
        PersonaSelectionScreenInteractor(userRepository, testScope.backgroundScope)
    private val clickDebouncer = ClickDebouncer<ClickableIdentifier>(TimeSource.Monotonic)
    private var selectedUserId: Int? = null
    private val viewModel =
        PersonaPodViewModel(
            userId = USER_ID,
            name = USER_NAME,
            personaSelectionScreenInteractor = personaSelectionScreenInteractor,
            clickDebouncer = clickDebouncer,
            onPersonaSelected = { selectedUserId = it },
        )

    @Test
    fun selectPersona_callsCallbackWithUserId() = testScope.runTest {
        assertThat(selectedUserId).isNull()
        viewModel.selectPersona()
        assertThat(selectedUserId).isEqualTo(USER_ID)
    }

    companion object {
        const val USER_NAME = "John Doe"
        const val USER_ID = 12
    }
}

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

import android.content.pm.UserInfo
import android.os.UserManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.login.domain.PersonaSelectionScreenInteractor
import com.android.login.testutils.collectLastValue
import com.android.login.testutils.data.FakeUserRepository
import com.google.common.truth.Correspondence
import com.google.common.truth.Truth.assertThat
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/** Test suite for [PersonaPodSelectorViewModel]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class PersonaPodSelectorViewModelTest {
    private val userRepository = FakeUserRepository()
    private var testDispatcher = UnconfinedTestDispatcher()
    private var testScope = TestScope(testDispatcher)
    private val personaSelectionScreenInteractor =
        PersonaSelectionScreenInteractor(userRepository, testScope.backgroundScope)
    private val clickDebouncer = ClickDebouncer<ClickableIdentifier>(TimeSource.Monotonic)
    private val viewModel =
        PersonaPodSelectorViewModel(
            personaSelectionScreenInteractor,
            testScope.backgroundScope,
            clickDebouncer,
            onPersonaSelected = {},
        )

    companion object {
        val equalsByName: Correspondence<PersonaPodViewModel, PersonaPodViewModel> =
            Correspondence.from({ one, another -> one!!.name == another!!.name }, "are the same")
    }

    fun makePersonaViewModel(id: Int, name: String) =
        PersonaPodViewModel(
            userId = id,
            name = name,
            personaSelectionScreenInteractor = personaSelectionScreenInteractor,
            clickDebouncer = clickDebouncer,
            onPersonaSelected = {},
        )

    @Test
    fun personaList_emptyUserInfoList_propagatesEmptyPersonaList() = testScope.runTest {
        val personae by collectLastValue(viewModel.personae)
        userRepository.setUsers(emptyList())
        assertThat(personae).isEmpty()
    }

    @Test
    fun personaList_oneUser_propagatesOnePersona() = testScope.runTest {
        val personae by collectLastValue(viewModel.personae)
        userRepository.setUsers(listOf(UserInfo(12, "Twelfth User", UserInfo.FLAG_FULL)))

        assertThat(personae)
            .comparingElementsUsing(equalsByName)
            .containsExactly(makePersonaViewModel(12, "Twelfth User"))
    }

    @Test
    fun personaList_twoUsers_propagatesTwoPersonae() = testScope.runTest {
        val personae by collectLastValue(viewModel.personae)
        userRepository.setUsers(
            listOf(
                UserInfo(14, "Fourteenth User", UserInfo.FLAG_FULL),
                UserInfo(15, "Fifteenth User", UserInfo.FLAG_FULL),
            )
        )

        assertThat(personae)
            .comparingElementsUsing(equalsByName)
            .containsExactly(
                makePersonaViewModel(14, "Fourteenth User"),
                makePersonaViewModel(15, "Fifteenth User"),
            )
    }

    // TODO(b/462479477): Move this test to UserRepositoryTest.
    @Test
    fun personaList_headlessSystemUser_doesNotPropagate() = testScope.runTest {
        val personae by collectLastValue(viewModel.personae)
        userRepository.setUsers(
            listOf(
                UserInfo(
                    0,
                    "Headless System User",
                    null,
                    UserInfo.FLAG_SYSTEM,
                    UserManager.USER_TYPE_SYSTEM_HEADLESS,
                ),
                UserInfo(
                    10,
                    "Human User",
                    null,
                    UserInfo.FLAG_FULL,
                    UserManager.USER_TYPE_FULL_SECONDARY,
                ),
            )
        )

        assertThat(personae)
            .comparingElementsUsing(equalsByName)
            .containsExactly(makePersonaViewModel(10, "Human User"))
    }

    // TODO(b/462479477): Move this test to UserRepositoryTest.
    @Test
    fun personaList_profile_doesNotPropagate() = testScope.runTest {
        val personae by collectLastValue(viewModel.personae)
        userRepository.setUsers(
            listOf(
                UserInfo(
                    20,
                    "Work Profile",
                    null,
                    UserInfo.FLAG_PROFILE,
                    UserManager.USER_TYPE_PROFILE_MANAGED,
                ),
                UserInfo(
                    10,
                    "Human User",
                    null,
                    UserInfo.FLAG_FULL,
                    UserManager.USER_TYPE_FULL_SECONDARY,
                ),
            )
        )

        assertThat(personae)
            .comparingElementsUsing(equalsByName)
            .containsExactly(makePersonaViewModel(10, "Human User"))
    }
}

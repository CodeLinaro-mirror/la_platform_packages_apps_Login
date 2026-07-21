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

import android.content.Context
import android.content.pm.UserInfo
import android.platform.test.annotations.EnableFlags
import android.platform.test.flag.junit.SetFlagsRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.login.domain.PersonaSelectionScreenInteractor
import com.android.login.testutils.collectLastValue
import com.android.login.testutils.collectValues
import com.android.login.testutils.data.FakeUserRepository
import com.android.login.testutils.ui.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlin.time.TestTimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Test suite for [PersonaSelectionScreenViewModel]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class PersonaSelectionScreenViewModelTest {
    private companion object {
        // The total duration for the loading state with animations:
        // 100ms (exit animation) + 200ms (enter animation) + 1000ms (minimum loading duration)
        val LOADING_DURATION_MS = 1300L
    }

    private val appContext: Context = ApplicationProvider.getApplicationContext()
    private val userRepository = FakeUserRepository()
    private var testDispatcher = UnconfinedTestDispatcher()
    private var testScope = TestScope(testDispatcher)
    private val personaSelectionScreenInteractor =
        PersonaSelectionScreenInteractor(userRepository, testScope.backgroundScope)
    private val timeSource = TestTimeSource()

    protected lateinit var clickDebouncer: ClickDebouncer<ClickableIdentifier>
    private lateinit var viewModel: PersonaSelectionScreenViewModel

    @get:Rule val setFlagsRule = SetFlagsRule()
    @get:Rule val mainDispatcherRule = MainDispatcherRule(testDispatcher)

    @Before
    fun setUp() {
        clickDebouncer = ClickDebouncer(timeSource)
        viewModel =
            PersonaSelectionScreenViewModel(
                appContext,
                personaSelectionScreenInteractor,
                timeSource,
                clickDebouncer,
            )
    }

    @Test
    fun createAndLoginToNewPersona_incrementsUserCount() = testScope.runTest {
        val users: List<UserInfo>? by collectLastValue(userRepository.getLoginScreenUsers())
        val previousUserCount: Int = checkNotNull(users).size
        viewModel.createAndLoginToNewPersona()
        advanceUntilIdle()
        val newUserCount: Int = checkNotNull(users).size
        assertThat(newUserCount).isEqualTo(previousUserCount + 1)
    }

    @Test
    fun createAndLoginToNewPersona_logsIntoNewUser() = testScope.runTest {
        val previousUser: UserInfo = userRepository.currentUser
        viewModel.createAndLoginToNewPersona()
        advanceUntilIdle()
        val newUser: UserInfo = userRepository.currentUser
        assertThat(newUser.userHandle).isNotEqualTo(previousUser.userHandle)
    }

    @Test
    fun isPersonaAdditionAllowed_returnsFalseIfUserLimitReached() = testScope.runTest {
        userRepository.markUserLimitReached()
        val isPersonaAdditionAllowed by collectLastValue(viewModel.isPersonaAdditionAllowed)
        assertThat(isPersonaAdditionAllowed).isFalse()
    }

    @Test
    fun isPersonaAdditionAllowed_returnsFalseIfUserAdditionRestrictionPresent() =
        testScope.runTest {
            userRepository.restrictUserAddition()
            val isPersonaAdditionAllowed by collectLastValue(viewModel.isPersonaAdditionAllowed)
            assertThat(isPersonaAdditionAllowed).isFalse()
        }

    @Test
    fun startGuestSession_doesNotIncrementLoginScreenUsersCount() = testScope.runTest {
        val users: List<UserInfo>? by collectLastValue(userRepository.getLoginScreenUsers())
        val previousUserCount: Int = checkNotNull(users).size
        viewModel.startNewGuestSession()
        advanceUntilIdle()
        val newUserCount: Int = checkNotNull(users).size
        assertThat(newUserCount).isEqualTo(previousUserCount)
    }

    @Test
    fun startGuestSession_logsIntoNewGuestUser() = testScope.runTest {
        val previousUser: UserInfo = userRepository.currentUser
        viewModel.startNewGuestSession()
        advanceUntilIdle()
        assertThat(userRepository.currentUser.userHandle).isNotEqualTo(previousUser.userHandle)
        assertThat(userRepository.currentUser.isGuest).isTrue()
    }

    @Test
    fun isGuestAdditionAllowed_returnsFalseIfUserAdditionRestrictionPresent() = testScope.runTest {
        userRepository.restrictUserAddition()
        val isGuestAdditionAllowed by collectLastValue(viewModel.isGuestAdditionAllowed)
        assertThat(isGuestAdditionAllowed).isFalse()
    }

    @Test
    @EnableFlags(android.os.Flags.FLAG_DISALLOW_ADD_GUEST)
    fun isGuestAdditionAllowed_returnsFalseIfGuestAdditionRestrictionPresent() = testScope.runTest {
        userRepository.restrictGuestAddition()
        val isGuestAdditionAllowed by collectLastValue(viewModel.isGuestAdditionAllowed)
        assertThat(isGuestAdditionAllowed).isFalse()
    }

    @Test
    fun isGuestAdditionAllowed_returnsFalseIfGuestLimitReached() = testScope.runTest {
        userRepository.markGuestLimitReached()
        val isGuestAdditionAllowed by collectLastValue(viewModel.isGuestAdditionAllowed)
        assertThat(isGuestAdditionAllowed).isFalse()
    }

    @Test
    fun createAndLoginToNewPersona_showsExitingAndLoadingStates() = testScope.runTest {
        val uiStates by collectValues(viewModel.uiState)
        assertThat(uiStates).isEqualTo(listOf(UiState.PERSONA_SELECTION))

        viewModel.createAndLoginToNewPersona()

        // Immediately, we should be in LOADING state
        assertThat(viewModel.uiState.value).isEqualTo(UiState.LOADING)

        // Advance past the loading duration
        testDispatcher.scheduler.advanceTimeBy(LOADING_DURATION_MS)
        testDispatcher.scheduler.runCurrent()
        assertThat(viewModel.uiState.value).isEqualTo(UiState.HIDDEN)

        // Advance past the remaining switching delay
        advanceUntilIdle()

        assertThat(uiStates)
            .isEqualTo(listOf(UiState.PERSONA_SELECTION, UiState.LOADING, UiState.HIDDEN))
    }

    @Test
    fun startGuestSession_showsExitingAndLoadingStates() = testScope.runTest {
        val uiStates by collectValues(viewModel.uiState)
        assertThat(uiStates).isEqualTo(listOf(UiState.PERSONA_SELECTION))

        viewModel.startNewGuestSession()

        assertThat(viewModel.uiState.value).isEqualTo(UiState.LOADING)

        testDispatcher.scheduler.advanceTimeBy(LOADING_DURATION_MS)
        testDispatcher.scheduler.runCurrent()
        assertThat(viewModel.uiState.value).isEqualTo(UiState.HIDDEN)

        advanceUntilIdle()
        assertThat(uiStates)
            .isEqualTo(listOf(UiState.PERSONA_SELECTION, UiState.LOADING, UiState.HIDDEN))
    }

    @Test
    fun loginAsExistingPersona_showsExitingState() = testScope.runTest {
        val userId = 12
        userRepository.setUsers(listOf(UserInfo(userId, "User $userId", UserInfo.FLAG_FULL)))
        assertThat(viewModel.uiState.value).isEqualTo(UiState.PERSONA_SELECTION)

        viewModel.loginAsExistingPersona(userId)

        assertThat(viewModel.uiState.value).isEqualTo(UiState.HIDDEN)
    }
}

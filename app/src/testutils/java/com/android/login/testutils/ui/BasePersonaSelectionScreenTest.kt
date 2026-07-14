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

package com.android.login.testutils.ui

import android.content.Context
import android.content.pm.UserInfo
import android.os.UserHandle
import android.os.UserManager
import android.platform.test.annotations.EnableFlags
import android.platform.test.flag.junit.SetFlagsRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.android.login.domain.PersonaSelectionScreenInteractor
import com.android.login.res.R
import com.android.login.testutils.data.FakeUserRepository
import com.android.login.testutils.domain.FakeAccessibilityInteractor
import com.android.login.ui.viewmodel.AccessibilityViewModel
import com.android.login.ui.viewmodel.ClickDebouncer
import com.android.login.ui.viewmodel.ClickableIdentifier
import com.android.login.ui.viewmodel.PersonaSelectionScreenViewModel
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

/** Base test suite for the PersonaSelectionScreenTest (used in LoginRoboTests and LoginUiTests). */
@ExperimentalCoroutinesApi
abstract class BasePersonaSelectionScreenTest {
    companion object {
        /** Timeout for waiting for asynchronous operations in UI tests to avoid flakiness. */
        const val WAIT_TIMEOUT_MS = 5000L

        const val FULL_USER_NAME = "Human User"
        const val FULL_USER_ID = 10

        const val SECOND_FULL_USER_NAME = "Human User 2"
        const val SECOND_FULL_USER_ID = 11

        const val WORK_PROFILE_NAME = "Work Profile"
        const val WORK_PROFILE_ID = 20

        const val SYSTEM_USER_NAME = "Headless System User"
        const val SYSTEM_USER_ID = 0

        const val REMOVED_GUEST_USER_NAME = "User for Previous Guest Session"
        const val REMOVED_GUEST_USER_ID = 30

        const val NEW_GUEST_USER_NAME = "New guest user"
        const val NEW_GUEST_USER_ID = 40

        const val EPHEMERAL_FLAGS = UserInfo.FLAG_EPHEMERAL or UserInfo.FLAG_FULL

        val WORK_USER =
            UserInfo(
                WORK_PROFILE_ID,
                WORK_PROFILE_NAME,
                null,
                UserInfo.FLAG_PROFILE,
                UserManager.USER_TYPE_PROFILE_MANAGED,
            )
        val FULL_USER =
            UserInfo(
                FULL_USER_ID,
                FULL_USER_NAME,
                null,
                UserInfo.FLAG_FULL,
                UserManager.USER_TYPE_FULL_SECONDARY,
            )
        val SECOND_FULL_USER =
            UserInfo(
                SECOND_FULL_USER_ID,
                SECOND_FULL_USER_NAME,
                null,
                UserInfo.FLAG_FULL,
                UserManager.USER_TYPE_FULL_SECONDARY,
            )
        val SYSTEM_USER =
            UserInfo(
                SYSTEM_USER_ID,
                SYSTEM_USER_NAME,
                null,
                UserInfo.FLAG_SYSTEM,
                UserManager.USER_TYPE_SYSTEM_HEADLESS,
            )
        // Newly created guest users should not be shown on the login screen when switching
        // to the session.
        val GUEST_USER =
            UserInfo(
                NEW_GUEST_USER_ID,
                NEW_GUEST_USER_NAME,
                null,
                EPHEMERAL_FLAGS,
                UserManager.USER_TYPE_FULL_GUEST,
            )
        // At the moment, ephemeral users are not immediately removed upon logout, they
        // are marked with FLAG_DISABLED and are scheduled to be cleaned up upon next
        // boot. However, UserManager.getAliveUsers() would still list them.
        val REMOVED_GUEST_USER =
            UserInfo(
                REMOVED_GUEST_USER_ID,
                REMOVED_GUEST_USER_NAME,
                null,
                EPHEMERAL_FLAGS or UserInfo.FLAG_DISABLED,
                UserManager.USER_TYPE_FULL_GUEST,
            )
    }

    protected abstract val appContext: Context
    public abstract val composeTestRule: ComposeTestRule

    protected val userRepository = FakeUserRepository()
    protected val testDispatcher = UnconfinedTestDispatcher()
    protected val testScope = TestScope(testDispatcher)
    protected val personaSelectionScreenInteractor =
        PersonaSelectionScreenInteractor(userRepository, testScope.backgroundScope)
    protected val timeSource = TestTimeSource()
    protected val fakeAccessibilityInteractor = FakeAccessibilityInteractor()
    protected val accessibilityViewModel = AccessibilityViewModel(fakeAccessibilityInteractor)
    protected lateinit var viewModel: PersonaSelectionScreenViewModel
    protected lateinit var clickDebouncer: ClickDebouncer<ClickableIdentifier>

    @get:Rule val setFlagsRule = SetFlagsRule()

    protected fun withUsers(vararg usersInfos: UserInfo) {
        userRepository.setUsers(usersInfos.asList())
    }

    abstract fun setupPersonaSelectionScreen()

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
        withUsers(SYSTEM_USER, FULL_USER)
        setupPersonaSelectionScreen()
    }

    @Test
    fun personaSelectionScreen_fullUser_IsShown() {
        composeTestRule
            .onNodeWithText(FULL_USER_NAME)
            .assertExists("Could not find persona of human user")
    }

    @Test
    fun personaSelectionScreen_headlessSystemUser_isNotShown() {
        composeTestRule
            .onAllNodesWithContentDescription(
                appContext.getString(R.string.persona_content_description)
            )
            .assertCountEquals(1)
    }

    @Test
    fun personaSelectionScreen_workProfileUser_isNotShown() {
        withUsers(SYSTEM_USER, FULL_USER, WORK_USER)
        composeTestRule
            .onAllNodesWithContentDescription(
                appContext.getString(R.string.persona_content_description)
            )
            .assertCountEquals(1)
    }

    @Test
    fun personaSelectionScreen_guestUsers_areNotShown() {
        withUsers(SYSTEM_USER, FULL_USER, GUEST_USER, REMOVED_GUEST_USER)
        composeTestRule
            .onAllNodesWithContentDescription(
                appContext.getString(R.string.persona_content_description)
            )
            .assertCountEquals(1)
    }

    @Test
    fun personaSelectionScreen_personaButton_handlesClicks() = testScope.runTest {
        composeTestRule.onNodeWithText(FULL_USER_NAME).performClick()
        composeTestRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MS) {
            userRepository.currentUser.userHandle.identifier == FULL_USER_ID
        }
        assertThat(userRepository.currentUser.userHandle.identifier).isEqualTo(FULL_USER_ID)
    }

    @Test
    fun personaSelectionScreen_personaButton_debouncesClicks() = testScope.runTest {
        withUsers(SYSTEM_USER, FULL_USER, SECOND_FULL_USER)
        composeTestRule.onNodeWithText(FULL_USER_NAME).performClick()
        composeTestRule.onNodeWithText(SECOND_FULL_USER_NAME).performClick() // Ignored
        composeTestRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MS) {
            userRepository.currentUser.userHandle.identifier == FULL_USER_ID
        }
        assertThat(userRepository.currentUser.userHandle.identifier).isEqualTo(FULL_USER_ID)
    }

    @Test
    fun personaSelectionScreen_addPersonaButton_isShown() {
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.add_persona_button_label))
            .assertExists("Could not find add persona button")
    }

    @Test
    fun personaSelectionScreen_addPersonaButton_createsANewUser() = testScope.runTest {
        val previousUser: UserHandle = userRepository.currentUser.userHandle
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.add_persona_button_label))
            .performClick()
        advanceUntilIdle()
        composeTestRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MS) {
            userRepository.currentUser.userHandle != previousUser
        }
        val newUser: UserHandle = userRepository.currentUser.userHandle
        assertThat(newUser).isNotEqualTo(previousUser)
    }

    @Test
    fun personaSelectionScreen_addPersonaButton_isDisabledIfUserLimitReached() {
        userRepository.markUserLimitReached()
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.add_persona_button_label))
            .assertIsNotEnabled()
    }

    @Test
    fun personaSelectionScreen_addPersonaButton_isDisabledIfUserAdditionIsRestricted() {
        userRepository.restrictUserAddition()
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.add_persona_button_label))
            .assertIsNotEnabled()
    }

    @Test
    fun personaSelectionScreen_guestSessionButton_isShown() {
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.start_guest_session_button_label))
            .assertExists("Could not find start guest session button")
    }

    @Test
    fun personaSelectionScreen_guestSessionButton_isDisabledIfUserAdditionIsRestricted() {
        userRepository.restrictUserAddition()
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.start_guest_session_button_label))
            .assertIsNotEnabled()
    }

    @Test
    @EnableFlags(android.os.Flags.FLAG_DISALLOW_ADD_GUEST)
    fun personaSelectionScreen_guestSessionButton_isDisabledIfGuestAdditionIsRestricted() {
        userRepository.restrictGuestAddition()
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.start_guest_session_button_label))
            .assertIsNotEnabled()
    }

    @Test
    fun personaSelectionScreen_guestSessionButton_isDisabledIfPreviousGuestIsNotCleanedUpYet() {
        userRepository.markGuestLimitReached()
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.start_guest_session_button_label))
            .assertIsNotEnabled()
    }

    @Test
    fun personaSelectionScreen_guestSessionButton_isEnabledAfterAutomaticCleanupOfOldGuestSession() {
        withUsers(SYSTEM_USER, FULL_USER, GUEST_USER)
        composeTestRule
            .onNodeWithText(appContext.getString(R.string.start_guest_session_button_label))
            .assertIsNotEnabled()

        // Switching back to system user triggers the cleanup of the guest user.
        userRepository.switchToUser(UserHandle.of(NEW_GUEST_USER_ID))
        userRepository.switchToUser(UserHandle.of(SYSTEM_USER_ID))

        composeTestRule
            .onNodeWithText(appContext.getString(R.string.start_guest_session_button_label))
            .assertIsEnabled()
    }

    @Test
    fun personaSelectionScreen_accessibilityButton_isShown() {
        composeTestRule.apply { onAccessibilityButton().assertIsDisplayed().assertIsEnabled() }
    }

    @Test
    fun personaSelectionScreen_accessibilityButton_whenClicked_showAccessibilityDialogIsCalled() {
        composeTestRule.apply {
            onAccessibilityButton().performClick()
            waitForIdle()
            assertThat(fakeAccessibilityInteractor.showAccessibilityDialogCallArgs).hasSize(1)
        }
    }

    private fun ComposeTestRule.onAccessibilityButton() =
        onNode(
            hasClickAction() and
                hasContentDescription(
                    appContext.getString(R.string.accessibility_button_description)
                )
        )
}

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

package com.android.login.domain

import android.content.pm.UserInfo
import android.graphics.Bitmap
import android.os.UserHandle
import android.os.UserManager
import android.platform.test.annotations.EnableFlags
import android.platform.test.flag.junit.SetFlagsRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.login.testutils.collectLastValue
import com.android.login.testutils.data.FakeUserRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Test suite for [PersonaSelectionScreenInteractor]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class PersonaSelectionScreenInteractorTest {
    companion object {
        const val DEFAULT_LOGIN_TIME: Long = 12345678
        const val SYSTEM_USER_ID = UserHandle.USER_SYSTEM
        const val GUEST_USER_ID = 11

        val GUEST_USER =
            UserInfo(
                GUEST_USER_ID,
                "Current Guest",
                /* iconPath= */ null,
                /* flags= */ 0,
                /* userType= */ UserManager.USER_TYPE_FULL_GUEST,
            )
        val SYSTEM_USER =
            UserInfo(
                SYSTEM_USER_ID,
                "SYSTEM USER",
                /* iconPath= */ null,
                /* flags= */ UserInfo.FLAG_SYSTEM,
                /* userType= */ UserManager.USER_TYPE_SYSTEM_HEADLESS,
            )
    }

    private val userRepository = FakeUserRepository()
    private var testDispatcher = UnconfinedTestDispatcher()
    private var testScope = TestScope(testDispatcher)
    private val interactor =
        PersonaSelectionScreenInteractor(userRepository, testScope.backgroundScope)

    @get:Rule val setFlagsRule: SetFlagsRule = SetFlagsRule()

    // Note that situation with the same login time should not happen on real devices,
    // but this might happen in other tests.
    @Test
    fun personaList_withSameLoginTimeFallbackToId() = testScope.runTest {
        val personae: List<PersonaModel>? by collectLastValue(interactor.personae)
        val unorderedUsers = mutableListOf<UserInfo>()
        unorderedUsers.add(createUser(10, "First user", DEFAULT_LOGIN_TIME))
        unorderedUsers.add(createUser(12, "Third user", DEFAULT_LOGIN_TIME))
        unorderedUsers.add(createUser(11, "Forth user reused ID gap", DEFAULT_LOGIN_TIME))
        userRepository.setUsers(unorderedUsers)
        assertThat(personae!![0].name).isEqualTo("First user")
        assertThat(personae!![1].name).isEqualTo("Forth user reused ID gap")
        assertThat(personae!![2].name).isEqualTo("Third user")
    }

    @Test
    fun personaList_orderedByLastLoginTime() = testScope.runTest {
        val personae: List<PersonaModel>? by collectLastValue(interactor.personae)
        val users = mutableListOf<UserInfo>()
        users.add(createUser(10, "Unused user", DEFAULT_LOGIN_TIME))
        users.add(createUser(11, "Recent user", DEFAULT_LOGIN_TIME + 1000))
        users.add(createUser(12, "Somewhat used user", DEFAULT_LOGIN_TIME + 100))
        userRepository.setUsers(users)
        val remainingUsers = userRepository.getLoginScreenUsers().first()
        assertThat(remainingUsers).hasSize(3)
        assertThat(personae!![0].name).isEqualTo("Recent user")
        assertThat(personae!![1].name).isEqualTo("Somewhat used user")
        assertThat(personae!![2].name).isEqualTo("Unused user")
    }

    @Test
    fun userSessionEnding_triggersGuestCleanup() = testScope.runTest {
        val regularUser = createUser(10, "Regular User", DEFAULT_LOGIN_TIME)
        userRepository.setUsers(listOf(regularUser, SYSTEM_USER, GUEST_USER))

        // Ensure the guest user is present before the test action.
        assertThat(userRepository.getGuestUsers()).containsExactly(GUEST_USER)

        // Simulate guest login.
        userRepository.switchToUser(UserHandle.of(GUEST_USER_ID))
        assertThat(userRepository.getGuestUsers()).containsExactly(GUEST_USER)

        // Signal guest session ending (switching back to system user).
        userRepository.switchToUser(UserHandle.of(SYSTEM_USER_ID))

        // Check that the guest user has been removed.
        assertThat(userRepository.getGuestUsers()).isEmpty()

        // Verify that the regular user was not affected.
        val remainingUsers = userRepository.getLoginScreenUsers().first()
        assertThat(remainingUsers).hasSize(1)
        assertThat(remainingUsers.first().name).isEqualTo("Regular User")
    }

    @Test
    fun userSessionEnding_disabledGuestIsNotDeleted() = testScope.runTest {
        // Simulate guest login.
        userRepository.setUsers(listOf(SYSTEM_USER, GUEST_USER))
        userRepository.switchToUser(UserHandle.of(GUEST_USER_ID))
        assertThat(userRepository.getGuestUsers()).containsExactly(GUEST_USER)

        // Disable the guest user.
        val disabledGuestUser =
            UserInfo(
                GUEST_USER_ID,
                "Old Guest",
                /* iconPath= */ null,
                /* flags= */ UserInfo.FLAG_DISABLED,
                /* userType= */ UserManager.USER_TYPE_FULL_GUEST,
            )
        userRepository.setUsers(listOf(SYSTEM_USER, disabledGuestUser))
        assertThat(userRepository.getGuestUsers()).containsExactly(disabledGuestUser)

        // Signal user switch.
        userRepository.switchToUser(UserHandle.of(SYSTEM_USER_ID))

        // Guest user is not deleted because it is already disabled.
        assertThat(userRepository.getGuestUsers()).containsExactly(disabledGuestUser)
    }

    @Test
    fun isPersonaAdditionAllowed_returnsTrueByDefault() = testScope.runTest {
        val isPersonaAdditionAllowed by collectLastValue(interactor.isPersonaAdditionAllowed)
        assertThat(isPersonaAdditionAllowed).isTrue()
    }

    @Test
    fun isPersonaAdditionAllowed_returnsFalseIfUserLimitReached() = testScope.runTest {
        userRepository.markUserLimitReached()
        val isPersonaAdditionAllowed by collectLastValue(interactor.isPersonaAdditionAllowed)
        assertThat(isPersonaAdditionAllowed).isFalse()
    }

    @Test
    fun isPersonaAdditionAllowed_returnsFalseIfUserAdditionRestrictionPresent() =
        testScope.runTest {
            userRepository.restrictUserAddition()
            val isPersonaAdditionAllowed by collectLastValue(interactor.isPersonaAdditionAllowed)
            assertThat(isPersonaAdditionAllowed).isFalse()
        }

    @Test
    fun isGuestAdditionAllowed_returnsTrueByDefault() = testScope.runTest {
        val isGuestAdditionAllowed by collectLastValue(interactor.isGuestAdditionAllowed)
        assertThat(isGuestAdditionAllowed).isTrue()
    }

    @Test
    fun isGuestAdditionAllowed_returnsFalseIfUserAdditionRestrictionPresent() = testScope.runTest {
        userRepository.restrictUserAddition()
        val isGuestAdditionAllowed by collectLastValue(interactor.isGuestAdditionAllowed)
        assertThat(isGuestAdditionAllowed).isFalse()
    }

    @Test
    @EnableFlags(android.os.Flags.FLAG_DISALLOW_ADD_GUEST)
    fun isGuestAdditionAllowed_returnsFalseIfGuestAdditionRestrictionPresent() = testScope.runTest {
        userRepository.restrictGuestAddition()
        val isGuestAdditionAllowed by collectLastValue(interactor.isGuestAdditionAllowed)
        assertThat(isGuestAdditionAllowed).isFalse()
    }

    @Test
    fun isGuestAdditionAllowed_returnsFalseIfGuestLimitReached() = testScope.runTest {
        userRepository.markGuestLimitReached()
        val isGuestAdditionAllowed by collectLastValue(interactor.isGuestAdditionAllowed)
        assertThat(isGuestAdditionAllowed).isFalse()
    }

    @Test
    fun loginAsExistingPersona_switchesToExistingUser() = testScope.runTest {
        val userId = 10
        val users = mutableListOf<UserInfo>()
        users.add(createUser(userId, "First user", DEFAULT_LOGIN_TIME))
        userRepository.setUsers(users)

        interactor.loginAsExistingPersona(userId)
        assertThat(userRepository.currentUser.id).isEqualTo(10)
    }

    @Test
    fun createNewPersona_addsNewUser() = testScope.runTest {
        val users: List<UserInfo>? by collectLastValue(userRepository.getLoginScreenUsers())
        val previousUserCount: Int = checkNotNull(users).size

        val name = "New User"
        val userId = interactor.createNewPersona(name)

        val newUserCount: Int = checkNotNull(users).size
        assertThat(newUserCount).isEqualTo(previousUserCount + 1)
        assertThat(userId).isNotNull()
        val newUser = checkNotNull(users).first { it.id == userId }
        assertThat(newUser).isNotNull()
        assertThat(newUser.name).isEqualTo(name)
        assertThat(newUser.flags).isEqualTo(UserInfo.FLAG_FULL)
        assertThat(newUser.userType).isEqualTo(UserManager.USER_TYPE_FULL_SECONDARY)
    }

    @Test
    fun createGuestUser_addsNewGuestUser() = testScope.runTest {
        var guests: List<UserInfo> = userRepository.getGuestUsers()
        val previousGuestCount: Int = guests.size

        val userId = interactor.createGuestUser()

        guests = userRepository.getGuestUsers()
        val newGuestCount: Int = guests.size
        assertThat(newGuestCount).isEqualTo(previousGuestCount + 1)
        assertThat(userId).isNotNull()
        val newGuest = guests.first { it.id == userId }
        assertThat(newGuest).isNotNull()
        assertThat(newGuest.flags).isEqualTo(UserInfo.FLAG_EPHEMERAL)
        assertThat(newGuest.userType).isEqualTo(UserManager.USER_TYPE_FULL_GUEST)
    }

    @Test
    fun getUserImage_delegatesToUserRepository() = testScope.runTest {
        val userId = 10
        val isLightMode = true
        val customBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val customRepository = FakeUserRepository(imageRetriever = { _, _ -> customBitmap })
        val customInteractor =
            PersonaSelectionScreenInteractor(customRepository, testScope.backgroundScope)

        val bitmap = customInteractor.getUserImage(userId, isLightMode)
        assertThat(bitmap).isSameInstanceAs(customBitmap)
    }

    private fun createUser(id: Int, name: String, loginTime: Long): UserInfo =
        UserInfo(id, name, null, UserInfo.FLAG_FULL, UserManager.USER_TYPE_FULL_SECONDARY).also {
            it.lastLoggedInTime = loginTime
        }
}

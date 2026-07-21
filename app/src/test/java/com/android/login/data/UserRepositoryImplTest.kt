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

package com.android.login.data

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Flags
import android.os.NewUserRequest
import android.os.NewUserResponse
import android.os.UserHandle
import android.os.UserManager
import android.platform.test.annotations.DisableFlags
import android.platform.test.annotations.EnableFlags
import android.platform.test.flag.junit.SetFlagsRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
@Config(shadows = [UserRepositoryImplTest.ShadowUserManager::class])
class UserRepositoryImplTest {

    /** Custom shadow of UserManager to support testing createUser(NewUserRequest) API. */
    @Implements(UserManager::class)
    class ShadowUserManager : org.robolectric.shadows.ShadowUserManager() {
        var createUserResult: NewUserResponse? = null
        val createUserRequests = mutableListOf<NewUserRequest>()

        @Implementation
        protected fun createUser(request: NewUserRequest): NewUserResponse {
            createUserRequests.add(request)
            return createUserResult
                ?: NewUserResponse(null, UserManager.USER_OPERATION_ERROR_UNKNOWN)
        }
    }

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val userManager: UserManager = context.getSystemService(UserManager::class.java)!!
    private val activityManager: ActivityManager =
        context.getSystemService(ActivityManager::class.java)!!
    private val devicePolicyManager: DevicePolicyManager =
        context.getSystemService(DevicePolicyManager::class.java)!!

    private val shadowDpm = shadowOf(devicePolicyManager)
    private val shadowUm = Shadow.extract(userManager) as ShadowUserManager

    private val broadcastDispatcher = BroadcastDispatcher(context, testDispatcher)
    private val userIconProvider = UserIconProvider(context, testDispatcher)

    private lateinit var userRepository: UserRepositoryImpl

    @get:Rule val setFlagsRule = SetFlagsRule()

    @Before
    fun setUp() {
        shadowDpm.setDeviceOwner(null)
        shadowUm.clearUserRestrictions(UserHandle.of(10))
        shadowUm.createUserResult = null
        shadowUm.createUserRequests.clear()

        userRepository =
            UserRepositoryImpl(
                userManager,
                activityManager,
                devicePolicyManager,
                broadcastDispatcher,
                context,
                testDispatcher,
                testScope,
                userIconProvider,
            )
    }

    @Test
    @EnableFlags(Flags.FLAG_ADMIN_STATES_ON_MANAGED_DEVICES)
    fun createNewUser_deviceManaged_createsAdminUserAndSetsRestriction() =
        runTest(testDispatcher) {
            val admin = ComponentName("com.android.foo", "bar")
            shadowDpm.setDeviceOwner(admin)

            val user = UserHandle.of(10)
            shadowUm.createUserResult = NewUserResponse(user, UserManager.USER_OPERATION_SUCCESS)

            val result = userRepository.createNewUser("Test Admin")

            assertThat(result).isEqualTo(user)
            assertThat(shadowUm.createUserRequests).hasSize(1)
            val request = shadowUm.createUserRequests[0]
            assertThat(request.name).isEqualTo("Test Admin")
            assertThat(request.userType).isEqualTo(UserManager.USER_TYPE_FULL_SECONDARY)
            assertThat(request.isAdmin).isTrue()
            assertThat(userManager.hasUserRestriction(UserManager.DISALLOW_GRANT_ADMIN, user))
                .isTrue()
        }

    @Test
    @EnableFlags(Flags.FLAG_ADMIN_STATES_ON_MANAGED_DEVICES)
    fun createNewUser_deviceNotManaged_createsNonAdminUser() =
        runTest(testDispatcher) {
            shadowDpm.setDeviceOwner(null)

            val user = UserHandle.of(10)
            shadowUm.createUserResult = NewUserResponse(user, UserManager.USER_OPERATION_SUCCESS)

            val result = userRepository.createNewUser("Test User")

            assertThat(result).isEqualTo(user)
            assertThat(shadowUm.createUserRequests).hasSize(1)
            val request = shadowUm.createUserRequests[0]
            assertThat(request.name).isEqualTo("Test User")
            assertThat(request.isAdmin).isFalse()
            assertThat(userManager.hasUserRestriction(UserManager.DISALLOW_GRANT_ADMIN, user))
                .isFalse()
        }

    @Test
    @DisableFlags(Flags.FLAG_ADMIN_STATES_ON_MANAGED_DEVICES)
    fun createNewUser_flagDisabled_createsNonAdminUser() =
        runTest(testDispatcher) {
            val admin = ComponentName("com.android.foo", "bar")
            shadowDpm.setDeviceOwner(admin)

            val user = UserHandle.of(10)
            shadowUm.createUserResult = NewUserResponse(user, UserManager.USER_OPERATION_SUCCESS)

            val result = userRepository.createNewUser("Test User")

            assertThat(result).isEqualTo(user)
            assertThat(shadowUm.createUserRequests).hasSize(1)
            val request = shadowUm.createUserRequests[0]
            assertThat(request.name).isEqualTo("Test User")
            assertThat(request.isAdmin).isFalse()
            assertThat(userManager.hasUserRestriction(UserManager.DISALLOW_GRANT_ADMIN, user))
                .isFalse()
        }

    @Test
    fun createNewUser_creationFails_returnsNull() =
        runTest(testDispatcher) {
            shadowUm.createUserResult =
                NewUserResponse(null, UserManager.USER_OPERATION_ERROR_UNKNOWN)

            val result = userRepository.createNewUser("Test User")

            assertThat(result).isNull()
        }
}

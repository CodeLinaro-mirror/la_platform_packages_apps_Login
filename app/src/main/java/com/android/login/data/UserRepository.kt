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

import android.annotation.UserIdInt
import android.content.pm.UserInfo
import android.graphics.Bitmap
import android.os.UserHandle
import android.os.UserManager.USER_TYPE_SYSTEM_HEADLESS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A repository / model for interacting with the users present on the device. */
abstract class UserRepository {
    companion object {
        const val TAG = "UserRepository"

        @UserInfo.UserInfoFlag
        private const val FLAGS_EPHEMERAL_BEING_REMOVED =
            UserInfo.FLAG_DISABLED or UserInfo.FLAG_EPHEMERAL
    }

    /** A flow that emits the list of users on the device whenever it changes. */
    protected abstract val users: Flow<List<UserInfo>>

    /**
     * Gets the list of users present on the device that are eligible to be displayed on the login
     * screen.
     *
     * Since users can be dynamically updated on the device, the list of users is presented as a
     * [Flow]. Each emitted value of the [Flow] is supposed to be used atomically to update the
     * state of users on the login screen.
     */
    fun getLoginScreenUsers(): Flow<List<UserInfo>> {
        return users.map { users -> users.filter { shouldUserBeDisplayed(it) } }
    }

    /** Returns true if regular users limit is not reached yet. */
    abstract fun hasRegularUserCapacity(): Flow<Boolean>

    /** Switches to the given user, and returns true if successful. */
    abstract fun switchToUser(user: UserHandle): Boolean

    /**
     * Returns false if there is an [android.os.UserManager.DISALLOW_ADD_USER] restriction, true
     * otherwise.
     */
    abstract fun isUserAdditionUnrestricted(): Flow<Boolean>

    /**
     * Returns false if there is an [android.os.UserManager.DISALLOW_ADD_GUEST] restriction, true
     * otherwise.
     */
    abstract fun isGuestAdditionUnrestricted(): Flow<Boolean>

    /** Returns true if guest users limit is not reached yet. */
    abstract fun hasGuestUserCapacity(): Flow<Boolean>

    /**
     * Emits the new user's ID whenever switching to another user. This can be used to detect start
     * and end of a user session.
     */
    abstract fun currentUserId(): Flow<Int>

    /**
     * Creates a new user and returns a handle of the newly created user.
     *
     * See [switchToUser] to switch to an existing user.
     */
    abstract suspend fun createNewUser(userName: String): UserHandle?

    /** Creates a new guest user and returns a handle of the newly created user. */
    abstract suspend fun createGuestUser(): UserHandle?

    /** Obtains an image associated with the user. */
    abstract suspend fun getUserImage(@UserIdInt userId: Int, isLightMode: Boolean): Bitmap

    /** Gets the list of guest users on the device. */
    abstract suspend fun getGuestUsers(): List<UserInfo>

    /**
     * Removes the specified user from the device when possible. User is removed even if the caller
     * has the {@link #DISALLOW_REMOVE_USER} restriction. Returns true if the user has been removed
     * or is slated for removal.
     */
    abstract suspend fun removeUser(user: UserHandle): Boolean

    private fun shouldUserBeDisplayed(user: UserInfo): Boolean =
        when {
            user.userType == null -> false
            !user.supportsSwitchTo() -> false
            // Filter out headless system user.
            // Login app is being displayed by headless system user. Allowing switching to headless
            // system user won't achieve anything since it would just display the login app again.
            user.userType.equals(USER_TYPE_SYSTEM_HEADLESS) -> false
            // Filter out guest users: when a guest user gets created they could be still shown
            // on the login screen for a short moment before starting the session.
            user.isGuest() -> false
            // At the moment, ephemeral users are not immediately removed upon logout, they
            // are marked with FLAG_DISABLED and are scheduled to be cleaned up upon next
            // boot. However, UserManager.getAliveUsers() would still list them.
            (user.flags and FLAGS_EPHEMERAL_BEING_REMOVED) == FLAGS_EPHEMERAL_BEING_REMOVED -> false
            else -> true
        }
}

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

import android.annotation.SuppressLint
import android.annotation.UserIdInt
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.UserInfo
import android.graphics.Bitmap
import android.os.Flags
import android.os.NewUserRequest
import android.os.NewUserResponse
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import com.android.login.qualifiers.Background
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * An implementation of [UserRepository] that uses [UserManager] as its source of user information.
 */
class UserRepositoryImpl
@Inject
constructor(
    private val userManager: UserManager,
    private val activityManager: ActivityManager,
    private val devicePolicyManager: DevicePolicyManager,
    private val broadcastDispatcher: BroadcastDispatcher,
    @ApplicationContext private val appContext: Context,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    applicationScope: CoroutineScope,
    private val userIconProvider: UserIconProvider,
) : UserRepository() {

    companion object {
        const val TAG = "UserRepositoryImpl"
    }

    private fun userUpdateEvents(): Flow<Intent> =
        merge(
                broadcastDispatcher.broadcastFlow(
                    Intent.ACTION_USER_ADDED,
                    { _, intent -> intent },
                ),
                broadcastDispatcher.broadcastFlow(
                    Intent.ACTION_USER_REMOVED,
                    { _, intent -> intent },
                ),
                broadcastDispatcher.broadcastFlow(
                    Intent.ACTION_USER_SWITCHED,
                    { _, intent -> intent },
                ),
                broadcastDispatcher.broadcastFlow(
                    Intent.ACTION_USER_INFO_CHANGED,
                    { _, intent -> intent },
                ),
                broadcastDispatcher.broadcastFlow(
                    Intent.ACTION_BOOT_COMPLETED,
                    { _, intent -> intent },
                ),
            )
            .onStart { emit(Intent()) }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override val users: StateFlow<List<UserInfo>> =
        userUpdateEvents()
            .onEach { intent ->
                if (intent.action == Intent.ACTION_USER_INFO_CHANGED) {
                    val userId = intent.getIntExtra(Intent.EXTRA_USER_HANDLE, UserHandle.USER_NULL)
                    if (userId != UserHandle.USER_NULL) {
                        Log.d(TAG, "User info changed for user $userId, invalidating image cache.")
                        userIconProvider.invalidateUserIcon(userId)
                    }
                }
            }
            .map { userManager.aliveUsers }
            .flowOn(backgroundDispatcher)
            .stateIn(
                scope = applicationScope,
                started = SharingStarted.Eagerly,
                initialValue = userManager.aliveUsers,
            )

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override suspend fun getGuestUsers(): List<UserInfo> =
        withContext(backgroundDispatcher) { userManager.getGuestUsers() }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override fun isUserAdditionUnrestricted(): Flow<Boolean> {
        return flow {
                // The main use case is Unicorn, but disallow user addition from the login screen if
                // any user has user addition restricted.
                val isRestricted =
                    userManager.hasUserRestriction(UserManager.DISALLOW_ADD_USER) ||
                        (Flags.loginAddUserEnforcement() &&
                            isUserAdditionRestrictedOnAnyOtherUser())
                emit(!isRestricted)
            }
            .flowOn(backgroundDispatcher)
    }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override fun isGuestAdditionUnrestricted(): Flow<Boolean> {
        return flow { emit(!userManager.hasUserRestriction(UserManager.DISALLOW_ADD_GUEST)) }
            .flowOn(backgroundDispatcher)
    }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override fun hasRegularUserCapacity(): Flow<Boolean> =
        userUpdateEvents()
            .map { _ -> userManager.canAddMoreUsers(UserManager.USER_TYPE_FULL_SECONDARY) }
            .flowOn(backgroundDispatcher)

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override fun hasGuestUserCapacity(): Flow<Boolean> =
        userUpdateEvents()
            .map { _ -> userManager.canAddMoreUsers(UserManager.USER_TYPE_FULL_GUEST) }
            .flowOn(backgroundDispatcher)

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override fun currentUserId(): Flow<Int> =
        broadcastDispatcher
            .broadcastFlow(Intent.ACTION_USER_SWITCHED, { _, intent -> intent })
            .map { intent -> intent.getIntExtra(Intent.EXTRA_USER_HANDLE, UserHandle.USER_NULL) }
            .onStart { emit(ActivityManager.getCurrentUser()) }
            .flowOn(backgroundDispatcher)

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override suspend fun createNewUser(userName: String): UserHandle? =
        withContext(backgroundDispatcher) {
            Log.d(TAG, "Attempting to create a new user")
            val builder =
                NewUserRequest.Builder()
                    .setName(userName)
                    .setUserType(UserManager.USER_TYPE_FULL_SECONDARY)
            if (Flags.adminStatesOnManagedDevices() && devicePolicyManager.isDeviceManaged) {
                builder.setAdmin()
            }
            val userCreationResponse: NewUserResponse = userManager.createUser(builder.build())

            val newUser: UserHandle? = userCreationResponse.user
            if (!userCreationResponse.isSuccessful || (newUser == null)) {
                Log.e(
                    TAG,
                    "User creation failed. Error code = ${userCreationResponse.operationResult}",
                )
                return@withContext null
            }

            if (Flags.adminStatesOnManagedDevices() && devicePolicyManager.isDeviceManaged) {
                userManager.setUserRestriction(UserManager.DISALLOW_GRANT_ADMIN, true, newUser)
            }
            newUser
        }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override suspend fun createGuestUser(): UserHandle? =
        withContext(backgroundDispatcher) {
            try {
                val userInfo = userManager.createGuest(appContext)
                userInfo?.userHandle
            } catch (e: UserManager.UserOperationException) {
                Log.e(TAG, "Creation of Guest user failed", e)
                null
            }
        }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override fun switchToUser(user: UserHandle): Boolean {
        Log.d(TAG, "Attempting switching user to ${user.identifier}")

        val result = activityManager.switchUser(user)
        if (!result) {
            Log.e(TAG, "Unexpected error in switching to user ${user.identifier}")
        }
        return result
    }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    override suspend fun removeUser(user: UserHandle): Boolean =
        withContext(backgroundDispatcher) {
            Log.d(TAG, "Attempting to remove user ${user.identifier}")
            UserManager.isRemoveResultSuccessful(
                userManager.removeUserWhenPossible(user, /* overrideDeviceAdmin= */ true)
            )
        }

    /**
     * Gets the user's image. Delegates to UserIconProvider, passing a lambda (::getUserIcon) that
     * knows how to fetch the icon from the UserManager.
     */
    override suspend fun getUserImage(@UserIdInt userId: Int, isLightMode: Boolean): Bitmap {
        return userIconProvider.getUserImage(userId, isLightMode) {
            // Pass the member function as the 'fetchIcon' lambda
            getUserIcon(userId)
        }
    }

    // Permission is auto-granted by the system so no need to perform permission checks.
    @SuppressLint("MissingPermission")
    private fun getUserIcon(@UserIdInt userId: Int): Bitmap? {
        return userManager.getUserIcon(userId)
    }

    /** Checks if any full secondary user has the DISALLOW_ADD_USER restriction. */
    private suspend fun isUserAdditionRestrictedOnAnyOtherUser(): Boolean {
        return userManager.aliveUsers.any { user ->
            user.userType == UserManager.USER_TYPE_FULL_SECONDARY &&
                userManager.hasUserRestrictionForUser(
                    UserManager.DISALLOW_ADD_USER,
                    user.userHandle,
                )
        }
    }
}

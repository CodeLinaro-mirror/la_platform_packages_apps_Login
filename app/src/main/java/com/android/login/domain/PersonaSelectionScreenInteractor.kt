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

import android.annotation.UserIdInt
import android.content.pm.UserInfo
import android.graphics.Bitmap
import android.os.Flags
import android.os.UserHandle
import android.util.Log
import com.android.login.data.UserRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PersonaSelectionScreenInteractor
@Inject
constructor(private val userRepository: UserRepository, applicationScope: CoroutineScope) {
    companion object {
        private const val TAG = "PersonaSelectionScreenInteractor"
    }

    val currentUserId: Flow<Int> = userRepository.currentUserId()

    val personae: Flow<List<PersonaModel>> =
        userRepository.getLoginScreenUsers().map(::toSortedPersonaModels)

    val isPersonaAdditionAllowed: Flow<Boolean>
        get() =
            combine(
                userRepository.hasRegularUserCapacity(),
                userRepository.isUserAdditionUnrestricted(),
            ) { hasCapacity, isUnrestricted ->
                hasCapacity && isUnrestricted
            }

    val isGuestAdditionAllowed: Flow<Boolean>
        get() =
            combine(
                userRepository.hasGuestUserCapacity(),
                userRepository.isUserAdditionUnrestricted(),
                userRepository.isGuestAdditionUnrestricted(),
            ) { hasCapacity, isUserUnrestricted, isGuestUnrestricted ->
                hasCapacity &&
                    isUserUnrestricted &&
                    (!Flags.disallowAddGuest() || isGuestUnrestricted)
            }

    init {
        applicationScope.launch {
            userRepository.currentUserId().collect { currentUserId ->
                // Cleanup guest users when the session ends, i.e. switching back to system user.
                if (currentUserId == UserHandle.USER_SYSTEM) {
                    Log.d(TAG, "User session ended, triggering guest cleanup.")
                    cleanupGuestUsers()
                }
            }
        }
    }

    fun loginAsExistingPersona(@UserIdInt userId: Int): Boolean {
        return userRepository.switchToUser(UserHandle.of(userId))
    }

    @UserIdInt
    suspend fun createNewPersona(name: String): Int? {
        val userHandle: UserHandle? = userRepository.createNewUser(name)
        return userHandle?.identifier
    }

    @UserIdInt
    suspend fun createGuestUser(): Int? {
        val userHandle: UserHandle? = userRepository.createGuestUser()
        return userHandle?.identifier
    }

    private suspend fun toSortedPersonaModels(users: List<UserInfo>): List<PersonaModel> {
        return users.sortedByRecentLogin().map { user -> toPersonaModel(user) }
    }

    private suspend fun toPersonaModel(userInfo: UserInfo): PersonaModel {
        return PersonaModel(id = userInfo.id, name = (userInfo.name ?: ""))
    }

    suspend fun getUserImage(userId: Int, isLightMode: Boolean): Bitmap {
        return userRepository.getUserImage(userId, isLightMode)
    }

    // Temporary fix to cleanup the guests that failed to be deleted by the system after the guest
    // session ended. Filter disabled guests because that means their removal is already in
    // progress.
    // TODO(b/408021585): Remove this temporary fix when the guest deletion issue is resolved.
    suspend fun cleanupGuestUsers() {
        userRepository
            .getGuestUsers()
            .filter { guestUser -> guestUser.isEnabled() }
            .forEach { guestUser -> userRepository.removeUser(guestUser.getUserHandle()) }
    }
}

// Sorting by ID is the fallback, it should not happen on the real device, but might be useful
// in tests.
private fun List<UserInfo>.sortedByRecentLogin(): List<UserInfo> =
    sortedWith(compareByDescending<UserInfo> { it.lastLoggedInTime }.thenBy { it.id })

private fun List<UserInfo>.limitSize(limit: Int): List<UserInfo> =
    if (this.size <= limit) this else this.subList(0, limit)

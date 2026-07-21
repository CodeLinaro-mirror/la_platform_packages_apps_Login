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

package com.android.login.testutils.data

import android.annotation.UserIdInt
import android.content.pm.UserInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.UserHandle
import android.os.UserManager
import android.util.DisplayMetrics
import com.android.login.data.UserRepository
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

typealias ImageRetriever = (Int, Boolean) -> Bitmap

/**
 * A fake, in-memory implementation of [UserRepository] for tests.
 *
 * Allows updating users, and observing its state from tests.
 */
class FakeUserRepository(
    private val imageRetriever: ImageRetriever = FakeUserRepository::emptyBitmap
) : UserRepository() {

    companion object {
        val SYSTEM_USER =
            UserInfo(
                /* id = */ UserHandle.USER_SYSTEM,
                /* name = */ "SYSTEM USER",
                /* iconPath = */ null,
                /* flags = */ UserInfo.FLAG_SYSTEM,
                /* userType = */ UserManager.USER_TYPE_FULL_SYSTEM,
            )

        fun generateDefaultBitmap(): Bitmap {
            val displayMetrics =
                DisplayMetrics().apply { densityDpi = DisplayMetrics.DENSITY_DEFAULT }
            return Bitmap.createBitmap(displayMetrics, 1, 1, Bitmap.Config.ARGB_8888)
        }

        fun emptyBitmap(userId: Int, isLightMode: Boolean): Bitmap {
            return generateDefaultBitmap()
        }

        fun colorfulBitmap(userId: Int, isLightMode: Boolean) =
            createBitmap(pickColor(userId), 640) // size in pixels

        internal fun pickColor(userId: Int): Int {
            val hue = shuffleToFloatRange("hue", userId, 0.0F, 360.0F)
            val saturation = shuffleToFloatRange("sat", userId, 0.4F, 1.0F)
            val value = shuffleToFloatRange("val", userId, 0.5F, 1.0F)

            return Color.HSVToColor(floatArrayOf(hue, saturation, value))
        }

        internal fun shuffleToFloatRange(
            prefix: String,
            input: Int,
            min: Float,
            max: Float,
        ): Float {
            // Use the first two bytes of SHA-256 to easily get a "shuffle" from user id to color
            // space.
            // This is test-only code :)
            val digest =
                MessageDigest.getInstance("SHA-256")
                    .digest("shuffle $input $prefix".toByteArray(Charsets.UTF_8))
            val derivedInt = ((digest[0].toInt() and 0xFF) shl 8) or (digest[1].toInt() and 0xFF)
            val maxDerivedInt = 0x10000
            return min + (derivedInt.toDouble() / maxDerivedInt.toDouble()).toFloat() * (max - min)
        }

        internal fun createBitmap(
            color: Int,
            size: Int,
            bitmapConfig: Bitmap.Config = Bitmap.Config.ARGB_8888,
        ) = Bitmap.createBitmap(size, size, bitmapConfig).also { Canvas(it).drawColor(color) }
    }

    var currentUser: UserInfo = SYSTEM_USER
        private set

    override val users: MutableStateFlow<List<UserInfo>> = MutableStateFlow(emptyList())
    private val hasNoAddUserRestriction: MutableStateFlow<Boolean> = MutableStateFlow(true)
    private val hasNoAddGuestRestriction: MutableStateFlow<Boolean> = MutableStateFlow(true)
    private val hasGuestUserCapacity: MutableStateFlow<Boolean> = MutableStateFlow(true)
    private val hasRegularUserCapacity: MutableStateFlow<Boolean> = MutableStateFlow(true)
    private val currentUserId: MutableStateFlow<Int> = MutableStateFlow(currentUser.id)

    private val nextUserId = AtomicInteger(/* initialValue= */ 10)

    /**
     * Sets the internal list of users. Results in the outgoing flow in [getUsers] getting updated.
     */
    fun setUsers(users: List<UserInfo>) {
        this.users.value = users
        currentUser = users.find { it.userHandle == currentUser.userHandle } ?: SYSTEM_USER
    }

    override suspend fun getGuestUsers(): List<UserInfo> {
        return users.value.filter { it.isGuest }
    }

    override fun isUserAdditionUnrestricted(): Flow<Boolean> {
        return hasNoAddUserRestriction
    }

    override fun isGuestAdditionUnrestricted(): Flow<Boolean> {
        return hasNoAddGuestRestriction
    }

    override fun hasRegularUserCapacity(): Flow<Boolean> = hasRegularUserCapacity

    override fun hasGuestUserCapacity(): Flow<Boolean> =
        // Also check hasGuestUserCapacity property if a test case intends to specifically verify
        // the UserManager.canAddMoreUsers() flow.
        combine(
            hasGuestUserCapacity,
            users.map { userList -> userList.none { it.isGuest && it.isEnabled } },
        ) { hasCapacity, hasNoActiveGuests ->
            hasCapacity && hasNoActiveGuests
        }

    override fun currentUserId(): Flow<Int> = currentUserId

    fun markUserLimitReached() {
        hasRegularUserCapacity.value = false
    }

    fun markUserLimitNotReached() {
        hasRegularUserCapacity.value = true
    }

    fun markGuestLimitReached() {
        hasGuestUserCapacity.value = false
    }

    fun restrictUserAddition() {
        hasNoAddUserRestriction.value = false
    }

    fun unrestrictUserAddition() {
        hasNoAddUserRestriction.value = true
    }

    fun restrictGuestAddition() {
        hasNoAddGuestRestriction.value = false
    }

    fun unrestrictGuestAddition() {
        hasNoAddGuestRestriction.value = true
    }

    fun numberOfUsers() = users.value.size

    override fun switchToUser(user: UserHandle): Boolean {
        currentUser = checkNotNull(users.value.find { it.userHandle == user })
        currentUserId.value = user.identifier
        return true
    }

    override suspend fun createNewUser(userName: String): UserHandle? {
        if (!hasNoAddUserRestriction.value || !hasRegularUserCapacity.value) {
            return null
        }
        val nextId = nextUserId.getAndIncrement()
        val newUser =
            UserInfo(
                /* id = */ nextId,
                /* name = */ userName,
                /* iconPath = */ null,
                /* flags = */ UserInfo.FLAG_FULL,
                /* userType = */ UserManager.USER_TYPE_FULL_SECONDARY,
            )
        users.update { users -> users.plus(newUser) }
        return newUser.userHandle
    }

    override suspend fun createGuestUser(): UserHandle? {
        if (!hasNoAddGuestRestriction.value || !hasGuestUserCapacity.value) {
            return null
        }
        val nextId = nextUserId.getAndIncrement()
        val newUser =
            UserInfo(
                /* id = */ nextId,
                /* name = */ "Guest",
                /* iconPath = */ null,
                /* flags = */ UserInfo.FLAG_EPHEMERAL,
                /* userType = */ UserManager.USER_TYPE_FULL_GUEST,
            )
        users.update { users -> users.plus(newUser) }
        return newUser.userHandle
    }

    override suspend fun removeUser(user: UserHandle): Boolean {
        val previousUsers = users.getAndUpdate { currentUsers ->
            currentUsers.filterNot { it.userHandle == user }
        }

        return previousUsers.any { it.userHandle == user }
    }

    override suspend fun getUserImage(@UserIdInt userId: Int, isLightMode: Boolean): Bitmap {
        return imageRetriever(userId, isLightMode)
    }
}

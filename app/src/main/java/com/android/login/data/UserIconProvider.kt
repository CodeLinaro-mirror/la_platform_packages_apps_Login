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
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import androidx.annotation.GuardedBy
import androidx.core.graphics.drawable.toBitmap
import com.android.internal.util.UserIcons
import com.android.login.qualifiers.Background
import com.android.login.res.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private sealed class ImageKey {
    abstract val userId: Int

    data class Custom(override val userId: Int) : ImageKey()

    data class Default(override val userId: Int, val isLightMode: Boolean) : ImageKey()
}

/**
 * Manages caching, scaling, and default generation for user icons. It does not fetch the icon
 * itself, but accepts a fetcher function.
 */
@Singleton
class UserIconProvider
@Inject
constructor(
    @param:ApplicationContext @field:ApplicationContext private val appContext: Context,
    @param:Background @field:Background private val backgroundDispatcher: CoroutineDispatcher,
) {

    private val cacheLock = Any()

    @GuardedBy("cacheLock") private val imageCache = mutableMapOf<ImageKey, Bitmap>()

    suspend fun getUserImage(
        @UserIdInt userId: Int,
        isLightMode: Boolean,
        fetchIcon: () -> Bitmap?,
    ): Bitmap {
        val maxPixelSize = appContext.resources.getDimensionPixelSize(R.dimen.persona_icon_size)

        val customImageKey = ImageKey.Custom(userId)
        val defaultImageKey = ImageKey.Default(userId, isLightMode)

        synchronized(cacheLock) {
            imageCache[customImageKey]?.let {
                return it
            }
            imageCache[defaultImageKey]?.let {
                return it
            }
        }

        val userIcon: Bitmap? =
            withContext(backgroundDispatcher) {
                fetchIcon()?.let { bitmap ->
                    Icon.scaleDownIfNecessary(bitmap, maxPixelSize, maxPixelSize)
                }
            }

        if (userIcon != null) {
            synchronized(cacheLock) { imageCache[customImageKey] = userIcon }
            return userIcon
        }

        // If fetch failed, generate, cache, and return a default icon
        return withContext(backgroundDispatcher) {
                generateDefaultUserIcon(userId, maxPixelSize, isLightMode)
            }
            .also { synchronized(cacheLock) { imageCache[defaultImageKey] = it } }
    }

    /** Invalidates the cached icons for a specific user. */
    fun invalidateUserIcon(@UserIdInt userId: Int) {
        synchronized(cacheLock) { imageCache.keys.removeAll { it.userId == userId } }
    }

    private fun generateDefaultUserIcon(
        @UserIdInt userId: Int,
        pixelSize: Int,
        isLightMode: Boolean,
    ): Bitmap {
        val drawable =
            checkNotNull(UserIcons.getDefaultUserIcon(appContext.resources, userId, isLightMode))
        return drawable.toBitmap(width = pixelSize, height = pixelSize, config = null)
    }
}

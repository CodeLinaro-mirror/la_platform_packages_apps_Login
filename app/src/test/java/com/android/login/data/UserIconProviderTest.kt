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

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.internal.util.UserIcons
import com.android.login.res.R
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class UserIconProviderTest {

    private companion object {
        const val TEST_USER_ID = 10
    }

    private val testDispatcher = UnconfinedTestDispatcher()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var provider: UserIconProvider
    private lateinit var fakeFetchedBitmap: Bitmap

    // Store the actual icon size from resources
    private var actualIconSize: Int = 0

    @Before
    fun setUp() {
        actualIconSize = context.resources.getDimensionPixelSize(R.dimen.persona_icon_size)

        // Ensure our test resources are loaded correctly
        assertThat(actualIconSize).isGreaterThan(0)

        // Create a fake bitmap that matches the exact size, so it won't be scaled down
        fakeFetchedBitmap =
            Bitmap.createBitmap(actualIconSize, actualIconSize, Bitmap.Config.ARGB_8888)

        // Initialize the provider
        provider = UserIconProvider(context, testDispatcher)
    }

    /** Helper function to generate the exact default bitmap the provider is expected to create. */
    private fun createExpectedDefaultBitmap(isLightMode: Boolean = true): Bitmap {
        val drawable =
            checkNotNull(
                UserIcons.getDefaultUserIcon(
                    context.resources,
                    TEST_USER_ID,
                    /* light= */ isLightMode,
                )
            )
        return drawable.toBitmap(width = actualIconSize, height = actualIconSize, config = null)
    }

    @Test
    fun getUserImage_onCacheMiss_fetchesAndCachesIcon() =
        runTest(testDispatcher) {
            var fetcherCallCount = 0
            val fetcher = {
                fetcherCallCount++
                fakeFetchedBitmap
            }

            val result = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)

            // The fetcher was called
            assertThat(fetcherCallCount).isEqualTo(1)
            // The returned bitmap is the one from the fetcher
            assertThat(result.sameAs(fakeFetchedBitmap)).isTrue()
        }

    @Test
    fun getUserImage_onCacheMiss_returnsDefaultIconOnFetchFail() =
        runTest(testDispatcher) {
            var fetcherCallCount = 0
            val fetcher = {
                fetcherCallCount++
                null // Simulate fetch failure
            }

            val result = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)

            // The fetcher was called
            assertThat(fetcherCallCount).isEqualTo(1)
            // The bitmap is identical to the expected default icon
            val expectedDefaultBitmap = createExpectedDefaultBitmap()
            assertThat(result.sameAs(expectedDefaultBitmap)).isTrue()
        }

    @Test
    fun getUserImage_onCacheHit_returnsCachedIconWithoutFetching() =
        runTest(testDispatcher) {
            var fetcherCallCount = 0
            val fetcher = {
                fetcherCallCount++
                fakeFetchedBitmap
            }

            // First call (cache miss)
            val result1 = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)

            // Fetcher was called
            assertThat(fetcherCallCount).isEqualTo(1)
            assertThat(result1.sameAs(fakeFetchedBitmap)).isTrue()

            // Second call (cache hit)
            val result2 = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)

            // Fetcher was NOT called again
            assertThat(fetcherCallCount).isEqualTo(1)

            // The exact same bitmap instance was returned from the cache
            assertThat(result2).isSameInstanceAs(result1)
        }

    @Test
    fun getUserImage_cachesDefaultIconOnFetchFail() =
        runTest(testDispatcher) {
            var fetcherCallCount = 0
            val fetcher = {
                fetcherCallCount++
                null // Simulate fetch failure
            }

            // First call (cache miss, generates default)
            val result1 = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)

            // Fetcher was called
            assertThat(fetcherCallCount).isEqualTo(1)
            assertThat(result1.sameAs(createExpectedDefaultBitmap())).isTrue()

            // Second call (should be a cache hit on the default icon)
            val result2 = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)

            // Fetcher was NOT called again
            assertThat(fetcherCallCount).isEqualTo(1)
            // The exact same default bitmap instance was returned
            assertThat(result2).isSameInstanceAs(result1)
        }

    @Test
    fun invalidateUserIcon_clearsCacheAndForcesRefetch() =
        runTest(testDispatcher) {
            var fetcherCallCount = 0
            val fetcher = {
                fetcherCallCount++
                // Return a new bitmap instance each time to check instance equality
                Bitmap.createBitmap(actualIconSize, actualIconSize, Bitmap.Config.ARGB_8888)
            }

            // First call (cache miss)
            val result1 = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)
            assertThat(fetcherCallCount).isEqualTo(1)

            // Invalidate the cache
            provider.invalidateUserIcon(TEST_USER_ID)

            // Second call (should be a cache miss again)
            val result2 = provider.getUserImage(TEST_USER_ID, /* isLightMode= */ true, fetcher)

            // Fetcher was called a second time
            assertThat(fetcherCallCount).isEqualTo(2)
            // A new bitmap was returned, not the cached one
            assertThat(result2).isNotSameInstanceAs(result1)
        }
}

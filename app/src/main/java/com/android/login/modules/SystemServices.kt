/**
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.android.login.modules

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager
import android.uilatencystats.UiLatencyStatsManager
import android.view.WindowManager
import com.android.login.domain.Constants.SHARED_PREF_NAME
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlin.time.TimeSource

@Module
@InstallIn(SingletonComponent::class)
class SystemServices {
    @Provides
    fun userManager(@ApplicationContext ctx: Context): UserManager =
        checkNotNull(ctx.getSystemService(UserManager::class.java))

    @Provides
    fun activityManager(@ApplicationContext ctx: Context): ActivityManager =
        checkNotNull(ctx.getSystemService(ActivityManager::class.java))

    @Provides
    fun devicePolicyManager(@ApplicationContext ctx: Context): DevicePolicyManager =
        checkNotNull(ctx.getSystemService(DevicePolicyManager::class.java))

    @Provides
    fun windowManager(@ApplicationContext ctx: Context): WindowManager =
        checkNotNull(ctx.getSystemService(WindowManager::class.java))

    @Provides
    // Even with [directBootAware], this would be using CE storage, which might cause problems
    // since even though HSUM system user will never be locked by an LSKF, the CE storage keys might
    // not be loaded in time we want to access this. Therefore, we're also using
    // [defaultToDeviceProtectedStorage] so that this defaults to DE storage, which will always be
    // available.
    fun sharedPreferences(@ApplicationContext ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)

    @Provides fun timeSource(): TimeSource.WithComparableMarks = TimeSource.Monotonic

    @Provides
    fun uiLatencyStatsManager(@ApplicationContext ctx: Context): UiLatencyStatsManager? =
        if (com.android.server.ui_latency_stats.Flags.uiLatencyStatsService()) {
            ctx.getSystemService(UiLatencyStatsManager::class.java)
        } else {
            null
        }
}

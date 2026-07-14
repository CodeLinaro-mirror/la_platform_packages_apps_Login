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

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.internal.util.FrameworkStatsLog
import com.android.login.domain.Constants.SHARED_PREF_NAME
import com.android.login.domain.MetricsImpl.Companion.METRICS_SENT_BOOT_HISTORY_KEY
import com.android.login.testutils.domain.FakeBootHistoryProvider
import com.android.login.testutils.domain.FakeStatsLogWriter
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MetricsTest {
    lateinit var sharedPreferences: SharedPreferences
    private val bootHistoryProvider = FakeBootHistoryProvider()
    private val statsLogWriter = FakeStatsLogWriter()
    lateinit var metrics: Metrics

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        sharedPreferences = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)
        metrics =
            MetricsImpl(
                context,
                sharedPreferences,
                bootHistoryProvider,
                statsLogWriter,
                /* uiLatencyStatsManager = */ null,
            )
    }

    fun setSharedPreferences(key: String, value: String) {
        val edit = sharedPreferences.edit()
        edit.putString(key, value)
        edit.apply()
    }

    @Test
    fun sendLauncherShownTimeStat_newBootHistory_sendsStats() {
        // The current boot history does not match with the one recorded in shared preferences
        val newBootHistory = "9760088977"
        val oldBootHistory = "1760088977"
        bootHistoryProvider.setBootHistory(newBootHistory)
        setSharedPreferences(METRICS_SENT_BOOT_HISTORY_KEY, oldBootHistory)

        // Send launcher shown time stat
        metrics.sendLauncherShownTimeStat(9770000000)

        // Then
        assertThat(statsLogWriter.loggedAtomId)
            .isEqualTo(FrameworkStatsLog.BOOT_TIME_EVENT_ELAPSED_TIME_REPORTED)
        assertThat(statsLogWriter.loggedEventId)
            .isEqualTo(FrameworkStatsLog.BOOT_TIME_EVENT_ELAPSED_TIME__EVENT__LAUNCHER_SHOWN)
        assertThat(statsLogWriter.loggedTime).isEqualTo(9770000000)
        assertThat(sharedPreferences.getString(METRICS_SENT_BOOT_HISTORY_KEY, ""))
            .isEqualTo(newBootHistory)
    }

    @Test
    fun sendLauncherShownTimeStat_sameBootHistory_doesNotSendStats() {
        // The current boot history matches with the one recorded in shared preferences
        val sameBootHistory = "1760088977"
        bootHistoryProvider.setBootHistory(sameBootHistory)
        setSharedPreferences(METRICS_SENT_BOOT_HISTORY_KEY, sameBootHistory)

        // Send launcher shown time stat
        metrics.sendLauncherShownTimeStat(9770000000)

        // Then
        assertThat(statsLogWriter.loggedAtomId).isNull()
        assertThat(statsLogWriter.loggedEventId).isNull()
        assertThat(statsLogWriter.loggedTime).isNull()
        assertThat(sharedPreferences.getString(METRICS_SENT_BOOT_HISTORY_KEY, ""))
            .isEqualTo(sameBootHistory)
    }
}

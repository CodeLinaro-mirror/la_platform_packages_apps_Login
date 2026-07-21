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

import android.annotation.WorkerThread
import android.content.Context
import android.content.SharedPreferences
import android.uilatencystats.UiLatencyStatsManager
import android.util.Log
import androidx.core.content.edit
import com.android.internal.util.FrameworkStatsLog
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

private const val TAG = "LoginAppMetrics"

interface Metrics {
    fun sendLauncherShownTimeStat(timestamp: Long)
}

interface BootHistoryProvider {
    fun getBootHistory(): String
}

interface StatsLogWriter {
    fun write(atomId: Int, eventId: Int, time: Long)
}

class SystemPropertiesBootHistoryProvider @Inject constructor() : BootHistoryProvider {

    private val bootTimeEpoch: String by lazy { readBootTimeEpoch() }

    override fun getBootHistory(): String = bootTimeEpoch

    @WorkerThread
    private fun readBootTimeEpoch(): String {
        var btime = ""
        try {
            java.io.File("/proc/stat").forEachLine { line ->
                if (line.startsWith("btime ")) {
                    btime = line.substringAfter("btime ").trim()
                }
            }
        } catch (e: java.io.IOException) {
            Log.e(TAG, "Failed to read /proc/stat", e)
        }
        return btime
    }
}

class FrameworkStatsLogWriter @Inject constructor() : StatsLogWriter {
    override fun write(atomId: Int, eventId: Int, time: Long) {
        FrameworkStatsLog.write(atomId, eventId, time)
    }
}

class MetricsImpl
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val sharedPreferences: SharedPreferences,
    private val bootHistoryProvider: BootHistoryProvider,
    private val statsLogWriter: StatsLogWriter,
    private val uiLatencyStatsManager: UiLatencyStatsManager?,
) : Metrics {

    companion object {
        const val METRICS_SENT_BOOT_HISTORY_KEY = "metrics_sent_boot_history"
    }

    // Whether the EVENT_LAUNCHER_SHOWN has been reported to UiLatencyStatsService for the current
    // app lifecycle. Used only if UiLatencyStatsService is available.
    private var isLauncherShownReported = false

    override fun sendLauncherShownTimeStat(timestamp: Long) {
        // if UiLatencyStatsService is available, delegate reporting the stat to the service.
        if (uiLatencyStatsManager != null) {
            if (!isLauncherShownReported) {
                uiLatencyStatsManager.reportEvent(
                    UiLatencyStatsManager.EVENT_LAUNCHER_SHOWN,
                    timestamp,
                )
                isLauncherShownReported = true
            }
            return
        }

        if (!tryMarkingBootAsReported()) {
            return
        }
        Log.i(TAG, "LAUNCHER_SHOWN at $timestamp.")
        statsLogWriter.write(
            FrameworkStatsLog.BOOT_TIME_EVENT_ELAPSED_TIME_REPORTED,
            FrameworkStatsLog.BOOT_TIME_EVENT_ELAPSED_TIME__EVENT__LAUNCHER_SHOWN,
            timestamp,
        )
    }

    /**
     * Checks if the current boot session has already been processed in this physical boot session.
     * If not, marks the boot as processed and returns true. If the current boot is already
     * processed, it returns false.
     */
    private fun tryMarkingBootAsReported(): Boolean {
        val currentBootHistory = bootHistoryProvider.getBootHistory()
        val lastBootHistory = sharedPreferences.getString(METRICS_SENT_BOOT_HISTORY_KEY, "")

        return if (currentBootHistory.isNotEmpty() && currentBootHistory == lastBootHistory) {
            false
        } else {
            sharedPreferences.edit {
                putString(METRICS_SENT_BOOT_HISTORY_KEY, currentBootHistory)
                apply()
            }
            true
        }
    }
}

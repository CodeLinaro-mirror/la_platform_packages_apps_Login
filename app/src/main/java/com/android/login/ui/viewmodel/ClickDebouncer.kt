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

package com.android.login.ui.viewmodel

import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class ClickDebouncer<T : Enum<T>>(
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic
) {
    val defaultDebounceTime = 1.seconds

    /**
     * [lastClickTimeMark] records when a particular click handler was executed for the last time
     */
    private val lastClickTimeMark: MutableMap<T, ComparableTimeMark> = mutableMapOf()

    fun onDebounceClick(
        onClick: () -> Unit,
        clickableIdentifier: T,
        debounceTimeDuration: Duration = defaultDebounceTime,
    ): () -> Unit {
        return {
            timeSource.markNow().let { currentTimeMark ->
                val lastTimeMark =
                    lastClickTimeMark[clickableIdentifier]
                        ?: (currentTimeMark - debounceTimeDuration)
                val latestTimeToDebounce = lastTimeMark + debounceTimeDuration
                if (latestTimeToDebounce.hasPassedNow()) {
                    lastClickTimeMark[clickableIdentifier] = currentTimeMark
                    onClick()
                }
            }
        }
    }
}

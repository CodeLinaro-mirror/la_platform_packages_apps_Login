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

package com.android.login.testutils.domain

import com.android.login.domain.BootHistoryProvider
import com.android.login.domain.StatsLogWriter

class FakeBootHistoryProvider() : BootHistoryProvider {
    private var history: String = ""

    override fun getBootHistory(): String {
        return history
    }

    fun setBootHistory(value: String) {
        history = value
    }
}

class FakeStatsLogWriter() : StatsLogWriter {
    var loggedAtomId: Int? = null
    var loggedEventId: Int? = null
    var loggedTime: Long? = null

    override fun write(atomId: Int, eventId: Int, time: Long) {
        loggedAtomId = atomId
        loggedEventId = eventId
        loggedTime = time
    }
}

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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Fake identifier of a clickable event */
enum class ClickableEventId {
    Event1,
    Event2,
}

@RunWith(AndroidJUnit4::class)
class ClickDebouncerTest {
    val timeSource = TestTimeSource()
    val clickDebouncer = ClickDebouncer<ClickableEventId>(timeSource)
    var functionExecutionCounter = 0

    @Before
    fun setUp() {
        functionExecutionCounter = 0
    }

    fun modelFunction() {
        functionExecutionCounter++
    }

    @Test
    fun onDebounceClick_debouncesClicksUnderTimeLimit() {
        clickDebouncer.onDebounceClick(::modelFunction, ClickableEventId.Event1)()
        timeSource += (clickDebouncer.defaultDebounceTime - 10.milliseconds)
        clickDebouncer.onDebounceClick(::modelFunction, ClickableEventId.Event1)()
        assertThat(functionExecutionCounter).isEqualTo(1)
    }

    @Test
    fun onDebounceClick_doesNotDebounceClicksUnderTimeLimitForDifferentIdentifiers() {
        clickDebouncer.onDebounceClick(::modelFunction, ClickableEventId.Event1)()
        timeSource += (clickDebouncer.defaultDebounceTime - 10.milliseconds)
        clickDebouncer.onDebounceClick(::modelFunction, ClickableEventId.Event2)()
        assertThat(functionExecutionCounter).isEqualTo(2)
    }

    @Test
    fun onDebounceClick_doesNotDebounceClicksOverTimeLimit() {
        clickDebouncer.onDebounceClick(::modelFunction, ClickableEventId.Event1)()
        timeSource += (clickDebouncer.defaultDebounceTime + 10.milliseconds)
        clickDebouncer.onDebounceClick(::modelFunction, ClickableEventId.Event2)()
        assertThat(functionExecutionCounter).isEqualTo(2)
    }
}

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

import android.view.Display.DEFAULT_DISPLAY
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.login.testutils.domain.FakeAccessibilityInteractor
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/** Test suite for [AccessibilityViewModel]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class AccessibilityViewModelTest {
    private var testScope = TestScope(UnconfinedTestDispatcher())
    private val fakeAccessibilityInteractor = FakeAccessibilityInteractor()
    private val viewModel = AccessibilityViewModel(fakeAccessibilityInteractor)

    @Test
    fun showAccessibilityDialog_callsInteractor() = testScope.runTest {
        viewModel.showAccessibilityDialog(DEFAULT_DISPLAY)

        assertThat(fakeAccessibilityInteractor.showAccessibilityDialogCallArgs)
            .isEqualTo(listOf(DEFAULT_DISPLAY))
    }
}

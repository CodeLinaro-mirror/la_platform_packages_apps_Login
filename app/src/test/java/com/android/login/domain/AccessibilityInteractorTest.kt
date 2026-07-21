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

import android.app.Application
import android.content.Context
import android.view.Display.DEFAULT_DISPLAY
import android.view.Display.INVALID_DISPLAY
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.internal.accessibility.common.ShortcutChooserDialogConstants
import com.android.internal.accessibility.common.ShortcutConstants.UserShortcutType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowApplication

/** Test suite for [AccessibilityInteractor]. */
@RunWith(AndroidJUnit4::class)
@ExperimentalCoroutinesApi
class AccessibilityInteractorTest {

    private var testScope = TestScope(UnconfinedTestDispatcher())

    private val appContext: Context = ApplicationProvider.getApplicationContext()
    private val underTest: AccessibilityInteractor = AccessibilityInteractorImpl(appContext)

    @Test
    fun showAccessibilityDialog_sendsIntent() = testScope.runTest {
        val displayId = DEFAULT_DISPLAY + 2

        underTest.showAccessibilityDialog(displayId)

        with(shadowOf(appContext as Application) as ShadowApplication) {
            assertThat(broadcastIntents).hasSize(1)
            broadcastIntents[0].let { intent ->
                assertThat(intent.`package`).isEqualTo(AccessibilityInteractorImpl.INTENT_PACKAGE)
                assertThat(intent.action).isEqualTo(AccessibilityInteractorImpl.INTENT_ACTION)
                assertThat(
                        intent.getIntExtra(
                            ShortcutChooserDialogConstants.SHORTCUT_TYPE,
                            UserShortcutType.DEFAULT,
                        )
                    )
                    .isEqualTo(UserShortcutType.QUICK_ACCESS)
                assertThat(
                        intent.getIntExtra(
                            ShortcutChooserDialogConstants.DISPLAY_ID,
                            INVALID_DISPLAY,
                        )
                    )
                    .isEqualTo(displayId)
            }
        }
    }
}

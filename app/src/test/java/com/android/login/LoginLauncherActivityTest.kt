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

package com.android.login

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.junit.rules.SetSystemPropertyRule
import org.robolectric.shadows.ShadowProcess

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class LoginLauncherActivityTest {

    @get:Rule var hiltRule = HiltAndroidRule(this)
    @get:Rule var setSystemPropertyRule = SetSystemPropertyRule()

    @Before
    fun setUp() {
        hiltRule.inject()
        // Robolectric by default creates Activity contexts without an associated Display.
        // This property ensures the Activity context is attached to a simulated display,
        // preventing UnsupportedOperationException when code calls Context#getDisplay().
        setSystemPropertyRule.set("robolectric.createActivityContexts", "true")
    }

    private fun simulateUser(userId: Int) {
        ShadowProcess.setUid(
            userId * UserHandle.PER_USER_RANGE + Process.FIRST_APPLICATION_UID + 10
        )
    }

    @Test
    fun onCreate_systemUser_activityIsSuccessfullyStarted() {
        // Ensure we run in the system user context
        simulateUser(UserHandle.USER_SYSTEM)

        ActivityScenario.launch(LoginLauncherActivity::class.java).use {
            assertThat(it.state).isEqualTo(Lifecycle.State.RESUMED)
        }
    }

    @Test
    fun onCreate_nonSystemUser_activityIsDestroyedAndDisabled() {
        // Simulate non-system user (e.g. 10)
        simulateUser(10)

        ActivityScenario.launch(LoginLauncherActivity::class.java).use {
            assertWithMessage("activity state").that(it.state).isEqualTo(Lifecycle.State.DESTROYED)
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val componentName = ComponentName(context, LoginLauncherActivity::class.java)
        val enabledSetting = context.packageManager.getComponentEnabledSetting(componentName)
        assertWithMessage("component enabled setting")
            .that(enabledSetting)
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
    }
}

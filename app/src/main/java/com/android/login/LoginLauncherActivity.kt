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
 * See the License for the specific language governing permissions a2nd
 * limitations under the License.
 */

package com.android.login

import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.os.UserHandle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.android.compose.theme.PlatformTheme
import com.android.login.domain.Metrics
import com.android.login.ui.LoginContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * [LoginLauncherActivity] is the default [ComponentActivity] that is launched as part of launching
 * Login.
 *
 * It displays a list of personae that exist on the device - which the user can log into by going
 * through an authentication flow. Additionally, it also allows for the addition of more personae,
 * and optionally launching Guest sessions.
 */
@AndroidEntryPoint(ComponentActivity::class)
class LoginLauncherActivity : Hilt_LoginLauncherActivity() {
    companion object {
        private const val TAG = "LoginLauncherActivity"
    }

    @Inject lateinit var metrics: Metrics
    // Remember if we already launched async tasks not to pile up multiple tasks.
    private var sentLauncherShownTimeStat = false

    override fun onResume() {
        super.onResume()
        // onResume is called after the rendering is done. So, report the shown time here.
        if (!sentLauncherShownTimeStat) {
            val shownTime = SystemClock.elapsedRealtime()
            sentLauncherShownTimeStat = true
            lifecycleScope.launch { metrics.sendLauncherShownTimeStat(shownTime) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Log.d(TAG, "onCreate() for user #$userId")

        if (userId != UserHandle.USER_SYSTEM) {
            Log.w(TAG, "Activity launch blocked (and disabled) for user #$userId")
            packageManager.setComponentEnabledSetting(
                componentName,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
            finish()
            return
        }

        setContent {
            PlatformTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(
                        LocalRippleThemeConfiguration provides
                            RippleDefaults.InsetFocusRingRippleThemeConfiguration
                    ) {
                        LoginContent()
                    }
                }
            }
        }
    }
}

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

import android.app.ActivityManager
import android.content.Context
import android.os.SystemProperties
import android.view.WindowManager
import androidx.annotation.Keep
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.function.Consumer
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * [LoginAppearanceViewModel] manages the appearance state of the Login UI.
 *
 * This includes determining whether the device currently supports cross-window blur. The
 * implementation for checking blur support closely mirrors what SystemUI does for the shade and the
 * bouncer (e.g., in `WindowRootViewBlurRepository`), taking into account both the [WindowManager]
 * state and high-end graphics capabilities.
 */
@HiltViewModel
class LoginAppearanceViewModel
@Inject
@Keep
constructor(
    @ApplicationContext private val context: Context,
    private val windowManager: WindowManager,
) : ViewModel() {
    private val isCrossWindowBlurEnabled = callbackFlow {
        val listener = Consumer<Boolean> { isEnabled -> trySend(isEnabled) }
        windowManager.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
        trySend(windowManager.isCrossWindowBlurEnabled)

        awaitClose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
    }

    private fun isBlurAllowed(): Boolean {
        return ActivityManager.isHighEndGfx() &&
            !SystemProperties.getBoolean("persist.sysui.disableBlur", false)
    }

    val isBlurSupported: StateFlow<Boolean> =
        isCrossWindowBlurEnabled
            .map { isCrossWindowBlurEnabled -> isBlurAllowed() && isCrossWindowBlurEnabled }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(),
                initialValue = isBlurAllowed() && windowManager.isCrossWindowBlurEnabled,
            )
}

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

import androidx.annotation.Keep
import androidx.lifecycle.ViewModel
import com.android.login.domain.AccessibilityInteractor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * [AccessibilityViewModel] is a [ViewModel] for managing the state of the Accessibility button.
 * This ViewModel handles the visibility of the button and forwards its interaction to the
 * interactor.
 */
@HiltViewModel
class AccessibilityViewModel
@Inject
@Keep
constructor(private val accessibilityInteractor: AccessibilityInteractor) : ViewModel() {
    /**
     * Shows the accessibility dialog on the given display.
     *
     * @param displayId The display ID to show the accessibility dialog on.
     */
    fun showAccessibilityDialog(displayId: Int) {
        accessibilityInteractor.showAccessibilityDialog(displayId)
    }
}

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

import android.content.Context
import android.content.Intent
import androidx.annotation.VisibleForTesting
import com.android.internal.accessibility.common.ShortcutChooserDialogConstants
import com.android.internal.accessibility.common.ShortcutConstants.UserShortcutType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** [AccessibilityInteractor] is an interface for interacting with accessibility functionality. */
interface AccessibilityInteractor {
    /**
     * Shows the accessibility dialog on the given display.
     *
     * @param displayId The display ID to show the accessibility dialog on.
     */
    fun showAccessibilityDialog(displayId: Int)
}

class AccessibilityInteractorImpl
@Inject
constructor(@param:ApplicationContext private val appContext: Context) : AccessibilityInteractor {
    @VisibleForTesting
    companion object {
        const val INTENT_PACKAGE = "com.android.systemui"
        const val INTENT_ACTION =
            "com.android.systemui.action.LAUNCH_ACCESSIBILITY_SHORTCUT_CHOOSER_DIALOG"
    }

    override fun showAccessibilityDialog(displayId: Int) {
        appContext.sendBroadcast(
            Intent().apply {
                setPackage(INTENT_PACKAGE)
                setAction(INTENT_ACTION)
                putExtra(
                    ShortcutChooserDialogConstants.SHORTCUT_TYPE,
                    UserShortcutType.QUICK_ACCESS,
                )
                putExtra(ShortcutChooserDialogConstants.DISPLAY_ID, displayId)
            }
        )
    }
}

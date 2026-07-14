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

import android.annotation.UserIdInt
import android.graphics.Bitmap
import com.android.login.domain.PersonaSelectionScreenInteractor

/**
 * [PersonaPodViewModel] abstracts the UI state of a persona pod and its interactions on the
 * [PersonaSelectionScreen].
 */
class PersonaPodViewModel(
    @UserIdInt val userId: Int,
    val name: String,
    private val personaSelectionScreenInteractor: PersonaSelectionScreenInteractor,
    private val clickDebouncer: ClickDebouncer<ClickableIdentifier>,
    private val onPersonaSelected: (Int) -> Unit,
) {
    suspend fun getUserImage(isLightMode: Boolean): Bitmap {
        return personaSelectionScreenInteractor.getUserImage(userId, isLightMode)
    }

    fun selectPersona() {
        onPersonaSelected(userId)
    }

    fun selectPersonaDebounced() =
        clickDebouncer.onDebounceClick(::selectPersona, ClickableIdentifier.Persona)()
}

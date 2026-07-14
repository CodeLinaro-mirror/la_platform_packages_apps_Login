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

import com.android.login.domain.PersonaModel
import com.android.login.domain.PersonaSelectionScreenInteractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * [PersonaPodSelectorViewModel] abstracts the UI state of a collection of personae and allows
 * selecting one of them.
 *
 * @param onPersonaSelected Callback invoked when a persona is selected. The parameter is the unique
 *   identifier of the selected persona - typically a userId.
 */
class PersonaPodSelectorViewModel(
    private val personaSelectionScreenInteractor: PersonaSelectionScreenInteractor,
    private val flowScope: CoroutineScope,
    private val clickDebouncer: ClickDebouncer<ClickableIdentifier>,
    private val onPersonaSelected: (Int) -> Unit,
) {

    val personae: StateFlow<List<PersonaPodViewModel>> =
        personaSelectionScreenInteractor.personae
            .map { personaList -> personaList.map { toPersonaPodViewModel(it) } }
            .stateIn(
                scope = flowScope,
                started = SharingStarted.WhileSubscribed(),
                initialValue = emptyList(),
            )

    private fun toPersonaPodViewModel(persona: PersonaModel) =
        PersonaPodViewModel(
            userId = persona.id,
            name = persona.name,
            personaSelectionScreenInteractor = personaSelectionScreenInteractor,
            clickDebouncer = clickDebouncer,
            onPersonaSelected = onPersonaSelected,
        )
}

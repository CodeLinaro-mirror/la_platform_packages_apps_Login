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

import android.content.Context
import android.os.UserHandle
import android.util.Log
import androidx.annotation.Keep
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.login.domain.PersonaSelectionScreenInteractor
import com.android.login.res.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Unique identifier of a clickable element for debouncing double clicks */
enum class ClickableIdentifier {
    Accessibility,
    AddGuest,
    AddPerson,
    Persona,
}

/** Represents the UI state of the persona selection screen. */
enum class UiState {
    /* Default state, persona selection screen is visible. */
    PERSONA_SELECTION,
    /** Animating out the persona selection screen before a state transition. */
    HIDDEN,
    /** Showing nothing but a loading indicator while a user creation is in progress. */
    LOADING,
}

/**
 * [PersonaSelectionScreenViewModel] is a [ViewModel] that represents a collection of personae on
 * the device, and allows picking a persona to log in, or creating a new persona with subsequent
 * login.
 */
@HiltViewModel
class PersonaSelectionScreenViewModel
@Inject
@Keep
constructor(
    @ApplicationContext private val appContext: Context,
    private val personaSelectionScreenInteractor: PersonaSelectionScreenInteractor,
    private val timeSource: TimeSource.WithComparableMarks,
    private val clickDebouncer: ClickDebouncer<ClickableIdentifier>,
) : ViewModel() {
    companion object {
        private const val TAG = "PersonaSelectionScreenViewModel"

        val EXIT_ANIMATION_DURATION = 100.milliseconds
        val ENTER_ANIMATION_DURATION = 200.milliseconds

        /** Minimum duration for which the loading indicator should be shown. */
        val MIN_LOADING_DURATION = 1000.milliseconds
    }

    val personaPodSelectorViewModel =
        PersonaPodSelectorViewModel(
            personaSelectionScreenInteractor = personaSelectionScreenInteractor,
            flowScope = viewModelScope,
            clickDebouncer = clickDebouncer,
            onPersonaSelected = ::loginAsExistingPersona,
        )

    val isPersonaAdditionAllowed: StateFlow<Boolean> =
        personaSelectionScreenInteractor.isPersonaAdditionAllowed.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(),
            initialValue = false,
        )

    val isGuestAdditionAllowed: StateFlow<Boolean> =
        personaSelectionScreenInteractor.isGuestAdditionAllowed.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(),
            initialValue = false,
        )

    private val _uiState = MutableStateFlow(UiState.PERSONA_SELECTION)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            personaSelectionScreenInteractor.currentUserId.collect { currentUserId ->
                // Always ensure that the UI is HIDDEN when we enter a session (login app is
                // covered by UserSwitchingDialog at this point) so that we can reshow it with
                // animation when coming back to the login screen.
                if (currentUserId != UserHandle.USER_SYSTEM && _uiState.value != UiState.HIDDEN) {
                    Log.d(TAG, "User session started, hiding UI.")
                    _uiState.value = UiState.HIDDEN
                }
                // Reshow UI with animation when coming back to the login screen.
                if (currentUserId == UserHandle.USER_SYSTEM && _uiState.value == UiState.HIDDEN) {
                    Log.d(TAG, "Back to login screen, showing UI.")
                    _uiState.value = UiState.PERSONA_SELECTION
                }
            }
        }
    }

    /** Log in as an existing persona. */
    fun loginAsExistingPersona(userId: Int) {
        viewModelScope.launch {
            _uiState.value = UiState.HIDDEN
            delay(EXIT_ANIMATION_DURATION)
            val result = personaSelectionScreenInteractor.loginAsExistingPersona(userId)
            if (!result) {
                _uiState.value = UiState.PERSONA_SELECTION
            }
        }
    }

    /** Creates a new persona and logs into it. */
    fun createAndLoginToNewPersona() {
        // Actual username will be set during SetupWizard, but this value will be used for the
        // UserSwitchingDialog once while switching to the new user to start SetupWizard.
        val name = appContext.getString(R.string.new_user_name)
        createUserAndLogin { personaSelectionScreenInteractor.createNewPersona(name) }
    }

    /** Creates a new user and logs into it. */
    fun startNewGuestSession() {
        createUserAndLogin { personaSelectionScreenInteractor.createGuestUser() }
    }

    private fun createUserAndLogin(createUser: suspend () -> Int?) = viewModelScope.launch {
        _uiState.value = UiState.LOADING
        // We already start creating a user while the animations are playing (i.e. no delay()
        // below), so we need to account for that additional delay before the loading indicator
        // becomes visible.
        val animationDuration = EXIT_ANIMATION_DURATION + ENTER_ANIMATION_DURATION
        val minDuration = MIN_LOADING_DURATION + animationDuration

        val startTime = timeSource.markNow()
        val userId = createUser()
        val elapsedTime = startTime.elapsedNow()

        var result = false
        if (userId != null) {
            // Ensure that we show the loading indicator for at least MIN_LOADING_DURATION
            // before switching users. This is to avoid the loading indicator just flashing for
            // a split second.
            if (elapsedTime < minDuration) {
                delay((minDuration - elapsedTime).inWholeMilliseconds)
            }

            _uiState.value = UiState.HIDDEN
            delay(EXIT_ANIMATION_DURATION)

            result = personaSelectionScreenInteractor.loginAsExistingPersona(userId)
        }
        if (!result) {
            // Failed to create or switch to the new user, reset UI state.
            _uiState.value = UiState.PERSONA_SELECTION
        }
    }

    /** New user creation with click debounce. */
    fun createAndLoginToNewPersonaDebounced() =
        clickDebouncer.onDebounceClick(
            ::createAndLoginToNewPersona,
            ClickableIdentifier.AddPerson,
        )()

    /** Guest session start with click debounce */
    fun startNewGuestSessionDebounced() =
        clickDebouncer.onDebounceClick(::startNewGuestSession, ClickableIdentifier.AddGuest)()
}

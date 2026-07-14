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

package com.android.login.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.login.res.R
import com.android.login.ui.viewmodel.AccessibilityViewModel
import com.android.login.ui.viewmodel.PersonaSelectionScreenViewModel
import com.android.login.ui.viewmodel.UiState
import com.android.login.ui.views.PersonaPodSelector
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Class to hold data for constructing an Icon. */
class IconData(val imageVector: ImageVector, val contentDescription: String)

private object PersonaSelectionScreenConstants {
    val ANIMATION_OFFSET_DP = 24.dp
}

/** [PersonaSelectionScreen] is the default screen shown by the Login app. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PersonaSelectionScreen(
    viewModel: PersonaSelectionScreenViewModel = hiltViewModel(),
    accessibilityViewModel: AccessibilityViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val isPersonaAdditionAllowed: Boolean by
        viewModel.isPersonaAdditionAllowed.collectAsStateWithLifecycle()
    val isGuestAdditionAllowed: Boolean by
        viewModel.isGuestAdditionAllowed.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val displayId = remember(context) { context.display.displayId }

    val uiState: UiState by viewModel.uiState.collectAsStateWithLifecycle()
    val previousUiState = remember { mutableStateOf(uiState) }
    val personaSelectionAlpha = remember {
        Animatable(if (uiState == UiState.PERSONA_SELECTION) 1f else 0f)
    }
    val personaSelectionOffset = remember {
        Animatable(
            if (uiState == UiState.PERSONA_SELECTION) 0.dp
            else PersonaSelectionScreenConstants.ANIMATION_OFFSET_DP,
            Dp.VectorConverter,
        )
    }
    val loadingIndicatorAlpha = remember { Animatable(if (uiState == UiState.LOADING) 1f else 0f) }

    LaunchedEffect(uiState) {
        handleUiStateChange(
            uiState,
            previousUiState,
            personaSelectionAlpha,
            personaSelectionOffset,
            loadingIndicatorAlpha,
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        val scrollState = rememberScrollState()
        Scaffold(
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = personaSelectionAlpha.value },
            containerColor = Color.Transparent,
            bottomBar = {
                BottomBar(
                    onAccessibilityButtonClick = {
                        accessibilityViewModel.showAccessibilityDialog(displayId)
                    },
                    onAddPersonaButtonClick = viewModel::createAndLoginToNewPersonaDebounced,
                    isPersonaAdditionAllowed = isPersonaAdditionAllowed,
                    onStartGuestSessionButtonClick = viewModel::startNewGuestSessionDebounced,
                    isGuestSessionEnabled = isGuestAdditionAllowed,
                    showScrollDivider = scrollState.value < scrollState.maxValue,
                )
            },
        ) { innerPadding ->
            val bottomBarHeight = innerPadding.calculateBottomPadding()
            // Intentionally not applying any padding here. Due to the missing TopBar, Scaffold
            // would normally apply systemBarInsets as top padding here, which isn't needed. The
            // bottom padding (to account for [BottomBar]) is handled internally by
            // [PersonaPodSelector] instead.
            PersonaPodSelector(
                viewModel.personaPodSelectorViewModel,
                bottomBarHeight,
                modifier = Modifier.fillMaxSize(),
                podOffset = personaSelectionOffset.value,
                scrollState = scrollState,
            )
        }

        if (loadingIndicatorAlpha.value > 0f) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingIndicator(
                    modifier =
                        Modifier.size(
                                54.dp *
                                    (LoadingIndicatorDefaults.ContainerWidth /
                                        LoadingIndicatorDefaults.IndicatorSize)
                            )
                            .graphicsLayer { alpha = loadingIndicatorAlpha.value }
                )
            }
        }
    }
}

/** [BottomBar] is the set of bottom buttons and messages on [PersonaSelectionScreen]. */
@Composable
fun BottomBar(
    onAccessibilityButtonClick: () -> Unit,
    onStartGuestSessionButtonClick: () -> Unit,
    onAddPersonaButtonClick: () -> Unit,
    isGuestSessionEnabled: Boolean,
    isPersonaAdditionAllowed: Boolean,
    showScrollDivider: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showScrollDivider) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
        Row(
            modifier = Modifier.height(IntrinsicSize.Min).fillMaxWidth().padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(space = 8.dp, alignment = Alignment.End),
            verticalAlignment = Alignment.Bottom,
        ) {
            BottomBarButtonWithIcon(
                iconData =
                    IconData(
                        imageVector = Icons.Default.AccessibilityNew,
                        contentDescription =
                            stringResource(R.string.accessibility_button_description),
                    ),
                onClick = onAccessibilityButtonClick,
                enabled = true,
            )
            BottomBarButtonWithText(
                text = stringResource(R.string.start_guest_session_button_label),
                onClick = onStartGuestSessionButtonClick,
                enabled = isGuestSessionEnabled,
            )
            BottomBarButtonWithText(
                text = stringResource(R.string.add_persona_button_label),
                onClick = onAddPersonaButtonClick,
                enabled = isPersonaAdditionAllowed,
            )
        }
    }
}

/**
 * [BottomBarButtonWithIcon] is a button in the bottom bar on [PersonaSelectionScreen] with icon
 * content.
 */
@Composable
fun BottomBarButtonWithIcon(iconData: IconData, onClick: () -> Unit, enabled: Boolean) {
    BottomBarButton(onClick = onClick, enabled = enabled, verticalPadding = 14.dp) {
        Icon(imageVector = iconData.imageVector, contentDescription = iconData.contentDescription)
    }
}

/**
 * [BottomBarButtonWithText] is a button in the bottom bar on [PersonaSelectionScreen] with text
 * content.
 */
@Composable
fun BottomBarButtonWithText(text: String, onClick: () -> Unit, enabled: Boolean) {
    BottomBarButton(onClick = onClick, enabled = enabled) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * [BottomBarButton] is a helper function to create a button in the bottom bar on
 * [PersonaSelectionScreen] with custom content.
 */
@Composable
private fun BottomBarButton(
    onClick: () -> Unit,
    enabled: Boolean,
    verticalPadding: Dp = 16.dp,
    content: @Composable RowScope.() -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = verticalPadding),
        modifier = Modifier.fillMaxHeight(),
        content = content,
    )
}

@Preview
@Composable
fun BottomBarButtonWithTextPreview() {
    BottomBarButtonWithText(text = "Sample text", onClick = {}, enabled = false)
}

private suspend fun handleUiStateChange(
    uiState: UiState,
    previousUiState: MutableState<UiState>,
    personaSelectionAlpha: Animatable<Float, AnimationVector1D>,
    personaSelectionOffset: Animatable<Dp, AnimationVector1D>,
    loadingIndicatorAlpha: Animatable<Float, AnimationVector1D>,
) = coroutineScope {
    if (uiState == previousUiState.value) {
        // This happens whenever the entire UI is recomposed (first draw or config change like
        // screen rotation).
        return@coroutineScope
    }

    // Hide the previous UI state.
    when (previousUiState.value) {
        UiState.PERSONA_SELECTION -> {
            hideAnimation(personaSelectionAlpha, personaSelectionOffset)
        }
        UiState.LOADING -> {
            hideAnimation(loadingIndicatorAlpha)
        }
        UiState.HIDDEN -> {
            // Do nothing.
        }
    }

    // Show the new UI state.
    when (uiState) {
        UiState.PERSONA_SELECTION -> {
            showAnimation(personaSelectionAlpha, personaSelectionOffset)
        }
        UiState.LOADING -> {
            showAnimation(loadingIndicatorAlpha)
        }
        UiState.HIDDEN -> {
            // Do nothing.
        }
    }
    previousUiState.value = uiState
}

/** Hides the composable with a fade-out and optional slide-up animation. */
private suspend fun hideAnimation(
    alpha: Animatable<Float, AnimationVector1D>,
    offset: Animatable<Dp, AnimationVector1D>? = null,
) = coroutineScope {
    val animateOffset = offset != null

    // Initial state.
    alpha.snapTo(1f)
    if (animateOffset) offset.snapTo(0.dp)

    // Target state.
    val alphaJob = launch {
        alpha.animateTo(
            0f,
            animationSpec =
                tween<Float>(
                    durationMillis =
                        PersonaSelectionScreenViewModel.EXIT_ANIMATION_DURATION.inWholeMilliseconds
                            .toInt()
                ),
        )
    }
    val offsetJob =
        if (animateOffset) {
            launch {
                offset.animateTo(
                    -PersonaSelectionScreenConstants.ANIMATION_OFFSET_DP,
                    animationSpec =
                        tween<Dp>(
                            durationMillis =
                                PersonaSelectionScreenViewModel.EXIT_ANIMATION_DURATION
                                    .inWholeMilliseconds
                                    .toInt()
                        ),
                )
            }
        } else null
    alphaJob.join()
    if (animateOffset) offsetJob?.join()
}

/** Shows the composable with a fade-in and optional slide-up animation. */
private suspend fun showAnimation(
    alpha: Animatable<Float, AnimationVector1D>,
    offset: Animatable<Dp, AnimationVector1D>? = null,
) = coroutineScope {
    val animateOffset = offset != null

    // Initial state.
    alpha.snapTo(0f)
    if (animateOffset) offset.snapTo(PersonaSelectionScreenConstants.ANIMATION_OFFSET_DP)

    // Target state.
    val alphaJob = launch {
        alpha.animateTo(
            1f,
            animationSpec =
                tween<Float>(
                    durationMillis =
                        PersonaSelectionScreenViewModel.ENTER_ANIMATION_DURATION.inWholeMilliseconds
                            .toInt()
                ),
        )
    }
    val offsetJob =
        if (animateOffset) {
            launch {
                offset.animateTo(
                    0.dp,
                    animationSpec =
                        tween<Dp>(
                            durationMillis =
                                PersonaSelectionScreenViewModel.ENTER_ANIMATION_DURATION
                                    .inWholeMilliseconds
                                    .toInt()
                        ),
                )
            }
        } else null
    alphaJob.join()
    if (animateOffset) offsetJob?.join()
}

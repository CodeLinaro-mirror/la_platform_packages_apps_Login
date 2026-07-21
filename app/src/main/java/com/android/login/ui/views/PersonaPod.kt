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

package com.android.login.ui.views

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import com.android.login.res.R
import com.android.login.ui.viewmodel.PersonaPodViewModel

object PersonaConstants {
    /** Duration for the avatar's clip shape morph animation on hover. */
    const val HOVER_ANIMATION_DURATION_MS = 150
}

/** [PersonaPod] is a selectable representation of a persona on [PersonaSelectionScreen]. */
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun PersonaPod(
    viewModel: PersonaPodViewModel,
    personaPodSize: PersonaPodSize,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val isHovered by interactionSource.collectIsHoveredAsState()
    val hoverAnimationProgress: Float by
        animateFloatAsState(
            targetValue = if (isHovered) 1f else 0f,
            animationSpec = tween(durationMillis = PersonaConstants.HOVER_ANIMATION_DURATION_MS),
        )
    val hoverMorph = Morph(MaterialShapes.Circle, MaterialShapes.Cookie12Sided)

    val isLightMode = !isSystemInDarkTheme()
    val imageState =
        produceState<Bitmap?>(initialValue = null, isLightMode, viewModel) {
            value = viewModel.getUserImage(isLightMode)
        }
    val image = imageState.value

    // NOTE: In order to choose a [personaPodSize] for the current display size and persona pod
    // count, [determineLayout] needs to be able to query the preferred size of a [PersonaPod]
    // using the [preferredSizeOfPersonaPod] function.
    // When you make layout changes to the [PersonaPod], make sure that [preferredSizeOfPersonaPod]
    // is up to date.
    // The test case [preferredSizeOfPersonaPod_matchesPersonaPodSize] ensures that the sizes match.
    Column(
        modifier =
            modifier.clickable(
                onClick = viewModel::selectPersonaDebounced,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val clipToSize = MorphPolygonShape(hoverMorph, hoverAnimationProgress)
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = stringResource(R.string.persona_content_description),
                modifier = Modifier.size(personaPodSize.avatarSize()).clip(clipToSize),
            )
        } else {
            Box(
                modifier =
                    Modifier.size(personaPodSize.avatarSize())
                        .clip(clipToSize)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
        }
        Spacer(Modifier.height(personaPodSize.avatarToNameGap()))
        PersonaName(personaPodSize, viewModel.name, interactionSource)
    }
}

/** The label below the persona's avatar that displays the persona's name. */
@Composable
fun PersonaName(
    personaPodSize: PersonaPodSize,
    name: String,
    interactionSource: InteractionSource,
) {
    val shape = RoundedCornerShape(360.dp)
    Box(
        Modifier.widthIn(max = personaPodSize.avatarSize())
            .padding(vertical = personaPodSize.nameVPaddingOutsideButton())
            .clip(shape)
            .background(color = MaterialTheme.colorScheme.surfaceContainer)
            .indication(interactionSource, ripple(focusRingShape = shape))
            .padding(
                vertical = personaPodSize.nameVPaddingInButton(),
                horizontal = personaPodSize.nameHPaddingInButton(),
            )
            .requiredHeight(personaPodSize.nameTextHeight()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            maxLines = 1,
            softWrap = false,
            style = personaPodSize.nameTextStyle(),
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Returns a [Shape], which is a partial morph (defined by [percentage]) between the two shapes from
 * [morph]
 */
class MorphPolygonShape(private val morph: Morph, private val percentage: Float) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val matrix = Matrix()
        matrix.scale(size.width, size.height)
        val path = morph.toPath(progress = percentage).asComposePath()
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

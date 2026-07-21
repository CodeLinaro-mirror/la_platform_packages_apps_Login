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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.login.ui.viewmodel.PersonaPodSelectorViewModel
import com.android.login.ui.viewmodel.PersonaPodViewModel

private object PersonaPodSelectorConstants {
    // Vertical space between [PersonaPodSelector]'s rows
    val ROW_SPACING = 48.dp

    // Horizontal space between [PersonaPodSelector]'s columns
    val COLUMN_SPACING = 40.dp

    // Outer paddings for the [PersonaPodSelector]
    val VERTICAL_PADDING = ROW_SPACING * 1.5f
    val HORIZONTAL_PADDING_WIDE = COLUMN_SPACING * 4.5f
    val HORIZONTAL_PADDING_NARROW = COLUMN_SPACING * 3

    // Assuming a single [PersonaPod]] with size [PersonaPodSize.LARGE] would be centered in the
    // middle of the screen, the [PersonaPod] would need to be offset by this amount so that the
    // avatar image of the [PersonaPod] is perfectly aligned with the avatar image of
    // [UserSwitchingDialog].
    // To compute this value manually, we need to compare the [PersonaPod] here with equivalent
    // element on [UserSwitchingDialog] and compute the difference in distance between the top of
    // the avatar image and the center of the element.
    // The distance for the equivalent element on [UserSwitchingDialog] is 13dp larger, therefore
    // the [PersonaPod] needs to be moved up by 13dp.
    val USER_SWITCHING_DIALOG_OFFSET = -13.dp
}

/**
 * [PersonaPodSelector] displays a list of persona pods on the device that humans can select from.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonaPodSelector(
    viewModel: PersonaPodSelectorViewModel,
    bottomBarHeight: Dp,
    modifier: Modifier = Modifier,
    podOffset: Dp = 0.dp,
    scrollState: ScrollState = rememberScrollState(),
) {
    val personae: List<PersonaPodViewModel> by
        viewModel.personae.collectAsStateWithLifecycle(initialValue = emptyList())

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Padding of the "pod selector grid".
        val topPadding = PersonaPodSelectorConstants.VERTICAL_PADDING
        val bottomPadding = bottomBarHeight + PersonaPodSelectorConstants.VERTICAL_PADDING
        val horizontalPadding =
            if (maxWidth >= maxHeight) PersonaPodSelectorConstants.HORIZONTAL_PADDING_WIDE
            else PersonaPodSelectorConstants.HORIZONTAL_PADDING_NARROW

        val layout =
            determineLayout(
                personae.size,
                maxWidth - horizontalPadding * 2,
                maxHeight - topPadding - bottomPadding,
            )

        val personaChunks = personae.chunked(layout.podsPerRow.coerceAtLeast(1))

        val density = LocalDensity.current
        val bottomBarHeightPx = with(density) { bottomBarHeight.roundToPx() }
        val topPaddingPx = with(density) { topPadding.roundToPx() }
        val bottomPaddingPx = with(density) { bottomPadding.roundToPx() }
        val horizontalPaddingPx = with(density) { horizontalPadding.roundToPx() }
        val userSwitchingDialogOffsetPx =
            with(density) { PersonaPodSelectorConstants.USER_SWITCHING_DIALOG_OFFSET.roundToPx() }
        val viewportHeightPx = with(density) { maxHeight.roundToPx() }
        val viewportWidthPx = with(density) { maxWidth.roundToPx() }

        val clipShape = remember(bottomBarHeightPx) { createBottomBarClipShape(bottomBarHeightPx) }

        Layout(
            content = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement =
                        Arrangement.spacedBy(PersonaPodSelectorConstants.ROW_SPACING),
                    modifier = Modifier.offset(y = podOffset),
                ) {
                    personaChunks.forEach { personaRow ->
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(PersonaPodSelectorConstants.COLUMN_SPACING)
                        ) {
                            personaRow.forEach {
                                PersonaPod(viewModel = it, personaPodSize = layout.podSize)
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize().clip(clipShape).verticalScroll(scrollState),
        ) { measurables, constraints ->
            // If small enough to not need scrolling, vertically center the elements in
            // [PersonaPodSelectorScreen] even though the content area has different paddings for
            // top and bottom (to adjust for the [BottomBar]). When scrolling is needed, ensure
            // the top and bottom padding are applied to prevent [BottomBar] overlapping the
            // [PersonaPod]s.

            val columnConstraints =
                constraints.copy(
                    minWidth = 0,
                    maxWidth = (viewportWidthPx - horizontalPaddingPx * 2).coerceAtLeast(0),
                    minHeight = 0,
                    maxHeight = Constraints.Infinity,
                )
            val placeable = measurables[0].measure(columnConstraints)
            val contentHeight = placeable.height
            val contentWidth = placeable.width

            val paddedContentHeight = contentHeight + topPaddingPx + bottomPaddingPx

            // For a single row of large pods, apply a vertical offset so they are aligned with the
            // avatar on the [UserSwitchingDialog].
            val isSingleLargeRow = personaChunks.size == 1 && layout.podSize == PersonaPodSize.LARGE
            val verticalOffsetPx = if (isSingleLargeRow) userSwitchingDialogOffsetPx else 0

            // Center the content inside the entire PersonaSelectionScreen (viewportHeightPx)
            val centerY = (viewportHeightPx - contentHeight) / 2 + verticalOffsetPx

            val isScrollable = paddedContentHeight > viewportHeightPx

            val layoutHeight =
                if (isScrollable) {
                    paddedContentHeight
                } else {
                    viewportHeightPx
                }

            layout(viewportWidthPx, layoutHeight) {
                val x = (viewportWidthPx - contentWidth) / 2
                val y =
                    if (isScrollable) {
                        topPaddingPx
                    } else {
                        centerY.coerceAtLeast(topPaddingPx)
                    }
                placeable.placeRelative(x, y)
            }
        }
    }
}

private data class PersonaPodSelectorLayout(val podSize: PersonaPodSize, val podsPerRow: Int)

/**
 * Determines the optimal [PersonaPodSelectorLayout] which specifies the layout of a
 * [PersonaPodSelector]. This is used because Jetpack Compose does not permit multi-pass
 * measurement, so the possible preferred sizes of a [PersonaPod] are checked using
 * [preferredSizeOfPersonaPod].
 */
private fun determineLayout(
    numPods: Int,
    availableWidth: Dp,
    availableHeight: Dp,
): PersonaPodSelectorLayout {
    // Order matters - should be from large to small.
    // This function will choose the first layout that "fits" into [availableWidth] x
    // [availableHeight] when displaying [numPods] [PersonaPod]s.
    // The UI should prefer larger pods if they fit, so larger pods should come first.
    val podSizes = listOf(PersonaPodSize.LARGE, PersonaPodSize.SMALL)

    val podSizeIterator = podSizes.listIterator()
    while (podSizeIterator.hasNext()) {
        val podSize = podSizeIterator.next()
        val personaPodPreferredSize = preferredSizeOfPersonaPod(podSize)

        // Calculate the maximum number of elements that fully fit vertically ([maxVisibleRows]) and
        // horizontally ([maxVisibleCols]) in the available space.
        val maxVisibleRows =
            maxElems(
                availableHeight,
                personaPodPreferredSize.height,
                PersonaPodSelectorConstants.ROW_SPACING,
            )
        val maxVisibleCols =
            maxElems(
                availableWidth,
                personaPodPreferredSize.width,
                PersonaPodSelectorConstants.COLUMN_SPACING,
            )

        val allPodsFit = numPods <= (maxVisibleRows * maxVisibleCols)
        if (!allPodsFit && podSizeIterator.hasNext()) {
            continue
        }

        if (allPodsFit) {
            return findBestLayoutForGivenSize(
                podSize,
                numPods,
                maxVisibleCols,
                maxVisibleRows,
                availableWidth,
                availableHeight,
                personaPodPreferredSize,
            )
        }

        // All pods don't fit on screen and we have reached the smallest size, use the maximum
        // number of columns possible. The resulting number of rows will be scrollable then.
        return PersonaPodSelectorLayout(podSize, maxVisibleCols)
    }

    throw IllegalStateException("Unreachable code in determineLayout")
}

data class PreferredSize(val width: Dp, val height: Dp)

/**
 * Calculates the [PreferredSize] of a [PersonaPod] when its layout is specified by [sizeSpec] .
 *
 * This is needed because Compose doesn't allow multi pass measurements. An alternative could be
 * duplicating the [PersonaPod]s as content with different sizes, then trying to use
 * SubcomposeLayout to measure them and decide which set will be shown / hidden - but that sounds
 * more complicated.
 */
fun preferredSizeOfPersonaPod(sizeSpec: PersonaPodSize): PreferredSize {
    val width = sizeSpec.avatarSize()
    val height =
        sizeSpec.avatarSize() +
            sizeSpec.avatarToNameGap() +
            sizeSpec.nameVPaddingOutsideButton() * 2 +
            sizeSpec.nameVPaddingInButton() * 2 +
            sizeSpec.nameTextHeight()

    return PreferredSize(width, height)
}

/**
 * Calculates the maximum integer number of elements that fit within [containerSize] if each element
 * has size [elemSize] and a gap of [gapBetweenElems] must always exist between two elements.
 */
private fun maxElems(containerSize: Dp, elemSize: Dp, gapBetweenElems: Dp): Int {
    // The return value should satisfy the condition:
    // (n * elemSize + (n-1) * gapBetweenElems) <= containerSize
    // The above inequality can be written as
    // n <= (containerSize + gapBetweenElems) / (elemSize + gapBetweenElems)
    return ((containerSize + gapBetweenElems) / (elemSize + gapBetweenElems)).toInt()
}

/**
 * Finds the best combination of rows and columns for a given pod size so that the aspect ratio of
 * the resulting grid best matches the aspect ratio of the available space. The number of pods have
 * to fit within the available space.
 */
private fun findBestLayoutForGivenSize(
    podSize: PersonaPodSize,
    numPods: Int,
    maxVisibleCols: Int,
    maxVisibleRows: Int,
    availableWidth: Dp,
    availableHeight: Dp,
    personaPodPreferredSize: PreferredSize,
): PersonaPodSelectorLayout {
    val availableAreaAspectRatio = availableWidth.value / availableHeight.value
    var bestScore = Float.MAX_VALUE // 1.0 is best, higher is worse.
    var bestLayout = PersonaPodSelectorLayout(podSize, maxVisibleCols)

    for (cols in 1..maxVisibleCols) {
        val rows = ceilDiv(numPods, cols)
        if (rows > maxVisibleRows) continue

        // Constraint: For two rows, both rows should be balanced (have roughly the same
        // number of elements).
        if (rows == 2) {
            val numInRow1 = cols
            val numInRow2 = numPods - numInRow1
            if (numInRow1 - numInRow2 > 1) continue
        }

        val width =
            cols * personaPodPreferredSize.width.value +
                (cols - 1) * PersonaPodSelectorConstants.COLUMN_SPACING.value
        val height =
            rows * personaPodPreferredSize.height.value +
                (rows - 1) * PersonaPodSelectorConstants.ROW_SPACING.value
        val aspectRatio = width / height

        // Proportional distance formula for aspect ratios
        // A perfect match resolves to 1.0; larger values mean a worse match.
        val score =
            if (aspectRatio > availableAreaAspectRatio) {
                aspectRatio / availableAreaAspectRatio
            } else {
                availableAreaAspectRatio / aspectRatio
            }

        if (score < bestScore) {
            bestScore = score
            bestLayout = PersonaPodSelectorLayout(podSize, cols)
        }
    }
    return bestLayout
}

/** Whole number int division, rounding up instead of down. */
private fun ceilDiv(dividend: Int, divisor: Int): Int = (dividend + divisor - 1) / divisor

/**
 * Creates a [Shape] that clips everything below [bottomBarHeightPx] from the bottom of the view.
 */
private fun createBottomBarClipShape(bottomBarHeightPx: Int): Shape {
    return object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density,
        ): Outline {
            return Outline.Rectangle(
                Rect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = (size.height - bottomBarHeightPx).coerceAtLeast(0f),
                )
            )
        }
    }
}

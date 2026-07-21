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

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Regression tests for b/493540274. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@RunWith(AndroidJUnit4::class)
class MorphPolygonShapeTest {

    @Test
    fun createOutline_doesNotAccumulateScale() {
        val morph = Morph(MaterialShapes.Circle, MaterialShapes.Cookie12Sided)
        val shape = MorphPolygonShape(morph, 0f)

        val outline1 =
            shape.createOutline(
                size = Size(10f, 10f),
                layoutDirection = LayoutDirection.Ltr,
                density = Density(1f),
            )
        val width1 = outline1.bounds.width

        val outline2 =
            shape.createOutline(
                size = Size(10f, 10f),
                layoutDirection = LayoutDirection.Ltr,
                density = Density(1f),
            )
        val width2 = outline2.bounds.width

        // Ensure that createOutline doesn't accumulate scale from previous calls.
        assertEquals(width1, width2)
    }

    @Test
    fun createOutline_doesNotStayZero() {
        val morph = Morph(MaterialShapes.Circle, MaterialShapes.Cookie12Sided)
        val shape = MorphPolygonShape(morph, 0f)

        shape.createOutline(
            size = Size.Zero,
            layoutDirection = LayoutDirection.Ltr,
            density = Density(1f),
        )

        val outline =
            shape.createOutline(
                size = Size(10f, 10f),
                layoutDirection = LayoutDirection.Ltr,
                density = Density(1f),
            )

        // Ensure that creating a zero-sized outline doesn't break future calls to createOutline.
        assertNotEquals(0f, outline.bounds.width)
    }
}

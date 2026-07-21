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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Various UI metrics specifications for different persona pod sizes. */
enum class PersonaPodSize {
    LARGE {
        override fun avatarSize(): Dp = 190.dp

        override fun avatarToNameGap(): Dp = 24.dp

        @Composable override fun nameTextStyle(): TextStyle = MaterialTheme.typography.titleMedium

        override fun nameTextHeight(): Dp = 24.dp

        override fun nameHPaddingInButton(): Dp = 24.dp

        override fun nameVPaddingInButton(): Dp = 16.dp

        override fun nameVPaddingOutsideButton() = 0.dp
    },
    SMALL {
        override fun avatarSize(): Dp = 120.dp

        override fun avatarToNameGap(): Dp = 16.dp

        @Composable override fun nameTextStyle(): TextStyle = MaterialTheme.typography.labelLarge

        override fun nameTextHeight(): Dp = 20.dp

        override fun nameHPaddingInButton(): Dp = 16.dp

        override fun nameVPaddingInButton(): Dp = 10.dp

        override fun nameVPaddingOutsideButton() = 4.dp
    };

    // Width and height of the avatar.
    abstract fun avatarSize(): Dp

    abstract fun avatarToNameGap(): Dp

    @Composable abstract fun nameTextStyle(): TextStyle

    abstract fun nameTextHeight(): Dp

    abstract fun nameHPaddingInButton(): Dp

    abstract fun nameVPaddingInButton(): Dp

    abstract fun nameVPaddingOutsideButton(): Dp
}

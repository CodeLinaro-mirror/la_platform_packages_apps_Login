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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.android.compose.layout.containerize
import com.android.login.ui.routes.PersonaSelection
import com.android.login.ui.viewmodel.LoginAppearanceViewModel

@Composable
fun LoginContent(appearanceViewModel: LoginAppearanceViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val isBlurSupported by appearanceViewModel.isBlurSupported.collectAsStateWithLifecycle()

    ContentContainer(isBlurSupported = isBlurSupported) {
        NavHost(navController = navController, startDestination = PersonaSelection) {
            composable<PersonaSelection> { PersonaSelectionScreen() }
            // TODO: b/432191135: Add authentication route.
        }
    }
}

@Composable
fun ContentContainer(isBlurSupported: Boolean, content: @Composable (BoxScope.() -> Unit)) {
    val containerLayout = calculateContainerLayout()
    val isContainerized = containerLayout != null
    AdaptStatusBarThemeToBackground(isContainerized)
    Box(
        Modifier.then(
                if (isContainerized) {
                    Modifier.containerize(contentContainerConfig(), containerLayout)
                } else {
                    Modifier.fillMaxSize()
                }
            )
            .background(
                color = calculateScrimColor(isBlurSupported),
                shape =
                    if (isContainerized) {
                        MaterialTheme.shapes.extraLarge
                    } else {
                        RectangleShape
                    },
            )
    ) {
        content()
    }
}

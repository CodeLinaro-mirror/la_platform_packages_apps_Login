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
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.util.function.Consumer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class LoginAppearanceViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var windowManager: WindowManager

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = mock()
        windowManager = mock()
        whenever(context.getSystemService(WindowManager::class.java)).thenReturn(windowManager)
        whenever(context.mainExecutor).thenReturn(Runnable::run)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun isBlurSupported_initiallyFalse() = runTest {
        whenever(windowManager.isCrossWindowBlurEnabled).thenReturn(false)
        val viewModel = LoginAppearanceViewModel(context, windowManager)

        val isSupported = viewModel.isBlurSupported.first()
        assertThat(isSupported).isFalse()
    }

    @Test
    fun isBlurSupported_initiallyTrue() = runTest {
        whenever(windowManager.isCrossWindowBlurEnabled).thenReturn(true)
        val viewModel = LoginAppearanceViewModel(context, windowManager)

        val isSupported = viewModel.isBlurSupported.first()
        assertThat(isSupported).isTrue()
    }

    @Test
    fun isBlurSupported_updatesWhenListenerNotified() = runTest {
        whenever(windowManager.isCrossWindowBlurEnabled).thenReturn(false)
        val viewModel = LoginAppearanceViewModel(context, windowManager)

        // Start collecting the StateFlow.
        val job = launch { viewModel.isBlurSupported.collect {} }
        advanceUntilIdle()

        // Verify the listener was registered and capture it so we can simulate system events
        val captor = argumentCaptor<Consumer<Boolean>>()
        verify(windowManager).addCrossWindowBlurEnabledListener(any(), captor.capture())
        val blurListener = captor.firstValue
        assertThat(viewModel.isBlurSupported.value).isFalse()

        // Simulate the system notifying that cross-window blur is now enabled
        blurListener.accept(true)
        advanceUntilIdle()
        assertThat(viewModel.isBlurSupported.value).isTrue()

        // Simulate the system notifying that cross-window blur is disabled again
        blurListener.accept(false)
        advanceUntilIdle()
        assertThat(viewModel.isBlurSupported.value).isFalse()

        job.cancel()
    }

    @Test
    fun isBlurSupported_cleansUpListener() = runTest {
        whenever(windowManager.isCrossWindowBlurEnabled).thenReturn(false)
        val viewModel = LoginAppearanceViewModel(context, windowManager)

        val captor = argumentCaptor<Consumer<Boolean>>()

        val job = launch { viewModel.isBlurSupported.collect {} }
        advanceUntilIdle()

        verify(windowManager).addCrossWindowBlurEnabledListener(any(), captor.capture())

        job.cancel()
        advanceUntilIdle()

        verify(windowManager).removeCrossWindowBlurEnabledListener(captor.firstValue)
    }
}

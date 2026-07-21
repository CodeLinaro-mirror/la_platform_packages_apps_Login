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

package com.android.login.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
@Config(shadows = [BroadcastDispatcherTest.ShadowContextImpl::class])
class BroadcastDispatcherTest {

    /**
     * Custom shadow for ContextImpl to support registering receivers for all users with flags.
     *
     * Robolectric's standard ShadowContextImpl (external/robolectric/shadows/framework/src/main/
     * java/org/robolectric/shadows/ShadowContextImpl.java) does not implement the 5-argument
     * sibling of registerReceiverForAllUsers (or its underlying 6-argument registerReceiverAsUser
     * delegate). By default, those calls fall through to physical binder logic in ContextImpl,
     * which fails in the Robolectric environment.
     */
    @Implements(className = "android.app.ContextImpl")
    class ShadowContextImpl : org.robolectric.shadows.ShadowContextImpl() {
        @RealObject private lateinit var realContextImpl: Context

        @Implementation
        protected fun registerReceiverForAllUsers(
            receiver: BroadcastReceiver?,
            filter: IntentFilter?,
            broadcastPermission: String?,
            scheduler: Handler?,
            flags: Int,
        ): Intent? {
            return realContextImpl.registerReceiver(
                receiver,
                filter,
                broadcastPermission,
                scheduler,
                flags,
            )
        }
    }

    companion object {
        private const val ACTION_1 = "com.example.ACTION_1"
        private const val ACTION_2 = "com.example.ACTION_2"
    }

    private val testDispatcher = UnconfinedTestDispatcher()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var broadcastDispatcher: BroadcastDispatcher

    @Before
    fun setUp() {
        broadcastDispatcher = BroadcastDispatcher(context, testDispatcher)
    }

    @Test
    fun registerObserver_receivesBroadcast() =
        runTest(testDispatcher) {
            var receivedIntent: Intent? = null
            val observer = ActionBroadcastObserver { _, intent -> receivedIntent = intent }

            broadcastDispatcher.registerObserver(ACTION_1, observer)

            sendBroadcast(ACTION_1)

            assertThat(receivedIntent?.action).isEqualTo(ACTION_1)
        }

    @Test
    fun unregisterObserver_stopsReceivingBroadcast() =
        runTest(testDispatcher) {
            var callCount = 0
            val observer = ActionBroadcastObserver { _, _ -> callCount++ }

            broadcastDispatcher.registerObserver(ACTION_1, observer)
            sendBroadcast(ACTION_1)
            assertThat(callCount).isEqualTo(1)

            // Verify that after unregistering, the observer no longer receives updates.
            broadcastDispatcher.unregisterObserver(ACTION_1, observer)
            sendBroadcast(ACTION_1)
            assertThat(callCount).isEqualTo(1)
        }

    @Test
    fun broadcastFlow_emitsBroadcasts() =
        runTest(testDispatcher) {
            // Collect the flow in a separate coroutine to verify emissions.
            val collected = mutableListOf<Intent>()
            val job = launch {
                broadcastDispatcher
                    .broadcastFlow(ACTION_1) { _, i -> i }
                    .collect { collected.add(it) }
            }

            sendBroadcast(ACTION_1)

            assertThat(collected).hasSize(1)
            assertThat(collected[0].action).isEqualTo(ACTION_1)

            job.cancel()
        }

    @Test
    fun broadcastFlow_emitsUnit() =
        runTest(testDispatcher) {
            val collected = mutableListOf<Unit>()
            val job = launch {
                broadcastDispatcher.broadcastFlow(ACTION_1).collect { collected.add(it) }
            }

            sendBroadcast(ACTION_1)

            assertThat(collected).hasSize(1)
            assertThat(collected[0]).isEqualTo(Unit)

            job.cancel()
        }

    @Test
    fun multipleObservers_sameAction() =
        runTest(testDispatcher) {
            var count1 = 0
            var count2 = 0
            val observer1 = ActionBroadcastObserver { _, _ -> count1++ }
            val observer2 = ActionBroadcastObserver { _, _ -> count2++ }

            // Both observers should receive the broadcast for the same action.
            broadcastDispatcher.registerObserver(ACTION_1, observer1)
            broadcastDispatcher.registerObserver(ACTION_1, observer2)

            sendBroadcast(ACTION_1)

            assertThat(count1).isEqualTo(1)
            assertThat(count2).isEqualTo(1)

            // Unregistering one should not affect the other.
            broadcastDispatcher.unregisterObserver(ACTION_1, observer1)
            sendBroadcast(ACTION_1)

            assertThat(count1).isEqualTo(1)
            assertThat(count2).isEqualTo(2)
        }

    @Test
    fun differentActions_areSeparated() =
        runTest(testDispatcher) {
            var count1 = 0
            var count2 = 0
            val observer1 = ActionBroadcastObserver { _, _ -> count1++ }
            val observer2 = ActionBroadcastObserver { _, _ -> count2++ }

            broadcastDispatcher.registerObserver(ACTION_1, observer1)
            broadcastDispatcher.registerObserver(ACTION_2, observer2)

            sendBroadcast(ACTION_1)

            assertThat(count1).isEqualTo(1)
            assertThat(count2).isEqualTo(0)

            sendBroadcast(ACTION_2)

            assertThat(count1).isEqualTo(1)
            assertThat(count2).isEqualTo(1)
        }

    @Test
    fun unregisterObserver_notRegistered_doesNotCrash() =
        runTest(testDispatcher) {
            val observer = ActionBroadcastObserver { _, _ -> }

            // To setup this state: register one, unregister it (so dispatcher exists but is
            // empty/unregistered), then try to unregister another one.
            val observer2 = ActionBroadcastObserver { _, _ -> }
            broadcastDispatcher.registerObserver(ACTION_1, observer2)
            broadcastDispatcher.unregisterObserver(ACTION_1, observer2)

            // Attempting to unregister an observer that was never added should simply be ignored.
            broadcastDispatcher.unregisterObserver(ACTION_1, observer)
        }

    @Test
    fun register_unregister_register_works() =
        runTest(testDispatcher) {
            var callCount = 0
            val observer = ActionBroadcastObserver { _, _ -> callCount++ }

            // Initial registration
            broadcastDispatcher.registerObserver(ACTION_1, observer)
            sendBroadcast(ACTION_1)
            assertThat(callCount).isEqualTo(1)

            // Unregister
            broadcastDispatcher.unregisterObserver(ACTION_1, observer)
            sendBroadcast(ACTION_1)
            assertThat(callCount).isEqualTo(1)

            // Re-register (should work as expected)
            broadcastDispatcher.registerObserver(ACTION_1, observer)
            sendBroadcast(ACTION_1)
            assertThat(callCount).isEqualTo(2)
        }

    private fun sendBroadcast(action: String) {
        context.sendBroadcast(Intent(action))
        // Robolectric processes broadcasts asynchronously on the main looper, so we must idle it.
        shadowOf(Looper.getMainLooper()).idle()
    }
}

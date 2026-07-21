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
import android.util.ArrayMap
import android.util.ArraySet
import android.util.Log
import androidx.annotation.GuardedBy
import com.android.login.qualifiers.Background
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.onFailure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * Centralized class to register observers for system broadcasts with a particular action.
 *
 * This is a relatively simple implementation and it does not support sticky intents. It also does
 * not support any filtering other than per-action. It reuses BroadcastReceiver for observers
 * sharing the same action.
 *
 * [broadcastFlow] methods also provide a way to subscribe to broadcasts using Kotlin flows.
 *
 * All notifications are dispatched using [backgroundDispatcher].
 */
class BroadcastDispatcher
@Inject
constructor(
    @ApplicationContext private val appContext: Context,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) {
    companion object {
        private const val TAG = "BroadcastDispatcher"
    }

    @GuardedBy("itself")
    private val actionDispatchers = ArrayMap<String, SingleActionSystemBroadcastDispatcher>()

    /**
     * Register an observer for broadcast with the dispatcher.
     *
     * @param action An action used to filter what broadcasts should be dispatched to this observer.
     * @param observer An observer to dispatch the [Intent]
     */
    fun registerObserver(action: String, observer: ActionBroadcastObserver) {
        synchronized(actionDispatchers) {
                actionDispatchers.getOrPut(action) {
                    SingleActionSystemBroadcastDispatcher(
                        action,
                        appContext,
                        backgroundDispatcher.asExecutor(),
                    )
                }
            }
            .addObserver(observer)
    }

    /** Unregister a previously registered observer. */
    fun unregisterObserver(action: String, observer: ActionBroadcastObserver) {
        val dispatcher = synchronized(actionDispatchers) { actionDispatchers.get(action) }
        if (dispatcher != null) {
            dispatcher.removeObserver(observer)
        } else {
            Log.w(TAG, "Trying to remove observer for $action that does not exist")
        }
    }

    /**
     * Returns a [Flow] that, when collected, emits a new value whenever a broadcast matching
     * [action] is received. The value will be computed from the action and intent using [map].
     *
     * @see registerObserver
     */
    fun <T> broadcastFlow(action: String, map: (String, Intent) -> T): Flow<T> =
        callbackFlow {
                val observer = ActionBroadcastObserver { action, intent ->
                    trySend(map(action, intent)).onFailure {
                        Log.e(TAG, "Failed to send $action broadcast - downstream cancelled")
                    }
                }
                registerObserver(action, observer)
                awaitClose { unregisterObserver(action, observer) }
            }
            .conflate()

    /**
     * Returns a [Flow] that, when collected, emits `Unit` whenever a broadcast matching [action] is
     * received.
     *
     * @see registerObserver
     */
    fun broadcastFlow(action: String): Flow<Unit> = broadcastFlow(action) { _, _ -> Unit }
}

/** Observer for system broadcasts. */
fun interface ActionBroadcastObserver {
    /** Called when a broadcast with the given [action] is received. */
    fun onBroadcast(action: String, intent: Intent)
}

/**
 * Class that allows multiple observers interested in the same action to reuse the same
 * BroadcastReceiver subscription.
 */
private class SingleActionSystemBroadcastDispatcher(
    private val action: String,
    private val appContext: Context,
    private val notificationExecutor: Executor,
) {

    @GuardedBy("itself") private val observers = ArraySet<ActionBroadcastObserver>()

    fun addObserver(observer: ActionBroadcastObserver) {
        val isFirst =
            synchronized(observers) {
                val wasEmpty = observers.isEmpty()
                observers.add(observer)
                wasEmpty
            }
        if (isFirst) {
            onFirstObserverAdded()
        }
    }

    fun removeObserver(observer: ActionBroadcastObserver) {
        val wasLast =
            synchronized(observers) {
                val removed = observers.remove(observer)
                removed && observers.isEmpty()
            }
        if (wasLast) {
            onLastObserverRemoved()
        }
    }

    private val receiver: BroadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != action) {
                    return
                }
                notifyObservers(intent)
            }
        }

    private fun onFirstObserverAdded() {
        val filter = IntentFilter(action)
        appContext.registerReceiverForAllUsers(
            receiver,
            filter,
            /* broadcastPermission= */ null,
            /* scheduler= */ null,
            Context.RECEIVER_EXPORTED,
        )
    }

    private fun onLastObserverRemoved() {
        appContext.unregisterReceiver(receiver)
    }

    private fun notifyObservers(intent: Intent) {
        val observers = synchronized(observers) { observers.toTypedArray() }
        for (observer in observers) {
            notificationExecutor.execute { observer.onBroadcast(action, intent) }
        }
    }
}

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

package com.android.login.modules

import com.android.login.domain.BootHistoryProvider
import com.android.login.domain.FrameworkStatsLogWriter
import com.android.login.domain.Metrics
import com.android.login.domain.MetricsImpl
import com.android.login.domain.StatsLogWriter
import com.android.login.domain.SystemPropertiesBootHistoryProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class Metrics {
    @Binds abstract fun metrics(metrics: MetricsImpl): Metrics

    @Binds
    abstract fun bootHistoryProvider(
        bootHistoryProvider: SystemPropertiesBootHistoryProvider
    ): BootHistoryProvider

    @Binds abstract fun statsLogWriter(statsLogWriter: FrameworkStatsLogWriter): StatsLogWriter
}

// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.automation

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.villena.topupbattery.data.ChargeLimitRepository

/**
 * Restores the previous battery configuration after the 24-hour 100% charge
 * expires (if it was not canceled or changed externally beforehand).
 */
class ResetChargeLimitWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = ChargeLimitRepository(applicationContext)

        if (!repository.isOneTime100Active) {
            return Result.success()
        }

        if (repository.checkAndHandleExternalChange()) {
            return Result.success()
        }

        if (repository.isDeadlineExpired()) {
            repository.cancelOneTime100Override(showToastFeedback = false)
        }

        return Result.success()
    }
}

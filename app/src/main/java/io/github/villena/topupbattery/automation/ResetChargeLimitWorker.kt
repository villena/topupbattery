// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.automation

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.villena.topupbattery.data.ChargeLimitRepository

/**
 * Restaura la configuración anterior de batería cuando se cumplen las 24 horas
 * de carga al 100 % (si no fue cancelada ni cambiada externamente antes).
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

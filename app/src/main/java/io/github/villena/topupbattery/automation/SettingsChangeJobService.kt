// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.automation

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import io.github.villena.topupbattery.data.ChargeLimitRepository

/**
 * Monitoriza en segundo plano cambios en Settings.Secure.charge_optimization_mode
 * sin consumo de batería. Si el usuario cambia la configuración de batería
 * mientras la carga al 100 % durante 24 h está activa, cancela el temporizador y notifica.
 */
class SettingsChangeJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        val repository = ChargeLimitRepository(applicationContext)
        if (repository.isOneTime100Active) {
            val handledExternal = repository.checkAndHandleExternalChange()
            if (!handledExternal) {
                // Sigue activa la carga al 100 %: reprogramamos para seguir vigilando
                schedule(applicationContext)
            }
        }
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val JOB_ID = 2001

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val modeUri = Settings.Secure.getUriFor(ChargeLimitRepository.SETTING_CHARGE_OPTIMIZATION_MODE)
            val adaptiveUri = Settings.Secure.getUriFor(ChargeLimitRepository.SETTING_ADAPTIVE_CHARGING_ENABLED)

            val jobInfo = JobInfo.Builder(
                JOB_ID,
                ComponentName(context, SettingsChangeJobService::class.java)
            )
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(
                        modeUri,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                    )
                )
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(
                        adaptiveUri,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                    )
                )
                .setTriggerContentUpdateDelay(500L)
                .setTriggerContentMaxDelay(2000L)
                .build()

            scheduler.schedule(jobInfo)
        }

        fun cancel(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            scheduler.cancel(JOB_ID)
        }
    }
}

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
 * Monitors changes to Settings.Secure.charge_optimization_mode in the background
 * with no battery drain. If the user changes the battery configuration while
 * the 24h 100% charge is active, cancels the timer and notifies the user.
 */
class SettingsChangeJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        val repository = ChargeLimitRepository(applicationContext)
        if (repository.isOneTime100Active) {
            val handledExternal = repository.checkAndHandleExternalChange()
            if (!handledExternal) {
                // 100% charge is still active: reschedule to keep monitoring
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

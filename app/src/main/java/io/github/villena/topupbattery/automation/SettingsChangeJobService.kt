// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.automation

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import io.github.villena.topupbattery.data.ChargeLimitRepository

/**
 * Monitors changes to Settings.Secure.charge_optimization_mode in the background
 * with no battery drain. If the user changes the battery configuration while
 * the 24h 100% charge is active, cancels the timer and notifies the user.
 */
class SettingsChangeJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        val repository = ChargeLimitRepository.getInstance(applicationContext)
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
            val builder = JobInfo.Builder(
                JOB_ID,
                ComponentName(context, SettingsChangeJobService::class.java)
            )
            ChargeLimitRepository.observedSettingUris().forEach { uri ->
                builder.addTriggerContentUri(
                    JobInfo.TriggerContentUri(
                        uri,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                    )
                )
            }
            val jobInfo = builder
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

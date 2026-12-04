// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.villena.topupbattery.data.ChargeLimitRepository

/**
 * Restores Quick Settings tile state, active 24h override notification, and
 * settings monitoring job after device reboot or app update.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val appContext = context.applicationContext
        val repository = ChargeLimitRepository(appContext)
        repository.checkAndHandleExternalChange()
        if (repository.isOneTime100Active) {
            if (repository.isDeadlineExpired()) {
                repository.cancelOneTime100Override(showToastFeedback = false)
            } else {
                SettingsChangeJobService.schedule(appContext)
                repository.ensureOverrideNotificationVisible()
            }
        }
        repository.requestTileRefresh()
    }
}

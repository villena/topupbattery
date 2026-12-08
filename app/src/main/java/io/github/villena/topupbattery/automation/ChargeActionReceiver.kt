// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.villena.topupbattery.data.ChargeLimitRepository

class ChargeActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val repository = ChargeLimitRepository.getInstance(context.applicationContext)
        when (intent.action) {
            ACTION_CANCEL_OVERRIDE -> repository.cancelOneTime100Override()
            ACTION_DISMISS_OVERRIDE_NOTIFICATION -> repository.isOverrideNotificationDismissed = true
        }
    }

    companion object {
        const val ACTION_CANCEL_OVERRIDE = "io.github.villena.topupbattery.ACTION_CANCEL_OVERRIDE"
        const val ACTION_DISMISS_OVERRIDE_NOTIFICATION =
            "io.github.villena.topupbattery.ACTION_DISMISS_OVERRIDE_NOTIFICATION"
    }
}

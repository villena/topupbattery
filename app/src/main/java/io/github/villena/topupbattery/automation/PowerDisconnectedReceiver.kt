// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.villena.topupbattery.data.ChargeLimitRepository

/**
 * Restores the 80% charging limit as soon as the charger is disconnected
 * when a TopUp timer expired while the device was still charging.
 */
class PowerDisconnectedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_POWER_DISCONNECTED) return
        val repository = ChargeLimitRepository.getInstance(context.applicationContext)
        repository.handlePowerDisconnected()
    }
}

// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.tile

import android.app.PendingIntent
import android.content.Intent
import android.database.ContentObserver
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.ChargeLimitRepository
import io.github.villena.topupbattery.notification.NotificationHelper
import io.github.villena.topupbattery.ui.MainActivity

class ChargeLimitTileService : TileService() {

    private lateinit var repository: ChargeLimitRepository
    private val mainHandler = Handler(Looper.getMainLooper())
    private val tileIcon by lazy { Icon.createWithResource(this, R.drawable.ic_battery_limit) }
    private var isObserverRegistered = false
    private var isListening = false

    private val countdownTicker = object : Runnable {
        override fun run() {
            if (!isListening) return
            repository.checkAndHandleExternalChange()
            updateTileState()
            scheduleNextMinuteTick()
        }
    }

    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            repository.checkAndHandleExternalChange()
            updateTileState()
            scheduleNextMinuteTick()
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = ChargeLimitRepository.getInstance(applicationContext)
    }

    override fun onTileAdded() {
        super.onTileAdded()
        if (!repository.isTileAdded) {
            repository.isTileAdded = true
        }
        repository.checkAndHandleExternalChange()
        updateTileState()
    }

    override fun onTileRemoved() {
        if (repository.isTileAdded) {
            repository.isTileAdded = false
        }
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        isListening = true
        if (!repository.isTileAdded) {
            repository.isTileAdded = true
        }
        repository.checkAndHandleExternalChange()
        repository.handleDeadlineExpired()
        repository.ensureOverrideNotificationVisible()
        registerSettingsObserver()
        updateTileState()
        scheduleNextMinuteTick()
    }

    override fun onStopListening() {
        isListening = false
        mainHandler.removeCallbacks(countdownTicker)
        unregisterSettingsObserver()
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        repository.checkAndHandleExternalChange()

        val isConfiguredToToggle = repository.hasWriteSecureSettings() &&
            (repository.isOneTime100Active || repository.isLimit80Enabled())

        if (!isConfiguredToToggle) {
            openMainActivity()
            return
        }

        val action = {
            if (repository.isOneTime100Active) {
                repository.cancelOneTime100Override()
            } else {
                repository.startOneTime100Override()
            }
            updateTileState()
            scheduleNextMinuteTick()
        }

        if (isLocked) {
            unlockAndRun(action)
        } else {
            action()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        tile.icon = tileIcon
        tile.label = getString(R.string.tile_label)

        when {
            !repository.hasWriteSecureSettings() -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = getString(R.string.tile_subtitle_permission_needed)
            }
            repository.isOneTime100Active -> {
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = if (repository.isWaitingForUnplug || repository.isDeadlineExpired()) {
                    getString(R.string.tile_subtitle_waiting_unplug)
                } else {
                    val remaining = NotificationHelper.formatRemainingTime(
                        this,
                        repository.overrideDeadlineMillis
                    )
                    getString(R.string.tile_subtitle_active, remaining)
                }
            }
            repository.isLimit80Enabled() -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = getString(R.string.tile_subtitle_limit_80_ready)
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = getString(R.string.tile_subtitle_setup_needed)
            }
        }

        tile.updateTile()
    }

    private fun scheduleNextMinuteTick() {
        mainHandler.removeCallbacks(countdownTicker)
        if (!isListening || !repository.isOneTime100Active) return
        val diff = (repository.overrideDeadlineMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        if (diff == 0L) return
        val rem = diff % 60_000L
        val delayMs = (if (rem == 0L) 60_000L else rem) + 50L
        mainHandler.postDelayed(countdownTicker, delayMs)
    }

    private fun openMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        startActivityAndCollapse(pendingIntent)
    }

    private fun registerSettingsObserver() {
        if (isObserverRegistered) return
        ChargeLimitRepository.observedSettingUris().forEach { uri ->
            contentResolver.registerContentObserver(uri, false, settingsObserver)
        }
        isObserverRegistered = true
    }

    private fun unregisterSettingsObserver() {
        if (!isObserverRegistered) return
        contentResolver.unregisterContentObserver(settingsObserver)
        isObserverRegistered = false
    }
}

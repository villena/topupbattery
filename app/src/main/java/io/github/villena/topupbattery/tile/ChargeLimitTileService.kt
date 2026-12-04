// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.tile

import android.app.PendingIntent
import android.content.Intent
import android.database.ContentObserver
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.ChargeLimitRepository
import io.github.villena.topupbattery.notification.NotificationHelper
import io.github.villena.topupbattery.ui.MainActivity

class ChargeLimitTileService : TileService() {

    private lateinit var repository: ChargeLimitRepository
    private var isObserverRegistered = false

    private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            repository.checkAndHandleExternalChange()
            updateTileState()
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = ChargeLimitRepository(applicationContext)
    }

    override fun onTileAdded() {
        super.onTileAdded()
        repository.isTileAdded = true
        repository.checkAndHandleExternalChange()
        updateTileState()
        repository.requestTileRefresh()
    }

    override fun onTileRemoved() {
        repository.isTileAdded = false
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        repository.isTileAdded = true
        repository.checkAndHandleExternalChange()
        repository.ensureOverrideNotificationVisible()
        registerSettingsObserver()
        updateTileState()
    }

    override fun onStopListening() {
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
        }

        if (isLocked) {
            unlockAndRun(action)
        } else {
            action()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_battery_limit)
        tile.label = getString(R.string.tile_label)

        when {
            !repository.hasWriteSecureSettings() -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = getString(R.string.tile_subtitle_permission_needed)
            }
            repository.isOneTime100Active -> {
                tile.state = Tile.STATE_ACTIVE
                val remaining = NotificationHelper.formatRemainingTime(
                    this,
                    repository.overrideDeadlineMillis
                )
                tile.subtitle = getString(R.string.tile_subtitle_active, remaining)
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
        val modeUri = Settings.Secure.getUriFor(ChargeLimitRepository.SETTING_CHARGE_OPTIMIZATION_MODE)
        val adaptiveUri = Settings.Secure.getUriFor(ChargeLimitRepository.SETTING_ADAPTIVE_CHARGING_ENABLED)
        contentResolver.registerContentObserver(modeUri, false, settingsObserver)
        contentResolver.registerContentObserver(adaptiveUri, false, settingsObserver)
        isObserverRegistered = true
    }

    private fun unregisterSettingsObserver() {
        if (!isObserverRegistered) return
        contentResolver.unregisterContentObserver(settingsObserver)
        isObserverRegistered = false
    }
}

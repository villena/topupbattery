// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.data

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.automation.ResetChargeLimitWorker
import io.github.villena.topupbattery.automation.SettingsChangeJobService
import io.github.villena.topupbattery.notification.NotificationHelper
import io.github.villena.topupbattery.shizuku.ShizukuPermissionHelper
import io.github.villena.topupbattery.tile.ChargeLimitTileService
import java.util.concurrent.TimeUnit

enum class BatteryOptimizationState {
    LIMIT_80,
    ADAPTIVE,
    OFF
}

class ChargeLimitRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasWriteSecureSettings(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

    private fun cacheKeyFor(key: String): String = "$KEY_CACHED_SETTING_PREFIX$key"

    private fun cacheSecureInt(key: String, value: Int) {
        prefs.edit { putInt(cacheKeyFor(key), value) }
    }

    private fun readSecureInt(key: String, defaultIfUnreadable: Int = 0): Int {
        try {
            val value = Settings.Secure.getInt(context.contentResolver, key)
            cacheSecureInt(key, value)
            return value
        } catch (_: Settings.SettingNotFoundException) {
            cacheSecureInt(key, 0)
            return 0
        } catch (_: SecurityException) {
            // In real APKs without testOnly, Android 12+ blocks direct reads of @hide keys.
            ShizukuPermissionHelper.readSecureInt(key).onSuccess { value ->
                cacheSecureInt(key, value)
                return value
            }
            return prefs.getInt(cacheKeyFor(key), defaultIfUnreadable)
        }
    }

    private fun writeSecureInt(key: String, value: Int): Boolean =
        try {
            val updated = Settings.Secure.putInt(context.contentResolver, key, value)
            if (updated) {
                cacheSecureInt(key, value)
            }
            updated
        } catch (_: SecurityException) {
            false
        }

    fun getChargeOptimizationMode(): Int =
        readSecureInt(SETTING_CHARGE_OPTIMIZATION_MODE, defaultIfUnreadable = 1)

    fun isAdaptiveChargingEnabled(): Boolean =
        readSecureInt(SETTING_ADAPTIVE_CHARGING_ENABLED) == 1

    fun getBatteryOptimizationState(): BatteryOptimizationState =
        when {
            getChargeOptimizationMode() == 1 -> BatteryOptimizationState.LIMIT_80
            isAdaptiveChargingEnabled() -> BatteryOptimizationState.ADAPTIVE
            else -> BatteryOptimizationState.OFF
        }

    fun isLimit80Enabled(): Boolean =
        getBatteryOptimizationState() == BatteryOptimizationState.LIMIT_80

    fun needsInitialStateSync(): Boolean {
        if (!hasWriteSecureSettings()) return false
        val key = cacheKeyFor(SETTING_CHARGE_OPTIMIZATION_MODE)
        if (prefs.contains(key)) return false
        getChargeOptimizationMode()
        return !prefs.contains(key)
    }

    /**
     * Directly applies one of the three charging optimization modes on the system
     * and updates the local cache. If a 24h override was active, cancels it.
     */
    fun setBatteryOptimizationState(state: BatteryOptimizationState): Boolean {
        if (!hasWriteSecureSettings()) return false
        if (isOneTime100Active) {
            clearOverrideStateOnly()
        }
        val (targetMode, targetAdaptive) = when (state) {
            BatteryOptimizationState.LIMIT_80 -> 1 to 0
            BatteryOptimizationState.ADAPTIVE -> 0 to 1
            BatteryOptimizationState.OFF -> 0 to 0
        }
        val updatedMode = writeSecureInt(SETTING_CHARGE_OPTIMIZATION_MODE, targetMode)
        val updatedAdaptive = writeSecureInt(SETTING_ADAPTIVE_CHARGING_ENABLED, targetAdaptive)
        requestTileRefresh()
        return updatedMode && updatedAdaptive
    }

    var overrideDeadlineMillis: Long
        get() = prefs.getLong(KEY_OVERRIDE_DEADLINE_MILLIS, 0L)
        private set(value) = prefs.edit { putLong(KEY_OVERRIDE_DEADLINE_MILLIS, value) }

    private var previousChargeOptMode: Int
        get() = prefs.getInt(KEY_PREVIOUS_CHARGE_OPT_MODE, 1)
        set(value) = prefs.edit { putInt(KEY_PREVIOUS_CHARGE_OPT_MODE, value) }

    private var previousAdaptiveCharging: Int
        get() = prefs.getInt(KEY_PREVIOUS_ADAPTIVE_CHARGING, 0)
        set(value) = prefs.edit { putInt(KEY_PREVIOUS_ADAPTIVE_CHARGING, value) }

    var isTileAdded: Boolean
        get() = prefs.getBoolean(KEY_IS_TILE_ADDED, false)
        set(value) = prefs.edit { putBoolean(KEY_IS_TILE_ADDED, value) }

    var hasAcceptedWelcome: Boolean
        get() = prefs.getBoolean(KEY_WELCOME_ACCEPTED, false)
        set(value) = prefs.edit { putBoolean(KEY_WELCOME_ACCEPTED, value) }

    private var hadPermissionBefore: Boolean
        get() = prefs.getBoolean(KEY_HAD_PERMISSION_BEFORE, false)
        set(value) = prefs.edit { putBoolean(KEY_HAD_PERMISSION_BEFORE, value) }

    fun syncPermissionState(): Boolean {
        val granted = hasWriteSecureSettings()
        if (granted) {
            hadPermissionBefore = true
            hasAcceptedWelcome = true
        } else if (hadPermissionBefore) {
            hadPermissionBefore = false
            hasAcceptedWelcome = false
            if (isOneTime100Active) {
                clearOverrideStateOnly()
            }
            requestTileRefresh()
        }
        return granted
    }

    var useAdaptiveDuringOverride: Boolean
        get() = prefs.getBoolean(KEY_USE_ADAPTIVE_DURING_OVERRIDE, false)
        set(value) {
            prefs.edit { putBoolean(KEY_USE_ADAPTIVE_DURING_OVERRIDE, value) }
            if (isOneTime100Active && hasWriteSecureSettings()) {
                val targetAdaptive = if (value) 1 else 0
                expectedOverrideAdaptive = targetAdaptive
                writeSecureInt(SETTING_ADAPTIVE_CHARGING_ENABLED, targetAdaptive)
            }
        }

    private var expectedOverrideAdaptive: Int
        get() = prefs.getInt(KEY_EXPECTED_OVERRIDE_ADAPTIVE, 0)
        set(value) = prefs.edit { putInt(KEY_EXPECTED_OVERRIDE_ADAPTIVE, value) }

    var isOverrideNotificationDismissed: Boolean
        get() = prefs.getBoolean(KEY_OVERRIDE_NOTIFICATION_DISMISSED, false)
        set(value) = prefs.edit { putBoolean(KEY_OVERRIDE_NOTIFICATION_DISMISSED, value) }

    val isOneTime100Active: Boolean
        get() = overrideDeadlineMillis > 0L

    /**
     * Checks whether the user manually modified battery settings on the system
     * while the 24h 100% charge was active.
     */
    fun checkAndHandleExternalChange(): Boolean {
        if (!isOneTime100Active) return false
        val expectedState = if (expectedOverrideAdaptive == 1) {
            BatteryOptimizationState.ADAPTIVE
        } else {
            BatteryOptimizationState.OFF
        }
        if (getBatteryOptimizationState() == expectedState) return false

        clearOverrideStateOnly()
        NotificationHelper.showExternalChangeAlert(context)
        requestTileRefresh()
        return true
    }

    /**
     * Enables 100% charging for 24 hours if the 80% limit is currently active.
     */
    fun startOneTime100Override(): Boolean {
        if (!hasWriteSecureSettings()) return false
        if (!isLimit80Enabled()) return false

        previousChargeOptMode = getChargeOptimizationMode()
        previousAdaptiveCharging = if (isAdaptiveChargingEnabled()) 1 else 0

        val targetAdaptive = if (useAdaptiveDuringOverride) 1 else 0
        expectedOverrideAdaptive = targetAdaptive

        val deadline = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(OVERRIDE_HOURS)

        val updatedMode = writeSecureInt(SETTING_CHARGE_OPTIMIZATION_MODE, 0)
        val updatedAdaptive = writeSecureInt(SETTING_ADAPTIVE_CHARGING_ENABLED, targetAdaptive)
        if (!updatedMode || !updatedAdaptive) return false

        overrideDeadlineMillis = deadline
        isOverrideNotificationDismissed = false
        scheduleDeadlineWorker()
        SettingsChangeJobService.schedule(context)
        NotificationHelper.showOverrideActiveNotification(context, deadline)
        requestTileRefresh()
        showToast(R.string.toast_100_activated)
        return true
    }

    /**
     * Cancels the 100% charge (manually or after the 24h expiration)
     * and restores the previous configuration.
     */
    fun cancelOneTime100Override(showToastFeedback: Boolean = true): Boolean {
        if (!hasWriteSecureSettings()) return false
        val modeToRestore = previousChargeOptMode
        val adaptiveToRestore = previousAdaptiveCharging
        clearOverrideStateOnly()

        val updatedMode = writeSecureInt(SETTING_CHARGE_OPTIMIZATION_MODE, modeToRestore)
        val updatedAdaptive = writeSecureInt(SETTING_ADAPTIVE_CHARGING_ENABLED, adaptiveToRestore)
        requestTileRefresh()
        if (updatedMode && updatedAdaptive && showToastFeedback) {
            showToast(R.string.toast_100_deactivated)
        }
        return updatedMode && updatedAdaptive
    }

    private fun showToast(resId: Int) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context.applicationContext, resId, Toast.LENGTH_SHORT).show()
        }
    }

    fun isDeadlineExpired(): Boolean {
        val deadline = overrideDeadlineMillis
        return deadline > 0L && System.currentTimeMillis() >= deadline
    }

    fun ensureOverrideNotificationVisible() {
        if (!isOneTime100Active || isOverrideNotificationDismissed) return
        if (!NotificationHelper.isOverrideNotificationActive(context)) {
            NotificationHelper.showOverrideActiveNotification(context, overrideDeadlineMillis)
        }
    }

    fun clearOverrideStateOnly() {
        overrideDeadlineMillis = 0L
        isOverrideNotificationDismissed = false
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME_DEADLINE_RESET)
        SettingsChangeJobService.cancel(context)
        NotificationHelper.cancelOverrideActiveNotification(context)
    }

    fun requestTileRefresh() {
        TileService.requestListeningState(
            context,
            ComponentName(context, ChargeLimitTileService::class.java)
        )
    }

    private fun scheduleDeadlineWorker() {
        val deadlineRequest = OneTimeWorkRequestBuilder<ResetChargeLimitWorker>()
            .setInitialDelay(OVERRIDE_HOURS, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME_DEADLINE_RESET,
            ExistingWorkPolicy.REPLACE,
            deadlineRequest
        )
    }

    companion object {
        const val SETTING_CHARGE_OPTIMIZATION_MODE = "charge_optimization_mode"
        const val SETTING_ADAPTIVE_CHARGING_ENABLED = "adaptive_charging_enabled"
        const val OVERRIDE_HOURS = 24L

        private const val PREFS_NAME = "charge_limit_prefs"
        private const val KEY_OVERRIDE_DEADLINE_MILLIS = "override_deadline_millis"
        private const val KEY_PREVIOUS_CHARGE_OPT_MODE = "previous_charge_opt_mode"
        private const val KEY_PREVIOUS_ADAPTIVE_CHARGING = "previous_adaptive_charging"
        private const val KEY_IS_TILE_ADDED = "is_tile_added"
        private const val KEY_USE_ADAPTIVE_DURING_OVERRIDE = "use_adaptive_during_override"
        private const val KEY_EXPECTED_OVERRIDE_ADAPTIVE = "expected_override_adaptive"
        private const val KEY_WELCOME_ACCEPTED = "welcome_accepted"
        private const val KEY_HAD_PERMISSION_BEFORE = "had_permission_before"
        private const val KEY_OVERRIDE_NOTIFICATION_DISMISSED = "override_notification_dismissed"
        private const val KEY_CACHED_SETTING_PREFIX = "cached_setting_"
        private const val WORK_NAME_DEADLINE_RESET = "reset_charge_limit_deadline"
    }
}

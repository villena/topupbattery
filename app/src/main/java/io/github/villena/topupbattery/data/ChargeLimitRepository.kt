// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.automation.ResetChargeLimitWorker
import io.github.villena.topupbattery.automation.SettingsChangeJobService
import io.github.villena.topupbattery.notification.NotificationHelper
import io.github.villena.topupbattery.shizuku.ShizukuPermissionHelper
import io.github.villena.topupbattery.tile.ChargeLimitTileService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class BatteryOptimizationState {
    LIMIT_80,
    ADAPTIVE,
    OFF
}

class ChargeLimitRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val tileComponent by lazy { ComponentName(context, ChargeLimitTileService::class.java) }
    private val recentSecureValues = HashMap<String, Pair<Int, Long>>()

    fun hasWriteSecureSettings(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

    private fun cacheKeyFor(key: String): String = "$KEY_CACHED_SETTING_PREFIX$key"

    private fun cacheSecureInt(key: String, value: Int) {
        recentSecureValues[key] = value to System.currentTimeMillis()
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
            val recent = recentSecureValues[key]
            if (recent != null && System.currentTimeMillis() - recent.second < RECENT_CACHE_TTL_MS) {
                return recent.first
            }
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
            if (!hadPermissionBefore || !hasAcceptedWelcome) {
                prefs.edit {
                    putBoolean(KEY_HAD_PERMISSION_BEFORE, true)
                    putBoolean(KEY_WELCOME_ACCEPTED, true)
                }
            }
        } else if (hadPermissionBefore) {
            prefs.edit {
                putBoolean(KEY_HAD_PERMISSION_BEFORE, false)
                putBoolean(KEY_WELCOME_ACCEPTED, false)
            }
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

    var isWaitingForUnplug: Boolean
        get() = prefs.getBoolean(KEY_WAITING_FOR_UNPLUG, false)
        private set(value) = prefs.edit { putBoolean(KEY_WAITING_FOR_UNPLUG, value) }

    val isOneTime100Active: Boolean
        get() = overrideDeadlineMillis > 0L

    fun isDeviceCharging(): Boolean {
        val batteryStatus = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING
    }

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

        val prevMode = 1
        val prevAdaptive = 0
        val targetAdaptive = if (useAdaptiveDuringOverride) 1 else 0
        val deadline = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(OVERRIDE_HOURS)

        val updatedMode = writeSecureInt(SETTING_CHARGE_OPTIMIZATION_MODE, 0)
        val updatedAdaptive = writeSecureInt(SETTING_ADAPTIVE_CHARGING_ENABLED, targetAdaptive)
        if (!updatedMode || !updatedAdaptive) return false

        prefs.edit {
            putInt(KEY_PREVIOUS_CHARGE_OPT_MODE, prevMode)
            putInt(KEY_PREVIOUS_ADAPTIVE_CHARGING, prevAdaptive)
            putInt(KEY_EXPECTED_OVERRIDE_ADAPTIVE, targetAdaptive)
            putLong(KEY_OVERRIDE_DEADLINE_MILLIS, deadline)
            putBoolean(KEY_OVERRIDE_NOTIFICATION_DISMISSED, false)
        }
        bgExecutor.execute {
            scheduleDeadlineWorker()
            SettingsChangeJobService.schedule(context)
            NotificationHelper.showOverrideActiveNotification(context, deadline)
            TileService.requestListeningState(context, tileComponent)
        }
        showToast(R.string.toast_100_activated)
        return true
    }

    /**
     * Cancels the 100% charge (manually or after the 24h expiration)
     * and restores the previous configuration.
     */
    fun cancelOneTime100Override(
        showToastFeedback: Boolean = true,
        showCompletedNotification: Boolean = false
    ): Boolean {
        if (!hasWriteSecureSettings()) return false
        val modeToRestore = previousChargeOptMode
        val adaptiveToRestore = previousAdaptiveCharging
        clearOverrideStateOnly()

        val updatedMode = writeSecureInt(SETTING_CHARGE_OPTIMIZATION_MODE, modeToRestore)
        val updatedAdaptive = writeSecureInt(SETTING_ADAPTIVE_CHARGING_ENABLED, adaptiveToRestore)
        requestTileRefresh()
        if (updatedMode && updatedAdaptive) {
            if (showToastFeedback) {
                showToast(R.string.toast_100_deactivated)
            }
            if (showCompletedNotification) {
                NotificationHelper.showOverrideCompletedNotification(context)
            }
        }
        return updatedMode && updatedAdaptive
    }

    /**
     * Handles an expired 24h timer: if the device is currently charging,
     * enters the waiting-for-unplug state instead of cutting the charge.
     * Returns true if the 80% limit was restored now.
     */
    fun handleDeadlineExpired(): Boolean {
        if (!isOneTime100Active) return false
        if (checkAndHandleExternalChange()) return false
        if (!isDeadlineExpired()) return false

        if (isDeviceCharging()) {
            val wasWaiting = isWaitingForUnplug
            isWaitingForUnplug = true
            scheduleUnplugCheckWorker()
            if (!wasWaiting) {
                if (!isOverrideNotificationDismissed) {
                    NotificationHelper.showWaitingForUnplugNotification(context)
                }
                requestTileRefresh()
            }
            return false
        }

        return cancelOneTime100Override(
            showToastFeedback = false,
            showCompletedNotification = true
        )
    }

    fun handlePowerDisconnected(): Boolean =
        isOneTime100Active && isDeadlineExpired() && handleDeadlineExpired()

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
            if (isWaitingForUnplug || isDeadlineExpired()) {
                NotificationHelper.showWaitingForUnplugNotification(context)
            } else {
                NotificationHelper.showOverrideActiveNotification(context, overrideDeadlineMillis)
            }
        }
    }

    fun clearOverrideStateOnly() {
        prefs.edit {
            putLong(KEY_OVERRIDE_DEADLINE_MILLIS, 0L)
            putBoolean(KEY_WAITING_FOR_UNPLUG, false)
            putBoolean(KEY_OVERRIDE_NOTIFICATION_DISMISSED, false)
        }
        bgExecutor.execute {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME_DEADLINE_RESET)
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME_UNPLUG_POLL)
            SettingsChangeJobService.cancel(context)
            NotificationHelper.cancelOverrideActiveNotification(context)
        }
    }

    fun requestTileRefresh() {
        bgExecutor.execute {
            TileService.requestListeningState(context, tileComponent)
        }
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

    private fun scheduleUnplugCheckWorker() {
        val unplugCheckRequest = PeriodicWorkRequestBuilder<ResetChargeLimitWorker>(
            15,
            TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME_UNPLUG_POLL,
            ExistingPeriodicWorkPolicy.KEEP,
            unplugCheckRequest
        )
    }

    companion object {
        private val bgExecutor = Executors.newSingleThreadExecutor()

        @SuppressLint("StaticFieldLeak") // Holds applicationContext only
        @Volatile
        private var instance: ChargeLimitRepository? = null

        fun getInstance(context: Context): ChargeLimitRepository {
            val appContext = context.applicationContext
            val existing = instance
            if (existing != null && existing.context === appContext) {
                return existing
            }
            return synchronized(this) {
                val locked = instance
                if (locked != null && locked.context === appContext) {
                    locked
                } else {
                    ChargeLimitRepository(appContext).also { instance = it }
                }
            }
        }

        const val SETTING_CHARGE_OPTIMIZATION_MODE = "charge_optimization_mode"
        const val SETTING_ADAPTIVE_CHARGING_ENABLED = "adaptive_charging_enabled"
        const val OVERRIDE_HOURS = 24L
        private const val RECENT_CACHE_TTL_MS = 1500L

        fun observedSettingUris(): List<Uri> = listOf(
            Settings.Secure.getUriFor(SETTING_CHARGE_OPTIMIZATION_MODE),
            Settings.Secure.getUriFor(SETTING_ADAPTIVE_CHARGING_ENABLED)
        )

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
        private const val KEY_WAITING_FOR_UNPLUG = "waiting_for_unplug"
        private const val KEY_CACHED_SETTING_PREFIX = "cached_setting_"
        private const val WORK_NAME_DEADLINE_RESET = "reset_charge_limit_deadline"
        private const val WORK_NAME_UNPLUG_POLL = "unplug_restore_poll"
    }
}

// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.data

import android.Manifest
import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.villena.topupbattery.automation.BootCompletedReceiver
import io.github.villena.topupbattery.automation.ChargeActionReceiver
import io.github.villena.topupbattery.automation.PowerDisconnectedReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChargeLimitRepositoryTest {

    private lateinit var app: Application
    private lateinit var repository: ChargeLimitRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        repository = ChargeLimitRepository(app)
    }

    private fun grantWriteSecureSettings() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
    }

    private fun revokeWriteSecureSettings() {
        shadowOf(app).denyPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
    }

    private fun setSystemBatteryState(chargeOptMode: Int, adaptiveEnabled: Int) {
        Settings.Secure.putInt(
            app.contentResolver,
            ChargeLimitRepository.SETTING_CHARGE_OPTIMIZATION_MODE,
            chargeOptMode
        )
        Settings.Secure.putInt(
            app.contentResolver,
            ChargeLimitRepository.SETTING_ADAPTIVE_CHARGING_ENABLED,
            adaptiveEnabled
        )
    }

    private fun setDeviceCharging(charging: Boolean) {
        val batteryIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(
                BatteryManager.EXTRA_STATUS,
                if (charging) BatteryManager.BATTERY_STATUS_CHARGING else BatteryManager.BATTERY_STATUS_DISCHARGING
            )
            putExtra(BatteryManager.EXTRA_PLUGGED, if (charging) BatteryManager.BATTERY_PLUGGED_AC else 0)
        }
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(batteryIntent)
    }

    @Test
    fun startOneTime100Override_failsWithoutWriteSecureSettings() {
        revokeWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)

        assertFalse(repository.startOneTime100Override())
        assertFalse(repository.isOneTime100Active)
    }

    @Test
    fun startOneTime100Override_failsWhenLimit80IsDisabled() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 0, adaptiveEnabled = 1)

        assertFalse(repository.startOneTime100Override())
        assertFalse(repository.isOneTime100Active)
    }

    @Test
    fun startOneTime100Override_andCancel_restoresLimit80State() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        repository.useAdaptiveDuringOverride = false

        assertTrue(repository.startOneTime100Override())
        assertTrue(repository.isOneTime100Active)
        assertEquals(BatteryOptimizationState.OFF, repository.getBatteryOptimizationState())

        assertTrue(repository.cancelOneTime100Override(showToastFeedback = false))
        assertFalse(repository.isOneTime100Active)
        assertEquals(BatteryOptimizationState.LIMIT_80, repository.getBatteryOptimizationState())
    }

    @Test
    fun startOneTime100Override_withKeepAdaptive_enablesAdaptiveDuringOverride() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        repository.useAdaptiveDuringOverride = true

        assertTrue(repository.startOneTime100Override())
        assertEquals(BatteryOptimizationState.ADAPTIVE, repository.getBatteryOptimizationState())

        assertTrue(repository.cancelOneTime100Override(showToastFeedback = false))
        assertEquals(BatteryOptimizationState.LIMIT_80, repository.getBatteryOptimizationState())
    }

    @Test
    fun checkAndHandleExternalChange_clearsOverrideWhenUserModifiesSystemSetting() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        repository.useAdaptiveDuringOverride = false

        assertTrue(repository.startOneTime100Override())
        assertFalse(repository.checkAndHandleExternalChange())

        // Simulate the user manually changing the setting in System Settings
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)

        assertTrue(repository.checkAndHandleExternalChange())
        assertFalse(repository.isOneTime100Active)
    }

    @Test
    fun syncPermissionState_revokingPermission_clearsOverrideAndResetsWelcome() {
        grantWriteSecureSettings()
        assertTrue(repository.syncPermissionState())
        assertTrue(repository.hasAcceptedWelcome)

        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        assertTrue(repository.startOneTime100Override())
        assertTrue(repository.isOneTime100Active)

        // Simulate revoking WRITE_SECURE_SETTINGS
        revokeWriteSecureSettings()

        assertFalse(repository.syncPermissionState())
        assertFalse(repository.isOneTime100Active)
        assertFalse(repository.hasAcceptedWelcome)
    }

    @Test
    fun setBatteryOptimizationState_appliesAllModesAndClearsActiveOverride() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        assertTrue(repository.startOneTime100Override())
        assertTrue(repository.isOneTime100Active)

        assertTrue(repository.setBatteryOptimizationState(BatteryOptimizationState.ADAPTIVE))
        assertFalse(repository.isOneTime100Active)
        assertEquals(BatteryOptimizationState.ADAPTIVE, repository.getBatteryOptimizationState())

        assertTrue(repository.setBatteryOptimizationState(BatteryOptimizationState.OFF))
        assertEquals(BatteryOptimizationState.OFF, repository.getBatteryOptimizationState())

        assertTrue(repository.setBatteryOptimizationState(BatteryOptimizationState.LIMIT_80))
        assertEquals(BatteryOptimizationState.LIMIT_80, repository.getBatteryOptimizationState())
    }

    @Test
    @Config(shadows = [ThrowingSecureSettingsShadow::class])
    fun needsInitialStateSync_andCacheFallback_workWhenSystemReadThrowsSecurityException() {
        ThrowingSecureSettingsShadow.throwOnGetInt = true
        try {
            // Without permission, initial sync is not required
            revokeWriteSecureSettings()
            assertFalse(repository.needsInitialStateSync())

            // When granted via ADB without prior cache or Shizuku, initial sync must be requested
            grantWriteSecureSettings()
            assertTrue(repository.needsInitialStateSync())

            // After applying the chosen state, it is cached and the dialog is no longer needed
            assertTrue(repository.setBatteryOptimizationState(BatteryOptimizationState.ADAPTIVE))
            assertFalse(repository.needsInitialStateSync())
            assertEquals(BatteryOptimizationState.ADAPTIVE, repository.getBatteryOptimizationState())

            // Switching to OFF also updates the cache even if getInt keeps throwing SecurityException
            assertTrue(repository.setBatteryOptimizationState(BatteryOptimizationState.OFF))
            assertEquals(BatteryOptimizationState.OFF, repository.getBatteryOptimizationState())
        } finally {
            ThrowingSecureSettingsShadow.throwOnGetInt = false
        }
    }

    @Test
    fun needsInitialStateSync_isFalseWhenSystemReadSucceeds() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)

        assertFalse(repository.needsInitialStateSync())
        assertEquals(BatteryOptimizationState.LIMIT_80, repository.getBatteryOptimizationState())
    }

    @Test
    fun manualNotificationDismiss_persistsUntilNextOverride() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        assertTrue(repository.startOneTime100Override())
        assertFalse(repository.isOverrideNotificationDismissed)

        ChargeActionReceiver().onReceive(
            app,
            Intent(ChargeActionReceiver.ACTION_DISMISS_OVERRIDE_NOTIFICATION)
        )
        assertTrue(repository.isOverrideNotificationDismissed)

        // Canceling and starting a new override resets the dismissed flag
        assertTrue(repository.cancelOneTime100Override(showToastFeedback = false))
        assertFalse(repository.isOverrideNotificationDismissed)
    }

    @Test
    fun bootCompletedReceiver_restoresLimitWhenDeadlineExpired() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        assertTrue(repository.startOneTime100Override())

        app.getSharedPreferences("charge_limit_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("override_deadline_millis", System.currentTimeMillis() - 1_000L)
            .commit()
        BootCompletedReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertFalse(repository.isOneTime100Active)
        assertEquals(BatteryOptimizationState.LIMIT_80, repository.getBatteryOptimizationState())
    }

    @Test
    fun handleDeadlineExpired_restoresImmediatelyWhenNotCharging() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        assertTrue(repository.startOneTime100Override())

        setDeviceCharging(false)
        app.getSharedPreferences("charge_limit_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("override_deadline_millis", System.currentTimeMillis() - 1_000L)
            .commit()

        assertTrue(repository.handleDeadlineExpired())
        assertFalse(repository.isOneTime100Active)
        assertFalse(repository.isWaitingForUnplug)
        assertEquals(BatteryOptimizationState.LIMIT_80, repository.getBatteryOptimizationState())
    }

    @Test
    fun handleDeadlineExpired_waitsForUnplugWhenCharging() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        assertTrue(repository.startOneTime100Override())

        setDeviceCharging(true)
        app.getSharedPreferences("charge_limit_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("override_deadline_millis", System.currentTimeMillis() - 1_000L)
            .commit()

        assertFalse(repository.handleDeadlineExpired())
        assertTrue(repository.isOneTime100Active)
        assertTrue(repository.isWaitingForUnplug)
        assertEquals(BatteryOptimizationState.OFF, repository.getBatteryOptimizationState())
    }

    @Test
    fun powerDisconnectedReceiver_restoresLimitWhenWaitingForUnplug() {
        grantWriteSecureSettings()
        setSystemBatteryState(chargeOptMode = 1, adaptiveEnabled = 0)
        assertTrue(repository.startOneTime100Override())

        setDeviceCharging(true)
        app.getSharedPreferences("charge_limit_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("override_deadline_millis", System.currentTimeMillis() - 1_000L)
            .commit()
        assertFalse(repository.handleDeadlineExpired())
        assertTrue(repository.isWaitingForUnplug)

        setDeviceCharging(false)
        PowerDisconnectedReceiver().onReceive(app, Intent(Intent.ACTION_POWER_DISCONNECTED))

        assertFalse(repository.isOneTime100Active)
        assertFalse(repository.isWaitingForUnplug)
        assertEquals(BatteryOptimizationState.LIMIT_80, repository.getBatteryOptimizationState())
    }

    @Implements(Settings.Secure::class)
    class ThrowingSecureSettingsShadow {
        companion object {
            @JvmStatic
            var throwOnGetInt: Boolean = false

            private val values = mutableMapOf<String, Int>()

            @JvmStatic
            @Implementation
            fun putInt(cr: ContentResolver?, name: String?, value: Int): Boolean {
                if (name != null) values[name] = value
                return true
            }

            @JvmStatic
            @Implementation
            fun getInt(cr: ContentResolver?, name: String?): Int {
                if (throwOnGetInt) {
                    throw SecurityException("Simulated Android 17+ hidden setting restriction")
                }
                return values[name] ?: throw Settings.SettingNotFoundException(name)
            }
        }
    }
}

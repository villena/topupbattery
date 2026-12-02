// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.data

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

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

        // Simulamos que el usuario cambió manualmente el ajuste en Ajustes del sistema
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

        // Simulamos que se revoca WRITE_SECURE_SETTINGS
        revokeWriteSecureSettings()

        assertFalse(repository.syncPermissionState())
        assertFalse(repository.isOneTime100Active)
        assertFalse(repository.hasAcceptedWelcome)
    }
}

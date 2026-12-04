// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.Manifest
import android.app.Application
import android.provider.Settings
import android.view.View
import android.widget.RadioButton
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.android.material.materialswitch.MaterialSwitch
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.BatteryOptimizationState
import io.github.villena.topupbattery.data.ChargeLimitRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChargingOptimizationActivityTest {

    private lateinit var app: Application
    private lateinit var repository: ChargeLimitRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        Settings.Secure.putInt(
            app.contentResolver,
            ChargeLimitRepository.SETTING_CHARGE_OPTIMIZATION_MODE,
            1
        )
        Settings.Secure.putInt(
            app.contentResolver,
            ChargeLimitRepository.SETTING_ADAPTIVE_CHARGING_ENABLED,
            0
        )
        repository = ChargeLimitRepository(app)
    }

    @Test
    fun showsOverrideWarning_whenOneTime100IsActive() {
        repository.useAdaptiveDuringOverride = false
        assertTrue(repository.startOneTime100Override())

        val controller = Robolectric.buildActivity(ChargingOptimizationActivity::class.java).setup()
        val activity = controller.get()

        val warningCard = activity.findViewById<View>(R.id.cardOverrideWarning)
        val warning = activity.findViewById<TextView>(R.id.tvOverrideWarning)
        val masterSwitch = activity.findViewById<MaterialSwitch>(R.id.switchUseOptimization)
        val optionsCard = activity.findViewById<View>(R.id.cardOptions)

        assertEquals(View.VISIBLE, warningCard.visibility)
        assertEquals(View.GONE, warning.visibility)
        assertFalse(masterSwitch.isChecked)
        assertEquals(View.GONE, optionsCard.visibility)

        warningCard.performClick()
        assertEquals(View.VISIBLE, warning.visibility)

        controller.pause().stop().destroy()
    }

    @Test
    fun selectingModes_updatesRepositoryState() {
        val controller = Robolectric.buildActivity(ChargingOptimizationActivity::class.java).setup()
        val activity = controller.get()

        val masterSwitch = activity.findViewById<MaterialSwitch>(R.id.switchUseOptimization)
        val radioLimit80 = activity.findViewById<RadioButton>(R.id.radioLimit80)
        val radioAdaptive = activity.findViewById<RadioButton>(R.id.radioAdaptive)
        val rowAdaptive = activity.findViewById<View>(R.id.rowAdaptive)

        assertTrue(masterSwitch.isChecked)
        assertTrue(radioLimit80.isChecked)
        assertFalse(radioAdaptive.isChecked)

        rowAdaptive.performClick()
        assertEquals(BatteryOptimizationState.ADAPTIVE, repository.getBatteryOptimizationState())
        assertTrue(radioAdaptive.isChecked)

        masterSwitch.performClick()
        assertEquals(BatteryOptimizationState.OFF, repository.getBatteryOptimizationState())
        assertFalse(masterSwitch.isChecked)

        controller.pause().stop().destroy()
    }
}

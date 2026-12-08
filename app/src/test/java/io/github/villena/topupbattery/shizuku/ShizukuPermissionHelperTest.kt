// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.shizuku

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.github.villena.topupbattery.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShizukuPermissionHelperTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun isShizukuInstalled_returnsFalseWhenPackageAbsent() {
        assertFalse(ShizukuPermissionHelper.isShizukuInstalled(app))
    }

    @Test
    fun grantWriteSecureSettings_failsWithLocalizedNotRunningMessage() {
        val result = ShizukuPermissionHelper.grantWriteSecureSettings(app)
        assertTrue(result.isFailure)
        assertEquals(
            app.getString(R.string.shizuku_error_not_running),
            result.exceptionOrNull()?.message
        )
    }

    @Test
    fun readSecureInt_failsWithNotRunningMessage() {
        val result = ShizukuPermissionHelper.readSecureInt("charge_optimization_mode")
        assertTrue(result.isFailure)
        assertEquals(
            "Shizuku service is not running.",
            result.exceptionOrNull()?.message
        )
    }
}

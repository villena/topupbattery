// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.Manifest
import android.app.Application
import android.content.ContentResolver
import android.content.DialogInterface
import android.provider.Settings
import android.view.View
import android.widget.RadioButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.BatteryOptimizationState
import io.github.villena.topupbattery.data.ChargeLimitRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
    }

    @Test
    @Config(shadows = [ThrowingSecureSettingsShadow::class])
    fun whenAdbSyncNeeded_showsDialogWithNoteAndAppliesSelectedMode() {
        ThrowingSecureSettingsShadow.throwOnGetInt = true
        try {
            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            val activity = controller.get()

            val dialog = ShadowDialog.getLatestDialog() as? AlertDialog
            assertNotNull("Expected initial ADB sync dialog to be shown", dialog)
            assertTrue(dialog!!.isShowing)

            val noteText = dialog.findViewById<TextView>(R.id.adbSyncNoteText)
            assertNotNull(noteText)
            assertEquals(View.VISIBLE, noteText!!.visibility)
            assertEquals(activity.getString(R.string.adb_sync_dialog_note), noteText.text.toString())

            val radioAdaptive = dialog.findViewById<RadioButton>(R.id.radioAdaptive)
            assertNotNull(radioAdaptive)
            radioAdaptive!!.performClick()

            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            ShadowLooper.idleMainLooper()

            val repository = ChargeLimitRepository(app)
            assertFalse(repository.needsInitialStateSync())
            assertEquals(BatteryOptimizationState.ADAPTIVE, repository.getBatteryOptimizationState())
            controller.pause().stop().destroy()
        } finally {
            ThrowingSecureSettingsShadow.throwOnGetInt = false
        }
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

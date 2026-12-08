// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.notification

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.github.villena.topupbattery.R
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationHelperTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun formatRemainingHours_pastDeadline_clampsToOneHour() {
        val past = System.currentTimeMillis() - 60_000L
        assertEquals(1L, NotificationHelper.formatRemainingHours(past))
    }

    @Test
    fun formatRemainingHours_roundsUpPartialHour() {
        val oneHourAndTenMin = System.currentTimeMillis() + 70 * 60_000L
        assertEquals(2L, NotificationHelper.formatRemainingHours(oneHourAndTenMin))
    }

    @Test
    fun formatRemainingTime_pastDeadline_formatsZeroHoursZeroMinutes() {
        val past = System.currentTimeMillis() - 5_000L
        assertEquals(
            app.getString(R.string.remaining_time_format, 0L, 0L),
            NotificationHelper.formatRemainingTime(app, past)
        )
    }

    @Test
    fun formatRemainingTime_futureDeadline_formatsExpectedHoursAndMinutes() {
        val twoHoursThirtyMin = System.currentTimeMillis() + 150 * 60_000L - 500L
        assertEquals(
            app.getString(R.string.remaining_time_format, 2L, 30L),
            NotificationHelper.formatRemainingTime(app, twoHoursThirtyMin)
        )
    }
}

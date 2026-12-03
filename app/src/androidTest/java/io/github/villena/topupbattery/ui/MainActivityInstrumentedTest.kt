// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.villena.topupbattery.R
import org.hamcrest.Matchers.not
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityInstrumentedTest {

    private fun targetContext(): Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private fun hasWriteSecureSettings(): Boolean =
        ContextCompat.checkSelfPermission(
            targetContext(),
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

    @Test
    fun aboutCard_isAlwaysDisplayed() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.cardAbout))
                .perform(scrollTo())
                .check(matches(isDisplayed()))
            onView(withId(R.id.tvAboutVersion))
                .check(matches(isDisplayed()))
            onView(withId(R.id.tvAboutGithub))
                .check(matches(isDisplayed()))
            onView(withId(R.id.tvAboutLinks))
                .check(matches(isDisplayed()))
        }
    }

    @Test
    fun withoutPermission_welcomeGateBlocksSetupUntilAccepted() {
        assumeFalse(hasWriteSecureSettings())

        // Ensure we start without having accepted the welcome screen
        targetContext()
            .getSharedPreferences("charge_limit_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("welcome_accepted", false) }

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.cardWelcome)).check(matches(isDisplayed()))
            onView(withId(R.id.cardSetupGuide)).check(matches(not(isDisplayed())))
            onView(withId(R.id.cardMainStatus)).check(matches(not(isDisplayed())))

            onView(withId(R.id.btnAcceptWelcome))
                .perform(scrollTo(), click())

            onView(withId(R.id.cardWelcome)).check(matches(not(isDisplayed())))
            onView(withId(R.id.cardSetupGuide)).check(matches(isDisplayed()))
            onView(withId(R.id.cardQuickTile)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun withPermission_mainStatusAndBatteryIllustrationAreDisplayed() {
        assumeTrue(hasWriteSecureSettings())

        // Prevent the initial ADB sync dialog from blocking the window if no cache exists yet
        targetContext()
            .getSharedPreferences("charge_limit_prefs", Context.MODE_PRIVATE)
            .edit {
                putInt("cached_setting_charge_optimization_mode", 1)
                putInt("cached_setting_adaptive_charging_enabled", 0)
            }

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.cardWelcome)).check(matches(not(isDisplayed())))
            onView(withId(R.id.cardSetupGuide)).check(matches(not(isDisplayed())))
            onView(withId(R.id.cardBatteryIllustration)).check(matches(isDisplayed()))
            onView(withId(R.id.cardMainStatus)).check(matches(isDisplayed()))
            onView(withId(R.id.cardQuickTile)).check(matches(isDisplayed()))
        }
    }
}

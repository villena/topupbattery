// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.gms.oss.licenses.OssLicensesActivity
import com.google.android.gms.oss.licenses.OssLicensesMenuActivity

class TopUpBatteryApp : Application() {

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

            override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity is OssLicensesMenuActivity || activity is OssLicensesActivity) {
                    val target =
                        activity.findViewById<View>(androidx.appcompat.R.id.decor_content_parent)
                            ?: activity.findViewById(android.R.id.content)
                            ?: return
                    ViewCompat.setOnApplyWindowInsetsListener(target) { view, insets ->
                        val bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars() or
                                WindowInsetsCompat.Type.displayCutout()
                        )
                        view.updatePadding(
                            left = bars.left,
                            top = bars.top,
                            right = bars.right,
                            bottom = bars.bottom
                        )
                        WindowInsetsCompat.CONSUMED
                    }
                    ViewCompat.requestApplyInsets(target)
                }
            }

            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}

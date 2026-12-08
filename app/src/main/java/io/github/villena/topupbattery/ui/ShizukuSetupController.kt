// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.ChargeLimitRepository
import io.github.villena.topupbattery.shizuku.ShizukuPermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class ShizukuSetupController(
    private val activity: AppCompatActivity,
    private val repository: ChargeLimitRepository,
    private val onShizukuUiChanged: () -> Unit,
    private val onPermissionGranted: () -> Unit,
    private val onGrantButtonEnabledChanged: (Boolean) -> Unit
) {

    private val permissionPollHandler = Handler(Looper.getMainLooper())
    private val permissionPollRunnable = object : Runnable {
        override fun run() {
            if (repository.hasWriteSecureSettings()) {
                onPermissionGranted()
            } else {
                permissionPollHandler.postDelayed(this, PERMISSION_POLL_INTERVAL_MS)
            }
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        activity.runOnUiThread { onShizukuUiChanged() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        activity.runOnUiThread { onShizukuUiChanged() }
    }

    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            activity.runOnUiThread {
                if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE &&
                    grantResult == PackageManager.PERMISSION_GRANTED
                ) {
                    grantPermissionViaShizuku()
                } else {
                    onShizukuUiChanged()
                }
            }
        }

    fun registerListeners() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
    }

    fun unregisterListeners() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
    }

    fun startPermissionPolling() {
        permissionPollHandler.removeCallbacks(permissionPollRunnable)
        permissionPollHandler.postDelayed(permissionPollRunnable, PERMISSION_POLL_INTERVAL_MS)
    }

    fun stopPermissionPolling() {
        permissionPollHandler.removeCallbacks(permissionPollRunnable)
    }

    fun handleGrantAction() {
        when {
            !ShizukuPermissionHelper.isShizukuInstalled(activity) -> openShizukuInPlayStore()
            !ShizukuPermissionHelper.isShizukuRunning() -> openShizukuApp()
            !ShizukuPermissionHelper.hasShizukuPermission() -> {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            }
            else -> grantPermissionViaShizuku()
        }
    }

    fun updateUi(statusView: TextView, actionButton: MaterialButton) {
        val isInstalled = ShizukuPermissionHelper.isShizukuInstalled(activity)
        val isRunning = ShizukuPermissionHelper.isShizukuRunning()
        val hasShizukuPerm = ShizukuPermissionHelper.hasShizukuPermission()

        statusView.setText(
            when {
                !isInstalled -> R.string.shizuku_status_not_installed
                !isRunning -> R.string.shizuku_status_not_running
                hasShizukuPerm -> R.string.shizuku_status_ready
                else -> R.string.shizuku_status_need_auth
            }
        )

        actionButton.setText(
            when {
                !isInstalled -> R.string.btn_install_shizuku
                !isRunning -> R.string.btn_open_shizuku
                else -> R.string.btn_grant_shizuku
            }
        )
        actionButton.isEnabled = true
    }

    private fun grantPermissionViaShizuku() {
        onGrantButtonEnabledChanged(false)
        activity.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                ShizukuPermissionHelper.grantWriteSecureSettings(activity.applicationContext)
            }
            onGrantButtonEnabledChanged(true)
            result.onSuccess {
                Toast.makeText(activity, R.string.grant_success_toast, Toast.LENGTH_SHORT).show()
                repository.requestTileRefresh()
                onPermissionGranted()
            }.onFailure { error ->
                Toast.makeText(
                    activity,
                    activity.getString(R.string.grant_error_toast, error.localizedMessage ?: "Error"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun openShizukuInPlayStore() {
        val pkg = ShizukuPermissionHelper.SHIZUKU_PACKAGE_NAME
        val marketIntent = Intent(Intent.ACTION_VIEW, "market://details?id=$pkg".toUri())
        if (marketIntent.resolveActivity(activity.packageManager) != null) {
            activity.startActivity(marketIntent)
        } else {
            activity.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    "https://play.google.com/store/apps/details?id=$pkg".toUri()
                )
            )
        }
    }

    private fun openShizukuApp() {
        val launchIntent = activity.packageManager.getLaunchIntentForPackage(
            ShizukuPermissionHelper.SHIZUKU_PACKAGE_NAME
        )
        if (launchIntent != null) {
            activity.startActivity(launchIntent)
        } else {
            openShizukuInPlayStore()
        }
    }

    private companion object {
        const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
        const val PERMISSION_POLL_INTERVAL_MS = 1000L
    }
}

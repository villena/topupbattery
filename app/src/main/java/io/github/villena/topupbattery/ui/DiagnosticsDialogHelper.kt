// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.ChargeLimitRepository
import io.github.villena.topupbattery.notification.NotificationHelper
import io.github.villena.topupbattery.shizuku.ShizukuPermissionHelper

object DiagnosticsDialogHelper {

    fun getAppVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
    } catch (_: Exception) {
        "1.0.0"
    }

    fun showPermissionsAndSystemDialog(
        context: Context,
        repository: ChargeLimitRepository,
        appVersionName: String = getAppVersionName(context)
    ) {
        val writeSecure = if (repository.hasWriteSecureSettings()) {
            context.getString(R.string.about_perm_granted)
        } else {
            context.getString(R.string.about_perm_denied)
        }
        val postNotifs = if (NotificationHelper.hasPostNotificationsPermission(context)) {
            context.getString(R.string.about_perm_granted)
        } else {
            context.getString(R.string.about_perm_denied)
        }
        val shizukuStatus = when {
            !ShizukuPermissionHelper.isShizukuInstalled(context) ->
                context.getString(R.string.about_shizuku_not_installed)
            !ShizukuPermissionHelper.isShizukuRunning() ->
                context.getString(R.string.about_shizuku_not_running)
            ShizukuPermissionHelper.hasShizukuPermission() ->
                context.getString(R.string.about_perm_granted)
            else ->
                context.getString(R.string.about_perm_denied)
        }
        val mode = repository.getBatteryOptimizationState().name

        val message = context.getString(
            R.string.about_permissions_system_message,
            Build.MODEL,
            Build.MANUFACTURER,
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            writeSecure,
            postNotifs,
            shizukuStatus,
            mode
        )

        val diagnosticText = buildDiagnosticReport(
            context = context,
            repository = repository,
            appVersionName = appVersionName,
            mode = mode
        )

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.about_link_permissions_system)
            .setMessage(message)
            .setNegativeButton(R.string.about_btn_copy_diagnostic) { _, _ ->
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(
                    ClipData.newPlainText("TopUp Diagnostic Info", diagnosticText)
                )
            }
            .setNeutralButton(R.string.about_btn_app_settings) { _, _ ->
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                )
            }
            .setPositiveButton(R.string.about_btn_close, null)
            .show()
    }

    private fun buildDiagnosticReport(
        context: Context,
        repository: ChargeLimitRepository,
        appVersionName: String,
        mode: String
    ): String {
        val versionCode = try {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        } catch (_: Exception) {
            0L
        }
        val writeSecure = if (repository.hasWriteSecureSettings()) "Granted" else "Not granted"
        val postNotifs = if (NotificationHelper.hasPostNotificationsPermission(context)) {
            "Granted"
        } else {
            "Not granted"
        }
        val shizukuStatus = when {
            !ShizukuPermissionHelper.isShizukuInstalled(context) -> "Not installed"
            !ShizukuPermissionHelper.isShizukuRunning() -> "Unavailable (service inactive)"
            ShizukuPermissionHelper.hasShizukuPermission() -> "Granted"
            else -> "Not granted"
        }
        val rawChargeOpt = repository.getChargeOptimizationMode()
        val rawAdaptive = repository.isAdaptiveChargingEnabled()
        val deadlineInfo = when {
            repository.isWaitingForUnplug -> "Waiting for unplug"
            repository.isOneTime100Active -> {
                val remainingMin = ((repository.overrideDeadlineMillis - System.currentTimeMillis())
                    .coerceAtLeast(0L) / 60_000L)
                "Active (${remainingMin} min remaining)"
            }
            else -> "Inactive"
        }

        return buildString {
            appendLine("=== TopUp Battery Diagnostic ===")
            appendLine("App: ${context.packageName} v$appVersionName ($versionCode)")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Security patch: ${Build.VERSION.SECURITY_PATCH}")
            appendLine("Build: ${Build.DISPLAY}")
            appendLine()
            appendLine("Permissions:")
            appendLine("- WRITE_SECURE_SETTINGS: $writeSecure")
            appendLine("- POST_NOTIFICATIONS: $postNotifs")
            appendLine("- Shizuku: $shizukuStatus")
            appendLine()
            appendLine("Battery & app state:")
            appendLine("- Detected mode: $mode")
            appendLine("- charge_optimization_mode: $rawChargeOpt")
            appendLine("- adaptive_charging_enabled: $rawAdaptive")
            appendLine("- One-time 100% charge: $deadlineInfo")
            appendLine("- Keep Adaptive Charging: ${repository.useAdaptiveDuringOverride}")
            append("- Tile added: ${repository.isTileAdded}")
        }
    }
}

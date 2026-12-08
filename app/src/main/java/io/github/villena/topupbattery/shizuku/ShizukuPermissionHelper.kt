// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.shizuku

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import io.github.villena.topupbattery.R
import rikka.shizuku.Shizuku
import java.lang.reflect.InvocationTargetException

object ShizukuPermissionHelper {

    const val SHIZUKU_PACKAGE_NAME = "moe.shizuku.privileged.api"

    fun isShizukuInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE_NAME, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    fun isShizukuRunning(): Boolean = Shizuku.pingBinder()

    fun hasShizukuPermission(): Boolean =
        isShizukuRunning() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

    private sealed class ShizukuCommandException(message: String) : IllegalStateException(message) {
        class NotRunning : ShizukuCommandException("Shizuku service is not running.")
        class NoPermission : ShizukuCommandException("App does not have Shizuku permission.")
        class NonZeroExit(val exitCode: Int, val stderr: String) :
            ShizukuCommandException(stderr.ifEmpty { "Command exited with code $exitCode" })
    }

    /**
     * Grants android.permission.WRITE_SECURE_SETTINGS by running `pm grant`
     * through Shizuku's privileged process (compatible with Android 15 and 16).
     */
    fun grantWriteSecureSettings(context: Context): Result<Unit> = runCatching {
        try {
            runShizukuCommand(
                "pm",
                "grant",
                context.packageName,
                Manifest.permission.WRITE_SECURE_SETTINGS
            )
        } catch (e: ShizukuCommandException) {
            val localizedMessage = when (e) {
                is ShizukuCommandException.NotRunning ->
                    context.getString(R.string.shizuku_error_not_running)
                is ShizukuCommandException.NoPermission ->
                    context.getString(R.string.shizuku_error_no_permission)
                is ShizukuCommandException.NonZeroExit ->
                    e.stderr.ifEmpty {
                        context.getString(R.string.shizuku_error_pm_grant_exit, e.exitCode)
                    }
            }
            error(localizedMessage)
        }
    }

    /**
     * Reads an integer from `Settings.Secure` via `settings get secure` using Shizuku.
     * Required on non-`testOnly` builds when Android blocks `@hide` keys without `@Readable`.
     */
    fun readSecureInt(key: String): Result<Int> = runCatching {
        runShizukuCommand("settings", "get", "secure", key).toIntOrNull() ?: 0
    }

    private fun runShizukuCommand(vararg args: String): String {
        if (!isShizukuRunning()) throw ShizukuCommandException.NotRunning()
        if (!hasShizukuPermission()) throw ShizukuCommandException.NoPermission()

        val process = invokeNewProcess(arrayOf(*args))
        val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
            throw ShizukuCommandException.NonZeroExit(exitCode, stderr)
        }
        return stdout
    }

    private val newProcessMethod by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply {
            isAccessible = true
        }
    }

    private fun invokeNewProcess(command: Array<String>): Process {
        return try {
            newProcessMethod.invoke(null, command, null, null) as Process
        } catch (e: InvocationTargetException) {
            throw e.cause ?: e
        }
    }
}

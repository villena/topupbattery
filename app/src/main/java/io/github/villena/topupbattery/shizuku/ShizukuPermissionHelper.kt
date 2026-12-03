// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.shizuku

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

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

    /**
     * Grants android.permission.WRITE_SECURE_SETTINGS by running `pm grant`
     * through Shizuku's privileged process (compatible with Android 15 and 16).
     */
    fun grantWriteSecureSettings(context: Context): Result<Unit> = runCatching {
        check(isShizukuRunning()) { "El servicio de Shizuku no está en ejecución." }
        check(hasShizukuPermission()) { "La app no tiene permiso de Shizuku." }

        val command = arrayOf(
            "pm",
            "grant",
            context.packageName,
            Manifest.permission.WRITE_SECURE_SETTINGS
        )

        val process = invokeNewProcess(command)
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
            error(stderr.ifEmpty { "pm grant devolvió el código $exitCode" })
        }
    }

    /**
     * Reads an integer from `Settings.Secure` via `settings get secure` using Shizuku.
     * Required on non-`testOnly` builds when Android blocks `@hide` keys without `@Readable`.
     */
    fun readSecureInt(key: String): Result<Int> = runCatching {
        check(isShizukuRunning()) { "El servicio de Shizuku no está en ejecución." }
        check(hasShizukuPermission()) { "La app no tiene permiso de Shizuku." }

        val process = invokeNewProcess(arrayOf("settings", "get", "secure", key))
        val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
            error(stderr.ifEmpty { "settings get devolvió el código $exitCode" })
        }
        stdout.toIntOrNull() ?: 0
    }

    private fun invokeNewProcess(command: Array<String>): Process {
        val newProcessMethod = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply {
            isAccessible = true
        }
        return newProcessMethod.invoke(null, command, null, null) as Process
    }
}

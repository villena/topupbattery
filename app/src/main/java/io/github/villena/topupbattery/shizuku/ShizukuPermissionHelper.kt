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
     * Concede android.permission.WRITE_SECURE_SETTINGS ejecutando `pm grant`
     * mediante el proceso privilegiado de Shizuku (compatible con Android 15 y 16).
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

        val newProcessMethod = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply {
            isAccessible = true
        }

        val process = newProcessMethod.invoke(null, command, null, null) as Process
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
            error(stderr.ifEmpty { "pm grant devolvió el código $exitCode" })
        }
    }
}

// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.automation.ChargeActionReceiver
import io.github.villena.topupbattery.ui.MainActivity
import java.util.Date

object NotificationHelper {

    private const val CHANNEL_OVERRIDE_ID = "charge_override_status"
    private const val CHANNEL_ALERT_ID = "charge_override_alerts"
    private const val NOTIFICATION_OVERRIDE_ID = 1001
    private const val NOTIFICATION_ALERT_ID = 1002

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val overrideChannel = NotificationChannel(
            CHANNEL_OVERRIDE_ID,
            context.getString(R.string.notif_channel_override_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_override_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERT_ID,
            context.getString(R.string.notif_channel_alert_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_alert_desc)
        }

        manager.createNotificationChannel(overrideChannel)
        manager.createNotificationChannel(alertChannel)
    }

    fun showOverrideActiveNotification(context: Context, deadlineMillis: Long) {
        if (!hasPostNotificationsPermission(context)) return
        ensureChannels(context)

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cancelIntent = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, ChargeActionReceiver::class.java).apply {
                action = ChargeActionReceiver.ACTION_CANCEL_OVERRIDE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            3,
            Intent(context, ChargeActionReceiver::class.java).apply {
                action = ChargeActionReceiver.ACTION_DISMISS_OVERRIDE_NOTIFICATION
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val endTimeText = DateFormat.getTimeFormat(context).format(Date(deadlineMillis))

        val notification = NotificationCompat.Builder(context, CHANNEL_OVERRIDE_ID)
            .setSmallIcon(R.drawable.ic_battery_limit)
            .setContentTitle(context.getString(R.string.notif_override_title))
            .setContentText(context.getString(R.string.notif_override_text, endTimeText))
            .setWhen(deadlineMillis)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openAppIntent)
            .setDeleteIntent(dismissIntent)
            .addAction(
                0,
                context.getString(R.string.notif_action_cancel),
                cancelIntent
            )
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_OVERRIDE_ID, notification)
    }

    fun isOverrideNotificationActive(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.activeNotifications.any { it.id == NOTIFICATION_OVERRIDE_ID }
    }

    fun cancelOverrideActiveNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_OVERRIDE_ID)
    }

    fun showExternalChangeAlert(context: Context) {
        if (!hasPostNotificationsPermission(context)) return
        ensureChannels(context)

        val openAppIntent = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.ic_battery_limit)
            .setContentTitle(context.getString(R.string.notif_external_change_title))
            .setContentText(context.getString(R.string.notif_external_change_text))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.notif_external_change_text))
            )
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ALERT_ID, notification)
    }

    fun formatRemainingTime(context: Context, deadlineMillis: Long): String {
        val diff = (deadlineMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val totalMinutes = (diff + 59_999L) / 60_000L
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return context.getString(R.string.remaining_time_format, hours, minutes)
    }

    fun formatRemainingHours(deadlineMillis: Long): Long {
        val diff = (deadlineMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        return ((diff + 3_599_999L) / 3_600_000L).coerceAtLeast(1L)
    }

    fun hasPostNotificationsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
}

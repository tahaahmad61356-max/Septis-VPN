package com.example.vpn

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object SeptisNotificationHelper {
    const val CHANNEL_STATUS = "septis_vpn_status"
    const val CHANNEL_EVENTS = "septis_vpn_events"
    const val CHANNEL_SECURITY = "septis_security_alerts"

    const val NOTIF_ID_TUNNEL = 4101
    const val NOTIF_ID_EVENT = 4102
    const val NOTIF_ID_SECURITY = 4103

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val statusChannel = NotificationChannel(
            CHANNEL_STATUS,
            "VPN Tunnel Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent status for active SEPTIS WireGuard tunnel"
            setShowBadge(false)
        }

        val eventChannel = NotificationChannel(
            CHANNEL_EVENTS,
            "VPN Connection Events",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications for VPN connect, disconnect, and server health updates"
        }

        val securityChannel = NotificationChannel(
            CHANNEL_SECURITY,
            "Security & Network Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts for connection drops, kill-switch warnings, and unsecured Wi-Fi"
        }

        manager.createNotificationChannels(listOf(statusChannel, eventChannel, securityChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun mainPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun postTunnelOngoing(context: Context, title: String, content: String) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_shield_septis)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(mainPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_TUNNEL, notification)
    }

    fun cancelTunnelOngoing(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_TUNNEL)
    }

    fun postVpnEvent(context: Context, title: String, message: String) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_shield_septis)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_EVENT, notification)
    }

    fun postSecurityAlert(context: Context, title: String, message: String) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_SECURITY)
            .setSmallIcon(R.drawable.ic_shield_septis)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID_SECURITY, notification)
    }
}

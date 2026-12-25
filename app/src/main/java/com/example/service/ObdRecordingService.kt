package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.settings.PermissionHelper

/**
 * Connected-device foreground service keeping OBD2 recording alive with the screen off.
 * Also hosts notification helpers for persistent recording status and new DTC alerts.
 */
class ObdRecordingService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels(this)
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: getString(R.string.app_name)
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: getString(R.string.service_recording_default)
        val notification = buildRecordingNotification(this, title, text)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID_RECORDING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID_RECORDING, notification)
            }
        } catch (_: SecurityException) {
            // Android 14+ may deny connectedDevice FGS without BLUETOOTH_CONNECT grant (e.g. simulator).
            stopSelf()
            return START_NOT_STICKY
        }

        return START_STICKY
    }

    companion object {
        private const val CHANNEL_RECORDING = "fiesta_recording"
        private const val CHANNEL_ALERTS = "fiesta_alerts"
        private const val NOTIFICATION_ID_RECORDING = 1001
        private const val NOTIFICATION_ID_DTC_BASE = 2000

        private const val ACTION_UPDATE = "com.example.service.ACTION_UPDATE"
        private const val ACTION_STOP = "com.example.service.ACTION_STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_TEXT = "extra_text"

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val recordingChannel = NotificationChannel(
                CHANNEL_RECORDING,
                context.getString(R.string.notif_channel_recording),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notif_channel_recording_desc)
                setShowBadge(false)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.notif_channel_alerts),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_alerts_desc)
            }

            manager.createNotificationChannel(recordingChannel)
            manager.createNotificationChannel(alertsChannel)
        }

        fun startOrUpdate(context: Context, title: String, text: String) {
            val perms = PermissionHelper.checkStatus(context)
            // On Android 14+, connectedDevice FGS requires BLUETOOTH_CONNECT; skip cleanly if missing.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !perms.bluetoothGranted) {
                return
            }
            ensureChannels(context)
            val intent = Intent(context, ObdRecordingService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: RuntimeException) {
                // Gracefully ignore background start restrictions (e.g. MIUI battery saver)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ObdRecordingService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: RuntimeException) {
                // Service may already be stopped
            }
        }

        fun notifyNewDtc(context: Context, codes: List<String>, isSimulated: Boolean) {
            if (codes.isEmpty()) return
            val perms = PermissionHelper.checkStatus(context)
            if (!perms.notificationGranted) return
            ensureChannels(context)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_DTC_BASE,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val prefix = if (isSimulated) "[Simülatör] " else ""
            val title = "${prefix}Yeni arıza kodu tespit edildi"
            val body = if (codes.size == 1) {
                "${codes.first()} kaydedildi. Detaylar için Arızalar sekmesine bak."
            } else {
                "${codes.joinToString(", ")} kaydedildi. Detaylar için Arızalar sekmesine bak."
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            try {
                NotificationManagerCompat.from(context)
                    .notify(NOTIFICATION_ID_DTC_BASE + (if (isSimulated) 1 else 0), notification)
            } catch (_: SecurityException) {
                // Permission revoked mid-session
            }
        }

        private fun buildRecordingNotification(
            context: Context,
            title: String,
            text: String
        ): Notification {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_RECORDING,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_RECORDING)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pendingIntent)
                .build()
        }
    }
}

package com.trilink.app.nfc

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.trilink.app.R

/**
 * Plain ongoing notification used while an NFC write is in flight.
 *
 * Live Updates (`Notification.ProgressStyle`) is a Phase 7 polish item; the
 * fallback path below is the contract-mandated low-version behaviour.
 */
class WriteNotifier(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun start() {
        if (!canNotify()) return
        ensureChannel()
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(context.getString(R.string.nfc_write_notification_title))
                .setContentText(context.getString(R.string.nfc_write_notification_text))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setProgress(0, 0, true)
                .build()
        runCatching { manager?.notify(NOTIFICATION_ID, notification) }
    }

    fun stop() {
        runCatching { manager?.cancel(NOTIFICATION_ID) }
    }

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun ensureChannel() {
        val existing = manager?.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.nfc_write_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                )
            manager?.createNotificationChannel(channel)
        }
    }

    private companion object {
        const val CHANNEL_ID = "nfc_write_progress"
        const val NOTIFICATION_ID = 4101
    }
}

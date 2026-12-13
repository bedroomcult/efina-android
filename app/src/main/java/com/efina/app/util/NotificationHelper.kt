package com.efina.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import com.efina.app.MainActivity
import com.efina.app.util.UpdateChecker.UpdateInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts system notifications when a new app update is available.
 *
 * Creates the notification channel on demand and fires a replaceable notification
 * (fixed ID) so repeated checks don't stack multiple notifications.
 */
@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val notificationManager: NotificationManagerCompat =
        NotificationManagerCompat.from(context)

    private val channelId = "efina_updates"
    private val notificationId = 1

    /**
     * Creates the notification channel (API 26+). Safe to call on every start.
     */
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Efina Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notify when a new version of Efina is available"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    /**
     * Posts a notification that an update is available. Tapping it opens MainActivity;
     * when the app comes to the foreground the existing UpdateDialog is shown.
     */
    fun notifyUpdate(updateInfo: UpdateInfo) {
        ensureChannel()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, notificationId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Efina Update Available")
            .setContentText("Version ${updateInfo.version} is ready to install")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        // POST_NOTIFICATIONS is granted at runtime on API 33+. Without this
        // check the call throws SecurityException on new installs; lint flagged
        // it, and it was previously masked because the lint step was allowed to
        // fail.
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationManager.notify(notificationId, notification)
    }

    // ── Reminders (budget / debt / scheduled) ──────────────────────────
    // Deduped per (kind,id): re-running the daily check replaces the same
    // notification instead of stacking a new one. Fired keys persist in
    // PreferencesManager so a restart does not re-notify everything.
    // ponytail: no per-entity settings UI — the OS channel toggle is the switch.

    private fun ensureReminderChannel(id: String, name: String, desc: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = desc
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun canPost(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED

    @androidx.annotation.RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    fun notifyReminder(kind: String, entityId: Long, title: String, text: String, deepLink: String, requestCode: Int) {
        ensureReminderChannel("efina_reminders", "Efina Reminders", "Budget, debt and scheduled reminders")
        if (!canPost()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = android.net.Uri.parse(deepLink)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, "efina_reminders")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        val nid = (kind.hashCode() and 0xFFFF) * 100000 + (entityId % 100000).toInt()
        notificationManager.notify(nid, notification)
    }
}

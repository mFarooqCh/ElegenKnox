package com.elegen.elegencashbook.data.notification

import android.Manifest
import android.annotation.SuppressLint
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
import com.elegen.elegencashbook.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** The app's notification channels and the one place that posts notifications. */
@Singleton
class AppNotifications @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /** Idempotent — Android keeps the user's per-channel choices when a channel is re-created. */
    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_DAILY_REMINDER, "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "A reminder to add the day's entries" },
                NotificationChannel(CHANNEL_GROUP_ACTIVITY, "Group activity", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Entries added by others to your group books" },
            )
        )
    }

    /** False when the user turned notifications off or (Android 13+) hasn't granted the permission. */
    fun canPost(): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Posts (or replaces, same [notificationId]) a notification that opens [tapIntent] when tapped.
     * [notificationId] doubles as the PendingIntent request code, so distinct ids keep distinct tap targets.
     */
    @SuppressLint("MissingPermission") // checked by canPost()
    fun post(channelId: String, notificationId: Int, title: String, text: String, tapIntent: Intent) {
        if (!canPost()) return
        val contentIntent = PendingIntent.getActivity(
            context, notificationId, tapIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_DAILY_REMINDER = "daily_reminder"
        const val CHANNEL_GROUP_ACTIVITY = "group_activity"

        const val ID_DAILY_REMINDER = 1
    }
}

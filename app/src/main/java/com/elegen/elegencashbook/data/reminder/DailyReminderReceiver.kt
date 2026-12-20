package com.elegen.elegencashbook.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.elegen.elegencashbook.MainActivity
import com.elegen.elegencashbook.core.common.AppScope
import com.elegen.elegencashbook.data.local.prefs.AppPreferences
import com.elegen.elegencashbook.data.notification.AppNotifications
import com.elegen.elegencashbook.domain.usecase.HasOwnEntryOnDay
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId

// Entry point instead of @AndroidEntryPoint: Hilt receivers need super.onReceive(), which Kotlin
// refuses on BroadcastReceiver's abstract onReceive.
@EntryPoint
@InstallIn(SingletonComponent::class)
interface DailyReminderEntryPoint {
    fun scheduler(): DailyReminderScheduler
    fun preferences(): AppPreferences
    fun notifications(): AppNotifications
    fun hasOwnEntryOnDay(): HasOwnEntryOnDay
    @AppScope fun appScope(): CoroutineScope
}

private fun Context.reminderDeps() =
    EntryPointAccessors.fromApplication(applicationContext, DailyReminderEntryPoint::class.java)

/** Fired by the Daily Reminder alarm. Not exported: only our own PendingIntent reaches it. */
class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val deps = context.reminderDeps()
        val pending = goAsync()
        deps.appScope().launch {
            try {
                // Re-arm first, so a failure below never loses tomorrow's reminder.
                deps.scheduler().reschedule()
                if (!deps.preferences().dailyReminderNow().enabled || !deps.notifications().canPost()) return@launch
                // null = couldn't tell in time (session still loading); stay quiet rather than nag wrongly.
                val hasEntry = withTimeoutOrNull(CHECK_TIMEOUT_MS) {
                    deps.hasOwnEntryOnDay()(LocalDate.now(), ZoneId.systemDefault())
                } ?: return@launch
                if (!hasEntry) {
                    deps.notifications().post(
                        channelId = AppNotifications.CHANNEL_DAILY_REMINDER,
                        notificationId = AppNotifications.ID_DAILY_REMINDER,
                        title = "Add today's entries",
                        text = "You haven't recorded any entries today.",
                        tapIntent = Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.elegen.elegencashbook.action.DAILY_REMINDER"
        private const val CHECK_TIMEOUT_MS = 8_000L
    }
}

/** Alarms are wiped on reboot and go stale on a clock or timezone change: re-arm for the new local time. */
class DailyReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESCHEDULE_ACTIONS) return
        val deps = context.reminderDeps()
        val pending = goAsync()
        deps.appScope().launch {
            try {
                deps.scheduler().reschedule()
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}

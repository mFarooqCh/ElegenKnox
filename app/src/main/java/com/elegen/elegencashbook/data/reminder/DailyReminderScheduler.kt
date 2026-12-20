package com.elegen.elegencashbook.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.elegen.elegencashbook.core.common.AppScope
import com.elegen.elegencashbook.data.local.prefs.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Arms the Daily Reminder alarm for the next occurrence of the chosen time. Inexact
 * ([AlarmManager.setWindow]) on purpose: exact alarms need an extra permission prompt.
 */
@Singleton
class DailyReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferences,
    @AppScope private val scope: CoroutineScope,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** Arms (or cancels, when turned off) from the stored setting. Re-arming replaces any pending alarm. */
    suspend fun reschedule() {
        val setting = prefs.dailyReminderNow()
        if (setting.enabled) {
            alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP,
                nextTriggerAt(ZonedDateTime.now(), setting.minuteOfDay),
                WINDOW_MS,
                alarmIntent(),
            )
        } else {
            alarmManager.cancel(alarmIntent())
        }
    }

    fun rescheduleInBackground() {
        scope.launch { reschedule() }
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, DailyReminderReceiver::class.java).setAction(DailyReminderReceiver.ACTION_FIRE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val WINDOW_MS = 10 * 60 * 1000L

        /** Next [minuteOfDay] strictly after [now], in [now]'s zone (local wall-clock time, DST-safe). */
        fun nextTriggerAt(now: ZonedDateTime, minuteOfDay: Int): Long {
            val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
            val today = now.toLocalDate().atTime(time).atZone(now.zone)
            val next = if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
            return next.toInstant().toEpochMilli()
        }
    }
}

package com.elegen.elegencashbook.data.notification

import android.content.Context
import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.elegen.elegencashbook.BookDetailsActivity
import com.elegen.elegencashbook.data.local.dao.BookDao
import com.elegen.elegencashbook.data.local.prefs.AppPreferences
import com.elegen.elegencashbook.data.sync.BookActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Posts one Group Activity Notification per Book (spec 9.7). */
@Singleton
class GroupActivityNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notifications: AppNotifications,
    private val prefs: AppPreferences,
    private val bookDao: BookDao,
) {
    suspend fun notify(activity: List<BookActivity>) {
        if (activity.isEmpty() || !notifications.canPost() || !prefs.groupActivityNotificationsNow()) return
        // The open app already shows new entries live (Realtime), so a notification would be noise.
        if (isForeground()) return
        for (book in activity) {
            val entity = bookDao.getById(book.bookId) ?: continue
            val n = book.newEntryCount
            val tap = Intent(context, BookDetailsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("book_id", entity.id)
                .putExtra("book_name", entity.name)
                .putExtra("business_id", entity.businessId)
            notifications.post(
                channelId = AppNotifications.CHANNEL_GROUP_ACTIVITY,
                notificationId = notificationIdFor(entity.id),
                title = entity.name,
                text = if (n == 1) "1 new entry from your team" else "$n new entries from your team",
                tapIntent = tap,
            )
        }
    }

    private suspend fun isForeground(): Boolean = withContext(Dispatchers.Main) {
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }

    private companion object {
        // Stable per Book (so a later pull replaces that Book's notification) and clear of the
        // small fixed ids AppNotifications hands out (Daily Reminder = 1).
        fun notificationIdFor(bookId: String): Int = 10_000 + (bookId.hashCode() and 0x7fffffff) % 1_000_000
    }
}

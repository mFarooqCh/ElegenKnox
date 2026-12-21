package com.elegen.elegencashbook.data.local.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "elegen_prefs")

/** Non-sensitive local prefs. Session/token material goes to the encrypted store in P3, not here. */
@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyActiveBusinessId = stringPreferencesKey("active_business_id")
    private val keyDeviceId = stringPreferencesKey("device_id")

    val activeBusinessId: Flow<String?> =
        context.dataStore.data.map { it[keyActiveBusinessId] }

    suspend fun setActiveBusinessId(id: String) {
        context.dataStore.edit { it[keyActiveBusinessId] = id }
    }

    suspend fun clearActiveBusinessId() {
        context.dataStore.edit { it.remove(keyActiveBusinessId) }
    }

    // In-memory only (process lifetime), not DataStore: "continue as guest" should only skip the
    // login prompt for the current app session. Closing and reopening the app must prompt again.
    private val _guestModeChosen = MutableStateFlow(false)
    val guestModeChosen: Flow<Boolean> = _guestModeChosen.asStateFlow()

    fun setGuestModeChosen(chosen: Boolean) {
        _guestModeChosen.value = chosen
    }

    /** Fresh-install state (deviceId regenerates on next use). */
    suspend fun clearAll() {
        cachedDeviceId = null
        _guestModeChosen.value = false
        context.dataStore.edit {
            // App Lock guards the phone, not an account: it must survive "sign out and wipe".
            val appLock = it[keyAppLockEnabled]
            it.clear()
            if (appLock != null) it[keyAppLockEnabled] = appLock
        }
    }

    private val deviceIdMutex = Mutex()
    @Volatile private var cachedDeviceId: String? = null

    /** Delta-pull cursor per entity type (spec §6.4); 0 = never pulled → first pull is a full hydration. */
    suspend fun lastPulledAt(entityType: String): Long =
        context.dataStore.data.first()[longPreferencesKey("last_pulled_$entityType")] ?: 0L

    suspend fun setLastPulledAt(entityType: String, epochMillis: Long) {
        context.dataStore.edit { it[longPreferencesKey("last_pulled_$entityType")] = epochMillis }
    }

    // Was a boolean "dark_theme"; now a 3-way mode. Any pre-existing boolean value is simply ignored
    // (falls back to SYSTEM), which is the sane default for an upgrade.
    private val keyThemeMode = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> =
        context.dataStore.data.map { ThemeMode.fromKey(it[keyThemeMode]) }
    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[keyThemeMode] = mode.key }
    }
    suspend fun themeModeNow(): ThemeMode =
        ThemeMode.fromKey(context.dataStore.data.first()[keyThemeMode])

    /** Stable per-install id for the sync envelope / LWW tiebreak (spec §6.6). */
    suspend fun deviceId(): String {
        cachedDeviceId?.let { return it }
        return deviceIdMutex.withLock {
            cachedDeviceId?.let { return it }
            val existing = context.dataStore.data.first()[keyDeviceId]
            val id = existing ?: UUID.randomUUID().toString().also { fresh ->
                context.dataStore.edit { it[keyDeviceId] = fresh }
            }
            cachedDeviceId = id
            id
        }
    }

    // ── 9.3 Backup ──
    private val keyLastSyncSucceededAt = longPreferencesKey("last_sync_succeeded_at")

    val lastSyncSucceededAt: Flow<Long?> = context.dataStore.data.map { it[keyLastSyncSucceededAt] }

    suspend fun setLastSyncSucceededAt(epochMillis: Long) {
        context.dataStore.edit { it[keyLastSyncSucceededAt] = epochMillis }
    }

    // Daily Reminder (9.4): per device. Unset = on at 22:00; it only posts once notifications are allowed.
    private val keyDailyReminderEnabled = booleanPreferencesKey("daily_reminder_enabled")
    private val keyDailyReminderMinute = intPreferencesKey("daily_reminder_minute_of_day")

    val dailyReminder: Flow<DailyReminderSetting> = context.dataStore.data.map {
        DailyReminderSetting(
            enabled = it[keyDailyReminderEnabled] ?: true,
            minuteOfDay = it[keyDailyReminderMinute] ?: DailyReminderSetting.DEFAULT_MINUTE_OF_DAY,
        )
    }
    suspend fun dailyReminderNow(): DailyReminderSetting = dailyReminder.first()
    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[keyDailyReminderEnabled] = enabled }
    }
    suspend fun setDailyReminderMinuteOfDay(minuteOfDay: Int) {
        context.dataStore.edit { it[keyDailyReminderMinute] = minuteOfDay }
    }

    // Group Activity Notifications (9.7): per device. Unset = on; they only post once notifications are allowed.
    private val keyGroupActivityNotifications = booleanPreferencesKey("group_activity_notifications_enabled")

    val groupActivityNotifications: Flow<Boolean> =
        context.dataStore.data.map { it[keyGroupActivityNotifications] ?: true }
    suspend fun groupActivityNotificationsNow(): Boolean = groupActivityNotifications.first()
    suspend fun setGroupActivityNotifications(enabled: Boolean) {
        context.dataStore.edit { it[keyGroupActivityNotifications] = enabled }
    }

    // ── 9.5 Amount Field Calculator (per device) ──
    private val keyCalculatorEnabled = booleanPreferencesKey("calculator_enabled")
    private val keyCalculatorStyle = stringPreferencesKey("calculator_style")

    val calculatorEnabled: Flow<Boolean> = context.dataStore.data.map { it[keyCalculatorEnabled] ?: false }
    val calculatorStyle: Flow<CalculatorStyle> =
        context.dataStore.data.map { CalculatorStyle.fromKey(it[keyCalculatorStyle]) }

    suspend fun setCalculatorEnabled(enabled: Boolean) {
        context.dataStore.edit { it[keyCalculatorEnabled] = enabled }
    }
    suspend fun setCalculatorStyle(style: CalculatorStyle) {
        context.dataStore.edit { it[keyCalculatorStyle] = style.key }
    }

    /** Style the Entry form should use right now; null = calculator off (plain amount field). */
    suspend fun activeCalculatorStyle(): CalculatorStyle? {
        val prefs = context.dataStore.data.first()
        return if (prefs[keyCalculatorEnabled] == true) CalculatorStyle.fromKey(prefs[keyCalculatorStyle]) else null
    }

    // --- App Lock (9.6): per device, survives logout and guest mode ---
    private val keyAppLockEnabled = booleanPreferencesKey("app_lock_enabled")

    val appLockEnabled: Flow<Boolean> = context.dataStore.data.map { it[keyAppLockEnabled] ?: false }
    suspend fun appLockEnabledNow(): Boolean = appLockEnabled.first()
    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[keyAppLockEnabled] = enabled }
    }
}

data class DailyReminderSetting(val enabled: Boolean, val minuteOfDay: Int) {
    companion object {
        const val DEFAULT_MINUTE_OF_DAY = 22 * 60
    }
}

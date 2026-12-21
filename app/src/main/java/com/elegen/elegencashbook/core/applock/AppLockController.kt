package com.elegen.elegencashbook.core.applock

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.elegen.elegencashbook.AppLockActivity
import com.elegen.elegencashbook.core.common.AppScope
import com.elegen.elegencashbook.data.local.prefs.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one app-wide App Lock hook: decides on every return to the foreground (via [AppLockRule]) and
 * covers whichever activity is in front with [AppLockActivity] until the phone's lock is passed.
 */
@Singleton
class AppLockController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferences,
    @AppScope private val scope: CoroutineScope,
) : Application.ActivityLifecycleCallbacks, DefaultLifecycleObserver {

    @Volatile private var enabled = false
    // elapsedRealtime, not wall clock: changing the phone's time must not skip the lock.
    private var backgroundedAt: Long? = null
    private var resumed: WeakReference<Activity>? = null

    var isLocked = false
        private set

    fun install(app: Application) {
        // Must be known before the first activity resumes, so a cold start locks.
        enabled = runBlocking { prefs.appLockEnabledNow() }
        app.registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        scope.launch {
            prefs.appLockEnabled.collect {
                enabled = it
                withContext(Dispatchers.Main) { resumed?.get()?.let(::applyRecentsPreview) }
            }
        }
    }

    fun unlock() {
        isLocked = false
    }

    override fun onStart(owner: LifecycleOwner) {
        val now = SystemClock.elapsedRealtime()
        isLocked = isLocked || AppLockRule.shouldLock(enabled && DeviceLock.isAvailable(context), backgroundedAt, now)
    }

    override fun onStop(owner: LifecycleOwner) {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onActivityResumed(activity: Activity) {
        resumed = WeakReference(activity)
        applyRecentsPreview(activity)
        if (isLocked && activity !is AppLockActivity) {
            // REORDER_TO_FRONT reuses a lock screen already in the task instead of stacking another.
            activity.startActivity(
                Intent(activity, AppLockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            )
        }
    }

    private fun applyRecentsPreview(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) activity.setRecentsScreenshotEnabled(!enabled)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}

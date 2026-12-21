package com.elegen.elegencashbook.core.applock

/** Decides whether App Lock must ask for the phone's lock when the app comes to the foreground. */
object AppLockRule {

    const val TIMEOUT_MS = 60_000L

    /** [backgroundedAt] is null on a cold start (the process never went to the background). */
    fun shouldLock(enabled: Boolean, backgroundedAt: Long?, now: Long): Boolean {
        if (!enabled) return false
        if (backgroundedAt == null) return true
        return now - backgroundedAt > TIMEOUT_MS
    }
}

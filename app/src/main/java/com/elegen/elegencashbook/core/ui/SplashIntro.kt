package com.elegen.elegencashbook.core.ui

import android.app.Activity
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver

// Splash draw-in is 900 ms and starts shortly after the process does; the margin covers that gap.
private const val SPLASH_INTRO_MS = 1100L

/**
 * Keeps the API 31+ system splash up until its Entry E draw-in has played, by withholding the
 * first frame. Only cold starts are held (deadline is measured from process start), so warm
 * launches and re-creations open instantly.
 */
fun Activity.holdSplashUntilIntroPlayed() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val deadline = Process.getStartUptimeMillis() + SPLASH_INTRO_MS
    if (SystemClock.uptimeMillis() >= deadline) return
    val content = findViewById<View>(android.R.id.content)
    content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
            if (SystemClock.uptimeMillis() < deadline) return false
            content.viewTreeObserver.removeOnPreDrawListener(this)
            return true
        }
    })
}

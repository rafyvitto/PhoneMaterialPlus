package com.rafyvitto.phoneplus.ui

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity

/**
 * Holds back the activity's first frame (the system launch splash or window background stays
 * visible) until [ready] returns true, so the UI never flashes in the default theme while the
 * saved settings are still being read. Gives up after [timeoutMs] so a slow disk can't hang the app.
 *
 * Call after `setContent`.
 */
fun ComponentActivity.holdFirstFrameUntil(timeoutMs: Long = 1_000, ready: () -> Boolean) {
    if (ready()) return
    val content = findViewById<View>(android.R.id.content)
    val start = SystemClock.uptimeMillis()
    content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
            // Returning false cancels this draw and schedules another pass on the next frame.
            if (!ready() && SystemClock.uptimeMillis() - start < timeoutMs) return false
            content.viewTreeObserver.removeOnPreDrawListener(this)
            return true
        }
    })
}

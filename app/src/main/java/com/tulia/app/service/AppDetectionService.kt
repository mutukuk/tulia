package com.tulia.app.service

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.tulia.app.core.AppRules
import com.tulia.app.core.Constants

/**
 * Reliable foreground-app detection from accessibility window events.
 *
 * - Listens only to [AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED]
 * - Debounces OEM event bursts (last package in window wins)
 * - Suppresses duplicate emissions for the same foreground package
 * - Never throws from the accessibility callback path
 */
class AppDetectionService(
    private val selfPackage: String,
    private val debounceMs: Long = Constants.DEBOUNCE_MS,
    private val listener: Listener,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) {

    interface Listener {
        /** Called once per distinct foreground transition after debounce settles. */
        fun onForegroundApp(packageName: String, decision: AppRules.Decision)
    }

    private val lock = Any()

    @Volatile
    private var lastEmittedPackage: String? = null

    private var pendingPackage: String? = null
    private var debounceRunnable: Runnable? = null

    fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            if (event == null) return
            if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

            val rawPackage = event.packageName?.toString()
            val packageName = rawPackage?.trim().orEmpty()

            Log.d(
                TAG,
                "TYPE_WINDOW_STATE_CHANGED pkg=${packageName.ifEmpty { "<empty>" }} " +
                    "class=${event.className}",
            )

            if (packageName.isEmpty()) {
                Log.w(TAG, "ignored empty packageName")
                return
            }

            if (packageName.equals(selfPackage, ignoreCase = true)) {
                Log.d(TAG, "ignored self package: $packageName")
                return
            }

            scheduleDebouncedDelivery(packageName)
        } catch (t: Throwable) {
            Log.e(TAG, "onAccessibilityEvent failed safely", t)
        }
    }

    fun reset() {
        synchronized(lock) {
            debounceRunnable?.let { mainHandler.removeCallbacks(it) }
            debounceRunnable = null
            pendingPackage = null
            lastEmittedPackage = null
        }
        Log.d(TAG, "detection state reset")
    }

    fun destroy() {
        reset()
    }

    private fun scheduleDebouncedDelivery(packageName: String) {
        synchronized(lock) {
            pendingPackage = packageName
            debounceRunnable?.let { mainHandler.removeCallbacks(it) }

            val runnable = Runnable {
                val target = synchronized(lock) {
                    pendingPackage.also {
                        pendingPackage = null
                        debounceRunnable = null
                    }
                } ?: return@Runnable

                try {
                    emitIfForegroundChanged(target)
                } catch (t: Throwable) {
                    Log.e(TAG, "emitIfForegroundChanged failed for $target", t)
                }
            }

            debounceRunnable = runnable
            mainHandler.postDelayed(runnable, debounceMs.coerceIn(Constants.DEBOUNCE_MS_MIN, Constants.DEBOUNCE_MS_MAX))
        }
    }

    private fun emitIfForegroundChanged(packageName: String) {
        val previous = lastEmittedPackage
        if (previous != null && previous.equals(packageName, ignoreCase = true)) {
            Log.d(TAG, "suppressed duplicate foreground: $packageName")
            return
        }

        lastEmittedPackage = packageName
        val decision = AppRules.evaluate(packageName)

        Log.i(
            TAG,
            "foreground confirmed: $packageName intercept=${decision.shouldIntercept} " +
                "delay=${decision.delaySeconds}s reason=${decision.reason} (was=$previous)",
        )

        listener.onForegroundApp(packageName, decision)
    }
}

private const val TAG = "TuliaAppDetection"

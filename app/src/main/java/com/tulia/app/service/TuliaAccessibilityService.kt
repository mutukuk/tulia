package com.tulia.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.tulia.app.TuliaApplication
import com.tulia.app.core.AppRules
import com.tulia.app.overlay.OverlayManager

/**
 * Accessibility entry point. Foreground detection is delegated to [AppDetectionService].
 */
class TuliaAccessibilityService : AccessibilityService() {

    private lateinit var overlayManager: OverlayManager
    private lateinit var appDetection: AppDetectionService
    private val sessionTracker = ForegroundSessionTracker()

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as TuliaApplication
        overlayManager = app.overlayManager

        appDetection = AppDetectionService(
            selfPackage = packageName,
            listener = AppDetectionService.Listener { packageName, decision ->
                handleForeground(packageName, decision)
            },
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        appDetection.onAccessibilityEvent(event)
    }

    override fun onInterrupt() {
        // Passive service — overlay lifecycle is managed elsewhere.
    }

    override fun onDestroy() {
        if (::appDetection.isInitialized) {
            appDetection.destroy()
        }
        overlayManager.release()
        sessionTracker.clear()
        super.onDestroy()
    }

    private fun handleForeground(packageName: String, decision: AppRules.Decision) {
        if (overlayManager.isVisible) return

        if (!decision.shouldIntercept) {
            sessionTracker.onNonBlockedForeground(packageName)
            return
        }

        if (sessionTracker.isAllowed(packageName)) return

        overlayManager.show(delaySeconds = decision.delaySeconds) {
            sessionTracker.markAllowed(packageName)
        }
    }
}

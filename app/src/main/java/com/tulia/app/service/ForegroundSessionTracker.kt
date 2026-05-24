package com.tulia.app.service

/**
 * Tracks apps that already passed the pause screen this foreground session,
 * so we do not re-intercept until the user leaves the app.
 */
internal class ForegroundSessionTracker {

    @Volatile
    private var allowedPackage: String? = null

    fun isAllowed(packageName: String): Boolean =
        allowedPackage?.equals(packageName, ignoreCase = true) == true

    fun markAllowed(packageName: String) {
        allowedPackage = packageName
    }

    /** Clears when user moves to a non-blocked foreground app (e.g. home, settings). */
    fun onNonBlockedForeground(packageName: String) {
        val current = allowedPackage ?: return
        if (!current.equals(packageName, ignoreCase = true)) {
            allowedPackage = null
        }
    }

    fun clear() {
        allowedPackage = null
    }
}

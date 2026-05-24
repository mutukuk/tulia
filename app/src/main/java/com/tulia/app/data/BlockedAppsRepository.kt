package com.tulia.app.data

import android.content.Context
import com.tulia.app.core.AppRules

/**
 * Persists blacklist overrides; per-app delays live in [AppRules] (in-memory).
 */
class BlockedAppsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadIntoAppRules() {
        val stored = prefs.getStringSet(KEY_BLOCKED, null) ?: return
        AppRules.replaceBlacklist(stored)
    }

    fun saveBlacklist(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_BLOCKED, packages).apply()
        AppRules.replaceBlacklist(packages)
    }

    fun getBlacklist(): Set<String> = AppRules.getBlacklist()

    companion object {
        private const val PREFS_NAME = "tulia_prefs"
        private const val KEY_BLOCKED = "blocked_packages"
    }
}

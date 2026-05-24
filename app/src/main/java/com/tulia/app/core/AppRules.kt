package com.tulia.app.core

/**
 * Central interception policy (singleton).
 *
 * Priority: whitelist → blacklist → unknown (safe fallback: never interrupt).
 */
object AppRules {

    data class Decision(
        val shouldIntercept: Boolean,
        val delaySeconds: Int,
        val reason: Reason,
    )

    enum class Reason {
        WHITELISTED,
        BLACKLISTED,
        UNKNOWN,
    }

    private val lock = Any()

    private val whitelist: MutableSet<String> = DEFAULT_WHITELIST.toMutableSet()
    private val blacklist: MutableSet<String> = DEFAULT_BLACKLIST.toMutableSet()
    private val perAppDelaySeconds: MutableMap<String, Int> = mutableMapOf()

    fun evaluate(packageName: String): Decision {
        val normalized = normalize(packageName)
        if (normalized.isEmpty()) {
            return unknownDecision()
        }

        synchronized(lock) {
            if (whitelist.contains(normalized)) {
                return Decision(
                    shouldIntercept = false,
                    delaySeconds = defaultDelaySeconds(),
                    reason = Reason.WHITELISTED,
                )
            }

            if (blacklist.contains(normalized)) {
                val delay = resolveDelaySeconds(normalized)
                return Decision(
                    shouldIntercept = true,
                    delaySeconds = delay,
                    reason = Reason.BLACKLISTED,
                )
            }

            return unknownDecision()
        }
    }

    /** Safe fallback: unknown apps are never interrupted. */
    private fun unknownDecision(): Decision =
        Decision(
            shouldIntercept = false,
            delaySeconds = defaultDelaySeconds(),
            reason = Reason.UNKNOWN,
        )

    fun isWhitelisted(packageName: String): Boolean =
        synchronized(lock) { whitelist.contains(normalize(packageName)) }

    fun isBlacklisted(packageName: String): Boolean =
        synchronized(lock) { blacklist.contains(normalize(packageName)) }

    fun getBlacklist(): Set<String> = synchronized(lock) { blacklist.toSet() }

    fun replaceBlacklist(packages: Collection<String>) {
        synchronized(lock) {
            blacklist.clear()
            blacklist.addAll(packages.map(::normalize).filter { it.isNotEmpty() })
        }
    }

    fun addToBlacklist(packageName: String) {
        val normalized = normalize(packageName)
        if (normalized.isEmpty()) return
        synchronized(lock) { blacklist.add(normalized) }
    }

    fun removeFromBlacklist(packageName: String) {
        synchronized(lock) { blacklist.remove(normalize(packageName)) }
    }

    fun setPerAppDelaySeconds(packageName: String, seconds: Int) {
        val normalized = normalize(packageName)
        if (normalized.isEmpty()) return
        synchronized(lock) {
            perAppDelaySeconds[normalized] = seconds.coerceIn(
                Constants.MIN_DELAY_SECONDS,
                Constants.MAX_DELAY_SECONDS,
            )
        }
    }

    fun getPerAppDelaySeconds(packageName: String): Int? =
        synchronized(lock) { perAppDelaySeconds[normalize(packageName)] }

    fun clearPerAppDelaySeconds(packageName: String) {
        synchronized(lock) { perAppDelaySeconds.remove(normalize(packageName)) }
    }

    fun clearAllPerAppDelays() {
        synchronized(lock) { perAppDelaySeconds.clear() }
    }

    private fun resolveDelaySeconds(normalizedPackage: String): Int {
        val custom = perAppDelaySeconds[normalizedPackage]
        val base = custom ?: defaultDelaySeconds()
        return base.coerceIn(Constants.MIN_DELAY_SECONDS, Constants.MAX_DELAY_SECONDS)
    }

    private fun defaultDelaySeconds(): Int = Constants.COUNTDOWN_SECONDS

    private fun normalize(packageName: String): String =
        packageName.trim().lowercase()

    /** Never interrupted — system, communication, navigation, banking. */
    private val DEFAULT_WHITELIST = setOf(
        // System / shell
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.miui.home",
        "com.sec.android.app.launcher",
        "com.transsion.hilauncher",
        // Phone
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.sh.smart.caller",
        // Messages / SMS
        "com.android.mms",
        "com.android.messaging",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        // Maps / navigation
        "com.google.android.apps.maps",
        "com.waze",
        // Banking / payments (common; not exhaustive)
        "com.chase.sig.android",
        "com.bankofamerica.bofa",
        "com.wf.wellsfargomobile",
        "com.capitalone.mobile",
        "com.usaa.mobile.android",
        "com.usbank.mobilebanking",
        "com.citi.citimobile",
        "com.paypal.android.p2pmobile",
        "com.squareup.cash",
        "com.venmo",
        "uk.co.hsbc.hsbcukmobilebanking",
        "com.barclays.android.barclaysmobilebanking",
    )

    /** Social / reward-loop apps (v0.1 defaults). */
    private val DEFAULT_BLACKLIST = setOf(
        "com.instagram.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.twitter.android",
        "com.google.android.youtube",
        "com.reddit.frontpage",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.snapchat.android",
        "com.pinterest",
        "com.discord",
        "com.spotify.music",
        "com.netflix.mediaclient",
        "com.linkedin.android",
        "com.tumblr",
        "com.bereal.ft",
        "com.instagram.barcelona",
        "tv.twitch.android.app",
    )
}

package com.tulia.app.core

import android.os.Build

/**
 * Detects the device OEM and returns battery / background protection instructions
 * for keeping TULIA reliable in the background.
 */
object OemProtectionGuide {

    enum class OemManufacturer {
        XIAOMI,
        HUAWEI,
        SAMSUNG,
        TECNO,
        INFINIX,
        GENERIC,
    }

    data class Guide(
        val manufacturer: OemManufacturer,
        val brandDisplayName: String,
        val summary: String,
        val steps: List<String>,
        val extraTips: List<String> = emptyList(),
    )

    private val guides: Map<OemManufacturer, Guide> = mapOf(
        OemManufacturer.XIAOMI to Guide(
            manufacturer = OemManufacturer.XIAOMI,
            brandDisplayName = "Xiaomi / Redmi / POCO",
            summary = "MIUI aggressively stops background apps unless you exempt TULIA.",
            steps = listOf(
                "Open Settings → Apps → Manage apps → TULIA.",
                "Enable Autostart.",
                "Tap Battery saver → No restrictions.",
                "Enable Display pop-up windows while running in background (if shown).",
                "Open Recents, pull down the TULIA card, and tap Lock.",
            ),
            extraTips = listOf(
                "Disable MIUI battery saver for TULIA if pauses stop after reboot.",
            ),
        ),
        OemManufacturer.HUAWEI to Guide(
            manufacturer = OemManufacturer.HUAWEI,
            brandDisplayName = "Huawei / Honor",
            summary = "EMUI / HarmonyOS requires manual launch and background permissions.",
            steps = listOf(
                "Open Settings → Battery → App launch.",
                "Find TULIA → switch to Manage manually.",
                "Enable Auto-launch, Secondary launch, and Run in background.",
                "Open Settings → Apps → Apps → TULIA → Battery → keep unrestricted.",
                "Add TULIA to Protected apps if your device shows that menu.",
            ),
            extraTips = listOf(
                "On newer Huawei devices, also disable Power-intensive prompt for TULIA.",
            ),
        ),
        OemManufacturer.SAMSUNG to Guide(
            manufacturer = OemManufacturer.SAMSUNG,
            brandDisplayName = "Samsung",
            summary = "One UI sleeping apps can block accessibility from staying active.",
            steps = listOf(
                "Open Settings → Apps → TULIA → Battery.",
                "Set battery usage to Unrestricted.",
                "Open Settings → Battery and device care → Battery → Background usage limits.",
                "Remove TULIA from Sleeping apps; add to Never sleeping apps if available.",
                "Open Recents, tap the TULIA icon → Lock this app.",
            ),
            extraTips = listOf(
                "Turn off Put unused apps to sleep while testing TULIA.",
            ),
        ),
        OemManufacturer.TECNO to Guide(
            manufacturer = OemManufacturer.TECNO,
            brandDisplayName = "Tecno",
            summary = "HiOS / Phone Master limits background activity unless TULIA is allowed.",
            steps = listOf(
                "Open Phone Master (or Security) → Autostart → enable TULIA.",
                "Open Settings → Battery → Background power consumption management.",
                "Find TULIA → choose Don't allow (or No restriction).",
                "Open Settings → Apps → Autostart → enable TULIA.",
                "Lock TULIA in Recents (menu or pull-down on the app card).",
            ),
            extraTips = listOf(
                "Disable ultra power saving while using TULIA.",
            ),
        ),
        OemManufacturer.INFINIX to Guide(
            manufacturer = OemManufacturer.INFINIX,
            brandDisplayName = "Infinix",
            summary = "XOS uses Transsion battery tools similar to Tecno — allow autostart and background run.",
            steps = listOf(
                "Open Phone Master → Boost → Autostart → enable TULIA.",
                "Open Settings → Battery → App power management → TULIA → Allow background activity.",
                "Open Settings → Apps → Autostart management → enable TULIA.",
                "Set TULIA battery mode to No restriction (Settings → Apps → TULIA → Battery).",
                "Lock TULIA in Recents so the system does not clear it.",
            ),
            extraTips = listOf(
                "If prompts still fail, reboot after changing autostart settings.",
            ),
        ),
        OemManufacturer.GENERIC to Guide(
            manufacturer = OemManufacturer.GENERIC,
            brandDisplayName = "Android",
            summary = "Allow TULIA to run without battery restrictions and keep it enabled in Accessibility.",
            steps = listOf(
                "Open Settings → Apps → TULIA → Battery → Unrestricted (or Don't optimize).",
                "Open Settings → Apps → Special access → Battery optimization → All apps → TULIA → Don't optimize.",
                "Ensure Accessibility and Display over other apps stay enabled for TULIA.",
                "Disable aggressive battery saver modes while testing.",
            ),
            extraTips = emptyList(),
        ),
    )

    fun detectManufacturer(): OemManufacturer {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()

        return when {
            matches(manufacturer, brand, "xiaomi", "redmi", "poco") -> OemManufacturer.XIAOMI
            matches(manufacturer, brand, "huawei", "honor") -> OemManufacturer.HUAWEI
            matches(manufacturer, brand, "samsung") -> OemManufacturer.SAMSUNG
            matches(manufacturer, brand, "tecno") -> OemManufacturer.TECNO
            matches(manufacturer, brand, "infinix") -> OemManufacturer.INFINIX
            else -> OemManufacturer.GENERIC
        }
    }

    fun getGuide(): Guide = getGuideFor(detectManufacturer())

    fun getGuideFor(manufacturer: OemManufacturer): Guide =
        guides[manufacturer] ?: guides.getValue(OemManufacturer.GENERIC)

    private fun matches(manufacturer: String, brand: String, vararg tokens: String): Boolean =
        tokens.any { token ->
            manufacturer.contains(token) || brand.contains(token)
        }
}

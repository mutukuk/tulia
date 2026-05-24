# TULIA (v0.1)

Android-only impulse control: intercepts selected apps with a 3-second full-screen pause before you continue.

## Architecture

```
app/src/main/java/com/tulia/app/
├── service/     TuliaAccessibilityService, ForegroundSessionTracker
├── overlay/     OverlayManager, OverlayLayoutFactory
├── core/        AppRules, CountdownEngine, OemProtectionGuide, PermissionHelper
├── data/        BlockedAppsRepository (local SharedPreferences)
└── ui/          MainActivity, SettingsScreen (Compose)
```

## Permissions

1. **Display over other apps** — overlay (`TYPE_APPLICATION_OVERLAY`)
2. **Accessibility** — `TYPE_WINDOW_STATE_CHANGED` for foreground detection

## OEM notes (Xiaomi / Samsung / Tecno)

- Disable battery optimization for TULIA
- Enable autostart (where available)
- Lock app in recents if the service is killed

## Build

Open in Android Studio or:

```bash
./gradlew assembleDebug
```

## App rules

- **Whitelist** — phone, messages, maps, banking, launchers (never interrupted)
- **Blacklist** — social/reward apps (Instagram, TikTok, X, YouTube, Reddit, etc.)
- **Per-app delay** — `AppRules.setPerAppDelaySeconds(pkg, seconds)` (in-memory)
- **Unknown apps** — never interrupted (safe fallback)

# Blockerolli v1.2

**Blockerolli** (`io.github.h1177111.blockerolli`) is a free, open-source (**GNU GPL v3.0**), fully on-device Android content blocker and habit-control app with **zero accounts, zero analytics, and zero backend servers**.

## What's Fixed in v1.2 (OnePlus / OxygenOS, Device Admin & AV Compatibility — Zero Features Removed)
- **Device Admin Prompt & Settings Guard Fix**: Fixed Settings Tamper Protection blocking Blockerolli's own Device Admin activation prompt on Android/OxygenOS (`SettingsGuardPolicy` now allows Device Admin activation screens, uses a neutral `Blockerolli Protection` admin label, and matches `"uninstall"` as a whole word while keeping Force Stop, Deactivate, Clear Data, Uninstall, and VPN Disconnect strictly guarded).
- **Quiet Idle Background Behavior (OnePlus Device Cleaner Fix)**: Removed the 5-second background `PackageManager` polling loop (relying on `RECEIVER_NOT_EXPORTED` dynamic `ACTION_PACKAGE_ADDED` monitoring), paused `UsageStatsManager` polling while the screen is off, stopped background `BlockActivity` pop-ups while locked/idle or lacking overlay permission, and avoided unnecessary VPN restarts on normal app installs.
- **Scoped Package Visibility & Zero Battery-Whitelist Permission**: Removed `QUERY_ALL_PACKAGES` (replaced with scoped `<queries>`) and removed `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (opens standard Android Battery Optimization settings directly) while keeping the full App Rules list, new-app detection, VPN app guard, and Unrestricted battery status check intact.
- **Minimal Accessibility Flags, Non-Fullscreen Overlay & Clean Build**: Switched `accessibility_service_config.xml` to `flagDefault`, replaced full-screen `MATCH_PARENT` Accessibility overlays with bounded/compact floating cards, replaced `ic_lock_lock` with `R.drawable.ic_shield_24`, trimmed vendor `QUICKBOOT_POWERON` actions from `BootReceiver`, and enabled R8 shrinking (`-dontobfuscate`).

## Key Features
- **On-device DNS filtering VPN (IPv4 + IPv6)**: Routes only DNS (UDP port 53) to Cloudflare 1.1.1.1 for Families (`1.1.1.3` / `1.0.0.3` and `2606:4700:4700::1113` / `2606:4700:4700::1003`) paired with an offline bundled index of 76,800+ adult domains (`StevenBlack/hosts`, MIT), offline `SERVFAIL` fallback, SafeSearch DNS enforcement (Google, Bing, DuckDuckGo; YouTube left untouched), known web-proxy domain blocking, and a 5-minute + 50-character-verified allowlist.
- **24h / 48h Slow Unlock + 50-char Friction**: Optional cooldown before weakening protection, disabling bedtime, or loosening app rules, plus a custom no-paste 50-character challenge.
- **Per-app Rules & Bypass Guards**: `Allow`, `Delay (15s + 10m pass)`, or `Block` per app; automatic delay/block on newly installed apps; minimum 15s delay on third-party VPN apps; configurable Bedtime hours upgrading `Delay` to strict `Block`.
- **Opt-in Screen Shield & Tamper Protection**: Disclosed Accessibility service (`TYPE_ACCESSIBILITY_OVERLAY`) covers NSFW cards and locks X/Reddit 18+ toggles without closing the app, blocks web-proxy/adult pages in browsers, and guards Blockerolli's Settings Force-Stop/Uninstall/VPN/Accessibility screens alongside optional Device Admin uninstall protection. Password/PIN fields, calls, contacts, SMS, emergency, and health/crisis apps & contexts are always exempted and screen contents are never logged or stored.
- **Calm Replacement Screen**: Curated public-domain and open-licensed passages across 8 languages (`en`, `ar`, `ru`, `es`, `ur`, `id`, `ms`, `tl`) with RTL support, Quran in Arabic with translation below by default, short stories, Memory Match, and Tic-Tac-Toe.

## Which APK Should You Download?
- **`blockerolli-v1.2-release.apk` / `blockerolli-v1.2-release-unsigned.apk`**: Recommended for everyday use (if signed with your release keystore or signed locally via `apksigner`). Minified & shrunk with R8, with debug diagnostics stripped out—avoids Play Protect warnings on debug-signed APKs.
- **`blockerolli-v1.2-debug.apk`**: Pre-signed with the standard Android debug key for ADB/developer testing, and includes `BuildConfig.DEBUG` Logcat diagnostics (`BlockerVPN`, `BlockerAppGuard`, `BlockerAccessibility`, `BlockerBoot`, `BlockerInstall`, `BlockerSlowUnlock`, `AdultHostsIndex`)—while still never logging Accessibility screen text, passwords, or personal keywords.
- Verify downloads with `sha256sum -c SHA256SUMS.txt`.

## Optional External Patches
Blockerolli never bundles, modifies, or distributes third-party APKs. Optional external Morphe `.mpp` patches (such as removing Reddit's 18+ toggle) belong in a separate repository or release outside Blockerolli.

# Blockerolli v1.3

**Blockerolli** (`io.github.h1177111.blockerolli`) is a free, open-source (**GNU GPL v3.0**), fully on-device Android content blocker and habit-control app with **zero accounts, zero analytics, and zero backend servers**.

## What's New in v1.3
- **Temporary Block (Custom Minutes)**: Lock selected apps or turn on a timed Focus Lock (upgrading all `Delay` apps to strict `Block`) for any custom number of minutes (`1`–`1440`) directly from the Home screen or per-app picker, with a live countdown badge and protected early exit.
- **Configurable 24h / 48h Slow Unlock Scopes**: Choose exactly which categories require the 24h/48h cooldown (`Core protection`, `App rules & temp blocks`, `SafeSearch & proxies`, `Screen Shield`, `Bedtime`, `Tamper & uninstall guards`) while keeping other settings protected by the 50-character challenge without waiting 24h.
- **Block Screen Force End & Anti-Spam Suppression**: Added a **Force end** button on the block screen that returns Home, revokes any active 10-minute delay pass for the blocked app, and temporarily suppresses follow-up block pop-ups from background sub-links while still dropping blocked DNS queries silently with `NXDOMAIN`.
- **Enhanced Screen Shield & On-Device Visual Nudity Shield (Android 11+)**: Expanded multilingual explicit-phrase detection and added an opt-in, 100% on-device visual nudity detector (`Low` / `Medium` / `High` sensitivity) that covers flagged visual regions with a floating card without storing, logging, or transmitting screenshots. Password/PIN fields, calls, contacts, SMS, emergency, and health/crisis apps and contexts remain strictly exempt.
- **RAM, Battery & Memory-Leak Optimizations**: GPU-downscaled visual nudity scanning into a tiny reusable `64x96` buffer (eliminating full-resolution bitmap spikes), paused visual scans when the screen is off, fixed Accessibility node recycling on Android < 13, added in-memory caches for app rules/DNS/passages with bounded LRU app-icon caching, freed the 76,800+ adult-hosts index when the VPN stops, and eliminated 1-second UI drawable/view recreation churn across `MainActivity`, `SettingsActivity`, `BlockActivity`, `SimpleGameView`, and `PillSwitchView`.

## Key Features
- **On-device DNS filtering VPN (IPv4 + IPv6)**: Routes only DNS (UDP port 53) to Cloudflare 1.1.1.1 for Families (`1.1.1.3` / `1.0.0.3` and `2606:4700:4700::1113` / `2606:4700:4700::1003`) paired with an offline bundled index of 76,800+ adult domains (`StevenBlack/hosts`, MIT), offline `SERVFAIL` fallback, SafeSearch DNS enforcement (Google, Bing, DuckDuckGo; YouTube left untouched), known web-proxy domain blocking, and a 5-minute + 50-character-verified allowlist.
- **24h / 48h Slow Unlock + 50-char Friction**: Optional per-scope cooldown before weakening protection, plus a custom no-paste 50-character challenge.
- **Per-app Rules, Temporary Blocks & Bypass Guards**: `Allow`, `Delay (15s + 10m pass)`, `Block`, or timed Temporary Block per app; automatic delay/block on newly installed apps; minimum 15s delay on third-party VPN apps; configurable Bedtime hours upgrading `Delay` to strict `Block`.
- **Opt-in Screen Shield & Tamper Protection**: Disclosed Accessibility service (`TYPE_ACCESSIBILITY_OVERLAY`) covers flagged cards, locks X/Reddit 18+ toggles without closing the app, blocks web-proxy/adult pages in browsers, optionally detects on-screen nudity on Android 11+, and guards Blockerolli's Settings Force-Stop/Uninstall/VPN/Accessibility screens alongside optional Device Admin uninstall protection.
- **Calm Replacement Screen**: Curated public-domain and open-licensed passages across 8 languages (`en`, `ar`, `ru`, `es`, `ur`, `id`, `ms`, `tl`) with RTL support, Quran in Arabic with translation below by default, short stories, Memory Match, and Tic-Tac-Toe.

## Which APK Should You Download?
- **`blockerolli-v1.3-release.apk` / `blockerolli-v1.3-release-unsigned.apk`**: Recommended for everyday use (signed with your release keystore in GitHub Secrets, or signed locally via `apksigner`). Minified & shrunk with R8, with debug diagnostics stripped out.
- **`blockerolli-v1.3-debug.apk`**: Pre-signed with the standard Android debug key for ADB/developer testing, and includes `BuildConfig.DEBUG` Logcat diagnostics (`BlockerVPN`, `BlockerAppGuard`, `BlockerAccessibility`, `BlockerBoot`, `BlockerInstall`, `BlockerSlowUnlock`, `AdultHostsIndex`)—while still never logging Accessibility screen text, passwords, screenshots, or personal keywords.
- Verify downloads with `sha256sum -c SHA256SUMS.txt`.

## Optional External Patches
Blockerolli never bundles, modifies, or distributes third-party APKs. Optional external Morphe `.mpp` patches (such as removing Reddit's 18+ toggle) belong in a separate repository or release outside Blockerolli.

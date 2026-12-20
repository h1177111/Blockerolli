# Blockerolli v1.4

**Blockerolli** (`io.github.h1177111.blockerolli`) is a free, open-source (**GNU GPL v3.0**), fully on-device Android content blocker and habit-control app with **zero accounts, zero analytics, and zero backend servers**.

## What's New in v1.4
- **Face-Safe On-Device Visual Nudity Shield**: Integrated Android's built-in offline `FaceDetector` alongside facial-feature, texture-smoothness, and HSV color checks on a portrait-proportioned reusable `128x256` buffer (`ScratchBuffer` + `RGB_565` face buffer, freed automatically on trim/disable/destroy) so human faces, selfies, talking-head portraits, and warm-toned food or wood stay unblocked while large exposed non-face regions remain covered.
- **Context-Aware Keyword Filtering**: Refined Screen Shield matching for `"porn"` so benign metaphorical compounds (`food porn`, `earth porn`, `architecture porn`, URL-encoded `food+porn`/`food%20porn`, `r/FoodPorn`, etc.) and recovery/anti-porn/blocker queries (`quit porn`, `porn addiction`, `porn blocker`, `porn-free`) stay allowed, while explicit URLs, sites, and phrases remain blocked.
- **Includes Everything from v1.3**: Custom-minute Temporary Block & Focus Lock, configurable 24h / 48h Slow Unlock scopes, Block Screen **Force end** with anti-spam suppression, and full RAM/battery/memory-leak optimizations.

## Key Features
- **On-device DNS filtering VPN (IPv4 + IPv6)**: Routes only DNS (UDP port 53) to Cloudflare 1.1.1.1 for Families (`1.1.1.3` / `1.0.0.3` and `2606:4700:4700::1113` / `2606:4700:4700::1003`) paired with an offline bundled index of 76,800+ adult domains (`StevenBlack/hosts`, MIT), offline `SERVFAIL` fallback, SafeSearch DNS enforcement (Google, Bing, DuckDuckGo; YouTube left untouched), known web-proxy domain blocking, and a 5-minute + 50-character-verified allowlist.
- **24h / 48h Slow Unlock + 50-char Friction**: Optional per-scope cooldown before weakening protection, plus a custom no-paste 50-character challenge.
- **Per-app Rules, Temporary Blocks & Bypass Guards**: `Allow`, `Delay (15s + 10m pass)`, `Block`, or timed Temporary Block per app; automatic delay/block on newly installed apps; minimum 15s delay on third-party VPN apps; configurable Bedtime hours upgrading `Delay` to strict `Block`.
- **Opt-in Screen Shield & Tamper Protection**: Disclosed Accessibility service (`TYPE_ACCESSIBILITY_OVERLAY`) covers flagged cards, locks X/Reddit 18+ toggles without closing the app, blocks web-proxy/adult pages in browsers, optionally detects on-screen nudity on Android 11+, and guards Blockerolli's Settings Force-Stop/Uninstall/VPN/Accessibility screens alongside optional Device Admin uninstall protection.
- **Calm Replacement Screen**: Curated public-domain and open-licensed passages across 8 languages (`en`, `ar`, `ru`, `es`, `ur`, `id`, `ms`, `tl`) with RTL support, Quran in Arabic with translation below by default, short stories, Memory Match, and Tic-Tac-Toe.

## Which APK Should You Download?
- **`blockerolli-v1.4-release.apk` / `blockerolli-v1.4-release-unsigned.apk`**: Recommended for everyday use (signed with your release keystore in GitHub Secrets, or signed locally via `apksigner`). Minified & shrunk with R8, with debug diagnostics stripped out.
- **`blockerolli-v1.4-debug.apk`**: Pre-signed with the standard Android debug key for ADB/developer testing, and includes `BuildConfig.DEBUG` Logcat diagnostics (`BlockerVPN`, `BlockerAppGuard`, `BlockerAccessibility`, `BlockerBoot`, `BlockerInstall`, `BlockerSlowUnlock`, `AdultHostsIndex`)—while still never logging Accessibility screen text, passwords, screenshots, or personal keywords.
- Verify downloads with `sha256sum -c SHA256SUMS.txt`.

## Optional External Patches
Blockerolli never bundles, modifies, or distributes third-party APKs. Optional external Morphe `.mpp` patches (such as removing Reddit's 18+ toggle) belong in a separate repository or release outside Blockerolli.

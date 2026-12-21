# Blockerolli v1.6

**Blockerolli** (`io.github.h1177111.blockerolli`) is a free, open-source (**GNU GPL v3.0**), fully on-device Android content blocker and habit-control app with **zero accounts, zero analytics, and zero backend servers**.

## What's New in v1.6
- **Removed 50-Character Check for `Delay → Allow`**: Switching an app (or the default rule for newly installed apps) from **Delay** to **Allow** now applies directly without the 50-character typing challenge, while leaving **Block** (`Block → Delay` or `Block → Allow`) still requires the 50-character check.
- **Includes Everything from v1.5**: Fixed Morphe/ReVanced & OnePlus app blocking with stock/patched family & domain linking, plus the real offline on-device LiteRT + Yahoo OpenNSFW Visual Nudity Shield.

## Key Features
- **On-device DNS filtering VPN (IPv4 + IPv6)**: Routes only DNS (UDP port 53) to Cloudflare 1.1.1.1 for Families (`1.1.1.3` / `1.0.0.3` and `2606:4700:4700::1113` / `2606:4700:4700::1003`) paired with an offline bundled index of 76,800+ adult domains (`StevenBlack/hosts`, MIT), offline `SERVFAIL` fallback, SafeSearch DNS enforcement (Google, Bing, DuckDuckGo; YouTube left untouched), known web-proxy domain blocking, and a 5-minute + 50-character-verified allowlist.
- **24h / 48h Slow Unlock + 50-char Friction**: Optional per-scope cooldown before weakening protection, plus a custom no-paste 50-character challenge.
- **Per-app Rules, Temporary Blocks & Bypass Guards**: `Allow`, `Delay (15s + 10m pass)`, `Block`, or timed Temporary Block per app (covering stock and Morphe/ReVanced siblings); automatic delay/block on newly installed apps; minimum 15s delay on third-party VPN apps; configurable Bedtime hours upgrading `Delay` to strict `Block`; **Force end** button on the Block screen.
- **Opt-in Screen Shield & Tamper Protection**: Disclosed Accessibility service (`TYPE_ACCESSIBILITY_OVERLAY`) covers flagged cards, locks X/Reddit 18+ toggles without closing the app, blocks web-proxy/adult pages in browsers with context-aware filtering (allowing benign terms like `food porn` or recovery searches), runs the on-device LiteRT OpenNSFW neural network on Android 11+, and guards Blockerolli's Settings Force-Stop/Uninstall/VPN/Accessibility screens alongside optional Device Admin uninstall protection.
- **Calm Replacement Screen**: Curated public-domain and open-licensed passages across 8 languages (`en`, `ar`, `ru`, `es`, `ur`, `id`, `ms`, `tl`) with RTL support, Quran in Arabic with translation below by default, short stories, Memory Match, and Tic-Tac-Toe.

## Which APK Should You Download?
- **`blockerolli-v1.6-release.apk` / `blockerolli-v1.6-release-unsigned.apk`**: Recommended for everyday use (signed with your release keystore in GitHub Secrets, or signed locally via `apksigner`). Minified & shrunk with R8, with debug diagnostics stripped out.
- **`blockerolli-v1.6-debug.apk`**: Pre-signed with the standard Android debug key for ADB/developer testing, and includes `BuildConfig.DEBUG` Logcat diagnostics (`BlockerVPN`, `BlockerAppGuard`, `BlockerAccessibility`, `BlockerBoot`, `BlockerInstall`, `BlockerSlowUnlock`, `AdultHostsIndex`, `BlockerNsfwMl`)—while still never logging Accessibility screen text, passwords, screenshots, or personal keywords.
- Verify downloads with `sha256sum -c SHA256SUMS.txt`.

## Optional External Patches
Blockerolli never bundles, modifies, or distributes third-party APKs. Optional external Morphe `.mpp` patches (such as removing Reddit's 18+ toggle) belong in a separate repository or release outside Blockerolli.


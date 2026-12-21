# Blockerolli v1.5

**Blockerolli** (`io.github.h1177111.blockerolli`) is a free, open-source (**GNU GPL v3.0**), fully on-device Android content blocker and habit-control app with **zero accounts, zero analytics, and zero backend servers**.

## What's New in v1.5
- **Fixed App Blocking for Morphe / ReVanced Patched Apps & OnePlus (OxygenOS 14/15)**:
  - Linked stock and patched app variants (`AppFamilyPolicy`) across YouTube, Instagram, Reddit, TikTok, X, Discord, and Snapchat (including Morphe, ReVanced, RVX, Instander, MyInsta, Infinity, Piko, and Aliucord packages) so blocking YouTube, Instagram, or Reddit automatically covers both stock and patched installs—plus their DNS domains (`youtube.com`, `youtu.be`, `googlevideo.com`, `instagram.com`, `cdninstagram.com`, `reddit.com`, `redd.it`, etc.) whenever blocked.
  - Hardened foreground enforcement on OnePlus/OxygenOS: separated UsageStats vs. Accessibility cooldowns so a background launch throttle can never suppress Accessibility enforcement, immediately returns strict-blocked apps to Home (`GLOBAL_ACTION_HOME`) before opening the calm Block screen, and falls back to an instant `TYPE_ACCESSIBILITY_OVERLAY` shield if Android blocks the activity launch.
- **Replaced Skin-Color Heuristic with Real On-Device Neural Network (LiteRT + Yahoo OpenNSFW)**:
  - Visual Nudity Shield now runs a real quantized **Yahoo OpenNSFW ResNet-50** neural network strictly offline via **Google AI Edge LiteRT** (memory-mapped directly from uncompressed assets, 2 CPU threads, zero per-scan heap allocations, freed immediately on trim/disable/destroy).
  - Scans two non-squashed `224x224` viewport crops (upper/lower in portrait, left/right in landscape) with automatic GPU-to-CPU fallback if an OEM `HardwareRenderer` returns blank frames, plus a debounced post-load re-scan so images/videos that finish loading after navigation are still caught.
  - Eliminates false positives on normal human faces, arms/skin, and warm-toned AI cartoons/illustrations while catching actual explicit imagery across browsers, stock social apps, and Morphe/ReVanced social clients.

## Key Features
- **On-device DNS filtering VPN (IPv4 + IPv6)**: Routes only DNS (UDP port 53) to Cloudflare 1.1.1.1 for Families (`1.1.1.3` / `1.0.0.3` and `2606:4700:4700::1113` / `2606:4700:4700::1003`) paired with an offline bundled index of 76,800+ adult domains (`StevenBlack/hosts`, MIT), offline `SERVFAIL` fallback, SafeSearch DNS enforcement (Google, Bing, DuckDuckGo; YouTube left untouched), known web-proxy domain blocking, and a 5-minute + 50-character-verified allowlist.
- **24h / 48h Slow Unlock + 50-char Friction**: Optional per-scope cooldown before weakening protection, plus a custom no-paste 50-character challenge.
- **Per-app Rules, Temporary Blocks & Bypass Guards**: `Allow`, `Delay (15s + 10m pass)`, `Block`, or timed Temporary Block per app (covering stock and Morphe/ReVanced siblings); automatic delay/block on newly installed apps; minimum 15s delay on third-party VPN apps; configurable Bedtime hours upgrading `Delay` to strict `Block`; **Force end** button on the Block screen.
- **Opt-in Screen Shield & Tamper Protection**: Disclosed Accessibility service (`TYPE_ACCESSIBILITY_OVERLAY`) covers flagged cards, locks X/Reddit 18+ toggles without closing the app, blocks web-proxy/adult pages in browsers with context-aware filtering (allowing benign terms like `food porn` or recovery searches), runs the on-device LiteRT OpenNSFW neural network on Android 11+, and guards Blockerolli's Settings Force-Stop/Uninstall/VPN/Accessibility screens alongside optional Device Admin uninstall protection.
- **Calm Replacement Screen**: Curated public-domain and open-licensed passages across 8 languages (`en`, `ar`, `ru`, `es`, `ur`, `id`, `ms`, `tl`) with RTL support, Quran in Arabic with translation below by default, short stories, Memory Match, and Tic-Tac-Toe.

## Which APK Should You Download?
- **`blockerolli-v1.5-release.apk` / `blockerolli-v1.5-release-unsigned.apk`**: Recommended for everyday use (signed with your release keystore in GitHub Secrets, or signed locally via `apksigner`). Minified & shrunk with R8, with debug diagnostics stripped out.
- **`blockerolli-v1.5-debug.apk`**: Pre-signed with the standard Android debug key for ADB/developer testing, and includes `BuildConfig.DEBUG` Logcat diagnostics (`BlockerVPN`, `BlockerAppGuard`, `BlockerAccessibility`, `BlockerBoot`, `BlockerInstall`, `BlockerSlowUnlock`, `AdultHostsIndex`, `BlockerNsfwMl`)—while still never logging Accessibility screen text, passwords, screenshots, or personal keywords.
- Verify downloads with `sha256sum -c SHA256SUMS.txt`.

## Optional External Patches
Blockerolli never bundles, modifies, or distributes third-party APKs. Optional external Morphe `.mpp` patches (such as removing Reddit's 18+ toggle) belong in a separate repository or release outside Blockerolli.


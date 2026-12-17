# Blockerolli

Blockerolli is a native Android content and habit-control app (`io.github.h1177111.blockerolli`) built in Kotlin with zero accounts, telemetry, or servers. Licensed under the [GNU GPL v3.0](LICENSE). See [PRIVACY.md](PRIVACY.md), [PASSAGES_SOURCES.md](PASSAGES_SOURCES.md), and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Features
- **Local DNS filtering VPN (IPv4 + IPv6)**: Routes only DNS (UDP port 53) to Cloudflare 1.1.1.1 for Families (`1.1.1.3` / `1.0.0.3` and `2606:4700:4700::1113` / `2606:4700:4700::1003`) combined with a bundled pre-indexed adult hosts list (76,800+ domains from `StevenBlack/hosts`, MIT), SafeSearch enforcement (Google, Bing, DuckDuckGo — YouTube left untouched), an `example.com` setup self-test, and a 5-minute + 50-character-verified allowlist.
- **24–48h Slow Unlock cooldown**: Optional 24h or 48h waiting timer before turning off core protection or loosening rules, plus one-tap cancellation while waiting.
- **Uninstall Guard (opt-in Device Admin)**: Prevents casual one-tap home-screen or App Info uninstalls while enabled and requires the 50-character check (and Slow Unlock if active) to deactivate from inside Blockerolli.
- **Cloudflare Family DNS auto-detection**: Detects when Private DNS (`family.cloudflare-dns.com`) or network Family DNS is already active to avoid double-routing DNS, while `AppGuardService` keeps per-app rules running even when the VPN is off.
- **Per-app Block / Delay (`15s` countdown + `10m` pass)**: Loosening rules (`Block > Delay > Allow`), turning off VPN/SafeSearch/Screen Shield/Uninstall Guard, adding allowlist domains, or clearing personal keywords requires a 50-character no-paste check.
- **Screen Shield (opt-in Accessibility)**: Disclosed upfront; skips password/PIN fields, skips protected dialer/contacts/SMS/health apps and crisis contexts, and covers flagged cards or 18+ toggles in X/Reddit without closing the whole app.
- **Calm replacement screen**: Curated public-domain / open-licensed passages across multiple languages (Quran in Arabic with translation below by default), calm short stories, Memory Match, and Tic-Tac-Toe.
- **Safety exemptions**: Calls, default dialer, telecom, contacts, default SMS/messaging apps, emergency services, health/medical apps, and crisis domains always remain allowed.

## Build, Test & Run
1. Install Java 17+, Android SDK (`compileSdk = 35`), and Gradle 9.6.0.
2. Run unit tests and build debug APK:
   ```bash
   gradle test assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
3. Install and launch on an emulator or USB-debugging device:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb shell am start -n io.github.h1177111.blockerolli/com.example.blocker.MainActivity
   ```
4. **Release signing (keys stay outside Git)**:
   ```bash
   cp keystore.properties.example keystore.properties
   # Edit keystore.properties with your keystore path/passwords (file is gitignored)
   gradle assembleRelease
   ```
   Or pass environment variables `BLOCKEROLLI_STORE_FILE`, `BLOCKEROLLI_STORE_PASSWORD`, `BLOCKEROLLI_KEY_ALIAS`, `BLOCKEROLLI_KEY_PASSWORD`.

## Current Android Limits
- **Uninstall Guard (Device Admin)** blocks casual launcher / App Info uninstalls while active, but on non-root / non-Device-Owner phones Android always permits the device owner to revoke Device Admin in *Android Settings > Security > Device admin apps*, reboot into Safe Mode, or uninstall via `adb uninstall`.
- Turning off VPN or Accessibility in Android System Settings is still controlled by the OS unless Settings guards are configured (planned for Stage 4).
- Android Safe Mode disables third-party Accessibility and user VPN services on non-managed devices.
- Background launches from services on Android 10+ require granting **Display over other apps**.

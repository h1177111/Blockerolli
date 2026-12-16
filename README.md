# Blocker (prototype 0.1)

Works: local IPv4 UDP DNS filter (`1.1.1.3` / `1.0.0.3`), Cloudflare Family DNS auto-detection (avoids double VPN routing when already active), test block of `example.com`, instant redirect to full-screen `BlockActivity` (Passages, Stories, 4x4 Memory Match & Tic-Tac-Toe games), 50-character no-paste check to turn off or loosen app rules (`Block > Delay > Allow`), reboot auto-restart, battery/overlay/usage checks, on-device allowlist with a 5-minute delay, passages loaded from `app/src/main/assets/passages.json`, and exact package/domain protection for calls, contacts, and health.

## Build, Test & Run on Android SDK Emulator (Linux, without Android Studio)
1. Ensure Java 17+, Android SDK (`ANDROID_HOME`), and Gradle 9.6.0 are installed.
2. Run JVM unit tests:
   ```bash
   gradle test
   ```
3. Build the debug APK:
   ```bash
   gradle assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
4. Start your Android emulator (or plug in a USB-debugging phone):
   ```bash
   emulator -avd <your_avd_name>
   ```
5. Install and launch:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb shell am start -n com.example.blocker/.MainActivity
   ```
6. In Android settings, set Private DNS to Automatic or Off (unless you intentionally want Private DNS `family.cloudflare-dns.com` without the local VPN), and turn off the browser's secure DNS.
7. Grant Display over other apps, unrestricted battery, and Usage access (if using Delay/Block on apps), turn protection on, and open `example.com` in the browser.

## Limits
- IPv4 UDP DNS only. No uninstall protection. Turning the VPN off in Android settings skips the 50-character check.
- On Android 10+, background launches from `BlockVpnService` require "Display over other apps" (`SYSTEM_ALERT_WINDOW`).

## Notes for another assistant
- See `AGENTS.md` and `CLAUDE.md`.
- Code: `app/src/main/java/com/example/blocker/`, tests: `app/src/test/java/com/example/blocker/`, passages: `app/src/main/assets/passages.json`. Keep it small. Test only with harmless domains.
- Never write scripture from memory—only add verbatim passages from trusted sources to `passages.json`.
- Never block calls, contacts, or health sites.

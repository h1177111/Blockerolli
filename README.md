# Blocker (prototype 0.1)

Works: local VPN DNS filter, test block of `example.com`, full-screen block page (`BlockActivity`) with a 4x4 memory game, 50-character check to turn off, battery optimisation warning, on-device allowlist with a 5-minute delay, random passages loaded from `app/src/main/assets/passages.json`, and per-app Allow / Delay (15s) / Block rules (never blocking calls, contacts, or health sites).

## Build & Run on Android SDK Emulator (Linux, without Android Studio)
1. Ensure Java, Android SDK (`ANDROID_HOME`), and Gradle 9.6.0 are installed.
2. Build the debug APK:
   ```bash
   gradle assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
3. Start your Android emulator (or plug in a USB-debugging phone):
   ```bash
   emulator -avd <your_avd_name>
   ```
4. Install and launch:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb shell am start -n com.example.blocker/.MainActivity
   ```
5. In Android settings, set Private DNS to Automatic or Off, and turn off the browser's secure DNS.
6. Allow unrestricted battery (and Usage access if using Delay/Block on apps), turn protection on, and open `example.com` in the browser.

## Limits
- IPv4 UDP DNS only. No uninstall protection. Turning the VPN off in Android settings skips the 50-character check.
- On Android 10+, background activity starts from a service may require full-screen/overlay permission depending on OEM; tapping the `"Take a moment"` notification always opens `BlockActivity`.

## Notes for another assistant
- See `AGENTS.md`.
- Code: `app/src/main/java/com/example/blocker/`, passages: `app/src/main/assets/passages.json`. Keep it small. Test only with harmless domains.
- Never write scripture from memory—only add verbatim passages from trusted sources to `passages.json`.
- Never block calls, contacts, names, or health sites.

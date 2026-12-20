# Note to Future Assistants / Agents (see also `CLAUDE.md`)

- **Primary project**: `Blockerolli` (`io.github.h1177111.blockerolli`, Kotlin namespace `com.example.blocker`) is a **native Android app written in Kotlin** (`app/src/main/java/com/example/blocker/`), built with AGP 9.5.0, Gradle 9.6.0, Java 17 bytecode, `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`.
- **Do NOT replace or delete the Kotlin/Android code**: Keep all Android source, test, and Gradle files intact.
- **About `web-preview/` and Node files**: `web-preview/`, `package.json`, `vite.config.ts`, `tsconfig.json`, and `metadata.json` exist only to satisfy the AI Studio browser preview container on port 3000. Do not confuse them with the Android app, and do not overwrite the Kotlin codebase with a web rewrite.

## Architecture & Key Files (`app/src/`)
- `ProtectionPolicy.kt`: Pure-Kotlin, Android-free policy logic (JUnit-testable on JVM):
  - `AppMode` (`ALLOW < DELAY < BLOCK`), `isLoosening(from, to)`, `isTightening(from, to)`.
  - Exact protected package set (`protectedPackages`, `isProtectedPackage`) — no `.contains()` substring matching.
  - Exact/subdomain suffix matching (`matchesDomainOrSuffix`, `protectedDomains`, `isProtectedDomain`, `isDomainBlocked`) — no `.contains()` substring matching.
  - Cloudflare Family DNS detection helper (`isCloudflareFamilyDns`, `matchingCloudflareFamilyDns` for `1.1.1.3`, `1.0.0.3`, `2606:4700:4700::1113`, `2606:4700:4700::1003`, `family.cloudflare-dns.com`).
  - SafeSearch DNS helpers (`safeSearchTarget` for Google Search/Bing/DuckDuckGo only — YouTube is deliberately untouched — plus `extractDnsQuestionType`, `buildDnsIpv4Reply`, `buildDnsEmptyNoErrorReply`).
- `ContentGuardPolicy.kt` & `BlockerAccessibilityService.kt`: Accessibility Screen Shield (`TYPE_ACCESSIBILITY_OVERLAY`) that covers flagged cards (`COVER_NODE`) and bounces/locks X & Reddit 18+ toggles (`COVER_SETTINGS_TOGGLE`) without closing the whole app, redirects adult browser text (`REDIRECT_BLOCK`), supports personal masked keywords, and strictly skips protected apps (`ProtectionPolicy.isProtectedPackage`) and medical/crisis contexts (`isSafeHealthContext`).
- `BlockVpnService.kt`: Local IPv4 UDP-only DNS VPN (`10.0.0.2/32`, DNS `10.0.0.1`) forwarding allowed queries to `1.1.1.3` / `1.0.0.3`, enforcing SafeSearch VIPs when enabled, detecting `0.0.0.0`/`::` upstream blocks, redirecting directly to `BlockActivity`, tracking foreground app continuously across `ACTIVITY_RESUMED`/`ACTIVITY_PAUSED` so expired 10-minute `DELAY` passes re-block even if the app stays open, and persisting `protection_enabled` across reboots (cleared only on `ACTION_STOP` or `onRevoke()`).
- `BootReceiver.kt`: Restarts `BlockVpnService` on `BOOT_COMPLETED` / `QUICKBOOT_POWERON` if `AppRules.isProtectionEnabled(context)` is true and `VpnService.prepare(context) == null`.
- `DnsDetector.kt`: Inspects underlying non-VPN networks (`ConnectivityManager` + `LinkProperties`) so `MainActivity` / `SetupActivity` avoid accidentally double-routing DNS through the VPN when Cloudflare Family DNS is already active.
- `AppRules.kt`: `SharedPreferences` (`blocker_prefs`) persistence for per-app modes, 10-minute temporary passes, and `protection_enabled`, delegating matching to `ProtectionPolicy`.
- `Allowlist.kt`: On-device domain allowlist with a 5-minute cooling-off delay (`matchesDomainOrSuffix`).
- `NoPasteEditText.kt` & `ChallengeDialog.kt`: 50-character challenge UI that rejects paste/drag/multi-character insertions and gates turning protection off, loosening any app rule (`Block > Delay > Allow`), and clearing personal hidden keywords.
- `SetupPrefs.kt`, `SetupActivity.kt`, `SettingsActivity.kt`, `MainActivity.kt`, `BlockActivity.kt`, `SimpleGameView.kt`, `UiStyle.kt`: Material 3 dynamic/expressive UI (`system_accent*` on API 31+), Settings menu for SafeSearch (YouTube left off by request), Accessibility Screen Shield + masked personal hidden words, optional external Morphe Reddit `.mpp` patch guide, 8 languages (`en`, `ar`, `ru`, `es`, `ur`, `id`, `ms`, `tl`), RTL/LTR rendering, Arabic Quran with smaller darker translation below by default, reading sources, and instant-redirect block screen with `Passages` / `Stories` / `Games` tabs.
- `Passages.kt` & `app/src/main/assets/passages.json`: 70 curated multi-language entries across 8 languages (Tanzil Arabic Quran + Pickthall/Kuliev/Cortés/Junagarhi/Kemenag/Basmeih/Filipino translations, JPS 1917/KJV/Reina-Valera 1909/Synodal/Smith & Van Dyke/UGV/TB/BM/ADB scriptures, verified public-domain quotes, and calm original short stories).
- `app/src/test/java/com/example/blocker/ProtectionPolicyTest.kt`: JVM JUnit 4 unit tests (`testImplementation("junit:junit:4.13.2")`).

## Hard Rules
1. Keep all user data on the device (`SharedPreferences` and local assets; never log Accessibility screen contents and never display saved personal trigger words back as a readable list).
2. Never block calls, contacts, emergency/messaging, or health apps/sites — use exact package names and domain/subdomain suffixes only (never `.contains()`).
3. Never write scripture or religious texts from memory—only add verbatim passages from trusted sources to `app/src/main/assets/passages.json`.
4. Do NOT add YouTube Restricted Mode (user relies on YouTube's built-in moderation).
5. Test only with harmless domains (e.g., `example.com`).
6. Keep changes small, focused, and verified with `gradle test && gradle assembleDebug` when JDK/Gradle/Android SDK are available.
7. **Always bump version & prepare a release after every app update**: After any code/feature/fix change to the Android app, always increment `versionCode` by `1` and bump `versionName` by `+0.1` (`1.4 -> 1.5 -> ... -> 1.9 -> 2.0 -> 2.1`) in `app/build.gradle.kts`, update the default tag in `.github/workflows/release.yml`, update `RELEASE_NOTES.md`, and surface the GitHub push/release action so the user can release immediately without having to ask.

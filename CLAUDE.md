# CLAUDE.md

See `AGENTS.md` for full rules. Key context for reviewers and assistants (including claude.ai and coding agents):

- **Real codebase**: Native Android Kotlin app (`app/src/main/java/com/example/blocker/`, applicationId `io.github.h1177111.blockerolli`, AGP 9.5.0, Gradle 9.6.0, `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`).
- **Ignore `web-preview/`**: `web-preview/`, `package.json`, `vite.config.ts`, `tsconfig.json`, and `metadata.json` are only a preview stub for the AI Studio container; never rewrite the Android app into React/web.
- **Core invariants**:
  - **Rule strictness (`Block > Delay > Allow`)**: Tightening applies directly; loosening (`Block -> Delay`, `Block -> Allow`, `Delay -> Allow`) or stopping protection requires the 50-character verification dialog (`ChallengeDialog` + `NoPasteEditText`, which rejects paste/drag/multi-char insertions).
  - **Delayed app re-blocking**: `BlockVpnService.checkForegroundApp()` tracks `activeForegroundPackage` across `ACTIVITY_RESUMED` and `ACTIVITY_PAUSED` so expired 10-minute passes re-trigger `BlockActivity` even if the user never left the app.
  - **Exact matching only**: `ProtectionPolicy` handles protected packages (calls, contacts, SMS/emergency, health) via exact `Set` lookup and protected/blocked/allowlisted domains via exact host or subdomain suffix (`host == domain || host.endsWith(".$domain")`) — never substring `.contains()`.
  - **Reboot & Family DNS**: `BootReceiver` restarts `BlockVpnService` after boot if `protection_enabled` was true. `DnsDetector` checks non-VPN networks for `1.1.1.3` / `1.0.0.3` / `2606:4700:4700::1113` / `2606:4700:4700::1003` / `family.cloudflare-dns.com` and prompts before starting a duplicate VPN.
  - **Languages, Settings & Quran Display**: `SettingsActivity` lets users toggle 8 languages (`en`, `ar`, `ru`, `es`, `ur`, `id`, `ms`, `tl`), RTL direction is applied for Arabic/Urdu, and Quran defaults to Arabic on top with an English (or selected-language) translation below in smaller darker text (`UiStyle.renderPassage` + `ProtectionPolicy.resolveQuranDisplay`).
  - **SafeSearch & Screen Shield**: `BlockVpnService` enforces SafeSearch via DNS for Google Search, Bing, and DuckDuckGo (YouTube is intentionally untouched). `BlockerAccessibilityService` + `ContentGuardPolicy` use `TYPE_ACCESSIBILITY_OVERLAY` to cover NSFW cards, X/Reddit 18+ toggles, and masked personal trigger words without closing the whole app, skipping protected apps and medical/crisis context. Settings also includes an optional external Morphe `.mpp` patch guide for Reddit.
  - **Local-only & passages**: Keep all state in `SharedPreferences`; never modify or fabricate scripture in `Passages.kt` / `app/src/main/assets/passages.json` unless explicitly asked with verbatim trusted sources.
  - **Release versioning**: After every Android app update (feature or fix), always bump `versionCode` by `1` and `versionName` by `+0.1` (`1.4 -> 1.5 -> ... -> 1.9 -> 2.0 -> 2.1`) in `app/build.gradle.kts`, update `.github/workflows/release.yml` default tag and `RELEASE_NOTES.md`, and surface the GitHub push/release action immediately.
- **Commands**:
  - Run unit tests: `gradle test`
  - Build APK: `gradle assembleDebug`
  - Install & launch on emulator/device: `adb install -r app/build/outputs/apk/debug/app-debug.apk && adb shell am start -n io.github.h1177111.blockerolli/com.example.blocker.MainActivity`

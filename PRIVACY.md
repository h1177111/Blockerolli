# Privacy Policy — Blockerolli

Blockerolli is designed to keep all personal data strictly on your device.

## 1. Data Stored on Your Device
All settings and state are stored locally in Android `SharedPreferences` (with `android:allowBackup="false"`, `backup_rules.xml`, and `data_extraction_rules.xml` excluding `sharedpref` and `file` domains so Android Auto Backup, cloud backup, and device-to-device transfer do not copy them off-device):
- App rules (`Allow`, `Delay`, `Block`), temporary block expiries, new-app default lock preference, known-app baseline package names, Bedtime hours window, Slow Unlock (`24h`/`48h`) timer state & chosen lock scopes, maintenance pause timestamps, and temporary 10-minute pass timestamps
- Allowlisted domains and their 5-minute cooling-off timers
- Reading language, category, and Quran display preferences
- Masked personal hidden keywords (never uploaded or shown back in plaintext)

Blockerolli has **no accounts, no analytics, no crash reporters, no ads, and no backend servers**.

## 2. Local DNS Filtering (`VpnService`)
When the local VPN filter is active:
- It binds a local tunnel that inspects **DNS queries (UDP port 53)** on-device over IPv4 (`10.0.0.1`) and IPv6 (`fd00:b10c::1`).
- Regular web/app traffic (`TCP`/`HTTPS`/payloads) does not pass through the VPN tunnel.
- Blocked domains, web-proxy domain blocks, SafeSearch rewrites, and allowlist rules are evaluated locally on your phone.
- Non-local DNS queries are forwarded directly from your device to Cloudflare 1.1.1.1 for Families (`1.1.1.3` / `1.0.0.3` and `2606:4700:4700::1113` / `2606:4700:4700::1003`). Query history is never logged or uploaded by Blockerolli.

## 3. Screen Shield (`AccessibilityService`)
Enabling **Blocker Screen Shield** is completely optional and requires your explicit confirmation on the in-app Accessibility disclosure screen first. When enabled:
- It scans visible on-screen text/content descriptions **only** in memory on your device to cover sensitive/NSFW cards, lock 18+ settings toggles in supported social apps (X, Reddit), redirect explicit or web-proxy browser pages, guard Blockerolli's own Force-Stop/Uninstall/VPN/Accessibility Settings screens against impulsive tampering (unless Slow Unlock is ready or maintenance pause is active), and support app block/delay rules.
- When optional **On-device nudity detection** is enabled on Android 11+, it analyzes a tiny downscaled frame (`64×96`) strictly in RAM for browsers and social feeds, immediately closes/recycles the buffer, and covers only the detected region.
- **Password and PIN fields** (`isPassword` or password `inputType` flags) are always skipped before reading node text or running visual checks.
- **Protected apps** (the default dialer, telecom, emergency, contacts, default SMS app, health/fitness apps, and Blockerolli itself) and **health/crisis contexts** are always skipped.
- Screen contents and frames are never written to disk, logged, or sent off your device.

## 4. Permissions Overview
- `BIND_VPN_SERVICE`: Run the on-device DNS filter.
- `BIND_ACCESSIBILITY_SERVICE`: Optional Screen Shield overlay and instant app detection.
- `PACKAGE_USAGE_STATS`: Detect foreground app transitions for Delay/Block rules.
- `SYSTEM_ALERT_WINDOW`: Redirect blocked sites/apps straight to the Blockerolli screen from background services on Android 10+.
- Scoped `<queries>` (`MAIN`/`LAUNCHER` and explicit target/VPN/browser packages): Display installed non-protected apps cleanly in the App Rules list without requesting `QUERY_ALL_PACKAGES`.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`: Keep VPN filtering and App Guard running reliably without silent OS termination.
- `RECEIVE_BOOT_COMPLETED`: Restart active protection after reboot.
- `POST_NOTIFICATIONS`: Show low-priority ongoing status notification for active foreground services.

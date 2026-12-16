# Blocker (prototype 0.1, untested)

Works: local VPN DNS filter, test block of example.com, notification that opens a passage, 50-character check to turn off.

## Run
1. Open this folder in Android Studio and let it sync.
2. Run on a phone (USB debugging on) or an emulator.
3. Set Android Private DNS to Automatic or Off, and turn off the browser's secure DNS.
4. Turn protection on, then open example.com. The page should fail to load and a notification should appear.

## Limits
- IPv4 UDP DNS only. No uninstall protection. Turning the VPN off in Android settings skips the 50-character check.
- DNS blocking cannot replace the web page itself, so the passage opens from a notification.

## Notes for another assistant
Code: app/src/main/java/com/example/blocker/. Keep it small. Test only with harmless domains.
Next: confirm it builds, then allowlist, battery warning, more passages from trusted sources.

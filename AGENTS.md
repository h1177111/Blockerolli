# Note to Future Assistants / Agents

- **Primary project**: This repository (`Blockerolli`) is a **native Android app written in Kotlin** (`app/src/main/java/com/example/blocker/`), built with AGP 9.5.0, Gradle 9.6.0, and `compileSdk = 35`.
- **Do NOT replace or delete the Kotlin/Android code**: Keep all Android source and Gradle files intact.
- **About `web-preview/` and Node files**: `web-preview/`, `package.json`, `vite.config.ts`, `tsconfig.json`, and `metadata.json` exist only to satisfy the AI Studio browser preview container on port 3000. Do not confuse them with the Android app, and do not overwrite the Kotlin codebase with a web rewrite.
- **Rules**:
  1. Keep all user data on the device (`SharedPreferences` and local assets; no cloud/backend).
  2. Never block calls, contacts, names, or health sites.
  3. Never write scripture or religious texts from memory—only add verbatim passages from trusted sources to `app/src/main/assets/passages.json`.
  4. Test only with harmless domains (e.g., `example.com`).
  5. Keep the codebase small and focused.

# DECISIONS

One line per technical decision that is not spelled out in `docs/`. Newest last.

1. SQLite driver: Node's built-in `node:sqlite` (`DatabaseSync`) instead of `better-sqlite3`, because the latter has no
   prebuilt binary for the installed Node 26 / Windows toolchain. Same synchronous `Repository` interface.
2. Receipt format: `base64url(payload JSON) + "." + base64url(ES256 DER signature)`, signed by the backend with
   `node:crypto` over segment 1's ASCII. Android verifies with `Signature("SHA256withECDSA")`.
3. Receipt payload contains `deviceHash` (HMAC-SHA256 of the device id with a server-only pepper), so the client cannot
   recompute it. The client therefore checks only `keyPrefix == stored prefix`, `status == ACTIVE` and `expiresAt`;
   the server remains authoritative. This is a tamper deterrent, not proof of licence validity.
4. Built-in starter presets live in code (`domain/BuiltInPresets.kt`) rather than an asset JSON, so the unit tests and
   the UI share one source of truth. Guide lessons still come from `assets/guide/headshot_guide.json`.
5. Typography uses `FontFamily.SansSerif`: Orbitron and Rajdhani TTFs were not available offline. Swapping them in later
   only touches `ui/theme/Type.kt`.
6. License re-validation window is 12 h, offline grace is 72 h (`LicenseRules`), matching `docs/PRODUCT_SPEC.md` §6.
7. The overlay panel never hosts a text field (no IME in overlay windows); "EDIT" opens the corresponding app screen,
   which also guarantees the crosshair disclosure is shown exactly once in a normal Activity.
8. Crosshair opacity is hard-capped at 0.8 both in settings (`CrosshairSpec`) and in the window alpha
   (`OverlayService.MAX_UNTOUCHABLE_ALPHA`) because Android 12+ blocks touches through very transparent untrusted
   overlays.
9. `SettingsRepository` stores a random UUIDv4 as the "device id" (not a hardware identifier), then the backend hashes
   it with the pepper. Nothing else about the device is sent.
10. Gradle/AGP versions are pinned in `android/gradle/libs.versions.toml` (AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28,
    Compose BOM 2024.12.01, Room 2.6.1, compile/target 35, minSdk 26, Java 17).
11. Room uses KSP (no kapt); no Hilt, no `androidx.security:security-crypto`. Secrets are encrypted with a
    Keystore-backed AES/GCM key in `data/license/SecureStore.kt`.
12. Detached Windows processes run the two gates (`android/gate.cmd`, `backend/gate.cmd`); they are development helpers
    only and are not part of the shipped app.
13. `node:sqlite` is loaded with `createRequire` in `src/db/database.ts`: it is a prefix-only builtin that Vite 5 (the
    bundler inside Vitest 2) cannot resolve, and a static `import` makes the whole test suite fail to load.
14. CSRF middleware requires `Content-Type: application/json` only when the request actually has a body, so
    body-less `DELETE` calls (device unbind) still need the `X-Requested-With: drip-admin` header but no content type.
15. Phase 5's `backend/scripts/smoke.sh` (curl + jq) is kept as documented; `backend/scripts/smoke.mjs` is the same flow
    in plain Node for Windows/CI, and `backend/scripts/adminCreateEnv.mjs` creates an admin non-interactively for it.
16. AGP defaults to Build-Tools 34.0.0 and installs it on first build; `compileSdk`/`targetSdk` stay at 35.
17. Release has no `signingConfig` on purpose: `assembleRelease` produces `app-release-unsigned.apk` for the R8 size
    gate, and the human adds their own keystore before shipping.
18. On this slow Windows host the Gradle test worker can miss its 120 s connect window when other tasks build in
    parallel, so `android/gate.cmd` and `android/build.cmd` pass `--no-parallel --max-workers=1`.
19. License state has an explicit `ready` flag: until the stored snapshot has been read, neither the UI nor the overlay
    treats the license as "unlicensed". Without it every cold start flashed the activation screen and the overlay could
    stop itself before its first config arrived.
20. `AppContainer` creates Room, WorkManager and the receipt asset lazily and schedules the 12 h worker on IO, so
    `Application.onCreate` no longer blocks the first frame. The preset-name Room flow starts with the first panel, not
    with the bubble.
21. Gradle configuration cache is on (`org.gradle.configuration-cache=true`, problems fail the build): configuration
    alone takes ~5 min on this host, and it is unchanged between runs.
22. The training mini-game writes the countdown state once per visible second and moves the smooth progress bar to
    `drawBehind`, so a running session no longer recomposes the whole screen 60 times a second.
23. Dev-side helpers live in `backend/scripts/` (createKey, verifyKey, serveApk, dbBindings) and use only node built-ins: they let a human mint and verify a key and hand the APK to a phone without a second toolchain. They talk to the running API, never to the database, and are not part of the shipped product.

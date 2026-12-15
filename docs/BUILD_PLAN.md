# BUILD PLAN — 7 phases

Each phase ends with its **gate** (commands pass, output shown) and a commit. Do not start a phase before the previous gate is green.
Device-only items are listed under "Needs device test" — the human confirms those.

## Phase 0 — Bootstrap
- Verify the Android Studio template builds. Read all docs. Write `docs/REFERENCE_NOTES.md` from the screenshot and `docs/DECISIONS.md` (empty list).
- Create `backend/` skeleton (package.json, tsconfig strict, vitest, src/index.ts health route). Add `.gitignore` rules (already provided).
- **DoD:** `./gradlew :app:assembleDebug` green; `cd backend && npm run typecheck && npm test && npm run build` green.

## Phase 1 — Foundation and design system
- Merge `AndroidManifest.snippet.xml` into the template manifest (do not replace it). Add dependencies: Compose BOM + Material 3, Navigation Compose, DataStore, Room + KSP,
  OkHttp, kotlinx-serialization, WorkManager, lifecycle-runtime-compose. Enable R8/shrink for release.
- Copy `ui/theme/*` from starter; add fonts; build `DripComponents` (Switch, Checkbox, Slider, NeonButton, SectionHeader, Chip, StatusBadge) with a debug-only component gallery screen.
- `SettingsRepository` (DataStore) with all keys/defaults; `AppContainer`; navigation shell; **permissions onboarding** and Help screen.
- **DoD:** gate green; unit tests for settings coercion; gallery screen renders in portrait and landscape.

## Phase 2 — Overlay engine
- Move `overlay/*` and `ui/panel/PanelHost.kt` from starter. Make them compile. Implement `OverlayPermission`, start/stop from `home`, geometry store, rotation handling,
  maximize/restore, notification actions, `OverlaySettingsBridge` (bubble size/opacity, panel opacity).
- Extract pure helpers (`clampRect`, default sizes, maximize rect, snap target) into `OverlayMath.kt` and **unit test** them.
- **DoD:** gate green. **Needs device test:** checklist below, items D1–D14.

## Phase 3 — Aim Settings and Visual Settings
- Presets (Room + seeds + screens + export/import), Aim Training game (`ScoreCalculator` tests), Headshot guide (asset JSON + screens), HUD settings,
  Crosshair (config → window, preview, color picker, disclosure dialog), Display Customization, panel sections wired to real settings, overlay→app route intents.
- **DoD:** gate green; unit tests for `PresetValidator`, `ScoreCalculator`; crosshair window flags/alpha asserted in a unit-testable builder. **Needs device test:** D15–D20.

## Phase 4 — Player Tools
- Profile + UID (validation, copy, hide), Match log CRUD + `StatsCalculator`, CSV export, Training Progress (`ProgressCalculator`), Account Safety checklist, Home dashboard.
- **DoD:** gate green; tests for K/D, win rate, headshot rate, streak across midnight and DST/time zones, XP/level.

## Phase 5 — Backend
- Implement everything in `docs/BACKEND_API.md`: DB + migrations, key logic, public API, admin API, admin dashboard, scripts, tests, README section "Deploy".
- **DoD:** `npm run typecheck && npm test && npm run build` green; manual curl script `backend/scripts/smoke.sh` passes (create admin → login → generate key → activate → validate → disable → validate fails).

## Phase 6 — License client and gating
- `SecureStore`, `LicenseApi`, `LicenseRepository`, `ReceiptVerifier` (unit test with a fixture signed by the backend), `LicenseWorker`, activation + settings license screens,
  overlay shutdown when blocked, offline grace.
- **DoD:** gate green; tests for state machine (Unlicensed→Active→Grace→Blocked), receipt verification (valid, tampered, wrong device), key normalization. **Needs device test:** D21–D23.

## Phase 7 — Hardening and release
- Performance pass vs budgets (profiler numbers in `docs/PERF.md`), a11y pass (TalkBack labels, contrast, 48 dp targets), process-death/rotation tests, strings extraction,
  R8 release build smoke test, lint clean (no errors), ProGuard rules for Room/serialization, crash-free manual run of every screen, README polish.
- **DoD:** `./gradlew :app:assembleRelease` green; installed release APK passes the full device checklist.

## Device test checklist (human)

| # | Check |
|---|---|
| D1 | Overlay permission flow: grant, return, bubble appears; deny → helpful message, no crash |
| D2 | Bubble drags smoothly; tap toggles panel; snaps to edge; opacity slider changes it live |
| D3 | Position remembered after stopping/starting the service and after app restart |
| D4 | Rotate portrait ↔ landscape with panel open: stays on-screen, size sane, no crash |
| D5 | Panel drag by header; resize by handle; min/max clamps; buttons still tappable |
| D6 | Minimize hides panel and keeps bubble; maximize/restore; close stops everything and removes notification |
| D7 | Open Free Fire (or any full-screen game/app): bubble visible above it, game touches pass through outside our windows, no frame drops you can feel |
| D8 | Notification actions Panel and Stop work |
| D9 | Swipe app from recents: overlay stops cleanly (no ghost windows) |
| D10 | Panel never shows a keyboard; "OPEN" items launch the right app screen from the overlay |
| D11 | Low-RAM behavior: service killed → no crash loop; user can restart from app |
| D12 | Small screen (≤ 5") and tablet: panel max 92 %, nothing clipped at min size |
| D13 | Battery: 30 min idle with bubble only → no noticeable drain (Settings → Battery) |
| D14 | Android 8/9 and 14+ behave the same (permission flow, notification, FGS) |
| D15 | Crosshair window centered, correct size/color, taps beneath it still work (Android 12+) |
| D16 | Crosshair disappears when switched off, when Enable Functions is off, and when overlay stops |
| D17 | Disclosure appears the first time crosshair is enabled |
| D18 | Aim training: smooth at 60 fps, accurate hit detection in both orientations |
| D19 | Presets export/import round-trip |
| D20 | Panel controls change settings live (opacity, size, accent) |
| D21 | Activation online; wrong key, disabled key, expired key, device-limit messages |
| D22 | Airplane mode: grace period works, locks after 72 h (simulate by changing stored time in a debug build) |
| D23 | Admin disables a key → app locks within 12 h or on next launch; overlay stops |

## Bug report template (for prompt D)

```
Device/Android: <model, version>   Build: debug/release
Steps: 1) ... 2) ...
Expected: ...   Actual: ...
logcat (DripOverlay + AndroidRuntime): <paste>
```

# DRIP CLIENT V1.7 — project pack for OpenCode

A premium **floating gaming companion** for Android with a Free Fire–inspired look (black + neon purple).
A purple bubble floats above other apps. Tap it and a compact, draggable, resizable control panel opens.
Behind the panel: sensitivity reference presets, an aim-training mini-game, practice guides, a crosshair
overlay, a personal stats logbook, and an admin-managed license-key system with a secure backend.

It is a **companion**. It never touches the game: no injection, no memory reading, no enemy tracking,
no anti-cheat bypass. Read `docs/GUARDRAILS.md` before anything else.

---

## Three things to know before you start

1. **Android only.** iOS does not let an app draw above other apps. "All mobile devices" in this pack means
   Android 8.0+ (API 26+), phones and tablets, portrait and landscape.
2. **Reference screenshot.** No screenshot reached me when this pack was written, so layout details come from
   your written spec. Save your screenshot as `docs/reference/reference.png` and attach it to your first
   OpenCode message so it can match the compact layout.
3. **Starter code is uncompiled.** I could not run an Android build while writing this. Files in `starter/` are
   reference code. OpenCode must compile, fix and test them using the gate commands below. The overlay code
   also needs a real phone to verify; an emulator is not enough.

---

## Build status (implemented)

The pack is implemented end to end and both gates pass on this machine (2026-12-15):

| Gate | Command | Result |
|---|---|---|
| Android | `cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` | `BUILD SUCCESSFUL`, 21/21 unit tests (`DomainRulesTest` 15, `OverlayBridgeTest` 6), lint `0 errors, 78 warnings` |
| Android release | `cd android && ./gradlew :app:assembleRelease` | `BUILD SUCCESSFUL`, R8 APK **1.80 MB** (budget ≤ 15 MB) |
| Backend | `cd backend && npm run typecheck && npm test && npm run build` | `TYPECHECK_EXIT=0`, `6 passed / 43 passed`, `BUILD_EXIT=0` |
| Backend smoke | `node scripts/smoke.mjs http://127.0.0.1:4000` | create admin → login → key → activate → validate → disable → `403 KEY_DISABLED`, `SMOKE_EXIT=0` |

Windows helpers: `android\gate.cmd`, `android\release.cmd`, `backend\verify.cmd`. The Gradle wrapper is committed, so
`./gradlew` (or `gradlew.bat`) works without a local Gradle install; the Gradle configuration cache is enabled, so a
second run of a gate skips configuration.

What the performance pass changed (per-frame allocations in the drag path, per-frame recomposition in the training
game, cold-start disk work, overlay cold start, haptics) is listed in `docs/PERF.md`.

The overlay itself still needs a real phone; see "Needs device test" in the final report / `docs/BUILD_PLAN.md`
(D1–D23). Choices that were not fixed by the docs are one line each in `docs/DECISIONS.md`.

---

## What is in this pack

```
drip-client/
├── README.md                 ← you are here
├── AGENTS.md                 ← rules OpenCode loads automatically every session
├── opencode.json             ← minimal OpenCode config (always loads GUARDRAILS)
├── .opencode/skills/drip-client-builder/SKILL.md   ← build runbook + pitfalls (loaded on demand)
├── docs/
│   ├── GUARDRAILS.md         ← what must never be built
│   ├── PRODUCT_SPEC.md       ← every feature, default, range, acceptance criterion
│   ├── ARCHITECTURE.md       ← stack, overlay engine, data, license client, performance, OEM quirks
│   ├── DESIGN_SYSTEM.md      ← colors, type, components, motion
│   ├── BACKEND_API.md        ← DB schema, endpoints, security checklist, admin dashboard
│   ├── BUILD_PLAN.md         ← 7 phases with Definition of Done + test plan
│   ├── PROMPTS.md            ← copy-paste prompts for OpenCode, one per phase
│   └── reference/            ← put reference.png here
└── starter/                  ← reference code (move into android/ and backend/ during Phase 0–2)
    ├── android/app/src/main/AndroidManifest.snippet.xml
    ├── android/app/src/main/java/com/dripclient/app/overlay/   (service, bubble, panel root, crosshair)
    ├── android/app/src/main/java/com/dripclient/app/ui/panel/PanelHost.kt
    ├── android/app/src/main/java/com/dripclient/app/ui/theme/  (colors, theme, animated switch)
    └── backend/ (schema.sql, .env.example)
```

---

## Setup (about 30 minutes — you do this part)

1. **Install:** JDK 17, Android Studio (latest stable) with Android SDK + platform-tools, Node.js 20 LTS or newer,
   Git, and OpenCode (`curl -fsSL https://opencode.ai/install | bash` or `npm i -g opencode-ai`).
2. **Unzip** this pack, `cd drip-client`, then `git init && git add -A && git commit -m "project pack"`.
3. **Create the Android project in Android Studio** (this avoids Gradle guesswork):
   New Project → *Empty Activity* (Compose) → Name `DripClient`, package `com.dripclient.app`,
   Minimum SDK **API 26**, Build config **Kotlin DSL** → Save location `drip-client/android`.
   Let Gradle sync, then run it once on a phone or emulator to confirm the template works.
4. **Save the screenshot** to `docs/reference/reference.png`.
5. **Start OpenCode** in the `drip-client/` folder: `opencode`. Do **not** run `/init` (AGENTS.md already exists).
   Pick a strong coding model with `/models`.
6. **Paste Prompt 0** from `docs/PROMPTS.md` (attach the screenshot). Then run the prompts in order.
   Start the next prompt only when the previous phase's gate passes.

---

## How to drive OpenCode

- Use **Plan mode** (Tab key toggles Plan/Build) for Prompt 0 and whenever the model seems lost.
  Use **Build mode** for the implementation prompts.
- One phase per session. Run `/new` between phases so context stays small; AGENTS.md reloads automatically.
- If something breaks, use the **Repair prompt** (R) in `docs/PROMPTS.md` and paste the exact error output.
- If OpenCode starts adding features that are not in `docs/PRODUCT_SPEC.md`, stop it and say:
  "Follow docs/PRODUCT_SPEC.md and docs/GUARDRAILS.md only. Revert anything else."
- Use `/undo` freely. Commit after every green gate.

## Gate commands

A phase is **not done** until these pass (OpenCode must run them and show the output):

```bash
# Android (from android/)
./gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
# Backend (from backend/)
npm run typecheck && npm test && npm run build
```

## Device testing (you)

OpenCode cannot see an overlay on a phone. After Phase 2, 3 and 6:

```bash
cd android && ./gradlew :app:installDebug
adb logcat -s DripOverlay:V AndroidRuntime:E
```

Run the checklist in `docs/BUILD_PLAN.md` ("Device test checklist"), then paste failures into the
**Device-bug prompt (D)**. Test at least: one Samsung, one Xiaomi/Redmi/Poco, one Oppo/Realme/Vivo if you can,
Android 8–10, Android 12, and Android 14+, plus one tablet or small-screen phone.

## Troubleshooting

| Symptom | Fix |
|---|---|
| Gradle: SDK location not found | Create `android/local.properties` with `sdk.dir=/path/to/Android/Sdk` |
| Bubble does not appear | Overlay permission not granted — open the in-app permission screen |
| Bubble disappears after a while (Xiaomi/Oppo/Vivo) | Allow background activity / autostart / pop-ups; see `docs/ARCHITECTURE.md` §9 |
| `ForegroundServiceStartNotAllowedException` | Service must be started while the app is visible |
| Taps near the crosshair ignored (Android 12+) | Crosshair window alpha must be ≤ 0.8 (already enforced in starter) |
| Backend: SQLite driver | This backend uses Node's built-in `node:sqlite` (Node 22+/26), not `better-sqlite3`; see `docs/DECISIONS.md` §1 |
| Gradle: test worker "Unable to connect … timeout after 120 s" | Busy machine. Re-run with `--no-parallel --max-workers=1` (the `.cmd` helpers already do) |
| Release APK is `app-release-unsigned.apk` | Add your own `signingConfig` (`docs/DECISIONS.md` §17); the unsigned APK exists for the R8 size check |

## Licensing and store notes

Fonts (Orbitron, Rajdhani) are SIL OFL: free to bundle, keep the license files. If you ever publish to Google Play
or ship to others, expect reviewers to look closely at an overlay app whose labels read "Aim Settings" and
"Enable Functions". Keep helper text clear that everything is a reference or practice tool (see GUARDRAILS).

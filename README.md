# DRIP CLIENT V1.7

A premium **floating gaming companion for Android** (black + neon purple). A purple bubble floats above other
apps; tap it and a compact, draggable, resizable panel opens with everything the app offers — sensitivity
reference presets, an aim-training mini-game, practice guides, an optional crosshair overlay, a player/matches
logbook and a licensed feature set backed by this repository's own Node + SQLite server.

It is a **companion, never a game modification**. It draws its own Android overlay windows and stores what you
type. It does not read, touch, hook, capture or automate Free Fire or any other game.
Read [`docs/GUARDRAILS.md`](docs/GUARDRAILS.md) — that document is binding.

> **Platform:** Android 8.0+ (API 26+), phones and tablets, portrait and landscape. iOS cannot run this:
> drawing above other apps is not permitted there.

---

## Build status

Both gates pass on this repository (last verified 2026-12-15):

| Gate | Command | Result |
|---|---|---|
| Android | `cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` | `BUILD SUCCESSFUL`, **21/21** unit tests, lint `0 errors, 78 warnings` |
| Android release | `cd android && ./gradlew :app:assembleRelease` | `BUILD SUCCESSFUL`, R8 APK **1.80 MB** (budget ≤ 15 MB) |
| Backend | `cd backend && npm run typecheck && npm test && npm run build` | typecheck 0, **6 files / 43 tests passed**, build 0 |
| Backend smoke | `node scripts/smoke.mjs http://127.0.0.1:8787` | create admin → login → key → activate → validate → disable → `403 KEY_DISABLED`, `SMOKE_EXIT=0` |

The overlay behaviour (drag, rotation, pass-through touches, battery, OEM quirks) still needs a **real phone**;
the checklist is D1–D23 in [`docs/BUILD_PLAN.md`](docs/BUILD_PLAN.md).

---

## Features

| Area | What it does |
|---|---|
| Floating bubble | Always-on-top purple bubble, drag anywhere, snaps to the nearest edge, remembers its position per orientation, adjustable size (40–72 dp) and opacity (30–100 %) |
| Panel | Opens on tap: drag by the header, resize from the bottom-right handle, minimise / maximise / close, size preset Compact / Standard / Large, auto-collapse 10/20/30 s, never more than 92 % of the screen |
| Sensitivity presets | Built-in starter presets plus your own: DPI, general, red dot, 2×, 4×, AWM, free look. Copy, edit, activate, export/import |
| Aim training | 60-second flick/reaction mini-game inside the app (own Compose surface): score, accuracy, average/best reaction, personal best, session history |
| Practice guides | Headshot routine and drill lessons from a bundled JSON asset, with progress tracking |
| Crosshair overlay | Optional separate untouchable window: style, size, thickness, gap, colour, offsets, outline. **Default OFF**, with a one-time disclosure before the first enable |
| Player & matches | Nickname, region, play style, UID (hidden by default), match log with kills/deaths/placement, stats and KD |
| Progress | Weekly goal, minutes and sessions, streaks |
| Account Safety Status | A **local checklist** you tick (official install, login secured, no shared credentials, no third-party tools) — not a ban checker and not an official status |
| Licence | Activation with a key, receipts signed by the backend, 12 h re-validation, 72 h offline grace, remote disable |
| Admin dashboard | Static web UI on the backend: keys, devices, audit log, stats |

### Technology

| Layer | Stack |
|---|---|
| App | Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), Navigation Compose, Room 2.6.1 (KSP), DataStore, WorkManager, OkHttp, kotlinx.serialization, Material 3. Material Icons Extended. AGP 8.7.3, Gradle 8.11.1, Java 17, compile/target SDK 35, minSdk 26 |
| Backend | Node 22.5+ (verified on Node 26), TypeScript 5.7, Express 4, built-in `node:sqlite`, `zod`, `jose`, `helmet`, `express-rate-limit`, Vitest + Supertest |
| Architecture | One `Activity` + Compose navigation; one foreground `Service` owning three overlay windows (bubble, panel, crosshair); manual dependency container (`AppContainer`, no Hilt/kapt) |

---

## Repository layout

```
drip-client/
├── android/                     Android Studio project (package com.dripclient.app)
│   ├── app/src/main/java/com/dripclient/app/
│   │   ├── overlay/             OverlayService, bubble/panel/crosshair windows, geometry store
│   │   ├── ui/                  Compose screens, panel host, theme, navigation
│   │   ├── data/                Room (DAOs, entities, repositories), DataStore settings, licence client
│   │   └── domain/              Pure logic: overlay math, presets, crosshair, score, stats, progress, key format
│   ├── app/src/test/            Unit tests (DomainRulesTest, OverlayBridgeTest)
│   └── gate.cmd / release.cmd   Windows helper scripts for the gates
├── backend/
│   ├── src/                     Express app, routes (public + admin), licence domain, SQLite repository
│   ├── admin-ui/                Static admin dashboard served at /admin
│   ├── scripts/                 smoke.mjs / smoke.sh / adminCreateEnv.mjs
│   └── keys/                    Receipt private key (git-ignored, generated locally)
├── docs/                        Product spec, architecture, design system, API, guardrails, build plan, decisions, perf
├── starter/                     Original reference code from the project pack (android/ + backend/ are authoritative)
├── AGENTS.md                    Rules the coding agent loads every session
└── README.md                    ← you are here
```

Key documents: [`docs/PRODUCT_SPEC.md`](docs/PRODUCT_SPEC.md) ·
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) · [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md) ·
[`docs/BACKEND_API.md`](docs/BACKEND_API.md) · [`docs/GUARDRAILS.md`](docs/GUARDRAILS.md) ·
[`docs/DECISIONS.md`](docs/DECISIONS.md) · [`docs/PERF.md`](docs/PERF.md).

---

## Requirements

| Tool | Version | Notes |
|---|---|---|
| JDK | 17 | Temurin/Adoptium recommended. `JAVA_HOME` must point at it |
| Android SDK | platform 35 + build-tools | Android Studio, or command-line tools; write `android/local.properties` with `sdk.dir=...` |
| Node.js | **22.5 or newer** (26 verified) | The backend uses the built-in `node:sqlite`; there is nothing to compile |
| Gradle | — | The wrapper is committed (`gradlew`, `gradlew.bat`, Gradle 8.11.1) — no local Gradle needed |
| Device | Android 8.0+ phone/tablet | Overlay behaviour cannot be verified on an emulator |

Windows notes: use `npm.cmd` if `npm.ps1` is blocked, and `gradlew.bat` from `android/`. If the repository path
contains characters such as `[` `]`, quote paths and prefer running the `.cmd` helpers.

---

## Quick start

### 1. Backend (terminal 1)

```bash
cd backend
npm install
cp .env.example .env        # Windows: copy .env.example .env
```

Edit `backend/.env` and set, at minimum:

```ini
PORT=8787
KEY_PEPPER=<32+ random bytes, base64>       # openssl rand -base64 48
ADMIN_JWT_SECRET=<32+ random bytes, base64>
RECEIPT_PRIVATE_KEY_PATH=./keys/receipt-private.pem
```

Generate the receipt key pair once (the private key stays on the server, the public key ships inside the APK):

```bash
node -e "const c=require('crypto'),fs=require('fs');const {privateKey,publicKey}=c.generateKeyPairSync('ec',{namedCurve:'P-256'});fs.mkdirSync('keys',{recursive:true});fs.writeFileSync('keys/receipt-private.pem',privateKey.export({type:'pkcs8',format:'pem'}));fs.writeFileSync('../android/app/src/main/assets/receipt_public.pem',publicKey.export({type:'spki',format:'pem'}))"
```

Create the first admin (no default credentials exist, ever), then start the server:

```bash
npm run admin:create         # asks for a username + password (min 12 chars)
npm run dev                  # http://localhost:8787  → dashboard at /admin
```

The SQLite schema is created automatically in `backend/data/drip.db` (git-ignored). `npm run db:backup` copies it.

Optional smoke test of the whole licence flow (needs the admin you just created):

```bash
ADMIN_USER=you ADMIN_PASS=... node scripts/smoke.mjs http://127.0.0.1:8787
```

### 2. Android app (terminal 2)

```bash
cd android
./gradlew :app:installDebug          # Windows: gradlew.bat :app:installDebug
```

Or open `android/` in Android Studio and press Run.

**Point the app at your backend.** The debug URL lives in `android/app/build.gradle.kts`:

```kotlin
buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8787/api/v1\"")
```

| Target | URL to use |
|---|---|
| Emulator | `http://10.0.2.2:8787/api/v1` (already set) |
| USB device | `adb reverse tcp:8787 tcp:8787`, then build with `-PdripApiUrl=http://127.0.0.1:8787/api/v1` |
| Phone over Wi-Fi | `http://<your-LAN-IP>:8787/api/v1` (same network, firewall open) |
| Production | set the `release` URL to your HTTPS host — **cleartext is only allowed in debug** |

### 3. First run

1. Open the app → activation screen → paste a licence key created in the admin dashboard
   (`/admin` → Keys → Create).
2. Android will ask for **"Display over other apps"** (`SYSTEM_ALERT_WINDOW`). Grant it.
3. Tap **Start overlay** on Home. The bubble appears; tap it to open the panel.
4. Notifications also grant panel/stop actions while the service runs in the foreground.

Set notification permission and battery optimisation exemptions on aggressive OEMs (Xiaomi/Oppo/Vivo) — see the
troubleshooting table and `docs/ARCHITECTURE.md` §9.

### 4. Handing a debug APK to a phone

The debug APK is self-contained; it only needs a reachable backend. Two ways to get it onto the device:

```bash
adb push android/app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/   # then tap it in Files
npm run apk:serve --prefix backend                                            # or download it over the network
```

`backend/scripts/serveApk.mjs` serves the APK folder on port 8899 and prints the LAN URL to open in the phone
browser (same Wi-Fi, port 8899 allowed through the firewall). `adb push` needs no install permission on the phone
— only tapping the file does.

Dev helpers on the backend (they talk to the running server, never to the database directly):

```bash
ADMIN_USER=you ADMIN_PASS=... npm run key:create --prefix backend   # mint + print a key, 30d / 2 devices
ADMIN_USER=you ADMIN_PASS=... npm run key:verify --prefix backend -- DRIP-XXXX-...  # prove a key works
npm run keys:bindings --prefix backend                              # which devices are bound to which key
```

`key:verify` activates with a throwaway device id and then clears the binding again, so the key stays unused for
the real phone.

---

## How the licence works

- Keys look like `DRIP-XXXX-XXXX-XXXX-XXXX`; the server stores a hash of each key, never the plaintext.
- Activating binds a **random app-generated device id** (not a hardware identifier) to the key, inside the
  configured device limit. The backend only ever sees: key, hashed device id, app version.
- Every successful call returns a **signed receipt** (ES256): `base64url(payload).base64url(signature)`. The app
  verifies it with the bundled public key as a tamper deterrent; the server stays authoritative.
- The app re-validates at most every **12 h** (WorkManager + on resume) and keeps working offline inside a
  **72 h grace window**.
- Disabling or expiring a key takes effect on the next validation: the app locks to the activation screen and the
  overlay service stops.
- Keys and receipts are stored encrypted with an Android Keystore AES/GCM key (`SecureStore`).

Admin dashboard: `http://localhost:8787/admin` — keys (create/disable/extend), activations, devices, audit log,
stats. All mutations need the CSRF token the dashboard attaches automatically.

---

## Verification (gates) and tests

```bash
# Android — from android/
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease          # R8 + resource shrinking, prints the APK size

# Backend — from backend/
npm run typecheck && npm test && npm run build
```

Unit tests cover the pure logic that must not regress: overlay geometry/clamping, crosshair parsing, presets,
score calculation, stats, progress, key format, licence rules, and the overlay licence/crosshair gating
(`DomainRulesTest` 15 tests, `OverlayBridgeTest` 6 tests). The backend has 43 tests over the public API, admin
API, licence rules, password hashing and receipts.

Windows helpers (already tuned for slow machines): `android\gate.cmd`, `android\release.cmd`,
`backend\verify.cmd`. The Gradle **configuration cache** is enabled: the first gate configures, later runs reuse it
(measured: 7 m 50 s → 11 s on an unchanged tree).

### Performance

| Budget | Target | Status |
|---|---|---|
| Idle bubble only | no timers, frame callbacks or polling | one `View`, no allocation in `onDraw`, Room starts on first panel |
| Panel drag | 60 fps on a mid-range phone | only `WindowManager.LayoutParams` writes per move; display size cached (no per-move allocation) |
| Training game | smooth while playing | countdown state written 1×/s; smooth bar drawn, not recomposed |
| Release APK | ≤ 15 MB with R8 | **1.80 MB** |
| Network | 10 s timeout on every call | OkHttp `callTimeout(10s)`, typed errors |

Details and the exact numbers: [`docs/PERF.md`](docs/PERF.md).

---

## Releasing

1. **Sign it.** `assembleRelease` produces `app-release-unsigned.apk` on purpose (`docs/DECISIONS.md` §17). Add a
   `signingConfig` with your keystore in `android/app/build.gradle.kts` (or sign in Android Studio).
2. **Point it at production.** Set the `release` `API_BASE_URL` to your HTTPS host.
3. **Harden the server.** Real `KEY_PEPPER`, `ADMIN_JWT_SECRET`, receipt private key, `COOKIE_SECURE=true`,
   `TRUST_PROXY=1` behind a reverse proxy. Keep `.env` and `keys/` off Git (they are ignored).
4. Bump `versionCode`/`versionName` and, if needed, `APP_MIN_VERSION_CODE` / `APP_LATEST_VERSION_CODE`.

---

## Device test checklist (D1–D23)

These cannot be verified from a CI machine. Install on a phone and log the overlay:

```bash
cd android && ./gradlew :app:installDebug
adb logcat -s DripOverlay:V AndroidRuntime:E
```

Highlights (full list in `docs/BUILD_PLAN.md`):

- **Overlay:** permission grant/deny, drag + snap + opacity, remembered position, rotation, panel drag/resize
  clamps, minimise/maximise/close, notification actions, above a real game with touches passing through,
  recents swipe, no keyboard, low-RAM restart, small phone and tablet at 92 %, 30 min battery, Android 8/9 vs 14+.
- **Features:** crosshair centring/size/colour and taps beneath it, crosshair off when disabled or the overlay
  stops, first-time disclosure, training at 60 fps with correct hits in both orientations, preset export/import,
  live panel controls.
- **Licence:** activation and every error message (wrong/disabled/expired/device limit), airplane-mode grace and
  72 h lock, admin disable → lock within 12 h and the overlay stops.

---

## Troubleshooting

| Symptom | Fix |
|---|---|
| `SDK location not found` | Create `android/local.properties` with `sdk.dir=C\:\\Android\\sdk` (your path) |
| Bubble does not appear | Overlay permission not granted, or the service was stopped from the notification |
| Bubble disappears after a while (Xiaomi/Oppo/Vivo) | Allow autostart / background activity / "display pop-up windows while running in background"; see `docs/ARCHITECTURE.md` §9 |
| `ForegroundServiceStartNotAllowedException` | Start the overlay from the visible app, not from a background receiver |
| Taps near the crosshair are ignored (Android 12+) | Crosshair window alpha must stay ≤ 0.8 — already enforced |
| App cannot reach the backend | Check the URL for your target (emulator `10.0.2.2`, USB `adb reverse` + `127.0.0.1`, Wi-Fi LAN IP) and the firewall; cleartext HTTP only works in debug |
| `401`/`403` from the admin API | Log in again in the dashboard; CSRF token and cookies are required for mutations |
| `node:sqlite` error on start | Node is older than 22.5 — upgrade Node |
| Gradle test worker `Unable to connect … timeout after 120 s` | Busy/slow machine: use `--no-parallel --max-workers=1` (the `.cmd` helpers already do) |
| Gradle configuration cache rejects the build | A plugin task is not cache-compatible; run with `--no-configuration-cache` and report the task |
| `app-release-unsigned.apk` has no signature | Expected — add your keystore (`docs/DECISIONS.md` §17) |
| `npm` script blocked in PowerShell | Use `npm.cmd` |

---

## What this project deliberately does not do

No memory reading, injection, hooking, patched APKs, native libraries in other processes, screen capture or OCR,
accessibility-based automation, auto-tap/macros, aim assist, trigger bots, enemy detection/ESP, anti-cheat
evasion, or calls to private Garena/Free Fire APIs. Sensitivity values are **reference settings you apply
manually in the game**, and the Account Safety Status is a **local checklist**, not an official verdict. See
[`docs/GUARDRAILS.md`](docs/GUARDRAILS.md) and the helper text in the app.

Fonts bundled with the brand are SIL OFL (Orbitron, Rajdhani); keep their licence files if you add them. If you
publish this on Google Play, expect close review of an overlay app with labels like "Aim Settings" — keep the
helper text honest and point to the guardrails.

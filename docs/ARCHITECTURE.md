# ARCHITECTURE

## 1. Stack decisions (and why)

| Layer | Choice | Why |
|---|---|---|
| App | **Native Android, Kotlin, Jetpack Compose, Material 3** | Drawing above other apps needs `WindowManager` + a foreground service. Web/PWA/cross-platform wrappers cannot do this reliably. |
| Overlay views | Bubble and crosshair = plain `View` with `Canvas`; panel = `ComposeView` | Plain views cost almost nothing while idle. Compose only exists while the panel is open. |
| Settings | Jetpack DataStore (Preferences) | Async, typed, observable. |
| Overlay geometry | `SharedPreferences` (tiny, written on gesture end) | Needs synchronous reads inside touch/rotation code. |
| Records | Room (KSP) | Presets, matches, training sessions. |
| Network | OkHttp + kotlinx.serialization | Small, no reflection. |
| Background | WorkManager (12-hourly license check) | Battery friendly; no polling loop in the service. |
| DI | Manual `AppContainer` in `DripApp` | Fewer build failures than Hilt/kapt. |
| Secrets | Android Keystore AES-GCM wrapper (own class `SecureStore`) | `security-crypto` is deprecated. |
| Backend | Node 20+, TypeScript, Express, better-sqlite3, zod, jose, helmet, express-rate-limit | Small, easy to host, easy for an AI tool to get right. |
| DB | SQLite (WAL) behind a repository interface | Zero-config; swap to Postgres later by re-implementing the repository. |
| Admin UI | Static HTML/CSS/JS served by the API (`backend/admin-ui`) | No build step. |

Android: minSdk 26 (needed for `TYPE_APPLICATION_OVERLAY`), compile/target = the latest stable SDK that Android Studio offers
(check the current Google Play target requirement before release). Java/Kotlin JVM target 17.

## 2. Packages

```
com.dripclient.app
├── DripApp.kt                 Application + AppContainer
├── MainActivity.kt            Compose host, nav, handles EXTRA_ROUTE in onCreate/onNewIntent
├── overlay/                   OverlayService, OverlayLifecycleOwner, PanelRoot, BubbleView, CrosshairView,
│                              OverlayGeometryStore, OverlayPermission, OverlaySettingsBridge
├── ui/theme/                  DripColors, Type, DripTheme, DripComponents (DripSwitch, DripSlider, DripCheckbox, NeonButton)
├── ui/panel/                  PanelHost + section composables (Aim, Visual, Player)
├── ui/screens/                activation, home, presets, training, guide, hud, crosshair, display, profile,
│                              matches, progress, safety, settings
├── data/settings/             SettingsRepository (DataStore) + SettingsModels
├── data/db/                   Room entities, DAOs, DripDatabase, seeds loader
├── data/license/              LicenseApi, LicenseRepository, SecureStore, ReceiptVerifier, LicenseWorker
├── domain/                    StatsCalculator, ProgressCalculator, ScoreCalculator, PresetValidator, KeyFormat
└── util/                      Clock, Result/AppError types, Haptics
```

## 3. Process and threading

- Activity and service run in the **same process**. `AppContainer` holds singletons.
- Service scope: `SupervisorJob() + Dispatchers.Main.immediate`, cancelled in `onDestroy`.
- Repositories expose `Flow`/`StateFlow`. Service collects `OverlaySettingsBridge.state` (a combined, `distinctUntilChanged` flow of
  enabledFunctions, crosshair config, bubble size/opacity, panel opacity, license-allows-overlay) and applies changes to windows.
- Never block in touch handlers. Never write DataStore/Room on every `ACTION_MOVE`.

## 4. Overlay engine (read fully before editing `overlay/`)

### 4.1 Windows
Three independent windows, all `TYPE_APPLICATION_OVERLAY`, `PixelFormat.TRANSLUCENT`, gravity TOP|START, absolute px x/y:

| Window | View | Flags | Notes |
|---|---|---|---|
| Bubble | `BubbleView` | `NOT_FOCUSABLE`, `NOT_TOUCH_MODAL`, `LAYOUT_IN_SCREEN`, `LAYOUT_NO_LIMITS` | Touchable, size = bubble size. Drag/tap in an `OnTouchListener` using **raw** coordinates. |
| Panel | `PanelRoot` (FrameLayout) → `ComposeView` | same as bubble | Created on open, **removed on minimize** (composition disposed). Never focusable → no IME. |
| Crosshair | `CrosshairView` | same + `NOT_TOUCHABLE` | **`lp.alpha ≤ 0.8`** (Android 12+ blocks touches passing through overlays above that opacity). Smallest possible window. |

`layoutInDisplayCutoutMode = SHORT_EDGES` on API 28+. Clamp every window to the real display size.

### 4.2 Lifecycle and Compose in a Service
`ComposeView` needs `ViewTreeLifecycleOwner`, `ViewTreeSavedStateRegistryOwner` and `ViewTreeViewModelStoreOwner` on the **window root view**.
`OverlayLifecycleOwner` provides all three; the service creates it in `onCreate` (CREATED→STARTED→RESUMED) and destroys it in `onDestroy`.

### 4.3 Gestures
- Bubble: touch slop → drag; tap → toggle panel; on drag end snap + save.
- Panel: `PanelRoot.onInterceptTouchEvent` decides the zone on `ACTION_DOWN`: header-drag zone (top 44 dp minus the right 132 dp where the buttons are),
  resize zone (bottom-right 36 dp), otherwise pass to Compose. It reports **total deltas from gesture start** (using `rawX/rawY`) to the service.
  Compose `detectDragGestures` must NOT be used for moving the window: the window moves under the finger and deltas jitter.
- Gesture end → save geometry (never during the gesture).

### 4.4 Geometry
Keys per orientation (`_p` portrait / `_l` landscape): `bubble_x/y`, `panel_x/y/w/h`. After rotation (`onConfigurationChanged`) reload for the new
orientation and clamp. Maximize stores a restore rect in memory only; any manual drag/resize exits maximized state.
Screen size comes from `DisplayManager.getDisplay(DEFAULT_DISPLAY).getRealMetrics` (works from a Service on all API levels).

### 4.5 Foreground service
`foregroundServiceType="specialUse"` + `FOREGROUND_SERVICE_SPECIAL_USE` + subtype property (Play Console will ask for the declaration).
Start with `ContextCompat.startForegroundService` **only from a visible Activity/user action**. `START_NOT_STICKY`.
If the service cannot start (denied/BG restriction), `stopSelf()` and show an in-app message — never crash.

### 4.6 Overlay → app navigation
Tapping "OPEN" in the panel starts `MainActivity` with `FLAG_ACTIVITY_NEW_TASK` and `EXTRA_ROUTE`. Allowed because the user has granted
`SYSTEM_ALERT_WINDOW` and a visible overlay window exists; start it only from a user tap. Collapse the panel afterwards.

### 4.7 Panel open/close animation
Service owns `panelVisible = mutableStateOf(false)`. Show: `addView`, then `post { panelVisible.value = true }`. Hide: `panelVisible.value = false`,
`postDelayed(remove, 150)`. `PanelHost` wraps content in `AnimatedVisibility`. Reduce-motion → durations 0.

## 5. Data

- `SettingsRepository`: keys and defaults exactly as `PRODUCT_SPEC.md` (§3, §5.4–5.6). Typed `Settings` data class, coercion on read.
- Room v1: `PresetEntity`, `MatchEntity`, `TrainingSessionEntity`, `LessonProgressEntity`. `exportSchema = true`; provide migrations from v2 on.
- Built-in presets and guide content come from `assets/` JSON, parsed once, validated; app never crashes on bad asset (log + empty list).
- No Free Fire data leaves the device (see GUARDRAILS).

## 6. License client

- `deviceId`: random UUIDv4 created on first launch, stored in app-private storage. Not a hardware identifier.
- `SecureStore`: AES-GCM key in Android Keystore; encrypts the license key and last receipt into DataStore.
- Flow: activate → store key + receipt + `lastValidatedAt` → `LicenseState` (`Unlicensed | Active(expiry, user) | Grace(until) | Blocked(reason)`).
- `ReceiptVerifier`: verifies the ES256 (ECDSA P-256, DER) signature with an embedded public key via `java.security.Signature`; rejects
  receipts whose `deviceId` or `keyPrefix` do not match. Server stays authoritative; client checks deter casual tampering only. Say this in the README of the repo, not in the UI.
- Debug build uses `BuildConfig.API_BASE_URL = http://10.0.2.2:8787/api/v1` with a **debug-only** network-security-config allowing cleartext; release is HTTPS only.
- Errors map to `LicenseError(code)` from BACKEND_API §4; UI shows friendly text.

## 7. Navigation

Compose Navigation with string routes: `activation, home, presets, preset/{id}, training, guide, guide/{lessonId}, hud, crosshair, display, profile, matches,
match/{id}, progress, safety, settings`. `MainActivity` reads `EXTRA_ROUTE` after license check passes. Lock screen routes when `LicenseState` is not allowed.

## 8. Performance budgets and rules

| Budget | Target |
|---|---|
| Idle (bubble only) | 0 timers, 0 frame callbacks, 0 polling; no wake locks |
| Panel drag | 60 fps on a mid-range phone; ≤ 1 `updateViewLayout` per MOVE event |
| Memory (panel open) | ≤ 80 MB PSS added by the app |
| Release APK | ≤ 15 MB with R8 + resource shrinking; fonts subset to Latin |
| Cold start | Bubble visible ≤ 1.5 s after permission granted |

Rules: dispose panel composition when minimized; no allocations in `onDraw`; glow = pre-built `Paint`/gradient, no per-frame blur;
use `derivedStateOf`/`remember` correctly; list items have stable keys; images are vectors.

## 9. Compatibility and OEM behaviour

| Area | Handling |
|---|---|
| Android 8–9 | `TYPE_APPLICATION_OVERLAY`; no cutout API below 28; notification channel required |
| Android 10–11 | Background activity start restrictions → only start Activity from visible overlay tap |
| Android 12+ | Untrusted-touch rule (alpha ≤ 0.8 for untouchable windows); FGS start-from-background limits |
| Android 13+ | `POST_NOTIFICATIONS` runtime permission |
| Android 14+ | Foreground service type + permission mandatory |
| Android 15/16 | Re-test overlay + FGS; edge-to-edge enforced in Activity |
| Foldables/tablets | Use real display bounds; panel max 92 %; `BoxWithConstraints` for app layouts |
| Notch/cutout | Clamp to full display; header never under cutout when maximized (inset by status bar height) |
| Samsung One UI | "Appear on top" + remove app from "Sleeping apps" |
| Xiaomi/Redmi/Poco (MIUI/HyperOS) | "Display pop-up windows while running in background", Autostart, battery = No restrictions |
| Oppo/Realme (ColorOS), Vivo/iQOO | "Display over other apps", allow background activity, allow high background power use |
| Huawei/Honor | Launch → manage manually (allow background activity) |

In-app **Help** screen shows these as plain steps with buttons to: overlay permission, app details, battery-optimization settings
(`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`; do not use the direct-request intent). Any vendor-specific intent must be in `try/catch`
and fall back to app details.

## 10. Errors and logging

- One `AppError` sealed type; no raw exceptions to UI. Network: timeouts, offline, 4xx/5xx mapped.
- `Log.d/w/e` with tag `DripOverlay` for overlay, `DripLicense` for license. Release builds log warnings+ only. Never log keys or tokens.
- `try/catch` around every `WindowManager.addView/updateViewLayout/removeView` (can throw `BadTokenException`, `IllegalArgumentException`, `SecurityException`).

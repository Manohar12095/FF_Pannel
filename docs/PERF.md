# PERFORMANCE NOTES

Budgets from `AGENTS.md`; verified where the harness allows, otherwise marked for the device pass.

| Budget | Target | How it is met | Status |
|---|---|---|---|
| Idle bubble-only state | no timers, no frame callbacks, no polling | The bubble is one `View` with a touch listener and pre-allocated paints. The service collects two cold flows (settings, license); Room and the preset flow start with the first panel, not with the bubble. Auto-collapse is a single `delay` job that exists only while the panel is open. | Code review; device test D13/D14 |
| Panel open drag | 60 fps on a mid-range phone | Dragging/resizing only writes `WindowManager.LayoutParams` from `MotionEvent`. The display size is cached (refreshed on configuration change), so a move allocates nothing. No recomposition, no Compose state write. | Device test D5/D10 |
| Release APK | ≤ 15 MB with R8 | R8 + resource shrinking; `assembleRelease` produced `app-release-unsigned.apk` = **1.80 MB**. | ✅ measured 2026-12-15 |
| Cold start → bubble | ≤ 1.5 s after permission | `Application.onCreate` no longer opens Room, WorkManager or the receipt asset; the service adds one view and the first config arrives from DataStore. | Device test D1 |
| Network | every call has a 10 s timeout | `LicenseApi` uses OkHttp with `callTimeout(10s)` and typed errors. | Unit/inspection |

## Performance pass (2026-12-15)

Every hot path that was measurable without a device was tightened:

| Hot path | Before | After |
|---|---|---|
| Bubble / panel drag, every `ACTION_MOVE` | `screen()` allocated `DisplayMetrics` + `Point` and looked up the display again (3 calls per move through `clamp`/`orient`) | Display size cached in `onCreate`/`onConfigurationChanged`; **zero allocation per move** |
| Training mini-game, running | Frame loop wrote `remainingMs` every frame → whole screen recomposed 60×/s, plus `reactions.toList()` per recomposition | Countdown state written once per visible second; the smooth 3 dp bar uses `drawBehind` (draw-phase invalidation only); score is `remember`ed |
| Cold start (app) | `Application.onCreate` built Room + OkHttp + read `receipt_public.pem`, and initialised WorkManager on the main thread | Room, repositories, receipt key and API are lazy; the 12 h worker is scheduled on `Dispatchers.IO`; the first frame only needs DataStore |
| Cold start (overlay) | The Room preset-name flow started with the bubble | Starts with the first panel open |
| Haptics | `getSystemService` + a new `VibrationEffect` on every tap | `Vibrator` and both effects cached per process |
| Cold start (UI) | The activation screen flashed and then navigated to Home, because the start destination was chosen before the stored license was read | One blank frame, then the correct start destination (`LicenseRepository.ready`) |
| Overlay first config | "License not loaded yet" was indistinguishable from "revoked", so the service could stop itself on a cold start | `OverlaySettingsBridge` emits nothing until the snapshot is read (`overlayConfigFor`, unit-tested) |
| Gradle configuration | ~5 min of configuration on every invocation | Configuration cache stored and reused (`org.gradle.configuration-cache=true`) |

Overlay geometry is still clamped with the pure functions in `domain/OverlayMath.kt` (unit-tested), so caching the
display size does not change any clamping rule.

## Gate output (2026-12-15)

```
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:lintDebug
BUILD SUCCESSFUL in 7m 50s
GATE_EXIT=0

DomainRulesTest:     tests="15" failures="0" errors="0"
OverlayBridgeTest:   tests="6"  failures="0" errors="0"
lint-results-debug.txt: 0 errors, 78 warnings
```

Release build (R8 + resource shrinking):

```
> Task :app:minifyReleaseWithR8
> Task :app:assembleRelease
BUILD SUCCESSFUL in 4m 48s
RELEASE_EXIT=0
app-release-unsigned.apk  1.80 MB
app-debug.apk            18.68 MB   (debug is not the shipping artifact)
```

Repeat run of the same gate, with the stored configuration:

```
> Task :app:lintDebug
BUILD SUCCESSFUL in 11s
57 actionable tasks: 1 executed, 56 up-to-date
Configuration cache entry reused.
REUSE_EXIT=0
```

## Notes

- The crosshair window is removed (not hidden) when the crosshair is off, so there is no invisible overlay left behind.
- The 12 h re-validation runs from a `WorkManager` job and on app resume; it is not a foreground timer.
- Room queries are `Flow`s; no polling.
- Wall-clock timings above come from a slow Windows CI-style machine (Gradle configuration alone used to take
  minutes); the numbers to watch are the budgets and the APK size, not the build durations.

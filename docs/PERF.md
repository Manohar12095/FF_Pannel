# PERFORMANCE NOTES

Budgets from `AGENTS.md`; verified where the harness allows, otherwise marked for the device pass.

| Budget | Target | How it is met | Status |
|---|---|---|---|
| Idle bubble-only state | no timers, no frame callbacks, no polling | The bubble is one `View` with a touch listener. The service only collects two cold flows (settings, license). Auto-collapse is a single `delay` job that exists only while the panel is open. | Code review; device test D13/D14 |
| Panel open drag | 60 fps on a mid-range phone | Dragging/resizing updates only `WindowManager.LayoutParams` from `MotionEvent`; no recomposition, no Compose state write, no allocation per move. | Device test D5/D10 |
| Release APK | ≤ 15 MB with R8 | R8 + resource shrinking; `assembleRelease` produced `app-release-unsigned.apk` = **1.78 MB** (debug APK 18.68 MB is not the shipping artifact). | ✅ measured 2026-12-15 |
| Cold start → bubble | ≤ 1.5 s after permission | Application starts DataStore + Room lazily; the service adds one view; no network before the first bubble frame. | Device test D1 |
| Network | every call has a 10 s timeout | `LicenseApi` uses OkHttp with `callTimeout(10s)` and typed errors. | Unit/inspection |

## Gate output (2026-12-15)

```
> Task :app:assembleDebug
> Task :app:testDebugUnitTest
> Task :app:lintDebug
BUILD SUCCESSFUL in 14m 9s
BUILD_EXIT=0

DomainRulesTest: tests="15" skipped="0" failures="0" errors="0"
lint-results-debug.txt: 0 errors, 79 warnings
```

Release build (R8 + resource shrinking):

```
> Task :app:minifyReleaseWithR8
> Task :app:assembleRelease
BUILD SUCCESSFUL in 7m 22s
RELEASE_EXIT=0
app-release-unsigned.apk  1.78 MB
```

## Notes

- The crosshair window is removed (not hidden) when the crosshair is off, so there is no invisible overlay left behind.
- The 12 h re-validation runs from a `WorkManager` job and on app resume; it is not a foreground timer.
- Room queries are `Flow`s; no polling. The panel loads preset names through the same flow.
- Wall-clock timings above come from a slow Windows CI-style machine (Gradle daemon start alone takes minutes); the
  numbers to watch are the budgets, not the build durations.

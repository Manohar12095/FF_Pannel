# PROMPTS FOR OPENCODE

Paste one prompt at a time, in order. Start each phase in a fresh session (`/new`). Prompt 0 in **Plan** mode; the rest in **Build** mode.
Replace nothing — they are written to work as-is.

---

## Prompt 0 — Orient (Plan mode, attach docs/reference/reference.png)

```
You are building DRIP CLIENT V1.7, an Android floating gaming companion plus a Node license backend.
Read AGENTS.md, docs/GUARDRAILS.md, docs/PRODUCT_SPEC.md, docs/ARCHITECTURE.md, docs/DESIGN_SYSTEM.md, docs/BACKEND_API.md and docs/BUILD_PLAN.md.
Load the skill "drip-client-builder".
Look at the attached reference screenshot (also at docs/reference/reference.png) and write docs/REFERENCE_NOTES.md: layout, density, control types, spacing, what to copy.
Do not write app code yet. Then reply with:
1) a 10-bullet plan for Phase 0 and Phase 1,
2) any conflicts or gaps you found between the docs (max 5),
3) anything you need from me (SDK paths, fonts, etc.).
```

## Prompt 1 — Phase 0 + 1: bootstrap, foundation, design system

```
Execute Phase 0 and Phase 1 from docs/BUILD_PLAN.md.
- Verify the existing Android project in android/ builds. Create backend/ skeleton (strict TypeScript, vitest, health route).
- Merge starter/android/app/src/main/AndroidManifest.snippet.xml into the template manifest (do not replace the template file). Set android:allowBackup="false".
- Copy starter/android/.../ui/theme/* into the app, add the dependencies listed in the plan, download Orbitron and Rajdhani into res/font (fallback to system fonts if offline, log in docs/DECISIONS.md).
- Build DripComponents (Switch, Checkbox, Slider, NeonButton, SectionHeader, Chip, StatusBadge) exactly per docs/DESIGN_SYSTEM.md and a debug-only gallery screen.
- Implement SettingsRepository, AppContainer, navigation shell, permissions onboarding and Help screen.
Work in small slices, compile after each. Finish by running the gate and pasting the real output, then commit "phase-1: foundation".
```

## Prompt 2 — Phase 2: overlay engine

```
Execute Phase 2 from docs/BUILD_PLAN.md. Read docs/ARCHITECTURE.md section 4 and the skill's overlay pitfalls first.
Move starter/android/.../overlay/* and ui/panel/PanelHost.kt into the app, fix them until they compile, then complete: OverlayPermission, start/stop from the home screen,
OverlaySettingsBridge, maximize/restore, rotation handling, notification actions, and OverlayMath.kt (pure functions) with unit tests.
Do not use Compose drag gestures to move the window; keep the PanelRoot raw-coordinate approach. The panel must never open a keyboard.
Run the gate. Then give me a "Needs device test" list mapped to D1–D14 in the plan, and the exact adb commands to install and read logs. Commit "phase-2: overlay engine".
```

## Prompt 3 — Phase 3: Aim Settings + Visual Settings

```
Execute Phase 3 from docs/BUILD_PLAN.md following docs/PRODUCT_SPEC.md sections 4, 5.1–5.6 exactly (labels, defaults, ranges).
Build: Room entities/DAOs/seeds, presets (list/detail/edit/export/import), aim-training mini-game with ScoreCalculator, headshot guide (assets JSON with original text, 8 lessons),
HUD settings, crosshair (config, CrosshairView window via the service, preview, color picker, one-time disclosure dialog), display customization,
and wire the panel sections to real settings and to app routes via EXTRA_ROUTE. Respect docs/GUARDRAILS.md.
Run the gate, list "Needs device test" D15–D20, commit "phase-3: aim + visual".
```

## Prompt 4 — Phase 4: Player Tools

```
Execute Phase 4 from docs/BUILD_PLAN.md following PRODUCT_SPEC 5.7–5.10: profile and UID (local only), match logbook with StatsCalculator and CSV export,
training progress with ProgressCalculator, local account-safety checklist, home dashboard. Add the unit tests named in the plan (include midnight and time-zone edge cases).
Run the gate and commit "phase-4: player tools".
```

## Prompt 5 — Phase 5: backend

```
Execute Phase 5 from docs/BUILD_PLAN.md. Implement docs/BACKEND_API.md completely: schema from starter/backend/schema.sql, key generation/hashing, public license API with receipts,
admin API with cookie sessions, admin dashboard in backend/admin-ui (no build step, no external CDN), audit log, rate limits, helmet/CSP, scripts, and every test in section 7.
Also write backend/scripts/smoke.sh and a "Deploy" section in backend/README.md. No default credentials; admin:create must prompt.
Run npm run typecheck && npm test && npm run build and the smoke script; paste the real output. Commit "phase-5: backend".
```

## Prompt 6 — Phase 6: license client and gating

```
Execute Phase 6 from docs/BUILD_PLAN.md. Implement SecureStore (Android Keystore AES-GCM, no security-crypto), LicenseApi, LicenseRepository state machine, ReceiptVerifier
(ES256 DER with an embedded public key; generate a fixture with the backend and unit test valid/tampered/wrong-device), LicenseWorker (12 h), activation + license screens,
overlay shutdown when blocked, 72 h offline grace, debug vs release API base URL with debug-only cleartext config. Never log keys.
Run the gate and commit "phase-6: license client". List "Needs device test" D21–D23.
```

## Prompt 7 — Phase 7: hardening and release

```
Execute Phase 7 from docs/BUILD_PLAN.md. Measure against docs/ARCHITECTURE.md section 8 and write the numbers to docs/PERF.md. Fix: accessibility labels and touch targets,
process-death and rotation state, strings extraction, R8/ProGuard rules, lint errors, dead code, TODOs. Build the release variant and smoke-test it.
Update README.md with real build/run/deploy instructions. Run all gates and commit "phase-7: hardening".
```

---

## R — Repair (paste real error output)

```
The build/test failed. Here is the exact output:
<paste>
Find the root cause (do not just silence the error), fix it with the smallest change, re-run the failing command and then the full gate. Show the output. If the fix needs a new dependency or version change, explain why in one line in docs/DECISIONS.md.
```

## D — Device bug (use the template in BUILD_PLAN.md)

```
Device bug report from a real phone:
<paste template>
Load the skill "drip-client-builder", read docs/ARCHITECTURE.md section 4 and 9. Explain the likely cause in ≤5 lines, fix it, add a unit test if the logic is pure,
re-run the gate, and tell me exactly what to retest.
```

## G — Guardrail reset (use if the model drifts)

```
Stop. Re-read docs/GUARDRAILS.md and docs/PRODUCT_SPEC.md. List anything you added or changed that is not in the spec, revert it, and continue with only the current phase.
```

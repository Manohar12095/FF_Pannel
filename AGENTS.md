# AGENTS.md — DRIP CLIENT V1.7

Floating gaming companion for Android (Kotlin + Jetpack Compose) with a Node.js + SQLite license backend.
Black + neon purple UI. A draggable purple bubble opens a resizable panel above other apps.
It is a standalone companion. **It never interacts with the Free Fire process.** See `docs/GUARDRAILS.md` (always apply).

## Repo layout

```
android/     Android Studio project (package com.dripclient.app, minSdk 26)
backend/     Node 20+ / TypeScript / Express / better-sqlite3 + static admin dashboard (backend/admin-ui)
docs/        PRODUCT_SPEC, ARCHITECTURE, DESIGN_SYSTEM, BACKEND_API, BUILD_PLAN, PROMPTS, GUARDRAILS
starter/     Reference code to move into android/ and backend/ (delete starter/ when empty)
```

## Read on demand (do not read everything every time)

| Task | Read |
|---|---|
| Any task | `docs/GUARDRAILS.md`, the current phase in `docs/BUILD_PLAN.md` |
| Features, labels, defaults, ranges | `docs/PRODUCT_SPEC.md` |
| Overlay, service, data layer, license client, performance | `docs/ARCHITECTURE.md` |
| Colors, fonts, components, animation | `docs/DESIGN_SYSTEM.md` |
| Backend, schema, endpoints, admin UI | `docs/BACKEND_API.md` |
| Overlay work | skill `drip-client-builder` (pitfalls list) |

## Commands

```bash
# Android — run from android/
./gradlew :app:assembleDebug        # build
./gradlew :app:lintDebug            # lint
./gradlew :app:testDebugUnitTest    # unit tests
./gradlew :app:assembleRelease      # R8 + shrink check (Phase 6)
# Backend — run from backend/
npm run dev | typecheck | test | build | admin:create
```

**Gate = build + lint + unit tests (Android) and typecheck + tests + build (backend). All must pass before you say a
phase or task is done. Paste the real command output. Never claim success from reading code.**

## Working agreement

1. Plan in ≤10 bullets, then implement the smallest vertical slice that compiles. Compile after each slice.
2. Implement only what `docs/PRODUCT_SPEC.md` says. No extra features, no renamed labels. Ambiguous product
   decision → ask one question; ambiguous technical detail → decide, note it in `docs/DECISIONS.md` (one line).
3. Overlay behaviour can only be verified on a real device. Finish with a **"Needs device test"** list; do not claim
   overlay behaviour works until the human confirms.
4. Never add a dependency without a one-line reason in `docs/DECISIONS.md`. Prefer AndroidX / Kotlin stdlib.
   No Hilt, no kapt (use KSP for Room), no deprecated `androidx.security:security-crypto`.
5. Commit after every green gate: `phase-N: short description`.
6. If a request conflicts with GUARDRAILS, stop, name the rule, propose a compliant alternative. Do not partially build it.

## Code standards

- Kotlin: no `!!` outside tests, no `GlobalScope`, structured coroutines, `Dispatchers.Main.immediate` for UI,
  IO work off main. Log tag for overlay code: `DripOverlay`.
- Compose: stateless composables + hoisted state, stable params, no work in composition, `collectAsStateWithLifecycle`
  in Activity UI. Strings in `strings.xml`. Colors only from `DripColors`. Touch targets ≥ 40dp in overlay, ≥ 48dp in app.
- Every screen has loading, empty and error states. Every network call has a timeout (10 s) and typed errors.
- Backend: validate all input (zod), parameterized SQL only, UTC epoch seconds, never log keys/passwords/tokens.
- Tests: pure logic (stats, presets, key format, license rules, geometry clamping) must have unit tests.

## Performance budgets (verify in Phase 6)

Idle bubble-only state: no timers, no frame callbacks, no polling. Panel open: smooth 60 fps drag on a mid-range phone.
Release APK ≤ 15 MB with R8. Cold start to bubble visible ≤ 1.5 s after permission is granted.

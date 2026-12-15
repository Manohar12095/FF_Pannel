---
name: drip-client-builder
description: Build and extend the DRIP CLIENT V1.7 Android floating companion (overlay bubble and resizable panel, Compose UI, DataStore and Room, license-key client) and its Node/SQLite license backend with admin dashboard. Use this skill whenever a task touches the floating icon, overlay service, WindowManager, panel drag or resize, crosshair overlay, sensitivity presets, aim training, player stats, license keys, the admin dashboard, or the name DRIP CLIENT, even if the request does not name the project. Provides the build runbook, the overlay pitfalls list, and the verification gates.
---

# DRIP CLIENT builder runbook

## 1. Orient (always, keep it short)

1. Read `AGENTS.md` and `docs/GUARDRAILS.md`.
2. Find the current phase in `docs/BUILD_PLAN.md` and read its Definition of Done.
3. Open only the doc for the task:
   - features, labels, defaults, ranges → `docs/PRODUCT_SPEC.md`
   - overlay, data, license client, performance, OEM → `docs/ARCHITECTURE.md`
   - look and motion → `docs/DESIGN_SYSTEM.md`
   - backend → `docs/BACKEND_API.md`

## 2. Work loop

plan (≤10 bullets) → smallest vertical slice → compile → fix → unit test pure logic → gate → commit.
Gate commands are in `AGENTS.md`. Show real output. Never say "done" from code reading alone.

## 3. Overlay pitfalls (read before touching `overlay/`)

1. Compose inside a Service needs `ViewTreeLifecycleOwner`, `ViewTreeSavedStateRegistryOwner`, `ViewTreeViewModelStoreOwner` on the **window root view**. Use `OverlayLifecycleOwner`.
2. Overlay windows are `FLAG_NOT_FOCUSABLE`. Never put a text field in the panel; the keyboard will not work and steals focus from the game. Text entry lives in `MainActivity`.
3. `isAttachedToWindow` is false right after `addView`. Do not guard `updateViewLayout`/`removeView` with it. Wrap in `try/catch (IllegalArgumentException)`.
4. Move/resize the window from **raw** coordinates (`rawX/rawY`) and report totals from gesture start. Compose drag deltas jitter because the window moves under the finger.
5. Untouchable overlays (crosshair) must set `lp.alpha ≤ 0.8` — Android 12+ blocks touches passing through more opaque overlays. Keep that window as small as possible.
6. Clamp position and size to the real display after every rotation. Geometry is stored per orientation.
7. Foreground service on Android 14+ needs `foregroundServiceType="specialUse"` plus the permission and the subtype property. Start it only from a visible Activity. `START_NOT_STICKY`.
8. Removing the panel on minimize disposes the composition; keep it that way so idle cost is zero.
9. Start `MainActivity` from the overlay only on a user tap while an overlay window is visible.
10. Vendor-specific settings intents must be in `try/catch` with a fallback to app details.
11. Do not use `androidx.security:security-crypto` (deprecated); use `SecureStore` on Android Keystore.
12. Never write to DataStore/Room on every touch move; save on gesture end.

## 4. Backend pitfalls

- Never log or store plaintext keys; store `HMAC-SHA256(pepper, key)` + prefix. Show the full key only once, at creation.
- Activation must be one `BEGIN IMMEDIATE` transaction (device-limit race). Test it with two concurrent calls.
- Time is UTC epoch seconds from an injectable `Clock`. Test expiry exactly at the boundary.
- Generic errors for bad keys and bad logins (no enumeration). Rate-limit. zod on every input. Parameterized SQL only.
- Receipt: ES256, DER signature (Node default), verified on the device with `java.security.Signature`.

## 5. When you cannot verify something

Overlay behaviour (touch, rotation, OEM quirks, performance) needs a real phone. End the task with a **Needs device test** list mapped to the checklist IDs (D1–D23) in `docs/BUILD_PLAN.md`, and wait for the human's result. Treat their logcat as ground truth.

## 6. Stop conditions

Stop and report instead of improvising if: a request conflicts with `docs/GUARDRAILS.md`; the spec is ambiguous about a product behaviour; a fix needs a dependency or SDK change not in the plan (note it in `docs/DECISIONS.md` first); the gate fails twice for the same root cause (explain what you tried).

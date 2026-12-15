# PRODUCT SPEC — DRIP CLIENT V1.7

Reference layout: `docs/reference/reference.png` (compact panel). If it conflicts with this file about **what a feature does**,
this file wins; if it conflicts about **how it looks**, the screenshot wins. Write observations to `docs/REFERENCE_NOTES.md`.

## 1. Product model

Two surfaces share one app:

| Surface | What it is | Rules |
|---|---|---|
| **Overlay** (OverlayService) | Bubble + compact panel above other apps; optional crosshair window | Quick controls only. **Never opens the keyboard.** Anything needing text entry or a full screen opens `MainActivity` at a route. |
| **App** (MainActivity) | Full-screen Compose app: activation, home, every feature screen, settings | Portrait and landscape. Edge-to-edge. |

Overlay → app: explicit intent to `MainActivity` with extra `route` (no browsable deep links).

## 2. Floating icon (bubble)

| ID | Requirement |
|---|---|
| FI-1 | Circular, neon-purple, default 56dp (40–72), shows "D" glyph with soft glow ring. |
| FI-2 | Smooth drag with touch slop (tap vs drag). Snap to nearest horizontal edge on release when "Snap to edge" is on (160 ms decelerate). |
| FI-3 | Tap toggles the panel (open ↔ minimize). |
| FI-4 | Opacity 30–100 % (default 100), changed live from Display Customization. |
| FI-5 | Position remembered separately for portrait and landscape; re-clamped after rotation and on next start. |
| FI-6 | Visible above other apps when overlay permission is granted. Persistent low-priority notification with **Panel** and **Stop** actions. |
| FI-7 | Never intercepts touches outside its own bounds. |

## 3. Panel window

| ID | Requirement |
|---|---|
| PW-1 | Header "DRIP CLIENT V1.7" + three buttons: minimize (hide panel, keep bubble), maximize/restore (92 % of screen, centered), close (stop overlay entirely). |
| PW-2 | Drag by the header (left of the buttons). Resize by bottom-right handle. Size clamps: min 260×220 dp, max 92 % of screen. |
| PW-3 | Default size: portrait 300×420 dp, landscape 380×260 dp. Size and position remembered per orientation. |
| PW-4 | Open/close animation: fade + scale 0.92→1, 160 ms; close 140 ms, then the window is removed. |
| PW-5 | Black background, 1 dp neon-purple border, 14 dp corners, panel opacity 50–100 % (default 96). |
| PW-6 | Sections are collapsible accordions (one open at a time on small heights); scrollable content; no clipped controls at min size. |
| PW-7 | Works in portrait, landscape, small (≈ 5") phones and tablets; survives rotation with state intact. |
| PW-8 | Optional auto-collapse after 10/20/30 s of no interaction (default off). |

## 4. Panel content (quick controls) ↔ app routes

### AIM SETTINGS

| Item | In panel | Opens in app (route) | What it really does |
|---|---|---|---|
| Enable Functions | Switch (default ON) | — | Master switch for DRIP CLIENT's own overlay helpers (crosshair window, auto-collapse). Off = helpers hidden. Does nothing to the game. |
| Sensitivity Presets | Chips with the selected preset | `presets` | Library of **reference profiles**. See §5.1. |
| Aim Training | START button | `training` | In-app flick/reaction mini-game. See §5.2. |
| Headshot Practice Guide | OPEN button | `guide` | In-app lessons + drills. See §5.3. |
| Custom HUD Settings | Size preset chips, Snap, Haptics, Auto-collapse | `hud` | Behaviour of DRIP CLIENT's own bubble/panel. See §5.4. |

### VISUAL SETTINGS

| Item | In panel | Opens in app | Behaviour |
|---|---|---|---|
| Custom Crosshair | Switch (default OFF) + style chips | `crosshair` | Draws a crosshair in its own overlay window. See §5.5. |
| Crosshair Color | 8 swatches + CUSTOM | `crosshair` | Preset swatches; custom = hue/saturation/brightness sliders + hex field (hex field only in app). |
| Crosshair Size | Slider 8–96 dp | — | Live. |
| Display Customization | Panel opacity, bubble opacity sliders; accent chips | `display` | See §5.6. |

### PLAYER TOOLS

| Item | In panel | Opens in app | Behaviour |
|---|---|---|---|
| Player Profile | Nickname + play-style summary, EDIT | `profile` | §5.7 |
| Free Fire UID | Masked UID + copy button | `profile` | §5.7 |
| Match Statistics | K/D, win %, matches summary | `matches` | §5.8 |
| Training Progress | Streak + level bar | `progress` | §5.9 |
| Account Safety Status | Badge (GOOD / REVIEW) | `safety` | §5.10 |

Other app routes: `home`, `activation`, `settings` (permissions, battery help, about, license status, "Sign out this device").

## 5. Feature definitions

### 5.1 Sensitivity Presets
- Free Fire sensitivity sliders are 0–100. Fields: **General, Red Dot, 2x Scope, 4x Scope, AWM Scope, Free Look**
  (verify names in the current game; field names are data-driven from one constant list).
- Built-in starter profiles (read-only, labelled "Starter profile"): 

| Name | General | Red Dot | 2x | 4x | AWM | Free Look |
|---|---|---|---|---|---|---|
| Balanced | 60 | 55 | 50 | 45 | 40 | 50 |
| Precision | 45 | 40 | 38 | 34 | 30 | 40 |
| Fast Flick | 78 | 72 | 66 | 60 | 52 | 60 |
| Scope Focus | 55 | 50 | 56 | 52 | 48 | 45 |

- Users can duplicate a built-in, create, rename, edit with sliders (0–100), delete custom presets, and **mark one active**.
- Detail screen shows a "copy into Free Fire manually" checklist: each field with its value and a tick box (state kept per session).
- Export/Import: share a preset as JSON text (Android share sheet) / paste to import (validate, clamp 0–100, max 50 presets).
- Helper text (required): "Reference values. Enter them yourself in Free Fire → Settings → Sensitivity. Results vary by device."
- AC: preset math/validation covered by unit tests; invalid JSON never crashes.

### 5.2 Aim Training (in-app mini-game)
- 60-second session on a dark play area. Round targets (purple, neon ring) appear one at a time at random positions inside the area (margin = radius + 8 dp).
- Difficulty: Easy (radius 36 dp, lifetime 1.4 s), Normal (28 dp, 1.0 s), Hard (20 dp, 0.7 s). A target that expires counts as a miss.
- Tap inside = hit (haptic if enabled), tap outside = miss. Reaction time = spawn → hit.
- Results: score, accuracy %, hits, misses, average and best reaction (ms). Saved as `TrainingSession`. Personal best highlighted.
- Pause on app background; session discarded if the app is closed. Works in landscape and portrait.
- Score = `hits*100 + max(0, 600 - reactionMs)/6` summed per hit, minus `misses*20`, floor 0 (put in `ScoreCalculator`, unit-tested).

### 5.3 Headshot Practice Guide
- Content from `assets/guide/headshot_guide.json`, **original text** (no copied guide content): 8 lessons — crosshair placement,
  sensitivity basics, tap vs burst, recoil control, movement and strafing, peeking and cover, 5-minute warm-up routine, common mistakes.
- Each lesson: title, summary (≤ 280 chars), 3–5 steps, a drill with a checklist, estimated minutes.
- Marking a lesson complete adds to Training Progress. Works offline.

### 5.4 Custom HUD Settings (DRIP CLIENT's own HUD)
Panel size preset (Compact 260×300 / Standard 300×420 / Large 360×520 portrait; landscape scaled), Snap to edge (on),
Haptics (on), Auto-collapse (Off/10/20/30 s), Bubble size (40–72 dp), Remember position (on).

### 5.5 Custom Crosshair
- Styles: DOT, CROSS, CROSS_GAP, CIRCLE, T_SHAPE. Parameters and ranges:

| Param | Default | Range |
|---|---|---|
| size | 32 dp | 8–96 |
| thickness | 2 dp | 1–6 |
| gap (CROSS_GAP) | 4 dp | 0–20 |
| opacity | 0.8 | 0.2–0.8 (**hard cap 0.8**) |
| offset X/Y | 0 | −40…40 dp |
| outline | on | on/off |
| color | #B026FF | any ARGB |

- Rendered in its own untouchable, unfocusable overlay window centered on screen + offset. Live preview in the panel and in the app.
- Only visible while overlay is running **and** Enable Functions is ON **and** crosshair is ON.
- First enable → disclosure dialog (see GUARDRAILS). Remember acknowledgment.
- AC: window is `FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE`, alpha ≤ 0.8, removed when any condition above turns false.

### 5.6 Display Customization
Accent color (Neon Purple default, Violet, Magenta, Ultramarine, Mint), panel opacity, bubble opacity, font scale 0.85–1.3,
Reduce motion (disables glow pulses and shortens animations to 0 ms). Applied live to panel and app.

### 5.7 Player Profile + Free Fire UID
- Nickname 1–20 chars, region (India, Southeast Asia, Brazil, Latin America, Middle East, Europe, North America, Other),
  play style (Rusher, Sniper, Support, Balanced), avatar = initials on accent circle.
- UID: digits only, 6–12 chars, "Hide UID" toggle, copy to clipboard. Stored locally. **Never sent to the backend. No lookup.**
- Text input only in the app. Panel shows read-only summary + copy.

### 5.8 Match Statistics (manual logbook)
- Add/edit/delete match: date-time, mode (BR Ranked, BR Casual, Clash Squad, Lone Wolf, Other), kills 0–99, headshots 0–kills (optional),
  damage 0–99999 (optional), placement 1–50 (BR) or result Win/Loss (CS), notes ≤ 200.
- Aggregates (domain class `StatsCalculator`, unit-tested): matches, wins (BR placement 1 or CS win), win rate,
  deaths = matches − wins, **K/D = kills / max(1, deaths)**, avg kills, avg damage, headshot rate = headshots / max(1, kills) (only matches with headshots logged),
  last-20 trend sparkline (Canvas). Filter by mode and by 7/30/all days. Export CSV via share sheet.

### 5.9 Training Progress
Streak (consecutive local days with ≥ 1 training session or completed lesson), best reaction, sessions this week,
weekly goal (minutes, default 60), 7-day bar chart, XP and level. XP = `score/10` per session + 25 per completed lesson;
level = `floor(xp / 200) + 1`. All derived from local data (`ProgressCalculator`, unit-tested including day boundaries and time zones).

### 5.10 Account Safety Status (local checklist)
Auto checks: overlay permission granted, device screen lock enabled (`KeyguardManager.isDeviceSecure`), license active, app up to date
(server `minSupportedVersionCode`). Manual ticks (stored locally): official Free Fire install only, two-step/linked login set in-game,
no password/OTP shared, no third-party hack/mod tools installed. Badge: GOOD (≥ 75 %) / REVIEW. Footer text:
"Local checklist. This is not an official account status or ban check."

## 6. License activation (separate from admin)

- App start: if no valid license → `activation` screen (key field, paste button, "Activate").
- Format `DRIP-XXXX-XXXX-XXXX-XXXX` (Crockford base32; input normalizes case, spaces, O→0, I/L→1).
- After activation: show status, expiry, user label, device count in `settings`. Re-validate on app start (if > 12 h since last) and via a
  12-hourly WorkManager job. Offline grace: 72 h from last successful validation, then locked to the activation screen.
- Locked/expired/disabled → overlay stops, panel closes, app shows the reason. See `docs/BACKEND_API.md`.
- **Admin**: separate web dashboard (`/admin`), never inside the app. Features in BACKEND_API.md §5.

## 7. Permissions flow (onboarding)

1. Explain why overlay permission is needed → open `ACTION_MANAGE_OVERLAY_PERMISSION` → on return re-check in `onResume`.
2. Android 13+: ask `POST_NOTIFICATIONS` (service still works if denied; explain).
3. "Having trouble?" help screen: battery optimization settings, app-info page, per-brand tips (text only, no vendor intents without try/catch).

## 8. Out of scope (do not build)

iOS, Play-Store listing assets, payments, in-app purchases, Free Fire account lookup, cloud sync of user data, social features,
anything in GUARDRAILS.

## 9. Global acceptance criteria

- No crash on rotation, permission revoke while running, service kill, low memory, airplane mode.
- Every user-visible string in `strings.xml`. TalkBack labels on all controls.
- Back navigation and process death restore state (use `rememberSaveable`/ViewModel + saved geometry).

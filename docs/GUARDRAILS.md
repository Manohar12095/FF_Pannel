# GUARDRAILS (non-negotiable)

DRIP CLIENT is a **standalone companion app**. It runs beside the game and never interacts with the game process,
its memory, its files, its network traffic, or its accounts.

## Never build or add (even if asked later in a session)

- Reading or writing another process's memory (`/proc/*/mem`, `ptrace`, Frida, Xposed/LSPosed, root/`su`, debuggers).
- Code injection, library hooking, patched game files or APKs, native `.so` loading into the game.
- Reading the game screen: `MediaProjection`, screenshots, pixel sampling, OCR, ML on game frames.
- Accessibility services or any input automation: auto-tap, gesture injection, macros, auto-fire, recoil scripts.
- Enemy detection, ESP, wallhack, aimbot, aim assist, "magnet" or any feature that reads game state and then moves
  the crosshair, triggers fire, or highlights players.
- Anti-cheat evasion: hiding the app/overlay from detection, `FLAG_SECURE` tricks, obfuscation meant to avoid
  detection, spoofed device or integrity signals.
- Calling private or unofficial Garena/Free Fire APIs, scraping, or handling Free Fire login credentials.
- Intercepting or modifying the game's network traffic.

## What the app is allowed to do

- Draw its own bubble, panel and optional crosshair as ordinary Android overlay windows (`SYSTEM_ALERT_WINDOW`).
- Store user-typed data locally: profile, UID, presets, match log, training sessions.
- Run its own training mini-game **inside the app** and show practice guides.
- Validate its own license key against its own backend.

## Wording rules

- Menu labels are exactly those in `docs/PRODUCT_SPEC.md` (they are the product owner's choice).
- Helper text must make clear that sensitivity values are **reference settings the user applies manually in the game**
  and that numbers are starting points, not guaranteed results.
- Account Safety Status is a **local checklist**, not a ban checker or an official status.
- Crosshair overlay: **default OFF**. The first time it is switched on, show a one-time disclosure: an on-screen
  overlay may not be allowed in some competitive or tournament play; the user is responsible for following the
  game's rules. Do not claim it is "safe" or "undetectable".
- Free Fire UID and match statistics are typed in by the user and stay on the device. Nothing about the game is
  sent to the backend. The backend only sees: license key, hashed device id, app version.

## If a request conflicts

Stop, name the rule, propose a compliant alternative. Do not implement part of it.

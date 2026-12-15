# DESIGN SYSTEM — black + neon purple

Match `docs/reference/reference.png` for density and layout. Tokens below are defaults; the screenshot wins on proportions.

## Colors (`DripColors`, never hard-code elsewhere)

| Token | Hex | Use |
|---|---|---|
| Black | `#000000` | Panel and app background |
| Surface | `#0B0A12` | Cards, rows |
| SurfaceRaised | `#14101F` | Inputs, inactive tracks |
| Border | `#2A1A4A` | Hairlines, inactive outlines |
| NeonPurple | `#B026FF` | Primary accent, active controls, header text |
| NeonPurpleDim | `#7A1FD1` | Pressed states, gradients |
| NeonGlow | `#B026FF` @ 40 % | Glow rings, focus |
| TextPrimary | `#F2EAFF` | Body text |
| TextDim | `#9C8FB8` | Secondary text |
| Success / Warning / Danger | `#3DFFA2` / `#FFC857` / `#FF3B6B` | Status only |

Accent alternates (Display Customization): Violet `#8A5CFF`, Magenta `#FF2DD1`, Ultramarine `#4D6BFF`, Mint `#2DFFB4`.
Contrast: TextPrimary on Black ≥ 12:1; TextDim on Surface ≥ 4.5:1.

## Typography

- Display / headers / buttons: **Orbitron** (Bold). Body / labels / numbers: **Rajdhani** (Medium/SemiBold). Both SIL OFL.
- Download from Google Fonts into `res/font/` as lowercase snake_case (`orbitron_bold.ttf`, `rajdhani_medium.ttf`, `rajdhani_semibold.ttf`).
  Subset to Latin if size matters. If a download is impossible, keep `FontFamily.SansSerif` and note it in `docs/DECISIONS.md` — the build must stay green.
- Overlay sizes: header 14 sp Orbitron Bold, section titles 12 sp Orbitron Bold letter-spacing 1 sp, row labels 13 sp Rajdhani SemiBold, helper 11 sp Rajdhani Medium.
- App sizes: title 22 sp, section 16 sp, body 14–16 sp. Respect the font-scale setting (0.85–1.3).

## Shape, spacing, elevation

Panel radius 14 dp; rows 10 dp; chips 8 dp; 4 dp spacing grid. Row height 40 dp (overlay), 52 dp (app). Panel padding 10 dp.
No Material elevation shadows; separation by 1 dp `Border` and glow only on: header underline, active switch, focused slider thumb, primary button.

## Components (build once in `ui/theme/DripComponents.kt`)

| Component | Spec |
|---|---|
| `DripSwitch` | 40×22 dp track, 18 dp thumb, 160 ms animation of thumb offset + track color (reference in `starter/.../DripComponents.kt`) |
| `DripCheckbox` | 20 dp rounded square, purple fill + animated check stroke, 120 ms |
| `DripSlider` | 4 dp track, `Border` inactive / `NeonPurple` active, 16 dp thumb with glow when pressed, value label right-aligned in Rajdhani |
| `NeonButton` | Filled purple (black text) and outlined variants; 40 dp high in overlay; pressed = `NeonPurpleDim` |
| `SectionHeader` | Orbitron caps, chevron rotates 180° (150 ms), 1 dp purple underline when expanded |
| `Chip` | Selectable, 28 dp high, selected = purple outline + 15 % purple fill |
| `StatusBadge` | GOOD (Success) / REVIEW (Warning) / BLOCKED (Danger), caps, 10 sp |

Slider and checkbox must be **fully custom drawn or heavily themed** — no default Material look. All controls expose semantics (role, state, label).

## Motion

| Moment | Animation |
|---|---|
| Panel open / close | Fade + scale 0.92→1 (160 ms) / reverse (140 ms) |
| Accordion | `animateContentSize` 180 ms, chevron rotation 150 ms |
| Switch | 160 ms |
| Bubble snap | 160 ms decelerate |
| Idle glow pulse | Optional 2.4 s alpha pulse on the bubble ring **only while panel is closed**; disabled by Reduce motion; no timers (use `ValueAnimator`, cancelled when hidden) |

## Layout rules

- Overlay panel is a single scrolling column of accordions. Row = label left, control right, min touch height 40 dp.
- At min size (260×220) show the header + one section; no horizontal scroll, no clipped controls.
- Landscape panel (380×260 default): two-column rows are allowed when width ≥ 360 dp.
- App: `BoxWithConstraints`; width ≥ 600 dp → two-pane (list + detail) for presets and matches.
- Always inset by `WindowInsets.safeDrawing` in the Activity.

# Phase 0 Audit Report — Orbital Command Console (v1.0.0 Baseline)

Generated prior to any asset modification. Baseline Gradle test suite: **BUILD SUCCESSFUL (45 tests / 0 failures)**.

## 1. Baseline Model Defects (`orbital_console.json`)

| Metric | v1.0.0 Baseline | v1.1.0 Target |
| :--- | :---: | :---: |
| Element count | **352** | `<= 230` (Phase 2), `<= 250` (Phase 5) |
| Coplanar Z-fighting pairs (`< 0.045 px`) | **92** | **0** |
| Thin micro-slivers (`< 0.25 px`) | **78** | **0** |
| Stretched faces (`> 2.0×` UV aspect) | **48** | **0** |
| Bounds out-of-range (`[-16, 32]`) | 0 | 0 |
| UV out-of-range (`[0, 16]`) | 0 | 0 |
| Missing / orphan PNGs | 0 / 0 | 0 / 0 |
| **Total Validation Issues** | **219** | **0** |

## 2. Locked Coordinate & Hitbox Constraints (`ConsoleHubLayout.java` & `HubRenderHelper.java`)

Model space mapping for `facing=north` (`16 px = 1.0 m`):
- `x_px = 8.0 - 16.0 * u`
- `y_px = 16.0 * y`
- `z_px = 8.0 + 16.0 * v`
- Local rotated wing rectangle `(lx0..lx1, ly0..ly1, y0..y1)` on wing `(centerU, centerV, yawDeg)`:
  `from = [ox - 16*lx1, 16*y0, oz + 16*ly0]`, `to = [ox - 16*lx0, 16*y1, oz + 16*ly1]`,
  `rotation = {"origin": [ox, 14.72, oz], "axis": "y", "angle": yawDeg}` where `ox = 8 - 16*centerU`, `oz = 8 + 16*centerV`.

| Anchor / Region | World `(u, v, y)` (m) | Model `[x, y, z]` (px) | Notes |
| :--- | :--- | :--- | :--- |
| Seated Player Eye | `(0, -1.98, 1.75)` | `(8.0, 28.0, -23.68)` | Keep legroom clear in front of `z < 1.5` |
| Lower Deck Surface (`DECK_Y`) | `y = 0.92` | `y = 14.72` | Exact height of Zone A/B/C control decks |
| Zone A — Left Desk (`+45°`) | `u=-1.05, v=-0.38`, `half=0.415×0.355` | `origin=[24.8, 14.72, 1.92]` | Plasma `lx∈[-0.35,-0.09]`, Dock `lx∈[-0.05,0.38]`, Comms `lx≈-0.38`, Rear rockers `ly∈[0.10,0.31]` |
| Zone B — Center Desk (`0°`) | `u=0.00, v=+0.08`, `half=0.50×0.38` | `x∈[0,16], z∈[3.2,15.36]` | Rear rockers `ly∈[0.14,0.33]`, Safety/Launch/Jog `ly∈[-0.16,0.09]`, Abort `ly∈[-0.34,-0.21]` |
| Zone C — Right Desk (`-45°`) | `u=+1.05, v=-0.38`, `half=0.415×0.355` | `origin=[-8.8, 14.72, 1.92]` | Keypad `lx∈[-0.38,-0.02]`, Gravitia Vault `lx∈[0.03,0.38]`, Alarm Visor `ly∈[0.27,0.312]` |
| Left Elbow Aux Gauges Pod (`+22.5°`) | `bu=-0.64, bv=-0.04, ly=+0.19, y=0.9725` | `origin=[18.24, 14.72, 7.36]`, top `y=15.56` | Java draws 3 live telemetry bars at `y=15.656` |
| Right Elbow Compass Pod (`-22.5°`) | `bu=+0.64, bv=-0.04, ly=+0.19, y=0.9725` | `origin=[-2.24, 14.72, 7.36]`, top `y=15.56` | Java draws rotating needle & radar sweep at `y=15.624` |
| Zone B Rear Sub-Screen | `v=0.395, y=0.92..0.98` | `z=14.32, y=14.72..15.68` | Java draws 8 EQ bars at `v=0.391` (`z=14.256`) |
| Twin Holographic Projector Towers | `u=±0.76, v=+0.44, top y=1.30` | `x=20.16 / -4.16, z=15.04, top y=20.80` | Java emits Fresnel rings at `y=1.315` + beam fans |
| Outer Wing Emitter Pods | `u=±1.18, v=+0.28, top y=1.125` | `x=26.88 / -10.88, z=12.48, top y=18.00` | Java emits Fresnel rings at `y=1.135` + wing fans |
| Quantum Reactor Chamber | `u=0, v=+0.36, y=0.20..0.68` | `x=8.0, z=13.76, y=3.20..10.88` | Front-open armored chamber around spinning 3D core |
| Side Cooling Vent Pods | `u=±0.68, v=+0.56, y=0.27..0.65` | `x=-2.88 / 18.88, z=16.96` | Java slides glowing louvers outward when cooling |
| Rear Spine Telemetry Screen | `u∈[-0.22,0.22], v≤0.680, y=0.31..0.81` | `x∈[4.48,11.52], z≤18.88, y=4.96..12.96` | Java renders live bars flush at `v=0.684` (`z=18.944`) |
| Upper 3-Wing Holographic HUD | Center `(0, 0.36, 1.75)` `1.68×1.24m`; Wings `(±1.23, 0.11, 1.73)` `0.86×1.22m` yaw `±28°` | Above `y ≈ 18.0 px` | Static towers must stay clear of HUD lower edges |

## 3. Complete 82-Texture Inventory

- **18 Java-referenced textures (filenames strictly locked in `HubRenderHelper.java`)**:
  `plasma`, `glass`, `armor`, `carbon`, `copper`, `hazard`, `dock_cradle`, `safety_plate`, `launch_housing`, `launch_cap`, `abort_bar`, `gravitia_vault`, `rocker_module`, `bulkhead`, `brushed_metal`, `desk_matte`, `jog_wheel`, `tower_pedestal`.
- **11 State-variant textures (`orbital_console_linked.json` & `orbital_console_armed.json`)**:
  `accent_armed`, `accent_linked`, `alarm_matrix_armed`, `flank_louver_armed`, `rear_radar_armed`, `rear_radar_linked`, `server_blade_armed`, `server_blade_linked`, `sub_screen_armed`, `top_armed`, `top_linked`.
- **19 Animated vertical-strip textures (`.mcmeta`, 4 frames each)**:
  `accent`, `accent_armed`, `accent_linked`, `coolant_manifold`, `flank_louver`, `flank_louver_armed`, `grav_coil`, `holo_lens`, `induction_coil`, `plasma`, `rear_radar`, `rear_radar_armed`, `rear_radar_linked`, `server_blade`, `server_blade_armed`, `server_blade_linked`, `sub_screen`, `sub_screen_armed`, `waveguide_tube`.
- **12 Primary `512×512` textures (Phase 3 / Gate B)**:
  `top`, `side`, `front`, `bottom`, `hull_center`, `hull_left`, `hull_right`, `desk_matte`, `carbon`, `brushed_metal`, `keel_plate`, `bulkhead`.

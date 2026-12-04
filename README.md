# Control Your Star

**Control Your Star** is a Minecraft **1.20.1 (Forge)** tactical command-station addon for **The Shooting Star** (`shooting_star_demo`). Place the **Orbital Command Console** in your base, dock a **Stellar Remote**, lock onto any coordinate or player through the live 2D/3D tactical map or fullscreen **SAT CAM**, tune beam parameters on the fly, and authorize orbital strikes from an interactive 3D physical command deck.

---

## Key Features

### 3D Curved C-Desk Orbital Command Console
- **Three-Wing Holographic HUD**:
  - **Left Wing (ARSENAL)**: Scrollable catalog of all installed official and addon Stellar Remote protocols with live cooldown & lock indicators.
  - **Center Hub**: Live 60 FPS 2D heightmap tactical map and 3D orbital feed with real-time weapon blast footprint preview, active Bulwark Ward radar, entity tracking, and clickable coordinate/zoom controls.
  - **Right Wing (TUNING & TARGETS)**: Range (`-` / `+` / exact numeric entry), Damage, Speed, Beam Width, Beam Color Picker (`#HEX` + presets), tactical policy toggles (`BREAK`, `ERASE`, `FILMS`, `CINEMA`, `SAFE FX`, `LOCK`, `CD`), and a scrollable Waypoint / Player Target Directory.
- **Interactive Physical 3D Launch Deck**:
  - Motorized sliding blast-gate **Remote Dock Bay** with rising cartridge elevator and clamping jaws.
  - Physical **Safety Interlock Lever**, **Hero Launch Switch** with transparent hinged cover, **Main Jog/Shuttle Wheel**, **Wide Emergency Abort Bar**, **Tactical Coordinate Keypad**, and the **SS-06 Gravitia Singularity Vault** (featuring a 3D miniature planet core with counter-rotating Dyson rings).
  - Live animated hardware: target-tracking **Orbital Compass**, 3-channel **Aux Telemetry Gauges**, skill-colored **Quantum Plasma Core**, rear switchboard rockers, and equalizer sub-screen.
  - Smooth cursor-steered camera presets (**`POV: HUB`**, **`POV: TABLE`**, **`POV: SCREEN`**).

### Fullscreen Optical SAT CAM
- Expand the center feed into a fullscreen top-down/angled orbital satellite camera with night vision (`NV`), mouse-wheel zoom, click-to-lock targeting, real-time weapon footprint overlay, and independently collapsible left (`ARSENAL`) & right (`TUNE / CTRL / WP`) HUD rails.

### Target Coordinate Cards
- Laser-lock any block or entity up to **256 blocks** away (`Right-Click`, or `Shift + Right-Click` to lock your feet) and upload saved coordinates directly to any Orbital Command Console in the same dimension.

### Native The Shooting Star & Rimulib Audio
- Directly uses the official **The Shooting Star** (`star_arm`, `star_press`, `grav_charge`, `grav_lock_*`, `shield_crack`) and **Rimulib** (`ws_bind`, `ws_bound`, `ws_hover`, `ws_deny`, `ws_info_close`) SoundEvents for a 100% cohesive audio experience with zero vanilla Minecraft click sounds.

### Optional Cinematic Interactions Integration
- Seamless 3D in-world console interaction when **Cinematic Interactions** (`cinematic`) is installed.

---

## Requirements

| Mod | Required | Minimum Version |
| :--- | :---: | :--- |
| **Minecraft** | Yes | `1.20.1` |
| **Minecraft Forge** | Yes | `47.1+` |
| **Rimulib** (`rimulib`) | Yes | `1.3.1+` |
| **The Shooting Star** (`shooting_star_demo`) | Yes | `1.6.1+` |
| **Cinematic Interactions** (`cinematic`) | Optional | `0.18.30+` |

---

## Crafting Recipes

### Orbital Command Console
```text
[ Iron Ingot ] [ Tinted Glass   ] [ Iron Ingot ]
[ Redstone Blk ] [ Compass      ] [ Redstone Blk ]
[ Iron Ingot ] [ Iron Block     ] [ Iron Ingot ]
```

### Target Coordinate Card (x2)
```text
[            ] [ Redstone    ] [            ]
[   Paper    ] [  Compass    ] [   Paper    ]
[            ] [ Iron Nugget ] [            ]
```

---

## Quick Start & Controls

1. Place the **Orbital Command Console** and right-click to open the 3D command station.
2. Click the **Remote Dock Bay** (or press **`INV`**) to dock a **Stellar Remote** from your inventory.
3. Select a weapon on the **Left Wing**, click the **Center Map** (or open **`SAT CAM`**) to lock a target, and tune sliders on the **Right Wing**.
4. Flip the **Safety Interlock** to `ARMED` and press **LAUNCH** (or unseal and double-press the **Gravitia Vault**).
5. Use **`POV`** (bottom-right) to switch between `HUB`, `TABLE`, and `SCREEN` views, **`RMB-Drag`** to pan the map, **`Scroll`** to zoom, and **`Esc`** to exit.

---

## Server Configuration

Server settings are generated in `world/serverconfig/control_your_star-server.toml` (operators can also adjust launch cooldown & active-strike lock directly from the console UI):
- Toggle whether a docked Stellar Remote is required
- Allow/lock **SS-06 Gravitia**
- Maximum targeting range & world border checks
- Custom launch cooldown duration, scope (`Global` / `Per Weapon`), Creative enforcement, and active-strike fire lock

---

## Building from Source

Requires **JDK 17** and the compile-only dependency jars in `libs/`.

```bash
./gradlew test build
```

Built JAR output: `build/libs/control_your_star-<version>.jar`.

---

## Credits

- **The Shooting Star** & **Rimulib** — created by **[rimuru.dev](https://www.tiktok.com/@rimuru.dev)**. *Control Your Star* is an independent community addon and does not redistribute any assets or code from *The Shooting Star* or *Rimulib*; both mods must be installed separately.
- **Cinematic Interactions** *(optional integration)* — created by **Southware**.

---

## License

Licensed under the [MIT License](LICENSE).

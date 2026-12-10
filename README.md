# Control Your Star

**Control Your Star** is a community addon for **The Shooting Star** (`shooting_star_demo`) that lets you call in orbital strikes straight from your base.

Place the **Orbital Command Console**, dock a **Stellar Remote**, pick any coordinate or player on the live map or fullscreen **SAT CAM**, tune your strike parameters, and fire directly from the 3D command desk.

---

## Features

### 3D Orbital Command Console
A hard-surface 3D command station with three holographic screens and working physical controls:
- **Left Screen (Arsenal)**: Browse all installed **The Shooting Star** weapons and third-party addon skills (such as *SA-Series*, *ST-16 Metal Star*, and *Solar Flare*) with live cooldown and lock status.
- **Center Screen (Live Map & 3D Feed)**: Live 2D heightmap radar and 3D orbital feed showing real blast radius previews, active Bulwark Wards, and nearby entities.
- **Right Screen (Tuning & Targets)**: Adjust Range, Damage, Speed, Beam Width, Beam Color (`#HEX` or presets), toggle options (`BREAK`, `ERASE`, `FILMS`, `CINEMA`, `SAFE FX`, `LOCK`, `CD`), and select saved waypoints or online players.
- **Interactive 3D Desk Hardware**: Motorized sliding Remote Dock, Safety Interlock Lever, guarded Launch button, Main Jog Dial, Emergency Abort bar, Tactical Keypad, gyroscopic **Quantum Plasma Core**, and the armored **SS-06 Gravitia** Black-Hole Singularity Vault.
- **Camera Views (`POV`)**: Switch between `HUB` (full desk), `TABLE` (elevated switches view), and `SCREEN` (holograms close-up), with smooth desk enter/exit motion and unified Rimulib 1.3.4 launch cutscenes.

### Fullscreen SAT CAM
Click **SAT CAM** on the console for a live top-down or angled orbital camera:
- Smooth inertial WASD panning (`Shift` turbo / `Ctrl` precision), 1:1 ground-plane drag panning with throw inertia, and zoom-to-cursor scroll controls.
- Full render-distance terrain streaming at wide `0.6x` zoom, Night Vision (`NV`), click-to-lock targeting, live entity tracking, and real blast footprint previews.
- Independently collapsible Left (`ARSENAL`) and Right (`TUNE / CTRL / WP`) HUD sidebars.

### Target Coordinate Cards
- Right-click any block or entity up to **256 blocks** away (`Shift + Right-Click` to save your own position).
- Right-click an Orbital Command Console with the card to upload the coordinates as a waypoint.

### Native Audio & Optional Mod Support
- Uses official **The Shooting Star** and **Rimulib** sound effects only (no vanilla Minecraft click sounds).
- Optional support for **Cinematic Interactions** (`cinematic`) on Forge 1.20.1 for smooth in-world desk seating.

---

## How to Use

1. Craft and place the **Orbital Command Console**, then right-click it.
2. Click the **Remote Dock** on the left side of the desk (or press **`INV`**) to dock a **Stellar Remote**.
3. Pick a weapon on the **Left Screen**, click anywhere on the **Center Map** (or open **`SAT CAM`**) to lock your target, and adjust sliders on the **Right Screen**.
4. Flip the **Safety Interlock Lever** to `ARMED` and press **LAUNCH** (or hit **`Space`**).
5. **Launching SS-06 Gravitia** (4 physical steps so it cannot be triggered by accident):
   1. Flip the **Safety Interlock Lever** to `ARMED`.
   2. Click the **SS-06 Gravitia Vault** on the right wing to start the Omega sequence.
   3. Click the **Quantum Plasma Core** on the left wing to overcharge containment.
   4. Click or scroll the **Main Jog Dial** in the center — the vault doors slide open, `SS-06 · Gravitia` is selected automatically, and the Black-Hole Core rises for 12 seconds. Click the core once (or press `Space`) to fire.

**Quick Controls**: `Space` Launch · `V` or `POV` Switch Camera View · `WASD / Drag` Pan Map · `Scroll` Zoom · `Esc` Cancel / Exit.

---

## Crafting Recipes

### Orbital Command Console
```text
[ Iron Ingot   ] [ Tinted Glass ] [ Iron Ingot   ]
[ Redstone Blk ] [ Compass      ] [ Redstone Blk ]
[ Iron Ingot   ] [ Iron Block   ] [ Iron Ingot   ]
```

### Target Coordinate Card (x2)
```text
[              ] [ Redstone     ] [              ]
[ Paper        ] [ Compass      ] [ Paper        ]
[              ] [ Iron Nugget  ] [              ]
```

---

## Requirements

| Mod | Required | Supported Versions |
| :--- | :---: | :--- |
| **Minecraft** | Yes | `1.20.1`, `1.21.1` (Forge & Fabric) · `1.21.11`, `26.3` (Fabric) |
| **Mod Loader** | Yes | Forge `47.1+` / `52.1+` · Fabric Loader `0.16.10+` |
| **Fabric API** | Fabric only | Matching your Minecraft version |
| **Rimulib** (`rimulib`) | Yes | `1.3.4+` |
| **The Shooting Star** (`shooting_star_demo`) | Yes | `1.6.1+` |
| **Cinematic Interactions** (`cinematic`) | Optional | `0.18.30+` (Forge 1.20.1) |

---

## Server Config

Generated at `world/serverconfig/control_your_star-server.toml` (operators can also tweak cooldown and active-strike lock directly inside the console UI):
- Require a docked Stellar Remote (`true` / `false`)
- Allow or disable **SS-06 Gravitia**
- Max targeting range & world border check
- Custom launch cooldown (`Global` or `Per Weapon`), Creative mode cooldown, and block firing while another strike is active

---

## Credits

- **The Shooting Star** & **Rimulib** — created by **[rimuru.dev](https://www.tiktok.com/@rimuru.dev)**. *Control Your Star* is an independent community addon and does not redistribute any code or assets from *The Shooting Star* or *Rimulib*; both mods must be installed separately.
- **Cinematic Interactions** *(optional integration)* — created by **Southware**.

## License

[MIT License](LICENSE)

# Control Your Star

**Control Your Star** is an addon for **The Shooting Star** (`shooting_star_demo`) that lets you call in orbital strikes straight from your base.

Place the **Orbital Command Console**, dock a **Stellar Remote**, pick any spot or player on the live map (or fullscreen **SAT CAM**), adjust your strike settings, and launch directly from the 3D desk.

---

## What It Adds

### Orbital Command Console
A full 3D command desk with three holographic screens and working physical switches:
- **Left Screen (Arsenal)**: Pick any installed **The Shooting Star** weapon or third-party addon skill, with live cooldown and lock status.
- **Center Screen (Live Map & 3D Feed)**: 2D heightmap radar and live 3D feed showing real blast radius outlines, active Bulwark Wards, and nearby entities.
- **Right Screen (Tuning & Targets)**: Adjust Range, Damage, Speed, Beam Width, Beam Color (`#HEX` or presets), toggle options (`BREAK`, `ERASE`, `FILMS`, `CINEMA`, `SAFE FX`, `LOCK`, `CD`), and pick saved waypoints or online players.
- **Working 3D Desk Hardware**: Motorized sliding Remote Dock, Safety Interlock Lever, guarded Launch button, Jog Dial, Emergency Abort bar, Tactical Keypad, Quantum Plasma Core, and the **SS-06 Gravitia** Black-Hole Singularity Vault.
- **Camera Views (`POV`)**: Switch between `HUB` (full desk), `TABLE` (switches close-up), and `SCREEN` (holograms close-up).

### Fullscreen SAT CAM
Click **SAT CAM** on the console to look straight down from orbit:
- Night vision (`NV`), scroll zoom, click-to-lock targeting, and blast radius preview.
- Collapsible Left (`ARSENAL`) and Right (`TUNE / CTRL / WP`) sidebars so you can see the whole ground clearly.

### Target Coordinate Cards
- Right-click any block or mob up to **256 blocks** away (`Shift + Right-Click` to save your own position).
- Right-click an Orbital Command Console with the card to upload the coordinates as a waypoint.

### Native Audio & Optional Mod Support
- Uses official **The Shooting Star** and **Rimulib** sound effects only (no vanilla Minecraft button clicks).
- Optional support for **Cinematic Interactions** (`cinematic`) on Forge 1.20.1 for smooth in-world desk seating.

---

## How to Use

1. Craft and place the **Orbital Command Console**, then right-click it.
2. Click the **Remote Dock** on the left side of the desk (or press **`INV`**) to insert a **Stellar Remote**.
3. Pick a weapon on the **Left Screen**, click anywhere on the **Center Map** (or open **`SAT CAM`**) to set your target, and adjust sliders on the **Right Screen**.
4. Flip the **Safety Interlock Lever** to `ARMED` and press **LAUNCH**.
5. **Launching SS-06 Gravitia** (4 physical steps so it cannot be fired by accident):
   1. Flip the **Safety Interlock Lever** to `ARMED`.
   2. Click the **SS-06 Gravitia Vault** on the right wing to start the unlock sequence.
   3. Click the **Quantum Plasma Core** on the left wing.
   4. Click or scroll the **Main Jog Dial** in the center — the vault doors slide open and the Black-Hole Core rises for 12 seconds. Click the core once to fire.

**Quick Controls**: `V` or `POV` changes camera view · `Right-Click Drag` pans the map · `Scroll` zooms · `Esc` cancels or exits.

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

| Mod | Required | Version |
| :--- | :---: | :--- |
| **Minecraft** | Yes | `1.20.1` (Forge) / `1.21.11` (Fabric) |
| **Forge / Fabric Loader** | Yes | Forge `47.1+` / Fabric `0.18.1+` |
| **Fabric API** *(Fabric only)* | Yes | `0.141.7+1.21.11` |
| **Rimulib** (`rimulib`) | Yes | `1.3.1+` (`1.3.4+` on Fabric) |
| **The Shooting Star** (`shooting_star_demo`) | Yes | `1.6.1+` |
| **Cinematic Interactions** (`cinematic`) | Optional | `0.18.30+` (Forge 1.20.1) |

---

## Server Config

Operators can also tweak cooldown and active-strike lock directly inside the console UI:
- Require a docked Stellar Remote (`true` / `false`)
- Allow or disable **SS-06 Gravitia**
- Max targeting range & world border check
- Custom launch cooldown (`Global` or `Per Weapon`), Creative mode cooldown, and block firing while another strike is active

---

## Credits

- **The Shooting Star** & **Rimulib** — created by **[rimuru.dev](https://www.tiktok.com/@rimuru.dev)**. *Control Your Star* is an independent community addon and does not include any code or assets from *The Shooting Star* or *Rimulib*; both mods must be installed separately.
- **Cinematic Interactions** *(optional integration)* — created by **Southware**.

## License

[MIT License](LICENSE)

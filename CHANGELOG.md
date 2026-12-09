# Changelog

## v1.1.0 — v2 Hard-Surface Visual Overhaul, Living Hardware & Omega Protocol (Forge 1.20.1)
- **Hard-Surface 3D Model v2 & True Forge Emissives**:
  - Rebuilt `orbital_console.json` (+ `_linked`, `_armed` variants) with `307` beveled, recessed, and layered elements, `0` Z-fighting, `23/23` exact Java-to-model alignment, and updated Blockbench source (`models_source/super_orbital_console.bbmodel`).
  - Added `38` true emissive glow overlay faces with `forge_data` (`block_light: 15`, `sky_light: 15`, `ambient_occlusion: false`) and `light_emission: 15` within a tight `2.06%` emissive area budget.
- **87 PBR-Baked Textures & Animated Strips (80/80 Strict QA Pass)**:
  - Replaced flat textures with a 3-family aerospace material system (Gunmetal chassis, Satin Silver-Titanium chamfered armor plates with crisp stencils & recessed bolts, Warm Brushed Copper structural clasps & dock pogo pins).
  - Upgraded to `14` Hero `1024×1024`, `13` Primary `512×512`, `36` Secondary `256×256` textures, plus `19` seamless `8–16` frame animated strips (`.mcmeta`) and `5` animated `glow_*` emissive strips.
- **Java Directional Shading & Living Hardware Animations**:
  - Added `ConsoleMotion` easing/spring/heartbeat/chasing-light math library and upgraded 3D deck buttons & switches to Minecraft-aligned world-normal directional face shading (`1.00 / 0.82 / 0.66 / 0.45`) with machined top-edge specular catchlights.
  - Added living ambient hardware (with 24-block LOD): twin spinning 3-blade exhaust cooling fans, counter-rotating optical Fresnel rings atop hologram towers, rotating armed warning beacons, 6 chasing wing-edge LED nodes with console boot cascade & armed heartbeat, hydraulic pier breathing pips, overshoot-eased `easeOutBack` Remote Dock gate, and progressive Gravitia vault hatch opening.
- **SS-06 Gravitia Cutscene Fix (`CINE: ON / OFF`)**:
  - Fixed TSS Gravitia's `duration() == 0` estimation (`2160` ticks) and server/client watchdogs (`2400` ticks) so the full 32.4s–105.9s planetary sequence plays uninterrupted.
  - Eliminated PRESS→STRIKE_LIVE cutscene race, preserved `Clock`-synced shots without trimming, prevented fallback observation override, and kept player chunks anchored during Gravitia.
  - Extended `CINE: OFF` cutscene suppression to `120s` across both the Orbital Console and SAT CAM.
- **HUB Rendering & Memory Optimizations**:
  - Added 500ms snapshot TTL & nearest-console priority to `WhiteSpaceHubPanels` so off-screen consoles do zero FBO work, raised idle world Center FBO interval (`150ms` → `400ms`), and cached the Target Directory (`250ms` open / `1000ms` idle).
  - Added 32-block detail LOD culling in `OrbitalConsoleRenderer` for sub-pixel desk switches & glass overlays, precomputed trig LUTs + shared row vertices for the Black-Hole Singularity sphere (eliminating ~4,200 trig calls/frame), and removed per-entity array allocations & `Math.hypot` sorting in `LiveTacticalMapRenderer` with adaptive idle chunk-scan budgets.
- **Redesigned 3D Quantum Plasma Core, Black-Hole Gravitia Vault & Corner Brackets**:
  - Rebuilt **Quantum Plasma Core** with 4 machined copper/titanium corner emitter pylons, a floating faceted 3D octahedron energy crystal, and dual counter-rotating 3D metallic gyroscopic containment rings.
  - Rebuilt **SS-06 Gravitia Vault** with armored satin-titanium/matte interlocking blast doors & brushed-copper locking jaws that retract cleanly (96%) without protruding bars, a stepped octagonal crucible plinth, and a true **Black-Hole Singularity Core** (event horizon sphere, luminous tilted accretion disk, twin relativistic polar jets, and counter-rotating machined Titanium/Copper Dyson rings).
  - Replaced thick opaque square hover borders across the desk with sleek aerospace corner L-brackets that pulse gold/violet on the active Omega step hardware.
- **4-Step Physical Hardware SS-06 Gravitia Omega Protocol (No Number Input, No Hold-to-Charge)**:
  - Step 1: Manually flip the physical **Safety Interlock Lever** to `ARMED` (no auto-arming for Gravitia).
  - Step 2: Click the **SS-06 Gravitia Vault** to initiate Omega Sequence (vault doors stay sealed).
  - Step 3: Click the physical **Quantum Plasma Core** on the Left Wing to overcharge containment (vault doors stay sealed).
  - Step 4: Click or scroll the physical **Main Jog Dial** on the Center Deck to calibrate gravity lock — only now do the armored blast doors smoothly slide 100% open (~1.2s) and the Singularity Core rises for 12s; 1 single click ignites SS-06 Gravitia immediately (plus matching 3-button tactile overlay in SAT CAM).

## v1.0.0 — Initial Public Release
- **Orbital Command Console Block & 3D Station**:
  - High-detail armored C-desk console model with 82 custom PBR-inspired textures and animated `.mcmeta` strips.
  - Motorized sliding blast-gate Remote Dock Bay with vertical cartridge elevator and animated clamping jaws.
  - Interactive physical deck switches: Safety Interlock Lever, Hero Launch Switch with hinged glass cover, Main Jog Wheel, Emergency Abort Bar, Tactical Coordinate Keypad, Rear Switchboard Rockers, and SS-06 Gravitia 3D Planet & Dyson Ring Vault.
  - Live animated deck instrumentation: target-tracking Orbital Compass, 3-channel Aux Telemetry Gauges, skill-colored Quantum Plasma Core, Comms VU-meter/antenna beacon, and rear equalizer sub-screen.
- **Curved 3-Wing Holographic HUD**:
  - Scrollable Arsenal supporting official & addon Stellar Remote skills.
  - Live 60 FPS 2D heightmap tactical map and 3D orbital feed with real weapon blast footprints, Bulwark Ward detection, and entity tracking.
  - Full parameter tuning (Range, Damage, Speed, Width, Color Picker), tactical policy toggles, and Waypoint/Player Target Directory.
  - Three cursor-steered camera presets (`POV: HUB`, `POV: TABLE`, `POV: SCREEN`) and non-obstructive full-text hover tooltips.
- **Fullscreen Optical SAT CAM**:
  - Live aerial satellite targeting camera with night vision, zoom, weapon footprint preview, full tuning/control parity, and independently collapsible left/right HUD rails.
- **Target Coordinate Cards**:
  - Handheld 256m laser target lock item with direct console waypoint upload.
- **Native TSS & Rimulib Audio Integration**:
  - Uses official The Shooting Star (`star_arm`, `star_press`, `grav_charge`, `grav_lock_*`, `shield_crack`) and Rimulib WhiteSpace (`ws_bind`, `ws_bound`, `ws_hover`, `ws_deny`, `ws_info_close`) sound events across all deck switches, UI controls, SAT CAM, and Coordinate Cards.
- **Server Safety & Compatibility**:
  - Configurable cooldown policy, active-strike lock, Gravitia server lock, range/border checks, and optional Cinematic Interactions support.

# Changelog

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

"""Single source of truth color palette for Orbital Command Console v1.1.0.

Aesthetic: Clean military/aerospace sci-fi — dark anodized titanium hull,
restrained cyan/amber tactical neon channels, selective warm copper collars,
designed to give calm contrast behind the bright WhiteSpace 3-wing HUD.
"""
from __future__ import annotations


def hex_rgb(code: str) -> tuple[int, int, int]:
    h = code.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


# Core Titanium Structural Ramp (5 steps)
TITAN_VOID   = hex_rgb("#12161d")  # Deep recessed shadow / seam groove
TITAN_DARK   = hex_rgb("#1b212b")  # Primary matte armor hull
TITAN_MID    = hex_rgb("#262e3a")  # Beveled deck plates & structural panels
TITAN_STEEL  = hex_rgb("#3a4453")  # Brushed steel & machined mounts
TITAN_EDGE   = hex_rgb("#566277")  # Chamfer specular highlight & bolts

# Tactical Neon Accents (restrained)
CYAN_BRIGHT  = hex_rgb("#38d6ff")  # Zone A/C active optical neon
CYAN_DEEP    = hex_rgb("#0e7fa8")  # Cyan glow halo / secondary channel
AMBER_BRIGHT = hex_rgb("#ffb02e")  # Zone B tactical / orbital gold alignment
AMBER_DEEP   = hex_rgb("#a8650c")  # Amber glow halo / hazard base

# Semantic State Accents
READY_EMERALD = hex_rgb("#2ee6a0")  # Linked / ready beacon
READY_DEEP    = hex_rgb("#0f7a53")
DANGER_RED    = hex_rgb("#ff4d5a")  # Armed / abort / launch crimson
DANGER_DEEP   = hex_rgb("#8f1d28")
GRAV_VIOLET   = hex_rgb("#b366ff")  # SS-06 Gravitia singularity seal
GRAV_DEEP     = hex_rgb("#5b21b6")

# Selective Metallic Trim
COPPER_BRIGHT = hex_rgb("#c7854b")
COPPER_MID    = hex_rgb("#b0703a")
COPPER_DARK   = hex_rgb("#6e4220")

PALETTE_BY_NAME = {
    "titan_void": TITAN_VOID,
    "titan_dark": TITAN_DARK,
    "titan_mid": TITAN_MID,
    "titan_steel": TITAN_STEEL,
    "titan_edge": TITAN_EDGE,
    "cyan": CYAN_BRIGHT,
    "cyan_deep": CYAN_DEEP,
    "amber": AMBER_BRIGHT,
    "amber_deep": AMBER_DEEP,
    "emerald": READY_EMERALD,
    "emerald_deep": READY_DEEP,
    "red": DANGER_RED,
    "red_deep": DANGER_DEEP,
    "violet": GRAV_VIOLET,
    "violet_deep": GRAV_DEEP,
    "copper": COPPER_MID,
    "copper_bright": COPPER_BRIGHT,
    "copper_dark": COPPER_DARK,
}

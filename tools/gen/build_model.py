"""Declarative 3D model builder for Orbital Command Console (v1.1.0).

Generates:
  - src/main/resources/assets/control_your_star/models/block/orbital_console.json
  - src/main/resources/assets/control_your_star/models/block/orbital_console_linked.json
  - src/main/resources/assets/control_your_star/models/block/orbital_console_armed.json

Design principles:
  - Preserves 100% of ConsoleHubLayout.java & HubRenderHelper.java anchors (3-wing desk,
    elbow compass/aux pods, remote dock pit, gravitia vault well, projector towers,
    outer wing emitters, reactor chamber, rear telemetry screen, cooling vent pods).
  - Automatic 1:1 aspect-locked UV calculation per face (zero texture stretching).
  - Minimum element thickness >= 0.28 px and >= 0.06 px separation (zero z-fighting).
  - Heavy grounded aerospace command-bridge silhouette (zero floating pods or loose clutter).
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parent.parent.parent
MODELS_DIR = REPO_ROOT / "src/main/resources/assets/control_your_star/models/block"

# Fixed world-to-model constants matching ConsoleHubLayout.java (facing=NORTH, 16 px = 1.0 m)
DECK_Y_PX = 14.72  # 0.92 m

# Wing origins: x = 8 - 16*u, z = 8 + 16*v
LEFT_DESK_OX, LEFT_DESK_OZ, LEFT_DESK_YAW = 24.80, 1.92, 45.0     # u=-1.05, v=-0.38
RIGHT_DESK_OX, RIGHT_DESK_OZ, RIGHT_DESK_YAW = -8.80, 1.92, -45.0  # u=+1.05, v=-0.38
LEFT_ELBOW_OX, LEFT_ELBOW_OZ, LEFT_ELBOW_YAW = 18.24, 7.36, 22.5   # u=-0.64, v=-0.04
RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW = -2.24, 7.36, -22.5
LEFT_EMIT_OX, LEFT_EMIT_OZ, LEFT_EMIT_YAW = 26.88, 12.48, 22.5     # u=-1.18, v=+0.28
RIGHT_EMIT_OX, RIGHT_EMIT_OZ, RIGHT_EMIT_YAW = -10.88, 12.48, -22.5

DISPLAY_SPEC = {
    "gui": {"rotation": [26, 145, 0], "translation": [0, -1.2, 0], "scale": [0.34, 0.34, 0.34]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.24, 0.24, 0.24]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.36, 0.36, 0.36]},
    "thirdperson_righthand": {"rotation": [65, 35, 0], "translation": [0, 1.5, 0], "scale": [0.25, 0.25, 0.25]},
    "firstperson_righthand": {"rotation": [0, 130, 0], "translation": [0, 1.5, 0], "scale": [0.28, 0.28, 0.28]},
}

FIT_TEXTURES = {
    "orbital_compass", "aux_gauges", "gravitia_vault", "dock_cradle", "comms_panel",
    "alarm_matrix", "sub_screen", "rear_radar", "server_blade", "holo_lens",
    "keypad", "keypad_frame", "capacitor_bank", "elbow_hinge", "elbow_lock_r",
    "launch_cap", "launch_housing", "safety_plate", "jog_wheel", "abort_bar",
    "rocker_module", "plasma_emitter_ring", "plasma_housing", "pillar_emitter",
    "optics_bezel", "armament_bezel",
}

ALL_MODEL_KEYS = [
    "abort_bar", "accent", "alarm_matrix", "armament_bezel", "armor", "aux_gauges",
    "bolster_clamp", "bottom", "braided_conduit", "brushed_metal", "bulkhead",
    "capacitor_bank", "carbon", "comms_panel", "coolant_manifold", "copper",
    "copper_collar", "deck_trim", "desk_matte", "dock_cradle", "elbow_hinge",
    "elbow_lock_r", "exhaust_shutter", "flank_louver", "foot_cowl", "front",
    "front_busbar", "glass", "grav_coil", "gravitia_vault", "hazard",
    "heatsink_vent", "holo_lens", "hull_center", "hull_left", "hull_right",
    "hydraulic_piston", "induction_coil", "jog_wheel", "keel_plate", "keypad",
    "keypad_frame", "launch_cap", "launch_housing", "monolith_column",
    "optics_bezel", "orbital_compass", "pier_armor", "pier_armor_r",
    "pier_radiator", "pillar_emitter", "plasma", "plasma_emitter_ring",
    "plasma_housing", "rail_bevel", "reactor_shroud", "rear_radar",
    "rocker_module", "safety_plate", "server_blade", "side", "sub_screen",
    "subfloor_grille", "top", "tower_pedestal", "vstrut_actuator",
    "waveguide_tube", "wrist_bolster", "zone_fire", "zone_power", "zone_tactical",
]


def _r(v: float) -> float:
    return round(float(v), 3)


def compute_face_uv(fw: float, fh: float, tex_key: str, fit: bool = False) -> list[float]:
    """Compute UV [u0, v0, u1, v1] inside [0, 16] with guaranteed aspect ratio <= 1.5x."""
    if fw <= 1e-4 or fh <= 1e-4:
        return [0.0, 0.0, 16.0, 16.0]
    if fit or tex_key in FIT_TEXTURES:
        aspect = fw / fh
        if aspect > 1.35:
            span_v = max(0.35, min(16.0, 16.0 / aspect))
            v0 = max(0.0, 8.0 - span_v * 0.5)
            return [_r(0.0), _r(v0), _r(16.0), _r(min(16.0, v0 + span_v))]
        if aspect < 1.0 / 1.35:
            span_u = max(0.35, min(16.0, 16.0 * aspect))
            u0 = max(0.0, 8.0 - span_u * 0.5)
            return [_r(u0), _r(0.0), _r(min(16.0, u0 + span_u)), _r(16.0)]
        return [0.0, 0.0, 16.0, 16.0]

    # Density-locked 1:1 texel aspect UV
    scale = min(1.0, 16.0 / max(fw, fh))
    du = max(0.25, min(16.0, fw * scale))
    dv = max(0.25, min(16.0, fh * scale))
    u0 = max(0.0, (16.0 - du) * 0.5)
    v0 = max(0.0, (16.0 - dv) * 0.5)
    return [_r(u0), _r(v0), _r(u0 + du), _r(v0 + dv)]


class ModelBuilder:
    def __init__(self) -> None:
        self.elements: list[dict[str, Any]] = []

    def add_box(
        self,
        name: str,
        x0: float, y0: float, z0: float,
        x1: float, y1: float, z1: float,
        tex: str | dict[str, str],
        rot: dict[str, Any] | None = None,
        fit_faces: set[str] | None = None,
        skip_faces: set[str] | None = None,
        face_rot: dict[str, int] | None = None,
    ) -> None:
        fx0, fx1 = min(x0, x1), max(x0, x1)
        fy0, fy1 = min(y0, y1), max(y0, y1)
        fz0, fz1 = min(z0, z1), max(z0, z1)
        dx, dy, dz = fx1 - fx0, fy1 - fy0, fz1 - fz0
        if min(dx, dy, dz) < 0.25:
            raise ValueError(f"Element {name} thinner than 0.25 px: ({dx:.3f}, {dy:.3f}, {dz:.3f})")

        face_dims = {
            "up": (dx, dz), "down": (dx, dz),
            "north": (dx, dy), "south": (dx, dy),
            "east": (dz, dy), "west": (dz, dy),
        }
        faces: dict[str, Any] = {}
        for fn, (fw, fh) in face_dims.items():
            if skip_faces and fn in skip_faces:
                continue
            tk = tex if isinstance(tex, str) else tex.get(fn, tex.get("default", "armor"))
            is_fit = bool(fit_faces and fn in fit_faces)
            fobj: dict[str, Any] = {
                "uv": compute_face_uv(fw, fh, tk, fit=is_fit),
                "texture": f"#{tk}",
            }
            if face_rot and fn in face_rot:
                fobj["rotation"] = face_rot[fn]
            faces[fn] = fobj

        el: dict[str, Any] = {
            "name": name,
            "from": [_r(fx0), _r(fy0), _r(fz0)],
            "to": [_r(fx1), _r(fy1), _r(fz1)],
            "faces": faces,
        }
        if rot is not None:
            el["rotation"] = {
                "origin": [_r(rot["origin"][0]), _r(rot["origin"][1]), _r(rot["origin"][2])],
                "axis": rot["axis"],
                "angle": rot["angle"],
            }
        self.elements.append(el)

    def add_wing_box(
        self,
        name: str,
        ox: float, oz: float, yaw: float,
        lx0: float, lx1: float,
        ly0: float, ly1: float,
        y0: float, y1: float,
        tex: str | dict[str, str],
        fit_faces: set[str] | None = None,
        skip_faces: set[str] | None = None,
        face_rot: dict[str, int] | None = None,
    ) -> None:
        x0 = ox - 16.0 * lx1
        x1 = ox - 16.0 * lx0
        z0 = oz + 16.0 * ly0
        z1 = oz + 16.0 * ly1
        rot = {"origin": [ox, DECK_Y_PX, oz], "axis": "y", "angle": yaw} if abs(yaw) > 1e-4 else None
        self.add_box(name, x0, y0, z0, x1, y1, z1, tex, rot=rot,
                     fit_faces=fit_faces, skip_faces=skip_faces, face_rot=face_rot)


# ---------------------------------------------------------------------------
# Assembly Builders (heavy aerospace massing, zero floating pods, 0 z-fight)
# ---------------------------------------------------------------------------

def build_base_and_piers(b: ModelBuilder) -> None:
    """Heavy stepped command plinth, unified floor bridge, and twin planted wing piers."""
    # 1. Central heavy floor plinth (leaves legroom clear in front of z=1.9)
    b.add_box("base/center_front_lip", 0.4, 0.0, 1.90, 15.6, 0.65, 2.48, "rail_bevel")
    b.add_box("base/center_subfloor", 0.4, 0.0, 2.54, 15.6, 0.55, 10.90,
              {"up": "subfloor_grille", "down": "bottom", "default": "rail_bevel"})
    b.add_box("base/center_hazard_toe", 1.2, 0.06, 10.96, 14.8, 0.72, 11.42, "hazard")
    b.add_box("base/center_plinth_rear", 0.0, 0.0, 11.48, 16.0, 1.45, 18.60,
              {"up": "keel_plate", "down": "bottom", "default": "foot_cowl"})
    b.add_box("base/center_plinth_step", 1.1, 1.45, 12.15, 14.9, 2.20, 18.00,
              {"up": "armor", "default": "keel_plate"}, skip_faces={"down"})

    # Grounded wing-floor tie beams tucked cleanly under the elbow overhang (no awkward protruding tabs on grass)
    for side_name, ox, oz, yaw in (
        ("left", LEFT_ELBOW_OX, LEFT_ELBOW_OZ, LEFT_ELBOW_YAW),
        ("right", RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW),
    ):
        b.add_wing_box(f"base/floor_bridge_{side_name}", ox, oz, yaw,
                       -0.14, 0.14, 0.04, 0.24, 0.06, 0.48,
                       {"up": "subfloor_grille", "down": "bottom", "default": "rail_bevel"})

    # 2. Twin massive cantilevered wing piers (Left +45 deg, Right -45 deg)
    for side_name, ox, oz, yaw, pier_tex in (
        ("left", LEFT_DESK_OX, LEFT_DESK_OZ, LEFT_DESK_YAW, "pier_armor"),
        ("right", RIGHT_DESK_OX, RIGHT_DESK_OZ, RIGHT_DESK_YAW, "pier_armor_r"),
    ):
        sgn = -1.0 if side_name == "left" else 1.0
        px0, px1 = (min(sgn * 0.41, sgn * 0.04), max(sgn * 0.41, sgn * 0.04))
        # Heavy planted landing footpad
        b.add_wing_box(f"base/pier_{side_name}_foot", ox, oz, yaw,
                       px0, px1, -0.34, 0.34, 0.0, 1.35,
                       {"up": "keel_plate", "down": "bottom", "default": "foot_cowl"})
        # Front & rear hazard toe bumpers (cleanly spaced off footpad)
        b.add_wing_box(f"base/pier_{side_name}_hazard_f", ox, oz, yaw,
                       px0 + 0.03, px1 - 0.03, -0.405, -0.348, 0.06, 0.96, "hazard")
        b.add_wing_box(f"base/pier_{side_name}_hazard_r", ox, oz, yaw,
                       px0 + 0.03, px1 - 0.03, 0.348, 0.405, 0.06, 0.96, "hazard")
        # Lower armored pedestal base
        b.add_wing_box(f"base/pier_{side_name}_cowl", ox, oz, yaw,
                       px0 + 0.03, px1 - 0.03, -0.27, 0.27, 1.35, 2.85,
                       {"up": "armor", "default": "foot_cowl"}, skip_faces={"down"})
        # Primary massive structural column rising cleanly to wing under-keel (y=12.60)
        b.add_wing_box(f"base/pier_{side_name}_column", ox, oz, yaw,
                       px0 + 0.06, px1 - 0.06, -0.21, 0.21, 2.85, 12.60,
                       {"north": pier_tex, "south": pier_tex, "east": "pier_radiator", "west": "pier_radiator", "default": "armor"},
                       skip_faces={"down"})
        # Outer flank recessed radiator louver bank
        out_x0 = (px0 + 0.01) if side_name == "left" else (px1 - 0.055)
        out_x1 = (px0 + 0.055) if side_name == "left" else (px1 - 0.01)
        b.add_wing_box(f"base/pier_{side_name}_radiator", ox, oz, yaw,
                       out_x0, out_x1, -0.14, 0.14, 4.0, 11.4, "pier_radiator")
        # Dual hydraulic shock pistons flanking front/rear of column (y=2.85..12.50, spaced cleanly off column)
        mid_x = (px0 + px1) * 0.5
        b.add_wing_box(f"base/pier_{side_name}_piston_f", ox, oz, yaw,
                       mid_x - 0.044, mid_x + 0.044, -0.285, -0.220, 2.85, 12.50, "hydraulic_piston", skip_faces={"down"})
        b.add_wing_box(f"base/pier_{side_name}_piston_r", ox, oz, yaw,
                       mid_x - 0.044, mid_x + 0.044, 0.220, 0.285, 2.85, 12.50, "hydraulic_piston", skip_faces={"down"})
        # Copper actuator collars wrapping pistons (spaced 0.06px off piston inner face -> ZERO z-fight!)
        b.add_wing_box(f"base/pier_{side_name}_collar_f", ox, oz, yaw,
                       mid_x - 0.058, mid_x + 0.058, -0.305, -0.228, 6.85, 7.60, "copper_collar")
        b.add_wing_box(f"base/pier_{side_name}_collar_r", ox, oz, yaw,
                       mid_x - 0.058, mid_x + 0.058, 0.228, 0.305, 6.85, 7.60, "copper_collar")
        # Upper cantilevered load-bearing gusset supporting inner half of wing deck
        in_x0 = (px1 + 0.01) if side_name == "left" else (-0.33)
        in_x1 = (0.33) if side_name == "left" else (px0 - 0.01)
        b.add_wing_box(f"base/pier_{side_name}_gusset", ox, oz, yaw,
                       in_x0, in_x1, -0.16, 0.16, 10.4, 12.60, "bulkhead")
        # Recessed glowing vertical accent strip on inner flank of pier column
        acc_x0 = (px1 - 0.05) if side_name == "left" else (px0 + 0.01)
        acc_x1 = (px1 - 0.01) if side_name == "left" else (px0 + 0.05)
        b.add_wing_box(f"base/pier_{side_name}_accent", ox, oz, yaw,
                       acc_x0, acc_x1, -0.12, 0.12, 3.6, 10.0, "accent")


def build_reactor_core_bay(b: ModelBuilder) -> None:
    """Open armored Quantum Reactor Core chamber beneath Zone B (core at x=8, z=13.76, y=3.2..10.88)."""
    b.add_box("reactor/pole_bottom", 4.8, 2.20, 11.6, 11.2, 3.10, 15.8,
              {"up": "plasma_emitter_ring", "default": "reactor_shroud"}, fit_faces={"up"}, skip_faces={"down"})
    b.add_box("reactor/pole_top", 4.8, 11.05, 11.6, 11.2, 12.35, 15.8,
              {"down": "plasma_emitter_ring", "default": "reactor_shroud"}, fit_faces={"down"})
    # Twin armored vertical containment pillars framing the open core window
    b.add_box("reactor/pillar_left", 1.2, 2.20, 11.6, 3.8, 12.35, 15.8,
              {"north": "reactor_shroud", "west": "induction_coil", "east": "side", "default": "armor"}, skip_faces={"down"})
    b.add_box("reactor/pillar_right", 12.2, 2.20, 11.6, 14.8, 12.35, 15.8,
              {"north": "reactor_shroud", "east": "induction_coil", "west": "side", "default": "armor"}, skip_faces={"down"})
    # Twin vertical V-strut actuators flanking outer edges of reactor bay
    b.add_box("reactor/vstrut_left", 0.35, 1.45, 12.35, 1.12, 12.35, 14.65, "vstrut_actuator", skip_faces={"down"})
    b.add_box("reactor/vstrut_right", 14.88, 1.45, 12.35, 15.65, 12.35, 14.65, "vstrut_actuator", skip_faces={"down"})
    # Twin armored front buttress knees grounding the pillars into the plinth
    b.add_box("reactor/knee_left", 1.40, 1.45, 10.60, 3.60, 3.40, 11.54, "foot_cowl", skip_faces={"down"})
    b.add_box("reactor/knee_right", 12.40, 1.45, 10.60, 14.60, 3.40, 11.54, "foot_cowl", skip_faces={"down"})
    # Coolant manifold pipes along inner back corners of chamber
    b.add_box("reactor/coolant_left", 3.86, 3.15, 14.80, 4.72, 11.00, 15.60, "coolant_manifold")
    b.add_box("reactor/coolant_right", 11.28, 3.15, 14.80, 12.14, 11.00, 15.60, "coolant_manifold")
    # Armored chamber back bulkhead
    b.add_box("reactor/chamber_back", 3.86, 2.20, 15.86, 12.14, 12.35, 16.65,
              {"north": "bulkhead", "default": "armor"}, skip_faces={"down"})
    # Front armored sill & header bars (wide open viewport y=3.05..11.15 for spinning core)
    b.add_box("reactor/window_sill", 3.86, 2.20, 11.10, 12.14, 3.00, 11.54, "front_busbar", skip_faces={"down"})
    b.add_box("reactor/window_header", 3.86, 11.20, 11.10, 12.14, 12.35, 11.54, "front")


def build_desk_center(b: ModelBuilder) -> None:
    """Zone B — Center Fire-Control Bridge (x=0..16, z=2.6..15.36, top y=14.72)."""
    # Heavy under-keel structural slab (y=12.40..13.55)
    b.add_box("desk_center/under_keel", 0.50, 12.40, 4.00, 15.50, 13.55, 15.80,
              {"down": "bottom", "north": "front_busbar", "default": "keel_plate"})
    # Main monolithic Zone B deck hull (y=13.55..14.72 — exact DECK_Y)
    b.add_box("desk_center/main_hull", 0.08, 13.55, 2.60, 15.92, DECK_Y_PX, 15.36,
              {"up": "top", "north": "front", "east": "hull_center", "west": "hull_center", "default": "hull_center"})
    # Ergonomic front palm/wrist bolster + left/right machined end clamps
    b.add_box("desk_center/wrist_bolster", 1.25, 13.95, 1.75, 14.75, 14.98, 2.54,
              {"up": "wrist_bolster", "north": "wrist_bolster", "default": "rail_bevel"})
    b.add_box("desk_center/bolster_clamp_l", 14.82, 13.85, 1.70, 15.90, 15.06, 2.54, "bolster_clamp")
    b.add_box("desk_center/bolster_clamp_r", 0.10, 13.85, 1.70, 1.18, 15.06, 2.54, "bolster_clamp")
    # Precision CNC-machined Zone B tactical bays (y=14.72..14.98 — cleanly below dynamic controls at 15.04+)
    # Wide Abort front bay (z=3.6..6.0)
    b.add_box("desk_center/abort_bed", 1.10, DECK_Y_PX, 3.60, 14.90, 14.98, 6.00,
              {"up": "zone_fire", "default": "deck_trim"}, skip_faces={"down"})
    # Mid row: Safety Lever bay (left x=11.3..15.4), Hero Launch bay (center x=5.0..11.0), Jog Wheel bay (right x=0.6..4.7)
    b.add_box("desk_center/safety_bed", 11.40, DECK_Y_PX, 6.60, 15.40, 14.98, 10.75,
              {"up": "desk_matte", "default": "deck_trim"}, skip_faces={"down"})
    b.add_box("desk_center/launch_bed", 5.05, DECK_Y_PX, 6.50, 10.95, 14.98, 10.85,
              {"up": "zone_fire", "default": "deck_trim"}, skip_faces={"down"})
    b.add_box("desk_center/jog_bed", 0.60, DECK_Y_PX, 6.60, 4.60, 14.98, 10.75,
              {"up": "desk_matte", "default": "deck_trim"}, skip_faces={"down"})
    # Raised architectural bay divider ribs between Safety / Launch / Jog (clean CNC machined feel)
    b.add_box("desk_center/rib_l", 11.02, DECK_Y_PX, 6.50, 11.34, 15.16, 10.85, "rail_bevel", skip_faces={"down"})
    b.add_box("desk_center/rib_r", 4.66, DECK_Y_PX, 6.50, 4.98, 15.16, 10.85, "rail_bevel", skip_faces={"down"})
    b.add_box("desk_center/rib_front", 0.60, DECK_Y_PX, 6.08, 15.40, 15.10, 6.42, "rail_bevel", skip_faces={"down"})
    # Rear switchboard bed (under BREAK / ERASE / CINEMA rockers at z=11.40..14.31, meeting sub_screen_housing flush)
    b.add_box("desk_center/rear_switch_bed", 0.55, DECK_Y_PX, 11.40, 15.45, 14.98, 14.31,
              {"up": "armament_bezel", "default": "deck_trim"}, skip_faces={"down", "south"})
    # Rear Micro-OLED Equalizer Sub-Screen housing (front face at z=14.32, behind Java EQ at 14.256)
    b.add_box("desk_center/sub_screen_housing", 0.64, DECK_Y_PX, 14.32, 15.36, 15.86, 15.36,
              {"north": "sub_screen", "up": "deck_trim", "default": "armor"},
              fit_faces={"north"}, skip_faces={"down"})
    # Subtle glowing chin accent strip beneath front wrist bolster
    b.add_box("desk_center/chin_accent", 2.20, 13.10, 2.54, 13.80, 13.50, 3.10, "accent")


def build_desk_left(b: ModelBuilder) -> None:
    """Zone A — Power Core, Comms, Recessed Remote Dock & Optics Switchbank (+45 deg)."""
    ox, oz, yaw = LEFT_DESK_OX, LEFT_DESK_OZ, LEFT_DESK_YAW

    b.add_wing_box("desk_left/under_keel", ox, oz, yaw,
                   -0.40, 0.39, -0.34, 0.34, 12.60, 13.60,
                   {"down": "bottom", "default": "keel_plate"})
    # Split main hull around recessed Remote Dock shaft (lx in [-0.05..0.38], ly in [-0.31..0.04])
    # Pull inner edge lx_max to 0.415 so it NEVER touches Zone B main_hull coplanarly!
    b.add_wing_box("desk_left/hull_rear", ox, oz, yaw,
                   -0.425, 0.415, 0.048, 0.38, 13.60, DECK_Y_PX,
                   {"up": "desk_matte", "default": "hull_left"})
    b.add_wing_box("desk_left/hull_front_l", ox, oz, yaw,
                   -0.425, -0.056, -0.38, 0.042, 13.60, DECK_Y_PX,
                   {"up": "zone_power", "default": "hull_left"})
    # Recessed Remote Dock shaft floor (below Java carbon floor at 14.80)
    b.add_wing_box("desk_left/dock_well_floor", ox, oz, yaw,
                   -0.050, 0.380, -0.312, 0.042, 13.60, 14.62,
                   {"up": "dock_cradle", "default": "carbon"}, fit_faces={"up"})
    # Perimeter structural lips around Remote Dock shaft
    b.add_wing_box("desk_left/hull_dock_front", ox, oz, yaw,
                   -0.050, 0.415, -0.38, -0.318, 13.60, DECK_Y_PX,
                   {"up": "deck_trim", "default": "hull_left"})
    b.add_wing_box("desk_left/hull_dock_inner", ox, oz, yaw,
                   0.386, 0.415, -0.312, 0.042, 13.60, DECK_Y_PX,
                   {"up": "deck_trim", "default": "hull_left"})

    # Front wrist bolster & clamp
    b.add_wing_box("desk_left/wrist_bolster", ox, oz, yaw,
                   -0.37, 0.36, -0.44, -0.386, 13.95, 14.96,
                   {"up": "wrist_bolster", "default": "rail_bevel"})
    b.add_wing_box("desk_left/bolster_clamp", ox, oz, yaw,
                   -0.425, -0.375, -0.44, -0.386, 13.85, 15.04, "bolster_clamp")

    # Outer cyan tactical rim guard (strictly inside Minecraft x <= 32.0 bound!)
    b.add_wing_box("desk_left/outer_bevel", ox, oz, yaw,
                   -0.448, -0.428, -0.36, 0.36, 13.80, 15.10,
                   {"up": "accent", "default": "rail_bevel"})

    # Plasma Core stepped socket housing (cleanly under Java plasma sheath at 15.39..16.67)
    b.add_wing_box("desk_left/plasma_base", ox, oz, yaw,
                   -0.345, -0.095, -0.305, 0.035, DECK_Y_PX, 15.08,
                   {"up": "plasma_housing", "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})
    b.add_wing_box("desk_left/plasma_emitter_ring", ox, oz, yaw,
                   -0.31, -0.13, -0.25, -0.02, 15.08, 15.34,
                   {"up": "plasma_emitter_ring", "default": "copper_collar"}, fit_faces={"up"}, skip_faces={"down"})

    # Comms Transceiver & Antenna Mast (under Java VU pips at 15.34 & beacon at 16.77)
    b.add_wing_box("desk_left/comms_unit", ox, oz, yaw,
                   -0.422, -0.352, -0.29, 0.03, DECK_Y_PX, 15.30,
                   {"up": "comms_panel", "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})
    b.add_wing_box("desk_left/comms_antenna", ox, oz, yaw,
                   -0.398, -0.366, -0.005, 0.027, 15.30, 16.72, "brushed_metal", skip_faces={"down"})

    # Raised perimeter trim coaming around Remote Dock (clear of sliding doors & front LED)
    b.add_wing_box("desk_left/dock_coaming_rear", ox, oz, yaw,
                   -0.055, 0.385, 0.050, 0.095, DECK_Y_PX, 15.10, "deck_trim", skip_faces={"down"})
    b.add_wing_box("desk_left/dock_coaming_l", ox, oz, yaw,
                   -0.088, -0.056, -0.31, 0.040, DECK_Y_PX, 15.06, "deck_trim", skip_faces={"down"})
    b.add_wing_box("desk_left/dock_coaming_r", ox, oz, yaw,
                   0.386, 0.415, -0.31, 0.040, DECK_Y_PX, 15.06, "deck_trim", skip_faces={"down"})

    # Rear Optics switchbank recessed bed (MODE / SAT CAM / FILMS)
    b.add_wing_box("desk_left/optics_bed", ox, oz, yaw,
                   -0.40, 0.39, 0.102, 0.33, DECK_Y_PX, 14.98,
                   {"up": "optics_bezel", "default": "deck_trim"}, skip_faces={"down"})


def build_desk_right(b: ModelBuilder) -> None:
    """Zone C — Coordinate Keypad, SS-06 Gravitia Singularity Vault & Rear Alarm Visor (-45 deg)."""
    ox, oz, yaw = RIGHT_DESK_OX, RIGHT_DESK_OZ, RIGHT_DESK_YAW

    b.add_wing_box("desk_right/under_keel", ox, oz, yaw,
                   -0.39, 0.40, -0.34, 0.34, 12.60, 13.60,
                   {"down": "bottom", "default": "keel_plate"})
    # Split hull around Gravitia Vault well; pull inner edge to -0.415 -> ZERO coplanar touch with Zone B!
    b.add_wing_box("desk_right/hull_keypad", ox, oz, yaw,
                   -0.415, 0.024, -0.38, 0.38, 13.60, DECK_Y_PX,
                   {"up": "zone_tactical", "default": "hull_right"})
    b.add_wing_box("desk_right/grav_well_floor", ox, oz, yaw,
                   0.030, 0.382, -0.305, 0.245, 13.60, 14.66,
                   {"up": "gravitia_vault", "default": "carbon"}, fit_faces={"up"})
    b.add_wing_box("desk_right/hull_grav_front", ox, oz, yaw,
                   0.030, 0.425, -0.38, -0.310, 13.60, DECK_Y_PX,
                   {"up": "deck_trim", "default": "hull_right"})
    b.add_wing_box("desk_right/hull_grav_rear", ox, oz, yaw,
                   0.030, 0.425, 0.250, 0.38, 13.60, DECK_Y_PX,
                   {"up": "deck_trim", "default": "hull_right"})
    b.add_wing_box("desk_right/hull_grav_outer", ox, oz, yaw,
                   0.388, 0.425, -0.305, 0.245, 13.60, DECK_Y_PX,
                   {"up": "deck_trim", "default": "hull_right"})

    # Front wrist bolster & clamp
    b.add_wing_box("desk_right/wrist_bolster", ox, oz, yaw,
                   -0.36, 0.37, -0.44, -0.386, 13.95, 14.96,
                   {"up": "wrist_bolster", "default": "rail_bevel"})
    b.add_wing_box("desk_right/bolster_clamp", ox, oz, yaw,
                   0.375, 0.425, -0.44, -0.386, 13.85, 15.04, "bolster_clamp")

    # Outer cyan tactical rim guard (strictly inside Minecraft x >= -16.0 bound!)
    b.add_wing_box("desk_right/outer_bevel", ox, oz, yaw,
                   0.428, 0.448, -0.36, 0.36, 13.80, 15.10,
                   {"up": "accent", "default": "rail_bevel"})

    # Coordinate Keypad recessed bezel bed (y=14.72..15.20, under Java keycaps at 15.28)
    b.add_wing_box("desk_right/keypad_bed", ox, oz, yaw,
                   -0.385, -0.015, -0.305, 0.245, DECK_Y_PX, 15.20,
                   {"up": "keypad", "default": "keypad_frame"}, fit_faces={"up"}, skip_faces={"down"})

    # Gravitia Vault armored coaming rails + violet grav-coil ribs
    b.add_wing_box("desk_right/grav_rail_l", ox, oz, yaw,
                   -0.008, 0.024, -0.305, 0.245, DECK_Y_PX, 15.32, "grav_coil", skip_faces={"down"})
    b.add_wing_box("desk_right/grav_rail_r", ox, oz, yaw,
                   0.388, 0.422, -0.305, 0.245, DECK_Y_PX, 15.32, "grav_coil", skip_faces={"down"})
    b.add_wing_box("desk_right/grav_rail_f", ox, oz, yaw,
                   0.030, 0.382, -0.340, -0.310, DECK_Y_PX, 15.26, "hazard", skip_faces={"down"})

    # Wide Rear Alarm Annunciator Visor bar (directly under Java pulsing LEDs at 15.97..16.10)
    b.add_wing_box("desk_right/alarm_visor", ox, oz, yaw,
                   -0.36, 0.36, 0.255, 0.345, DECK_Y_PX, 15.92,
                   {"up": "alarm_matrix", "north": "alarm_matrix", "default": "armor"},
                   fit_faces={"up"}, skip_faces={"down"})


def build_elbows(b: ModelBuilder) -> None:
    """Articulated elbow bridges housing Left Aux Gauges (+22.5) and Right Orbital Compass (-22.5)."""
    for side_name, ox, oz, yaw, pod_tex, hinge_tex in (
        ("left", LEFT_ELBOW_OX, LEFT_ELBOW_OZ, LEFT_ELBOW_YAW, "aux_gauges", "elbow_hinge"),
        ("right", RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW, "orbital_compass", "elbow_lock_r"),
    ):
        b.add_wing_box(f"elbow/{side_name}_bridge_keel", ox, oz, yaw,
                       -0.145, 0.145, -0.22, 0.32, 12.80, 14.55,
                       {"down": "bottom", "default": "keel_plate"})
        b.add_wing_box(f"elbow/{side_name}_hinge_cap", ox, oz, yaw,
                       -0.11, 0.11, -0.27, -0.10, 14.55, 15.12,
                       {"up": hinge_tex, "default": "brushed_metal"}, fit_faces={"up"}, skip_faces={"down"})
        # Exact instrument pod centered at ly=+0.19, top y=15.56 px (matches HubRenderHelper 100%)
        b.add_wing_box(f"elbow/{side_name}_gauge_pod", ox, oz, yaw,
                       -0.09, 0.09, 0.09, 0.29, 14.55, 15.56,
                       {"up": pod_tex, "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})
        b.add_wing_box(f"elbow/{side_name}_pod_collar", ox, oz, yaw,
                       -0.095, 0.095, 0.296, 0.338, 14.55, 15.42, "copper_collar", skip_faces={"down"})


def build_towers_and_emitters(b: ModelBuilder) -> None:
    """Grounded twin main projector towers (top y=20.80) + cantilevered outer wing emitter pods (top y=18.00)."""
    # 1. Twin Main Projector Towers (Left x=20.16, Right x=-4.16; z=15.04)
    for side_name, cx, sgn in (("left", 20.16, 1.0), ("right", -4.16, -1.0)):
        cz = 15.04
        # Heavy structural support pylon grounding the tower base cleanly into the rear shoulder & exhaust pod!
        b.add_box(f"tower/{side_name}_shoulder_arm",
                  cx - 2.30 if sgn > 0 else cx - 1.50, 10.86, cz - 1.50,
                  cx + 1.50 if sgn > 0 else cx + 2.30, 12.90, cz + 1.85,
                  "bulkhead")
        # Grounded outboard stabilizer leg tying tower shoulder cleanly into floor cabling trunk!
        leg_x0 = (cx - 0.55) if sgn > 0 else (cx - 1.15)
        leg_x1 = (cx + 1.15) if sgn > 0 else (cx + 0.55)
        b.add_box(f"tower/{side_name}_rear_strut", leg_x0, 0.0, cz - 0.65, leg_x1, 10.86, cz + 1.25,
                  {"south": "pier_radiator", "default": "foot_cowl"})
        # Heavy pedestal base (y=12.90..17.10)
        b.add_box(f"tower/{side_name}_base", cx - 2.20, 12.90, cz - 1.90, cx + 2.20, 17.10, cz + 1.90,
                  {"up": "armor", "default": "tower_pedestal"}, skip_faces={"down"})
        # Tapered projector column with optical waveguide grooves (y=17.10..19.55)
        b.add_box(f"tower/{side_name}_shaft", cx - 1.55, 17.10, cz - 1.45, cx + 1.55, 19.55, cz + 1.45,
                  {"north": "pillar_emitter", "south": "pillar_emitter", "east": "waveguide_tube", "west": "waveguide_tube", "default": "armor"},
                  skip_faces={"down"})
        # Flared emitter collar crown (y=19.55..20.38)
        b.add_box(f"tower/{side_name}_collar", cx - 1.95, 19.55, cz - 1.75, cx + 1.95, 20.38, cz + 1.75,
                  {"up": "deck_trim", "default": "copper_collar"})
        # Optical Fresnel Holographic Lens Aperture Cap (top at exact y=20.80 = 1.30m)
        b.add_box(f"tower/{side_name}_lens_cap", cx - 1.40, 20.38, cz - 1.40, cx + 1.40, 20.80, cz + 1.40,
                  {"up": "holo_lens", "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})

    # 2. Compact Outer Wing Emitter Pods (u=+-1.18, v=+0.28, top y=18.00 = 1.125m)
    # Anchored via heavy armored cantilever boom directly into main tower base (ZERO floating pods!)
    for side_name, ox, oz, yaw, sgn in (
        ("left", LEFT_EMIT_OX, LEFT_EMIT_OZ, LEFT_EMIT_YAW, 1.0),
        ("right", RIGHT_EMIT_OX, RIGHT_EMIT_OZ, RIGHT_EMIT_YAW, -1.0),
    ):
        # Heavy cantilever boom arm reaching cleanly inward from pod into main tower base & rear wing shoulder
        boom_lx0 = -0.05 if sgn > 0 else -0.44
        boom_lx1 = 0.44 if sgn > 0 else 0.05
        b.add_wing_box(f"wing_emit/{side_name}_boom", ox, oz, yaw,
                       boom_lx0, boom_lx1, -0.06, 0.08, 13.60, 15.15, "bulkhead")
        # Forward stabilizer gusset tying pod cleanly to rear of desk wing
        b.add_wing_box(f"wing_emit/{side_name}_wing_tie", ox, oz, yaw,
                       -0.075, 0.075, -0.24, -0.098, 13.70, 14.85, "keel_plate")
        b.add_wing_box(f"wing_emit/{side_name}_pedestal", ox, oz, yaw,
                       -0.11, 0.11, -0.095, 0.095, 13.40, 16.50,
                       {"up": "armor", "default": "tower_pedestal"})
        b.add_wing_box(f"wing_emit/{side_name}_collar", ox, oz, yaw,
                       -0.125, 0.125, -0.105, 0.105, 16.50, 17.50,
                       {"up": "deck_trim", "default": "pillar_emitter"})
        b.add_wing_box(f"wing_emit/{side_name}_lens", ox, oz, yaw,
                       -0.090, 0.090, -0.090, 0.090, 17.50, 18.00,
                       {"up": "holo_lens", "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})


def build_rear_mainframe(b: ModelBuilder) -> None:
    """Rear armored mainframe spine, server blade bays, rear radar screen, and twin cooling exhaust pods."""
    b.add_box("rear/monolith_spine", 3.20, 2.20, 16.72, 12.80, DECK_Y_PX, 18.20,
              {"south": "monolith_column", "up": "armor", "default": "bulkhead"}, skip_faces={"down"})
    b.add_box("rear/server_rack_l", 12.88, 2.20, 16.20, 15.80, 13.50, 18.10,
              {"south": "server_blade", "east": "heatsink_vent", "default": "armor"}, fit_faces={"south"}, skip_faces={"down"})
    b.add_box("rear/server_rack_r", 0.20, 2.20, 16.20, 3.12, 13.50, 18.10,
              {"south": "server_blade", "west": "heatsink_vent", "default": "armor"}, fit_faces={"south"}, skip_faces={"down"})
    # Rear Mainframe Telemetry Radar Screen (south face at z=18.84, behind Java live bars at z=18.944)
    b.add_box("rear/telemetry_frame", 3.40, 3.80, 18.26, 12.60, 13.40, 18.84,
              {"south": "rear_radar", "default": "deck_trim"}, fit_faces={"south"})
    # Rear top crown cap & capacitor bank + armored cross-beam linking the twin towers behind the HUD
    b.add_box("rear/crown_cap", 2.40, DECK_Y_PX, 15.42, 13.60, 15.70, 18.10,
              {"up": "capacitor_bank", "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})
    b.add_box("rear/tower_bridge_beam", -1.90, 14.80, 15.55, 17.90, 15.62, 16.45,
              {"up": "deck_trim", "default": "bulkhead"})

    # Twin Rear Cooling Exhaust Pods (sits right inside u=+-0.68 => x=-2.88 / 18.88 for Java sliding louvers!)
    for side_name, x0, x1, outer_face in (
        ("left", 15.90, 18.58, "east"),
        ("right", -2.58, 0.10, "west"),
    ):
        b.add_box(f"rear/exhaust_pod_{side_name}", x0, 3.60, 15.20, x1, 10.80, 18.40,
                  {outer_face: "flank_louver", "south": "exhaust_shutter", "up": "heatsink_vent", "default": "armor"})
        b.add_box(f"rear/exhaust_mount_{side_name}", x0 + 0.30, 1.45, 15.70, x1 - 0.30, 3.60, 17.90, "keel_plate")
        b.add_box(f"rear/exhaust_top_cap_{side_name}", x0 + 0.20, 10.80, 15.50, x1 - 0.20, 12.82, 18.10, "bulkhead", skip_faces={"down"})


def build_cabling(b: ModelBuilder) -> None:
    """Organized heavy armored conduit trunks tying plinth, rear tower struts, and exhaust bays (<= 9 elements)."""
    # Twin floor power trunks running cleanly from center plinth rear into tower rear struts
    b.add_box("cabling/trunk_left_low", 16.06, 0.0, 14.30, 19.55, 0.90, 15.75, "braided_conduit")
    b.add_box("cabling/trunk_right_low", -3.55, 0.0, 14.30, -0.06, 0.90, 15.75, "braided_conduit")
    # Copper junction collars lifted 0.06px off floor so down faces never z-fight with trunks
    b.add_box("cabling/collar_left_low", 17.20, 0.06, 14.18, 18.10, 1.04, 15.87, "copper")
    b.add_box("cabling/collar_right_low", -2.10, 0.06, 14.18, -1.20, 1.04, 15.87, "copper")
    # Twin diagonal floor conduits connecting center plinth forward sides cleanly to wing piers
    b.add_wing_box("cabling/pier_feed_left", LEFT_ELBOW_OX, LEFT_ELBOW_OZ, LEFT_ELBOW_YAW,
                   -0.22, 0.22, 0.26, 0.36, 0.0, 0.72, "braided_conduit")
    b.add_wing_box("cabling/pier_feed_right", RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW,
                   -0.22, 0.22, 0.26, 0.36, 0.0, 0.72, "braided_conduit")
    # Rear spine horizontal busbar tying server racks together
    b.add_box("cabling/rear_busbar", 0.40, 13.56, 17.30, 15.60, 14.35, 18.08, "front_busbar")


def build_purposeful_details(b: ModelBuilder) -> None:
    """Phase 5 purposeful architectural accents (keeps total well under 250 elements)."""
    # 1. Twin copper end caps flanking Zone B rear sub-screen
    b.add_box("detail/sub_screen_cap_l", 15.42, DECK_Y_PX, 14.38, 15.90, 15.92, 15.30, "copper_collar", skip_faces={"down"})
    b.add_box("detail/sub_screen_cap_r", 0.10, DECK_Y_PX, 14.38, 0.58, 15.92, 15.30, "copper_collar", skip_faces={"down"})
    # 2. Rear armored status indicator bars above telemetry radar
    b.add_box("detail/rear_beacon_l", 3.60, 13.52, 18.28, 6.80, 14.18, 18.78, "accent")
    b.add_box("detail/rear_beacon_r", 9.20, 13.52, 18.28, 12.40, 14.18, 18.78, "accent")
    # 3. Heavy deck tie-down clamps on Zone B under-keel flanks
    b.add_box("detail/keel_clamp_l", 15.56, 12.50, 5.20, 16.02, 13.45, 7.60, "bolster_clamp")
    b.add_box("detail/keel_clamp_r", -0.02, 12.50, 5.20, 0.44, 13.45, 7.60, "bolster_clamp")
    # 4. Twin armored optical dorsal fins & front indicator strips on main projector towers
    for side_name, cx in (("left", 20.16), ("right", -4.16)):
        b.add_box(f"detail/tower_{side_name}_fin", cx - 0.35, 17.20, 16.56, cx + 0.35, 19.80, 17.30, "rail_bevel")
        b.add_box(f"detail/tower_{side_name}_accent", cx - 1.65, 16.20, 12.78, cx + 1.65, 16.75, 13.08, "accent")
    # 5. Subtle front hazard corner strips on reactor window sill flanks
    b.add_box("detail/reactor_hazard_l", 1.40, 2.22, 10.22, 3.60, 2.82, 10.54, "hazard")
    b.add_box("detail/reactor_hazard_r", 12.40, 2.22, 10.22, 14.60, 2.82, 10.54, "hazard")


def build_console_model(include_details: bool = False) -> dict[str, Any]:
    b = ModelBuilder()
    build_base_and_piers(b)
    build_reactor_core_bay(b)
    build_desk_center(b)
    build_desk_left(b)
    build_desk_right(b)
    build_elbows(b)
    build_towers_and_emitters(b)
    build_rear_mainframe(b)
    build_cabling(b)

    if include_details:
        build_purposeful_details(b)

    textures: dict[str, str] = {"particle": "control_your_star:block/orbital_console_armor"}
    for key in ALL_MODEL_KEYS:
        textures[key] = f"control_your_star:block/orbital_console_{key}"

    return {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:cutout",
        "textures": textures,
        "display": DISPLAY_SPEC,
        "elements": b.elements,
    }


def build_variant_models() -> tuple[dict[str, Any], dict[str, Any]]:
    linked = {
        "parent": "control_your_star:block/orbital_console",
        "textures": {
            "top": "control_your_star:block/orbital_console_top_linked",
            "accent": "control_your_star:block/orbital_console_accent_linked",
            "server_blade": "control_your_star:block/orbital_console_server_blade_linked",
            "rear_radar": "control_your_star:block/orbital_console_rear_radar_linked",
        },
    }
    armed = {
        "parent": "control_your_star:block/orbital_console",
        "textures": {
            "top": "control_your_star:block/orbital_console_top_armed",
            "accent": "control_your_star:block/orbital_console_accent_armed",
            "server_blade": "control_your_star:block/orbital_console_server_blade_armed",
            "rear_radar": "control_your_star:block/orbital_console_rear_radar_armed",
            "flank_louver": "control_your_star:block/orbital_console_flank_louver_armed",
            "alarm_matrix": "control_your_star:block/orbital_console_alarm_matrix_armed",
            "sub_screen": "control_your_star:block/orbital_console_sub_screen_armed",
        },
    }
    return linked, armed


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=str(MODELS_DIR / "orbital_console.json"))
    ap.add_argument("--details", action="store_true", help="Include Phase 5 architectural details")
    ap.add_argument("--write-variants", action="store_true", help="Also write _linked.json and _armed.json")
    args = ap.parse_args()

    model = build_console_model(include_details=args.details)
    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {out_path} ({len(model['elements'])} elements, {len(model['textures'])} texture keys)")

    if args.write_variants:
        linked, armed = build_variant_models()
        (out_path.parent / "orbital_console_linked.json").write_text(json.dumps(linked, indent=2) + "\n", encoding="utf-8")
        (out_path.parent / "orbital_console_armed.json").write_text(json.dumps(armed, indent=2) + "\n", encoding="utf-8")
        print("Wrote orbital_console_linked.json and orbital_console_armed.json")


if __name__ == "__main__":
    main()

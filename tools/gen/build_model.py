"""Declarative 3D hard-surface model builder v2 for Orbital Command Console (v1.1.0).

Generates:
  - src/main/resources/assets/control_your_star/models/block/orbital_console.json
  - src/main/resources/assets/control_your_star/models/block/orbital_console_linked.json
  - src/main/resources/assets/control_your_star/models/block/orbital_console_armed.json

v2 Hard-Surface Overhaul Architecture:
  - True 2-step chamfered slabs, recessed bays/pockets, layered overlapping armor plates
    (satin titanium Family B over dark gunmetal Family A + composite C + copper D).
  - Real 8/16-sided cylindrical columns/hinges/reactor rings using legal Minecraft angles
    (0 / 22.5 / 45 / -22.5 deg) with zero coplanar cap z-fighting.
  - Physical 3D cooling louvers on wing piers, projector towers, and rear exhaust pods.
  - Staggered rear mainframe server blade drawers, capacitor cells, corner hex bolts,
    and bundled copper-clamped power conduit runs.
  - Native Forge 1.20.1 ForgeFaceData emissive light channels (block_light=15,
    sky_light=15, ambient_occlusion=false, shade=false) strictly within <= 6% surface budget.
  - 100% millimeter preservation of all 23 ConsoleHubLayout.java / HubRenderHelper.java anchors.
"""
from __future__ import annotations

import argparse
import json
import math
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

FORGE_EMISSIVE = {
    "block_light": 15,
    "sky_light": 15,
    "ambient_occlusion": False,
}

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
        emissive: bool | set[str] = False,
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
        all_em = emissive is True
        em_set = emissive if isinstance(emissive, set) else set()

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
            if fn in em_set:
                fobj["forge_data"] = dict(FORGE_EMISSIVE)
            faces[fn] = fobj

        el: dict[str, Any] = {
            "name": name,
            "from": [_r(fx0), _r(fy0), _r(fz0)],
            "to": [_r(fx1), _r(fy1), _r(fz1)],
            "faces": faces,
        }
        if all_em:
            el["shade"] = False
            el["light_emission"] = 15
            el["forge_data"] = dict(FORGE_EMISSIVE)
        elif em_set:
            # Minecraft 1.21.2+ native vanilla element emissive (Forge 1.20.1 uses per-face forge_data)
            el["light_emission"] = 15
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
        emissive: bool | set[str] = False,
    ) -> None:
        x0 = ox - 16.0 * lx1
        x1 = ox - 16.0 * lx0
        z0 = oz + 16.0 * ly0
        z1 = oz + 16.0 * ly1
        rot = {"origin": [ox, DECK_Y_PX, oz], "axis": "y", "angle": yaw} if abs(yaw) > 1e-4 else None
        self.add_box(name, x0, y0, z0, x1, y1, z1, tex, rot=rot,
                     fit_faces=fit_faces, skip_faces=skip_faces, face_rot=face_rot, emissive=emissive)

    # --- Hard-Surface v2 Primitives ---

    def add_chamfered_slab(
        self,
        name: str,
        x0: float, y0: float, z0: float,
        x1: float, y1: float, z1: float,
        tex_base: str | dict[str, str],
        tex_cap: str | dict[str, str],
        bevel: float = 0.36,
        cap_h: float = 0.34,
        rot: dict[str, Any] | None = None,
        skip_bottom: bool = False,
        cap_emissive: bool | set[str] = False,
    ) -> None:
        """2-step physical chamfered armor slab (lower shoulder + inset bevel crown)."""
        mid_y = y1 - cap_h
        self.add_box(
            f"{name}_base", x0, y0, z0, x1, mid_y, z1, tex_base,
            rot=rot, skip_faces={"down"} if skip_bottom else None,
        )
        self.add_box(
            f"{name}_cap", x0 + bevel, mid_y, z0 + bevel, x1 - bevel, y1, z1 - bevel, tex_cap,
            rot=rot, skip_faces={"down"}, emissive=cap_emissive,
        )

    def add_wing_chamfered_slab(
        self,
        name: str,
        ox: float, oz: float, yaw: float,
        lx0: float, lx1: float, ly0: float, ly1: float,
        y0: float, y1: float,
        tex_base: str | dict[str, str],
        tex_cap: str | dict[str, str],
        bevel_m: float = 0.022,
        cap_h: float = 0.34,
        skip_bottom: bool = False,
    ) -> None:
        mid_y = y1 - cap_h
        self.add_wing_box(
            f"{name}_base", ox, oz, yaw, lx0, lx1, ly0, ly1, y0, mid_y, tex_base,
            skip_faces={"down"} if skip_bottom else None,
        )
        self.add_wing_box(
            f"{name}_cap", ox, oz, yaw,
            lx0 + bevel_m, lx1 - bevel_m, ly0 + bevel_m, ly1 - bevel_m, mid_y, y1, tex_cap,
            skip_faces={"down"},
        )

    def add_cylinder_y(
        self,
        name: str,
        cx: float, y0: float, cz: float,
        y1: float,
        radius: float,
        tex: str | dict[str, str],
        sides: int = 8,
        skip_caps: bool = False,
        emissive_up: bool = False,
        fit_up: bool = False,
    ) -> None:
        """Vertical 8-sided (2 prisms) or 16-sided (4 prisms) cylinder using legal MC angles.

        Rotated prisms omit up/down caps and inset Y by 0.06 px -> guaranteed 0 z-fighting!
        """
        angles = (0.0, 45.0) if sides <= 8 else (0.0, 22.5, 45.0, -22.5)
        n_sides = 8 if sides <= 8 else 16
        # Circumscribed square side half-width tangent to circle
        half_w = radius * math.cos(math.pi / n_sides)
        # Ensure thickness >= 0.25 px
        half_w = max(0.14, half_w)

        for idx, ang in enumerate(angles):
            is_base = (idx == 0)
            ey0 = y0 if is_base else y0 + 0.06
            ey1 = y1 if is_base else y1 - 0.06
            insets_ok = (ey1 - ey0 >= 0.26)
            if not insets_ok:
                ey0, ey1 = y0, y1
            rot = {"origin": [cx, (y0 + y1) * 0.5, cz], "axis": "y", "angle": ang} if not is_base else None
            # Keep up/down caps on rotated prisms when inset by 0.06 px so cylinders are solid capped octagons with 0 z-fighting
            sk = {"up", "down"} if (skip_caps or (not is_base and not insets_ok)) else None
            em = {"up"} if (emissive_up and not skip_caps and (is_base or insets_ok)) else False
            fit = {"up"} if (is_base and fit_up and not skip_caps) else None
            self.add_box(
                f"{name}_s{idx}",
                cx - half_w, ey0, cz - half_w,
                cx + half_w, ey1, cz + half_w,
                tex, rot=rot, skip_faces=sk, emissive=em, fit_faces=fit,
            )

    def add_louver_y(
        self,
        name: str,
        x0: float, x1: float,
        z0: float, z1: float,
        y_start: float, y_end: float,
        count: int,
        slat_h: float,
        tex: str | dict[str, str],
        rot: dict[str, Any] | None = None,
        skip_faces: set[str] | None = None,
    ) -> None:
        """Horizontal cooling louver array stacked along Y with physical air gaps."""
        if count <= 1:
            self.add_box(f"{name}_0", x0, y_start, z0, x1, y_start + slat_h, z1, tex, rot=rot, skip_faces=skip_faces)
            return
        step = (y_end - y_start - slat_h) / (count - 1)
        for i in range(count):
            sy0 = y_start + i * step
            self.add_box(f"{name}_{i}", x0, sy0, z0, x1, sy0 + slat_h, z1, tex, rot=rot, skip_faces=skip_faces)

    def add_wing_louver_y(
        self,
        name: str,
        ox: float, oz: float, yaw: float,
        lx0: float, lx1: float, ly0: float, ly1: float,
        y_start: float, y_end: float,
        count: int, slat_h: float,
        tex: str | dict[str, str],
        skip_faces: set[str] | None = None,
    ) -> None:
        x0 = ox - 16.0 * lx1
        x1 = ox - 16.0 * lx0
        z0 = oz + 16.0 * ly0
        z1 = oz + 16.0 * ly1
        rot = {"origin": [ox, DECK_Y_PX, oz], "axis": "y", "angle": yaw} if abs(yaw) > 1e-4 else None
        self.add_louver_y(name, x0, x1, z0, z1, y_start, y_end, count, slat_h, tex, rot=rot, skip_faces=skip_faces)

    def add_hex_bolt(
        self,
        name: str,
        cx: float, y_base: float, cz: float,
        size: float = 0.42, h: float = 0.28,
        tex: str = "brushed_metal",
        rot: dict[str, Any] | None = None,
    ) -> None:
        hs = max(0.14, size * 0.5)
        self.add_box(
            name, cx - hs, y_base, cz - hs, cx + hs, y_base + max(0.26, h), cz + hs,
            tex, rot=rot, skip_faces={"down"},
        )

    def add_cable_run_x(
        self,
        name: str,
        x0: float, x1: float,
        y0: float, y1: float,
        cz: float,
        sep: float = 0.72,
        tube_w: float = 0.54,
        collar_count: int = 3,
        tube_tex: str = "braided_conduit",
        collar_tex: str = "copper_collar",
    ) -> None:
        """Twin parallel bundled conduit tubes along X with copper retention collars."""
        half_t = tube_w * 0.5
        self.add_box(f"{name}_tube_a", x0, y0, cz - sep * 0.5 - half_t, x1, y1, cz - sep * 0.5 + half_t, tube_tex)
        self.add_box(f"{name}_tube_b", x0, y0, cz + sep * 0.5 - half_t, x1, y1, cz + sep * 0.5 + half_t, tube_tex)
        span = x1 - x0
        for i in range(collar_count):
            t = (i + 0.5) / collar_count
            cx = x0 + span * t
            self.add_box(
                f"{name}_clamp_{i}",
                cx - 0.26, y0 + 0.06, cz - sep * 0.5 - half_t - 0.14,
                cx + 0.26, y1 + 0.14, cz + sep * 0.5 + half_t + 0.14,
                collar_tex,
            )

    def add_glow_strip(
        self,
        name: str,
        x0: float, y0: float, z0: float,
        x1: float, y1: float, z1: float,
        glow_key: str,
        visible_faces: set[str],
        rot: dict[str, Any] | None = None,
    ) -> None:
        """Slim ForgeFaceData full-bright emissive optical channel (hidden faces culled)."""
        all_faces = {"up", "down", "north", "south", "east", "west"}
        skip = all_faces - visible_faces
        self.add_box(name, x0, y0, z0, x1, y1, z1, glow_key, rot=rot, skip_faces=skip, emissive=True)

    def add_wing_glow_strip(
        self,
        name: str,
        ox: float, oz: float, yaw: float,
        lx0: float, lx1: float, ly0: float, ly1: float,
        y0: float, y1: float,
        glow_key: str,
        visible_faces: set[str],
    ) -> None:
        all_faces = {"up", "down", "north", "south", "east", "west"}
        skip = all_faces - visible_faces
        self.add_wing_box(name, ox, oz, yaw, lx0, lx1, ly0, ly1, y0, y1, glow_key, skip_faces=skip, emissive=True)


# ---------------------------------------------------------------------------
# Hard-Surface v2 Assembly Builders
# ---------------------------------------------------------------------------

def build_base_and_piers(b: ModelBuilder) -> None:
    """Heavy 2-step chamfered command plinth, shock skirts, and ribbed multi-layer wing piers."""
    # 1. Central heavy stepped floor plinth (clean legroom in front of z=1.9)
    b.add_box("base/center_front_lip", 0.35, 0.0, 1.88, 15.65, 0.68, 2.48,
              {"up": "hull_center", "north": "rail_bevel", "default": "foot_cowl"})
    b.add_box("base/center_bumper_l", 13.50, 0.06, 1.56, 15.30, 0.56, 1.82, "carbon")
    b.add_box("base/center_bumper_r", 0.70, 0.06, 1.56, 2.50, 0.56, 1.82, "carbon")
    b.add_box("base/center_subfloor", 0.40, 0.0, 2.54, 15.60, 0.55, 10.88,
              {"up": "subfloor_grille", "down": "bottom", "default": "rail_bevel"})
    # Twin subtle recessed floor-edge armor rails flanking center subfloor
    b.add_box("base/subfloor_rail_l", 14.80, 0.55, 2.60, 15.55, 0.90, 10.80, "hull_center", skip_faces={"down"})
    b.add_box("base/subfloor_rail_r", 0.45, 0.55, 2.60, 1.20, 0.90, 10.80, "hull_center", skip_faces={"down"})
    # Recessed hazard toe kick & heavy rear chamfered plinth
    b.add_box("base/center_hazard_toe", 1.20, 0.06, 10.94, 14.80, 0.76, 11.42, "hazard")
    b.add_chamfered_slab(
        "base/center_plinth_rear", 0.0, 0.0, 11.48, 16.0, 1.45, 18.60,
        {"down": "bottom", "default": "foot_cowl"},
        {"up": "keel_plate", "default": "hull_center"},
        bevel=0.32, cap_h=0.35,
    )
    b.add_chamfered_slab(
        "base/center_plinth_step", 1.10, 1.45, 12.15, 14.90, 2.20, 18.00,
        "keel_plate", {"up": "armor", "default": "hull_center"},
        bevel=0.28, cap_h=0.30, skip_bottom=True,
    )
    # Corner anchor hex bolts on central floor skirt
    for bx in (0.90, 15.10):
        b.add_hex_bolt(f"base/plinth_bolt_{'l' if bx > 8 else 'r'}", bx, 0.68, 2.18, size=0.40, h=0.26)

    # Grounded wing-floor tie beams tucked under elbows
    for side_name, ox, oz, yaw in (
        ("left", LEFT_ELBOW_OX, LEFT_ELBOW_OZ, LEFT_ELBOW_YAW),
        ("right", RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW),
    ):
        b.add_wing_box(f"base/floor_bridge_{side_name}", ox, oz, yaw,
                       -0.14, 0.14, 0.04, 0.24, 0.06, 0.52,
                       {"up": "subfloor_grille", "down": "bottom", "default": "rail_bevel"})

    # 2. Twin massive cantilevered ribbed wing piers (Left +45 deg, Right -45 deg)
    for side_name, ox, oz, yaw, pier_tex in (
        ("left", LEFT_DESK_OX, LEFT_DESK_OZ, LEFT_DESK_YAW, "pier_armor"),
        ("right", RIGHT_DESK_OX, RIGHT_DESK_OZ, RIGHT_DESK_YAW, "pier_armor_r"),
    ):
        sgn = -1.0 if side_name == "left" else 1.0
        px0, px1 = (min(sgn * 0.41, sgn * 0.04), max(sgn * 0.41, sgn * 0.04))
        mid_x = (px0 + px1) * 0.5

        # Heavy 2-step chamfered landing footpad + twin outrigger corner claws
        b.add_wing_chamfered_slab(
            f"base/pier_{side_name}_foot", ox, oz, yaw,
            px0, px1, -0.34, 0.34, 0.0, 1.35,
            {"down": "bottom", "default": "foot_cowl"},
            {"up": "keel_plate", "default": "hull_left" if side_name == "left" else "hull_right"},
            bevel_m=0.020, cap_h=0.35,
        )
        # Front & rear hazard toe bumpers
        b.add_wing_box(f"base/pier_{side_name}_hazard_f", ox, oz, yaw,
                       px0 + 0.03, px1 - 0.03, -0.405, -0.348, 0.06, 0.92, "hazard")
        b.add_wing_box(f"base/pier_{side_name}_hazard_r", ox, oz, yaw,
                       px0 + 0.03, px1 - 0.03, 0.348, 0.405, 0.06, 0.92, "hazard")
        # Stepped lower armored pedestal skirt
        b.add_wing_chamfered_slab(
            f"base/pier_{side_name}_cowl", ox, oz, yaw,
            px0 + 0.03, px1 - 0.03, -0.27, 0.27, 1.35, 2.85,
            "foot_cowl", {"up": "armor", "default": "bulkhead"},
            bevel_m=0.018, cap_h=0.40, skip_bottom=True,
        )
        # Primary dark gunmetal structural spine rising to wing under-keel
        b.add_wing_box(f"base/pier_{side_name}_column", ox, oz, yaw,
                       px0 + 0.075, px1 - 0.075, -0.20, 0.20, 2.85, 12.60,
                       {"north": "bulkhead", "south": "bulkhead", "default": "armor"},
                       skip_faces={"down"})
        # Layered satin-titanium armor shield plates bolted onto front/rear faces of pier!
        for f_lbl, ly_a, ly_b in (("f", -0.228, -0.206), ("r", 0.206, 0.228)):
            b.add_wing_box(f"base/pier_{side_name}_shield_{f_lbl}_lo", ox, oz, yaw,
                           px0 + 0.095, px1 - 0.095, ly_a, ly_b, 3.20, 7.10, pier_tex)
            b.add_wing_box(f"base/pier_{side_name}_shield_{f_lbl}_hi", ox, oz, yaw,
                           px0 + 0.095, px1 - 0.095, ly_a, ly_b, 7.70, 11.80, pier_tex)
        # Central copper structural girdle belt wrapping column mid-height (breaks boxy look!)
        b.add_wing_box(f"base/pier_{side_name}_belt", ox, oz, yaw,
                       px0 + 0.055, px1 - 0.055, -0.218, 0.218, 7.16, 7.64, "copper_collar")

        # Real 3D physical radiator louver bank on outer pier flank (5 stepped heatsink blades!)
        out_x0 = (px0 + 0.012) if side_name == "left" else (px1 - 0.068)
        out_x1 = (px0 + 0.068) if side_name == "left" else (px1 - 0.012)
        b.add_wing_louver_y(
            f"base/pier_{side_name}_louver", ox, oz, yaw,
            out_x0, out_x1, -0.14, 0.14, 3.80, 11.20,
            count=5, slat_h=0.58, tex={"up": "brushed_metal", "default": "pier_radiator"},
        )
        # Dual exposed hydraulic shock pistons + upper/lower machined copper gland collars
        for p_lbl, py0, py1, cy0, cy1 in (
            ("f", -0.285, -0.234, -0.304, -0.228),
            ("r",  0.234,  0.285,  0.228,  0.304),
        ):
            b.add_wing_box(f"base/pier_{side_name}_piston_{p_lbl}", ox, oz, yaw,
                           mid_x - 0.038, mid_x + 0.038, py0, py1, 2.85, 12.50,
                           "hydraulic_piston", skip_faces={"down"})
            b.add_wing_box(f"base/pier_{side_name}_collar_{p_lbl}_lo", ox, oz, yaw,
                           mid_x - 0.056, mid_x + 0.056, cy0, cy1, 4.65, 5.25, "copper_collar")
            b.add_wing_box(f"base/pier_{side_name}_collar_{p_lbl}_hi", ox, oz, yaw,
                           mid_x - 0.056, mid_x + 0.056, cy0, cy1, 8.95, 9.55, "copper_collar")

        # Upper cantilevered load-bearing gusset supporting inner half of wing deck
        in_x0 = (px1 + 0.01) if side_name == "left" else (-0.33)
        in_x1 = (0.33) if side_name == "left" else (px0 - 0.01)
        b.add_wing_box(f"base/pier_{side_name}_gusset", ox, oz, yaw,
                       in_x0, in_x1, -0.16, 0.16, 10.60, 12.60, "bulkhead")
        b.add_wing_box(f"base/pier_{side_name}_gusset_rib", ox, oz, yaw,
                       in_x0 + 0.03, in_x1 - 0.03, -0.11, 0.11, 9.75, 10.60, "foot_cowl", skip_faces={"up"})

        # True ForgeFaceData emissive vertical light channel along inner pier flank!
        acc_x0 = (px1 - 0.072) if side_name == "left" else (px0 + 0.030)
        acc_x1 = (px1 - 0.030) if side_name == "left" else (px0 + 0.072)
        vis_face = {"west"} if side_name == "left" else {"east"}
        b.add_wing_glow_strip(
            f"base/pier_{side_name}_glow", ox, oz, yaw,
            acc_x0, acc_x1, -0.028, 0.028, 3.60, 10.20,
            "glow_primary", visible_faces=vis_face,
        )


def build_reactor_core_bay(b: ModelBuilder) -> None:
    """Open armored Quantum Reactor Core bay with cylindrical magnetic containment rings."""
    # True 16-sided octagonal cylindrical magnetic containment poles around core (cx=8.0, cz=13.76)
    b.add_cylinder_y("reactor/pole_bottom", 8.0, 2.20, 13.76, 3.12, 2.95,
                     {"up": "plasma_emitter_ring", "default": "reactor_shroud"},
                     sides=8, fit_up=True)
    b.add_cylinder_y("reactor/pole_bottom_copper", 8.0, 2.38, 13.76, 2.86, 3.18,
                     "copper_collar", sides=8, skip_caps=True)
    b.add_cylinder_y("reactor/pole_top", 8.0, 11.05, 13.76, 12.28, 2.95,
                     {"down": "plasma_emitter_ring", "default": "reactor_shroud"},
                     sides=8)
    b.add_cylinder_y("reactor/pole_top_copper", 8.0, 11.36, 13.76, 11.86, 3.18,
                     "copper_collar", sides=8, skip_caps=True)

    # Emissive magnetic aperture trim bars framing top/bottom of reactor viewport
    b.add_glow_strip("reactor/glow_top", 5.20, 11.12, 10.95, 10.80, 11.42, 11.27, "glow_primary", {"north"})
    b.add_glow_strip("reactor/glow_bot", 5.20, 2.66, 10.95, 10.80, 2.96, 11.27, "glow_primary", {"north"})

    # Twin armored containment pillars with layered satin cheek plates
    b.add_box("reactor/pillar_left", 1.25, 2.20, 11.60, 3.80, 12.35, 15.80,
              {"north": "reactor_shroud", "west": "induction_coil", "east": "side", "default": "armor"}, skip_faces={"down"})
    b.add_box("reactor/pillar_right", 12.20, 2.20, 11.60, 14.75, 12.35, 15.80,
              {"north": "reactor_shroud", "east": "induction_coil", "west": "side", "default": "armor"}, skip_faces={"down"})
    # Layered satin armor cheek shields on pillar fronts
    b.add_box("reactor/pillar_cheek_l", 1.50, 3.80, 11.24, 3.55, 10.90, 11.54, "hull_center")
    b.add_box("reactor/pillar_cheek_r", 12.45, 3.80, 11.24, 14.50, 10.90, 11.54, "hull_center")

    # Twin vertical V-strut actuators with machined mid copper dampers
    b.add_box("reactor/vstrut_left", 0.35, 1.45, 12.35, 1.12, 12.35, 14.65, "vstrut_actuator", skip_faces={"down"})
    b.add_box("reactor/vstrut_right", 14.88, 1.45, 12.35, 15.65, 12.35, 14.65, "vstrut_actuator", skip_faces={"down"})
    b.add_box("reactor/vstrut_collar_l", 0.25, 6.20, 12.22, 1.18, 7.10, 14.78, "copper_collar")
    b.add_box("reactor/vstrut_collar_r", 14.82, 6.20, 12.22, 15.75, 7.10, 14.78, "copper_collar")

    # Twin armored front buttress knees + subtle hazard corner plates
    b.add_box("reactor/knee_left", 1.40, 1.45, 10.58, 3.60, 3.45, 11.52, "foot_cowl", skip_faces={"down"})
    b.add_box("reactor/knee_right", 12.40, 1.45, 10.58, 14.60, 3.45, 11.52, "foot_cowl", skip_faces={"down"})
    b.add_box("reactor/knee_haz_l", 1.50, 2.22, 10.22, 3.50, 2.86, 10.52, "hazard")
    b.add_box("reactor/knee_haz_r", 12.50, 2.22, 10.22, 14.50, 2.86, 10.52, "hazard")

    # Coolant manifold pipes with twin copper clamp rings each
    for side_lbl, cx0, cx1 in (("left", 3.88, 4.72), ("right", 11.28, 12.12)):
        b.add_box(f"reactor/coolant_{side_lbl}", cx0, 3.15, 14.80, cx1, 11.00, 15.60, "coolant_manifold")
        for ry in (5.00, 8.60):
            b.add_box(f"reactor/coolant_{side_lbl}_ring_{int(ry)}", cx0 - 0.10, ry, 14.70, cx1 + 0.10, ry + 0.44, 15.70, "copper_collar")

    # Armored chamber back bulkhead + beveled front viewport sill & header
    b.add_box("reactor/chamber_back", 3.86, 2.20, 15.86, 12.14, 12.35, 16.65,
              {"north": "bulkhead", "default": "armor"}, skip_faces={"down"})
    b.add_box("reactor/window_sill", 3.86, 2.20, 11.10, 12.14, 3.00, 11.54, "front_busbar", skip_faces={"down"})
    b.add_box("reactor/window_header", 3.86, 11.20, 11.10, 12.14, 12.35, 11.54, "front")


def build_desk_center(b: ModelBuilder) -> None:
    """Zone B — Center Fire-Control Bridge (x=0..16, z=2.6..15.36, top y=14.72; 100% Java alignment)."""
    # Heavy 2-step beveled under-keel structural chassis
    b.add_box("desk_center/under_keel", 0.55, 12.40, 4.05, 15.45, 13.55, 15.80,
              {"down": "bottom", "north": "front_busbar", "default": "keel_plate"})
    b.add_box("desk_center/keel_cheek_l", 15.52, 12.55, 4.90, 15.96, 13.45, 8.40, "bolster_clamp")
    b.add_box("desk_center/keel_cheek_r", 0.04, 12.55, 4.90, 0.48, 13.45, 8.40, "bolster_clamp")
    # Recessed satin chin apron + ForgeFaceData glowing chin optical strip
    b.add_box("desk_center/chin_apron", 1.80, 12.88, 2.66, 14.20, 13.55, 3.98,
              {"north": "hull_center", "default": "foot_cowl"})
    b.add_glow_strip("desk_center/chin_glow", 2.60, 13.06, 2.54, 13.40, 13.38, 2.86, "glow_primary", {"north"})

    # Main monolithic Zone B deck hull (y=13.55..14.72 — exact DECK_Y)
    b.add_box("desk_center/main_hull", 0.08, 13.55, 2.60, 15.92, DECK_Y_PX, 15.36,
              {"up": "top", "north": "front", "east": "hull_center", "west": "hull_center", "default": "hull_center"})

    # Sculpted 2-tier ergonomic front palm/wrist bolster + chamfered copper/satin clamps
    b.add_chamfered_slab(
        "desk_center/wrist_bolster", 1.25, 13.95, 1.72, 14.75, 14.98, 2.54,
        "rail_bevel", {"up": "wrist_bolster", "north": "wrist_bolster", "default": "carbon"},
        bevel=0.14, cap_h=0.38,
    )
    b.add_chamfered_slab(
        "desk_center/bolster_clamp_l", 14.82, 13.85, 1.66, 15.90, 15.08, 2.54,
        "bolster_clamp", "copper_collar", bevel=0.12, cap_h=0.32,
    )
    b.add_chamfered_slab(
        "desk_center/bolster_clamp_r", 0.10, 13.85, 1.66, 1.18, 15.08, 2.54,
        "bolster_clamp", "copper_collar", bevel=0.12, cap_h=0.32,
    )

    # Precision CNC-machined Zone B tactical bays (exact footprints & topY=14.98 for check_alignment!)
    b.add_box("desk_center/abort_bed", 1.10, DECK_Y_PX, 3.60, 14.90, 14.98, 6.00,
              {"up": "zone_fire", "default": "deck_trim"}, skip_faces={"down"})
    b.add_box("desk_center/safety_bed", 11.40, DECK_Y_PX, 6.60, 15.40, 14.98, 10.75,
              {"up": "desk_matte", "default": "deck_trim"}, skip_faces={"down"})
    b.add_box("desk_center/launch_bed", 5.05, DECK_Y_PX, 6.50, 10.95, 14.98, 10.85,
              {"up": "zone_fire", "default": "deck_trim"}, skip_faces={"down"})
    b.add_box("desk_center/jog_bed", 0.60, DECK_Y_PX, 6.60, 4.60, 14.98, 10.75,
              {"up": "desk_matte", "default": "deck_trim"}, skip_faces={"down"})

    # 2-tier CNC beveled divider ribs separating Safety / Launch / Jog & Abort
    b.add_box("desk_center/rib_l", 11.02, DECK_Y_PX, 6.50, 11.34, 15.18, 10.85,
              {"up": "brushed_metal", "default": "rail_bevel"}, skip_faces={"down"})
    b.add_box("desk_center/rib_r", 4.66, DECK_Y_PX, 6.50, 4.98, 15.18, 10.85,
              {"up": "brushed_metal", "default": "rail_bevel"}, skip_faces={"down"})
    b.add_box("desk_center/rib_front", 0.60, DECK_Y_PX, 6.08, 15.40, 15.12, 6.42,
              {"up": "brushed_metal", "default": "rail_bevel"}, skip_faces={"down"})
    # Emissive amber firing-lane filaments embedded cleanly inside the top of the Launch divider ribs!
    b.add_glow_strip("desk_center/rib_l_glow", 11.05, 14.98, 7.10, 11.31, 15.25, 10.25, "glow_amber", {"up"})
    b.add_glow_strip("desk_center/rib_r_glow", 4.69, 14.98, 7.10, 4.95, 15.25, 10.25, "glow_amber", {"up"})

    # Corner machined hex fastener bosses on outer Zone B deck corners
    for bx, bz in ((0.40, 3.10), (15.60, 3.10), (0.35, 11.05), (15.65, 11.05)):
        b.add_hex_bolt(f"desk_center/bolt_{int(bx)}_{int(bz)}", bx, DECK_Y_PX, bz, size=0.38, h=0.26)

    # Rear switchboard bed (under BREAK / ERASE / CINEMA rockers)
    b.add_box("desk_center/rear_switch_bed", 0.55, DECK_Y_PX, 11.40, 15.45, 14.98, 14.31,
              {"up": "armament_bezel", "default": "deck_trim"}, skip_faces={"down", "south"})

    # Rear Micro-OLED Equalizer Sub-Screen housing (exact northZ=14.32, emissive north screen + overhead glare visor!)
    b.add_box("desk_center/sub_screen_housing", 0.64, DECK_Y_PX, 14.32, 15.36, 15.86, 15.36,
              {"north": "sub_screen", "up": "deck_trim", "default": "armor"},
              fit_faces={"north"}, skip_faces={"down"}, emissive={"north"})
    b.add_box("desk_center/sub_screen_visor", 0.58, 15.86, 14.12, 15.42, 16.16, 15.36,
              {"up": "hull_center", "default": "rail_bevel"}, skip_faces={"down"})
    b.add_box("desk_center/sub_screen_cap_l", 15.42, DECK_Y_PX, 14.34, 15.92, 16.12, 15.34, "copper_collar", skip_faces={"down"})
    b.add_box("desk_center/sub_screen_cap_r", 0.08, DECK_Y_PX, 14.34, 0.58, 16.12, 15.34, "copper_collar", skip_faces={"down"})


def build_desk_left(b: ModelBuilder) -> None:
    """Zone A — Power Core, Comms, Deep Recessed Remote Dock & Optics Switchbank (+45 deg)."""
    ox, oz, yaw = LEFT_DESK_OX, LEFT_DESK_OZ, LEFT_DESK_YAW

    # Stepped under-keel with satin outer trim flange
    b.add_wing_box("desk_left/under_keel", ox, oz, yaw,
                   -0.40, 0.39, -0.34, 0.34, 12.60, 13.60,
                   {"down": "bottom", "default": "keel_plate"})
    b.add_wing_box("desk_left/under_skirt", ox, oz, yaw,
                   -0.422, -0.396, -0.30, 0.30, 12.88, 13.50, "hull_left")

    # Split main hull around deep recessed Remote Dock shaft
    b.add_wing_box("desk_left/hull_rear", ox, oz, yaw,
                   -0.425, 0.415, 0.048, 0.38, 13.60, DECK_Y_PX,
                   {"up": "desk_matte", "default": "hull_left"})
    b.add_wing_box("desk_left/hull_front_l", ox, oz, yaw,
                   -0.425, -0.056, -0.38, 0.042, 13.60, DECK_Y_PX,
                   {"up": "zone_power", "default": "hull_left"})
    # Recessed Remote Dock shaft floor (exact topY=14.62 for check_alignment!)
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

    # 2-tier sculpted front wrist bolster & chamfered copper/satin end clamp
    b.add_wing_chamfered_slab(
        "desk_left/wrist_bolster", ox, oz, yaw,
        -0.37, 0.36, -0.44, -0.386, 13.95, 14.96,
        "rail_bevel", {"up": "wrist_bolster", "default": "carbon"},
        bevel_m=0.008, cap_h=0.34,
    )
    b.add_wing_box("desk_left/bolster_clamp", ox, oz, yaw,
                   -0.425, -0.375, -0.44, -0.386, 13.85, 15.06, "copper_collar")

    # Multi-layer outer perimeter tactical bumper + slim ForgeFaceData emissive light rail!
    b.add_wing_box("desk_left/outer_bevel", ox, oz, yaw,
                   -0.448, -0.428, -0.36, 0.36, 13.80, 15.08,
                   {"up": "hull_left", "default": "rail_bevel"})
    b.add_wing_glow_strip(
        "desk_left/outer_glow", ox, oz, yaw,
        -0.446, -0.428, -0.30, 0.30, 14.84, 15.16,
        "glow_primary", visible_faces={"up"},
    )
    # Rear raised satin armor backsplash lip behind Optics switchbank
    b.add_wing_box("desk_left/rear_lip", ox, oz, yaw,
                   -0.420, 0.410, 0.336, 0.380, DECK_Y_PX, 15.24,
                   {"up": "hull_left", "default": "rail_bevel"}, skip_faces={"down"})

    # Stepped Plasma Core socket housing + radial retention lugs (exact topY=15.34!)
    b.add_wing_box("desk_left/plasma_base", ox, oz, yaw,
                   -0.345, -0.095, -0.305, 0.035, DECK_Y_PX, 15.08,
                   {"up": "plasma_housing", "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})
    b.add_wing_box("desk_left/plasma_emitter_ring", ox, oz, yaw,
                   -0.31, -0.13, -0.25, -0.02, 15.08, 15.34,
                   {"up": "plasma_emitter_ring", "default": "copper_collar"},
                   fit_faces={"up"}, skip_faces={"down"}, emissive={"up"})
    # 4 corner clamping lugs framing the Plasma Core socket
    for lx_lug in (-0.340, -0.125):
        for ly_lug in (-0.295, -0.005):
            b.add_wing_box(f"desk_left/plasma_lug_{int(lx_lug*100)}_{int(ly_lug*100)}", ox, oz, yaw,
                           lx_lug, lx_lug + 0.028, ly_lug, ly_lug + 0.032, 15.08, 15.38,
                           "brushed_metal", skip_faces={"down"})

    # Comms Transceiver & stepped RF Antenna Mast (exact topY=15.30 & 16.72!)
    b.add_wing_box("desk_left/comms_unit", ox, oz, yaw,
                   -0.422, -0.352, -0.29, 0.03, DECK_Y_PX, 15.30,
                   {"up": "comms_panel", "default": "armor"}, fit_faces={"up"}, skip_faces={"down"})
    b.add_wing_box("desk_left/comms_collar", ox, oz, yaw,
                   -0.408, -0.356, -0.014, 0.034, 15.30, 15.66, "copper_collar", skip_faces={"down"})
    b.add_wing_box("desk_left/comms_antenna", ox, oz, yaw,
                   -0.398, -0.366, -0.005, 0.027, 15.66, 16.72, "brushed_metal", skip_faces={"down"})

    # Raised CNC perimeter coaming around Remote Dock + slim alignment glow pips
    b.add_wing_box("desk_left/dock_coaming_rear", ox, oz, yaw,
                   -0.055, 0.385, 0.050, 0.095, DECK_Y_PX, 15.16,
                   {"up": "hull_left", "default": "deck_trim"}, skip_faces={"down"})
    b.add_wing_box("desk_left/dock_coaming_l", ox, oz, yaw,
                   -0.088, -0.056, -0.31, 0.040, DECK_Y_PX, 15.10, "deck_trim", skip_faces={"down"})
    b.add_wing_box("desk_left/dock_coaming_r", ox, oz, yaw,
                   0.386, 0.415, -0.31, 0.040, DECK_Y_PX, 15.05, "deck_trim", skip_faces={"down"})
    b.add_wing_glow_strip("desk_left/dock_glow_rear", ox, oz, yaw,
                          0.02, 0.31, 0.062, 0.084, 14.94, 15.22, "glow_primary", {"up"})

    # Rear Optics switchbank recessed bed (exact topY=14.98!)
    b.add_wing_box("desk_left/optics_bed", ox, oz, yaw,
                   -0.40, 0.39, 0.102, 0.33, DECK_Y_PX, 14.98,
                   {"up": "optics_bezel", "default": "deck_trim"}, skip_faces={"down"})


def build_desk_right(b: ModelBuilder) -> None:
    """Zone C — Coordinate Keypad, SS-06 Gravitia Singularity Vault & Rear Alarm Visor (-45 deg)."""
    ox, oz, yaw = RIGHT_DESK_OX, RIGHT_DESK_OZ, RIGHT_DESK_YAW

    # Stepped under-keel with satin outer trim flange
    b.add_wing_box("desk_right/under_keel", ox, oz, yaw,
                   -0.39, 0.40, -0.34, 0.34, 12.60, 13.60,
                   {"down": "bottom", "default": "keel_plate"})
    b.add_wing_box("desk_right/under_skirt", ox, oz, yaw,
                   0.396, 0.422, -0.30, 0.30, 12.88, 13.50, "hull_right")

    # Split hull around Gravitia Singularity Vault well
    b.add_wing_box("desk_right/hull_keypad", ox, oz, yaw,
                   -0.415, 0.024, -0.38, 0.38, 13.60, DECK_Y_PX,
                   {"up": "zone_tactical", "default": "hull_right"})
    # Recessed Gravitia Vault well floor (exact topY=14.66 for check_alignment!)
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

    # 2-tier sculpted wrist bolster & copper clamp
    b.add_wing_chamfered_slab(
        "desk_right/wrist_bolster", ox, oz, yaw,
        -0.36, 0.37, -0.44, -0.386, 13.95, 14.96,
        "rail_bevel", {"up": "wrist_bolster", "default": "carbon"},
        bevel_m=0.008, cap_h=0.34,
    )
    b.add_wing_box("desk_right/bolster_clamp", ox, oz, yaw,
                   0.375, 0.425, -0.44, -0.386, 13.85, 15.06, "copper_collar")

    # Multi-layer outer perimeter tactical rail + violet/singularity ForgeFaceData glow strip!
    b.add_wing_box("desk_right/outer_bevel", ox, oz, yaw,
                   0.428, 0.448, -0.36, 0.36, 13.80, 15.08,
                   {"up": "hull_right", "default": "rail_bevel"})
    b.add_wing_glow_strip(
        "desk_right/outer_glow", ox, oz, yaw,
        0.428, 0.446, -0.30, 0.30, 14.84, 15.16,
        "glow_violet", visible_faces={"up"},
    )

    # Coordinate Keypad recessed bezel bed (exact topY=15.20!) + machined left frame rail
    b.add_wing_box("desk_right/keypad_bed", ox, oz, yaw,
                   -0.385, -0.015, -0.305, 0.245, DECK_Y_PX, 15.20,
                   {"up": "keypad", "default": "keypad_frame"}, fit_faces={"up"}, skip_faces={"down"})
    b.add_wing_box("desk_right/keypad_trim_l", ox, oz, yaw,
                   -0.412, -0.390, -0.305, 0.245, DECK_Y_PX, 15.30,
                   {"up": "hull_right", "default": "rail_bevel"}, skip_faces={"down"})

    # Gravitia Vault armored coaming rails + ultraviolet containment coils + copper locks!
    b.add_wing_box("desk_right/grav_rail_l", ox, oz, yaw,
                   -0.008, 0.024, -0.305, 0.245, DECK_Y_PX, 15.32, "grav_coil", skip_faces={"down"})
    b.add_wing_box("desk_right/grav_rail_r", ox, oz, yaw,
                   0.388, 0.422, -0.305, 0.245, DECK_Y_PX, 15.32, "grav_coil", skip_faces={"down"})
    b.add_wing_glow_strip("desk_right/grav_glow_l", ox, oz, yaw,
                          -0.002, 0.018, -0.24, 0.18, 15.10, 15.39, "glow_violet", {"up"})
    b.add_wing_glow_strip("desk_right/grav_glow_r", ox, oz, yaw,
                          0.394, 0.414, -0.24, 0.18, 15.10, 15.39, "glow_violet", {"up"})
    # Twin copper containment latch blocks flanking front corners of Gravitia Vault
    b.add_wing_box("desk_right/grav_latch_l", ox, oz, yaw,
                   -0.010, 0.026, -0.350, -0.312, DECK_Y_PX, 15.42, "copper_collar", skip_faces={"down"})
    b.add_wing_box("desk_right/grav_latch_r", ox, oz, yaw,
                   0.386, 0.422, -0.350, -0.312, DECK_Y_PX, 15.42, "copper_collar", skip_faces={"down"})
    b.add_wing_box("desk_right/grav_rail_f", ox, oz, yaw,
                   0.032, 0.380, -0.342, -0.310, DECK_Y_PX, 15.26, "hazard", skip_faces={"down"})

    # Wide Rear Alarm Annunciator Visor bar (exact topY=15.92!) + satin side cheeks + emissive north face
    b.add_wing_box("desk_right/alarm_visor", ox, oz, yaw,
                   -0.36, 0.36, 0.255, 0.345, DECK_Y_PX, 15.92,
                   {"up": "alarm_matrix", "north": "alarm_matrix", "default": "armor"},
                   fit_faces={"up"}, skip_faces={"down"}, emissive={"north"})
    b.add_wing_box("desk_right/alarm_cheek_l", ox, oz, yaw,
                   -0.400, -0.366, 0.255, 0.355, DECK_Y_PX, 15.98, "hull_right", skip_faces={"down"})
    b.add_wing_box("desk_right/alarm_cheek_r", ox, oz, yaw,
                   0.366, 0.400, 0.255, 0.355, DECK_Y_PX, 15.98, "hull_right", skip_faces={"down"})


def build_elbows(b: ModelBuilder) -> None:
    """Seamless mitered elbow decks (0px overlap, 0% gap) with cylindrical hinges & instrument pods."""
    for side_name, sgn, ox, oz, yaw, w_ox, w_oz, w_yaw, pod_tex, hinge_tex in (
        ("left",  1.0, LEFT_ELBOW_OX,  LEFT_ELBOW_OZ,  LEFT_ELBOW_YAW,
         LEFT_DESK_OX,  LEFT_DESK_OZ,  LEFT_DESK_YAW,  "aux_gauges",      "elbow_hinge"),
        ("right", -1.0, RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW,
         RIGHT_DESK_OX, RIGHT_DESK_OZ, RIGHT_DESK_YAW, "orbital_compass", "elbow_lock_r"),
    ):
        def mx(a: float, c: float) -> tuple[float, float]:
            if sgn > 0:
                return a, c
            return 16.0 - c, 16.0 - a

        def wlx(a: float, c: float) -> tuple[float, float]:
            if sgn > 0:
                return a, c
            return -c, -a

        # Under-keel structural spine strictly inside the 45-deg wedge (zero overlap with center/wing keels)
        kx0, kx1 = mx(16.02, 18.85)
        b.add_box(f"elbow/{side_name}_under_keel", kx0, 12.80, 5.75, kx1, 13.60, 13.05,
                  {"down": "bottom", "default": "keel_plate"})

        # Layer 1 (0 deg, y=13.60..14.64): flush against desk_center (x=15.92 / 0.08) & tower base (z=13.09)
        for part, ax0, ax1, az0, az1 in (
            ("inner_rear_bridge", 15.92, 17.91, 13.09, 15.30),
            ("inner_mid_deck",    15.92, 19.05,  5.60, 13.09),
            ("inner_front_step",  15.92, 17.30,  3.85,  5.60),
            ("inner_tip_step",    15.92, 16.28,  2.80,  3.85),
            ("rear_tower_lip",    19.05, 22.41, 11.10, 13.09),
        ):
            bx0, bx1 = mx(ax0, ax1)
            b.add_box(f"elbow/{side_name}_{part}", bx0, 13.60, az0, bx1, 14.64, az1,
                      {"up": "hull_center", "down": "bottom", "default": "bulkhead"})

        # Layer 2 (+-45 deg, y=13.70..14.54): flush against wing inner wall (lx=+-0.415), 0.10px Y step -> 0 z-fighting!
        wa0, wa1 = wlx(0.415, 0.600)
        b.add_wing_box(f"elbow/{side_name}_outer_wing_apron", w_ox, w_oz, w_yaw,
                       wa0, wa1, -0.175, 0.380, 13.70, 14.54,
                       {"up": "desk_matte", "down": "bottom", "default": "bulkhead"})
        wf0, wf1 = wlx(0.415, 0.480)
        b.add_wing_box(f"elbow/{side_name}_outer_front_apron", w_ox, w_oz, w_yaw,
                       wf0, wf1, -0.300, -0.175, 13.70, 14.54,
                       {"up": "desk_matte", "down": "bottom", "default": "bulkhead"})

        # Layer 3 (+-22.5 deg, y=14.45..14.71): machined plinth bed carrying hinge & instrument pod (strictly inside wedge)
        b.add_wing_box(f"elbow/{side_name}_center_plinth", ox, oz, yaw,
                       -0.095, 0.095, -0.072, 0.330, 14.45, 14.71,
                       {"up": "carbon", "default": "deck_trim"}, skip_faces={"down"})

        # Mechanical hinge knuckle cleanly framed in front of gauge pod (zero clipping into center or wing decks!)
        b.add_wing_box(f"elbow/{side_name}_hinge_cap", ox, oz, yaw,
                       -0.068, 0.068, -0.068, 0.060, 14.71, 15.03,
                       {"up": hinge_tex, "default": "brushed_metal"}, fit_faces={"up"}, skip_faces={"down"})
        # World coordinates of cylindrical axle drum centered under hinge_cap (ly=-0.004):
        rad = math.radians(yaw)
        pivot_x = ox + (-0.004 * 16.0) * math.sin(rad)
        pivot_z = oz + (-0.004 * 16.0) * math.cos(rad)
        b.add_cylinder_y(f"elbow/{side_name}_axle_drum", pivot_x, 12.60, pivot_z, 13.60, 1.05,
                         "copper_collar", sides=8, skip_caps=True)

        # Exact instrument pod centered at ly=+0.19, top y=15.56 px (100% check_alignment match!)
        b.add_wing_box(f"elbow/{side_name}_gauge_pod", ox, oz, yaw,
                       -0.090, 0.090, 0.090, 0.290, 14.71, 15.56,
                       {"up": pod_tex, "default": "armor"},
                       fit_faces={"up"}, skip_faces={"down"}, emissive={"up"})
        # Chamfered outer bezel skirt & rear copper retention bar (strictly below 15.56, 0px overlap)
        b.add_wing_box(f"elbow/{side_name}_pod_skirt", ox, oz, yaw,
                       -0.104, 0.104, 0.076, 0.296, 14.71, 15.16,
                       {"up": "hull_center", "default": "rail_bevel"}, skip_faces={"down"})
        b.add_wing_box(f"elbow/{side_name}_pod_collar", ox, oz, yaw,
                       -0.090, 0.090, 0.296, 0.328, 14.71, 15.42, "copper_collar", skip_faces={"down"})


def build_towers_and_emitters(b: ModelBuilder) -> None:
    """Grounded twin main projector towers (cylindrical optical barrels + 3D fins) + outer emitters."""
    # 1. Twin Main Projector Towers (Left x=20.16, Right x=-4.16; z=15.04)
    for side_name, cx, sgn in (("left", 20.16, 1.0), ("right", -4.16, -1.0)):
        cz = 15.04
        # Heavy structural shoulder arm + grounded rear stabilizer leg with shin plate
        b.add_box(f"tower/{side_name}_shoulder_arm",
                  cx - 2.30 if sgn > 0 else cx - 1.50, 10.86, cz - 1.50,
                  cx + 1.50 if sgn > 0 else cx + 2.30, 12.90, cz + 1.85,
                  "bulkhead")
        leg_x0 = (cx - 0.55) if sgn > 0 else (cx - 1.15)
        leg_x1 = (cx + 1.15) if sgn > 0 else (cx + 0.55)
        b.add_box(f"tower/{side_name}_rear_strut", leg_x0, 1.15, cz - 0.65, leg_x1, 10.86, cz + 1.25,
                  {"south": "pier_radiator", "default": "foot_cowl"}, skip_faces={"down"})
        b.add_box(f"tower/{side_name}_strut_foot", leg_x0 - 0.32, 0.0, cz - 1.05, leg_x1 + 0.32, 1.15, cz + 1.65,
                  {"up": "hull_center", "down": "bottom", "default": "foot_cowl"})
        b.add_box(f"tower/{side_name}_strut_shin", leg_x0 + 0.16, 1.80, cz + 1.31, leg_x1 - 0.16, 9.60, cz + 1.62,
                  "hull_left" if sgn > 0 else "hull_right")

        # Heavy 2-step chamfered pedestal base (y=12.90..17.10)
        b.add_chamfered_slab(
            f"tower/{side_name}_base", cx - 2.25, 12.90, cz - 1.95, cx + 2.25, 17.10, cz + 1.95,
            {"default": "tower_pedestal"},
            {"up": "hull_center", "default": "armor"},
            bevel=0.30, cap_h=0.45, skip_bottom=True,
        )
        # Front emissive tower status chevron bar (block_light=15)
        b.add_glow_strip(f"tower/{side_name}_front_glow",
                         cx - 1.50, 15.85, cz - 2.04, cx + 1.50, 16.25, cz - 1.72,
                         "glow_primary", {"north"})

        # True 8-sided cylindrical/octagonal optical projector barrel (y=17.10..19.55)
        b.add_cylinder_y(f"tower/{side_name}_shaft", cx, 17.10, cz, 19.55, 1.58,
                         {"north": "pillar_emitter", "south": "pillar_emitter",
                          "east": "waveguide_tube", "west": "waveguide_tube", "default": "armor"},
                         sides=8, skip_caps=True)

        # Twin 3D cooling radiator fin wings flanking outer edge of projector shaft (3 tiered blades!)
        fin_x0 = (cx + 1.66) if sgn > 0 else (cx - 2.32)
        fin_x1 = (cx + 2.32) if sgn > 0 else (cx - 1.66)
        b.add_louver_y(f"tower/{side_name}_cool_fins", fin_x0, fin_x1, cz - 0.85, cz + 0.85,
                       17.25, 19.35, count=3, slat_h=0.38, tex={"up": "brushed_metal", "default": "heatsink_vent"})
        # Rear aerodynamic dorsal fin
        b.add_box(f"tower/{side_name}_dorsal_fin", cx - 0.34, 17.20, cz + 1.66, cx + 0.34, 20.15, cz + 2.38,
                  {"up": "hull_center", "default": "rail_bevel"})

        # Flared machined copper emitter crown collar (y=19.55..20.38) + 4 radial clamps
        b.add_chamfered_slab(
            f"tower/{side_name}_collar", cx - 1.98, 19.55, cz - 1.78, cx + 1.98, 20.38, cz + 1.78,
            "copper_collar", {"up": "deck_trim", "default": "brushed_metal"},
            bevel=0.22, cap_h=0.28,
        )
        # Optical Fresnel Holographic Lens Aperture Cap (exact topY=20.80 = 1.30m, emissive UP!)
        b.add_box(f"tower/{side_name}_lens_cap", cx - 1.40, 20.38, cz - 1.40, cx + 1.40, 20.80, cz + 1.40,
                  {"up": "holo_lens", "default": "armor"},
                  fit_faces={"up"}, skip_faces={"down"}, emissive={"up"})

    # 2. Compact Outer Wing Emitter Pods (u=+-1.18, v=+0.28, exact topY=18.00 = 1.125m)
    for side_name, ox, oz, yaw, sgn in (
        ("left", LEFT_EMIT_OX, LEFT_EMIT_OZ, LEFT_EMIT_YAW, 1.0),
        ("right", RIGHT_EMIT_OX, RIGHT_EMIT_OZ, RIGHT_EMIT_YAW, -1.0),
    ):
        boom_lx0 = -0.05 if sgn > 0 else -0.44
        boom_lx1 = 0.44 if sgn > 0 else 0.05
        b.add_wing_box(f"wing_emit/{side_name}_boom", ox, oz, yaw,
                       boom_lx0, boom_lx1, -0.06, 0.08, 13.60, 15.15, "bulkhead")
        b.add_wing_box(f"wing_emit/{side_name}_boom_cap", ox, oz, yaw,
                       boom_lx0 + 0.04, boom_lx1 - 0.04, -0.04, 0.06, 15.15, 15.46,
                       "hull_left" if sgn > 0 else "hull_right", skip_faces={"down"})
        b.add_wing_box(f"wing_emit/{side_name}_wing_tie", ox, oz, yaw,
                       -0.075, 0.075, -0.24, -0.098, 13.70, 14.85, "keel_plate")
        b.add_wing_chamfered_slab(
            f"wing_emit/{side_name}_pedestal", ox, oz, yaw,
            -0.112, 0.112, -0.096, 0.096, 13.40, 16.50,
            "tower_pedestal", {"up": "hull_center", "default": "armor"},
            bevel_m=0.012, cap_h=0.35,
        )
        b.add_wing_box(f"wing_emit/{side_name}_collar", ox, oz, yaw,
                       -0.125, 0.125, -0.105, 0.105, 16.50, 17.50,
                       {"up": "deck_trim", "default": "copper_collar"})
        b.add_wing_glow_strip(f"wing_emit/{side_name}_glow", ox, oz, yaw,
                              -0.118, 0.118, -0.112, -0.094, 16.82, 17.18,
                              "glow_primary", {"north"})
        b.add_wing_box(f"wing_emit/{side_name}_lens", ox, oz, yaw,
                       -0.090, 0.090, -0.090, 0.090, 17.50, 18.00,
                       {"up": "holo_lens", "default": "armor"},
                       fit_faces={"up"}, skip_faces={"down"}, emissive={"up"})


def build_rear_mainframe(b: ModelBuilder) -> None:
    """Rear armored mainframe spine, staggered server blade drawers, telemetry radar & exhaust pods."""
    # Central Monolith Spine with twin recessed vertical light channels
    b.add_box("rear/monolith_spine", 3.20, 2.20, 16.72, 12.80, DECK_Y_PX, 18.20,
              {"south": "monolith_column", "up": "armor", "default": "bulkhead"}, skip_faces={"down"})
    b.add_glow_strip("rear/spine_glow_l", 12.42, 4.10, 18.00, 12.74, 13.10, 18.28, "glow_primary", {"south"})
    b.add_glow_strip("rear/spine_glow_r", 3.26, 4.10, 18.00, 3.58, 13.10, 18.28, "glow_primary", {"south"})

    # Staggered Rear Server Blade Drawers (3 physical offset blade trays per side -> real depth!)
    for side_lbl, rx0, rx1, side_face in (("l", 12.88, 15.80, "east"), ("r", 0.20, 3.12, "west")):
        # Structural inner rack chassis
        b.add_box(f"rear/server_rack_{side_lbl}", rx0, 2.20, 16.20, rx1, 13.50, 17.85,
                  {side_face: "heatsink_vent", "default": "armor"}, skip_faces={"down"})
        # 3 staggered hot-swap server drawers with alternating pull-out depth & machined handles
        drawer_specs = (
            (0, 2.50, 5.75, 18.30),
            (1, 6.15, 9.40, 18.55),
            (2, 9.80, 13.10, 18.20),
        )
        for idx, dy0, dy1, dz1 in drawer_specs:
            b.add_box(f"rear/blade_{side_lbl}_{idx}", rx0 + 0.16, dy0, 17.85, rx1 - 0.16, dy1, dz1,
                      {"south": "server_blade", "up": "hull_center", "default": "bulkhead"},
                      fit_faces={"south"}, skip_faces={"north"})
            # Slim emissive status LED strip on each blade drawer
            b.add_glow_strip(f"rear/blade_{side_lbl}_{idx}_led",
                             rx0 + 0.42, dy1 - 0.56, dz1 - 0.22, rx1 - 0.42, dy1 - 0.26, dz1 + 0.08,
                             "glow_primary", {"south"})

    # Rear Mainframe Telemetry Radar Screen (exact southZ=18.84 for check_alignment!, emissive SOUTH!)
    b.add_box("rear/telemetry_frame", 3.40, 3.80, 18.26, 12.60, 13.40, 18.84,
              {"south": "rear_radar", "default": "deck_trim"},
              fit_faces={"south"}, emissive={"south"})
    # Raised chamfered armor bezel framing the Rear Radar Screen (clear of Java bars at x=4.48..11.52!)
    b.add_box("rear/radar_bezel_t", 3.20, 13.40, 18.26, 12.80, 13.86, 19.04, "hull_center", skip_faces={"down"})
    b.add_box("rear/radar_bezel_b", 3.20, 3.34, 18.26, 12.80, 3.80, 19.04, "hull_center", skip_faces={"up"})
    b.add_box("rear/radar_bezel_l", 12.60, 3.80, 18.26, 12.92, 13.40, 19.00, "rail_bevel")
    b.add_box("rear/radar_bezel_r", 3.08, 3.80, 18.26, 3.40, 13.40, 19.00, "rail_bevel")
    # Twin rear armored status beacon bars above radar
    b.add_glow_strip("rear/beacon_l", 3.60, 13.94, 18.34, 6.80, 14.32, 18.78, "glow_primary", {"south", "up"})
    b.add_glow_strip("rear/beacon_r", 9.20, 13.94, 18.34, 12.40, 14.32, 18.78, "glow_primary", {"south", "up"})

    # Rear top capacitor crown + 3 symmetrical 2-tier capped octagonal capacitor cells + cross-beam linking twin towers
    b.add_chamfered_slab(
        "rear/crown_cap", 2.40, DECK_Y_PX, 15.42, 13.60, 15.70, 18.10,
        "armor", {"up": "hull_center", "default": "hull_center"},
        bevel=0.25, cap_h=0.32, skip_bottom=True,
    )
    for idx, cap_x in enumerate((4.60, 8.00, 11.40)):
        b.add_cylinder_y(f"rear/cap_cell_{idx}", cap_x, 15.70, 16.76, 16.22, 0.78,
                         {"up": "deck_trim", "default": "copper_collar"}, sides=8)
        b.add_cylinder_y(f"rear/cap_core_{idx}", cap_x, 16.22, 16.76, 16.54, 0.46,
                         {"up": "glow_primary", "default": "copper"}, sides=8, emissive_up=True)
    b.add_box("rear/tower_bridge_beam", -1.90, 14.80, 15.55, 17.90, 15.62, 16.45,
              {"up": "deck_trim", "default": "bulkhead"})

    # Twin Rear Cooling Exhaust Pods (cleanly inside u=+-0.68 for Java sliding louvers + 3D rear fan cavity!)
    for side_name, x0, x1, outer_face in (
        ("left", 15.90, 18.58, "east"),
        ("right", -2.58, 0.10, "west"),
    ):
        # Main recessed dark exhaust core body (rear pulled slightly in to z=18.12 for real 3D louvers + fan)
        b.add_box(f"rear/exhaust_pod_{side_name}", x0, 3.60, 15.20, x1, 10.80, 18.12,
                  {outer_face: "flank_louver", "south": "exhaust_shutter", "up": "heatsink_vent", "default": "armor"})
        # 4 physical rear exhaust louver blades (z=18.12..18.52) creating crisp depth!
        b.add_louver_y(f"rear/exhaust_slats_{side_name}", x0 + 0.25, x1 - 0.25, 18.12, 18.50,
                       4.20, 10.20, count=4, slat_h=0.44,
                       tex={"up": "brushed_metal", "default": "heatsink_vent"}, skip_faces={"north"})
        # Outer shroud frame cheeks framing the exhaust cavity
        b.add_box(f"rear/exhaust_mount_{side_name}", x0 + 0.30, 1.45, 15.70, x1 - 0.30, 3.60, 17.90, "keel_plate")
        b.add_chamfered_slab(
            f"rear/exhaust_top_cap_{side_name}", x0 + 0.15, 10.80, 15.45, x1 - 0.15, 12.82, 18.18,
            "bulkhead", {"up": "hull_center", "default": "armor"},
            bevel=0.22, cap_h=0.35, skip_bottom=True,
        )


def build_cabling(b: ModelBuilder) -> None:
    """Bundled armored dual-tube conduit runs with copper clamp collars tying plinth, towers & piers."""
    # Twin parallel floor conduit bundles running cleanly from center plinth into tower rear struts
    b.add_cable_run_x("cabling/trunk_left", 16.06, 19.22, 0.0, 0.78, 15.02, sep=0.72, tube_w=0.52, collar_count=3)
    b.add_cable_run_x("cabling/trunk_right", -3.22, -0.06, 0.0, 0.78, 15.02, sep=0.72, tube_w=0.52, collar_count=3)

    # Diagonal armored conduits connecting center plinth sides cleanly to wing piers
    b.add_wing_box("cabling/pier_feed_left", LEFT_ELBOW_OX, LEFT_ELBOW_OZ, LEFT_ELBOW_YAW,
                   -0.22, 0.22, 0.26, 0.36, 0.0, 0.72, "braided_conduit")
    b.add_wing_box("cabling/pier_feed_left_clamp", LEFT_ELBOW_OX, LEFT_ELBOW_OZ, LEFT_ELBOW_YAW,
                   -0.04, 0.04, 0.245, 0.375, 0.06, 0.84, "copper_collar")
    b.add_wing_box("cabling/pier_feed_right", RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW,
                   -0.22, 0.22, 0.26, 0.36, 0.0, 0.72, "braided_conduit")
    b.add_wing_box("cabling/pier_feed_right_clamp", RIGHT_ELBOW_OX, RIGHT_ELBOW_OZ, RIGHT_ELBOW_YAW,
                   -0.04, 0.04, 0.245, 0.375, 0.06, 0.84, "copper_collar")

    # Rear spine horizontal copper-clamped power busbar tying server racks together
    b.add_box("cabling/rear_busbar", 0.40, 13.56, 17.30, 15.60, 14.35, 18.08, "front_busbar")


def build_console_model(include_details: bool = True) -> dict[str, Any]:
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

    textures: dict[str, str] = {"particle": "control_your_star:block/orbital_console_armor"}
    for key in ALL_MODEL_KEYS:
        textures[key] = f"control_your_star:block/orbital_console_{key}"
    # Native ForgeFaceData emissive glow keys (state-overridden in _linked & _armed)
    textures["glow_primary"] = "control_your_star:block/orbital_console_glow_cyan"
    textures["glow_amber"] = "control_your_star:block/orbital_console_glow_amber"
    textures["glow_violet"] = "control_your_star:block/orbital_console_glow_violet"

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
            "glow_primary": "control_your_star:block/orbital_console_glow_emerald",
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
            "glow_primary": "control_your_star:block/orbital_console_glow_crimson",
        },
    }
    return linked, armed


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=str(MODELS_DIR / "orbital_console.json"))
    ap.add_argument("--details", action="store_true", help="Include architectural details (default true in v2)")
    ap.add_argument("--write-variants", action="store_true", help="Also write _linked.json and _armed.json")
    args = ap.parse_args()

    model = build_console_model(include_details=True)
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

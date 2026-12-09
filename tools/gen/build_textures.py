"""Procedural texture generator for Orbital Command Console (v1.1.0).

Reads tools/gen/texture_spec.json and renders clean military/aerospace sci-fi textures
using tools/gen/palette.py and tools/gen/matlib.py.

Usage:
  python -m tools.gen.build_textures                       # generate all 82 textures
  python -m tools.gen.build_textures --group primary       # generate 12 primary 512x512 only
  python -m tools.gen.build_textures --only top,carbon     # generate specific textures
  python -m tools.gen.build_textures --out-dir tools/preview/tex --only top
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

# Support running both as `python tools/gen/build_textures.py` and `python -m tools.gen.build_textures`
REPO_ROOT = Path(__file__).resolve().parent.parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from tools.gen import palette as P
from tools.gen import matlib as M

SPEC_PATH = REPO_ROOT / "tools/gen/texture_spec.json"
DEFAULT_OUT = REPO_ROOT / "src/main/resources/assets/control_your_star/textures/block"


def state_colors(state: str):
    if state == "armed":
        return P.DANGER_RED, P.DANGER_DEEP
    if state == "linked":
        return P.READY_EMERALD, P.READY_DEEP
    return P.CYAN_BRIGHT, P.CYAN_DEEP


def accent_colors(name: str):
    if name == "amber":
        return P.AMBER_BRIGHT, P.AMBER_DEEP
    if name == "violet":
        return P.GRAV_VIOLET, P.GRAV_DEEP
    if name == "emerald":
        return P.READY_EMERALD, P.READY_DEEP
    if name == "red":
        return P.DANGER_RED, P.DANGER_DEEP
    return P.CYAN_BRIGHT, P.CYAN_DEEP


def render_static(entry: dict) -> Image.Image:
    size = entry["size"]
    kind = entry["kind"]
    seed = entry["seed"]
    state = entry.get("state", "idle")
    acc_name = entry.get("accent", "cyan")
    acc_rgb, acc_halo = accent_colors(acc_name)
    st_rgb, st_halo = state_colors(state)

    if kind == "top_deck":
        # Aerospace command deck plating: matte dark titanium + chamfered recessed service bays + segmented state channel
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 2), rivets=False,
                          tileable=True, sub_panel_tint=0.025).astype(np.float32)
        cut = max(8, size // 28)
        m = max(14, size // 22)
        M.draw_chamfer_panel(f, m, int(size * 0.14), size - m, int(size * 0.86), cut, P.TITAN_MID, recessed=False)
        M.draw_chamfer_panel(f, int(size * 0.18), int(size * 0.24), int(size * 0.82), int(size * 0.76), cut, P.TITAN_DARK, recessed=True)
        # Subtle corner flush bolts & recessed inset segmented status strip (safely away from tile edge -> 0 seam!)
        for rx in (m + cut, size - m - cut):
            for ry in (int(size * 0.14) + cut, int(size * 0.86) - cut):
                M._draw_rivet(f, rx, ry, max(2, size // 110))
        M.draw_recessed_channel_neon(f, int(size * 0.14), int(size * 0.065), int(size * 0.86), int(size * 0.088),
                                     st_rgb, st_halo, segments=3)
        arr = M._clamp_u8(f)
    elif kind == "side_armor":
        # Heavy ribbed aerospace side armor with recessed cooling intake slats and chamfered rib belt
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 1), rivets=False,
                          tileable=True, horizontal=True, sub_panel_tint=0.03).astype(np.float32)
        cut = max(8, size // 28)
        M.draw_chamfer_panel(f, int(size * 0.06), int(size * 0.10), int(size * 0.94), int(size * 0.42), cut, P.TITAN_MID, recessed=False)
        M.draw_chamfer_panel(f, int(size * 0.06), int(size * 0.58), int(size * 0.94), int(size * 0.90), cut, P.TITAN_MID, recessed=False)
        # Central horizontal structural tie channel with micro-louver vents
        y0, y1 = int(size * 0.45), int(size * 0.55)
        f[y0:y1, :, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
        M._draw_seam_h(f, y0, 0, size, width=max(2, size // 160), wrap=True)
        M._draw_seam_h(f, y1, 0, size, width=max(2, size // 160), wrap=True)
        for sx in range(int(size * 0.12), int(size * 0.88), max(16, size // 16)):
            f[y0 + 5:y1 - 5, sx:sx + max(6, size // 42), :3] = np.array(P.TITAN_STEEL, dtype=np.float32)
        for rx in (int(size * 0.11), int(size * 0.89)):
            for ry in (int(size * 0.16), int(size * 0.36), int(size * 0.64), int(size * 0.84)):
                M._draw_rivet(f, rx, ry, max(2, size // 110))
        arr = M._clamp_u8(f)
    elif kind == "front_armor":
        # Command bridge front fascia: stepped armored brow + restrained amber navigation bar
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 1), rivets=False,
                          tileable=True, sub_panel_tint=0.025).astype(np.float32)
        cut = max(10, size // 24)
        M.draw_chamfer_panel(f, int(size * 0.06), int(size * 0.08), int(size * 0.94), int(size * 0.72), cut, P.TITAN_MID, recessed=False)
        M.draw_chamfer_panel(f, int(size * 0.16), int(size * 0.18), int(size * 0.84), int(size * 0.62), cut, P.TITAN_DARK, recessed=True)
        M.draw_recessed_channel_neon(f, int(size * 0.12), int(size * 0.80), int(size * 0.88), int(size * 0.835),
                                     P.AMBER_BRIGHT, P.AMBER_DEEP, segments=4)
        for rx in (int(size * 0.12), int(size * 0.88)):
            for ry in (int(size * 0.14), int(size * 0.66)):
                M._draw_rivet(f, rx, ry, max(2, size // 110))
        arr = M._clamp_u8(f)
    elif kind == "bottom_plate":
        # Structural under-deck acoustic damping bays
        f = M.panel_plate(size, seed, base=P.TITAN_VOID, grid=(4, 4), rivets=False,
                          tileable=True, sub_panel_tint=0.02).astype(np.float32)
        step = size // 4
        pad = max(6, step // 8)
        cut = max(4, step // 10)
        for iy in range(4):
            for ix in range(4):
                M.draw_chamfer_panel(f, ix * step + pad, iy * step + pad,
                                     (ix + 1) * step - pad, (iy + 1) * step - pad,
                                     cut, P.TITAN_DARK, recessed=True)
        arr = M._clamp_u8(f)
    elif kind == "hull_zone":
        # Zone hull casing: dark matte titanium fascia + chamfered armor pad + inset zone neon channel
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 1), rivets=False,
                          tileable=True, sub_panel_tint=0.025).astype(np.float32)
        cut = max(8, size // 26)
        M.draw_chamfer_panel(f, int(size * 0.06), int(size * 0.24), int(size * 0.48), int(size * 0.90), cut, P.TITAN_MID, recessed=False)
        M.draw_chamfer_panel(f, int(size * 0.52), int(size * 0.24), int(size * 0.94), int(size * 0.90), cut, P.TITAN_MID, recessed=False)
        M.draw_recessed_channel_neon(f, int(size * 0.08), int(size * 0.095), int(size * 0.92), int(size * 0.130),
                                     acc_rgb, acc_halo, segments=3)
        for rx in (int(size * 0.11), int(size * 0.43), int(size * 0.57), int(size * 0.89)):
            for ry in (int(size * 0.30), int(size * 0.84)):
                M._draw_rivet(f, rx, ry, max(2, size // 115))
        arr = M._clamp_u8(f)
    elif kind == "desk_matte":
        # Low-glare stealth satin desk coating with hairline precision alignment ticks (lets bright UI & controls pop)
        f = M.brushed_titan(size, seed, base=P.TITAN_DARK, horizontal=True, strength=2.0).astype(np.float32)
        step = size // 4
        for g in range(0, size, step):
            M._draw_seam_h(f, g, 0, size, width=1, wrap=True)
            M._draw_seam_v(f, g, 0, size, width=1, wrap=True)
        # Subtle precision crosshair markers at intersections
        arm = max(4, size // 48)
        for iy in range(4):
            for ix in range(4):
                cx, cy = ix * step + step // 2, iy * step + step // 2
                f[cy, max(0, cx - arm):min(size, cx + arm + 1), :3] += 14.0
                f[max(0, cy - arm):min(size, cy + arm + 1), cx, :3] += 14.0
        arr = M._clamp_u8(f)
    elif kind == "carbon":
        arr = M.carbon_weave(size, seed, base=P.TITAN_VOID)
    elif kind == "brushed_metal":
        arr = M.brushed_titan(size, seed, base=P.TITAN_STEEL, horizontal=True, strength=4.2)
    elif kind == "keel_plate":
        # Heavy load-bearing structural truss plate with stamped stiffening pockets & structural hex bolts
        f = M.panel_plate(size, seed, base=P.TITAN_MID, grid=(2, 2), rivets=False,
                          tileable=True, horizontal=False, sub_panel_tint=0.025).astype(np.float32)
        half = size // 2
        pad = max(12, half // 9)
        cut = max(8, half // 12)
        for iy in range(2):
            for ix in range(2):
                x0, y0 = ix * half + pad, iy * half + pad
                x1, y1 = (ix + 1) * half - pad, (iy + 1) * half - pad
                M.draw_chamfer_panel(f, x0, y0, x1, y1, cut, P.TITAN_DARK, recessed=True)
                # Horizontal stiffening rib across recessed bay
                ym = (y0 + y1) // 2
                rib_h = max(4, half // 18)
                f[ym - rib_h:ym + rib_h, x0 + cut:x1 - cut, :3] = np.array(P.TITAN_STEEL, dtype=np.float32)
                M._draw_seam_h(f, ym - rib_h, x0 + cut, x1 - cut, width=1)
                M._draw_seam_h(f, ym + rib_h, x0 + cut, x1 - cut, width=1)
                for rx in (x0 + cut // 2, x1 - cut // 2):
                    for ry in (y0 + cut // 2, y1 - cut // 2):
                        M._draw_rivet(f, rx, ry, max(2, size // 100))
        arr = M._clamp_u8(f)
    elif kind == "bulkhead":
        # Interlocking armored blast-door bulkhead plating with recessed clamp latches
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 2), rivets=False,
                          tileable=True, sub_panel_tint=0.03).astype(np.float32)
        cut = max(10, size // 24)
        M.draw_chamfer_panel(f, int(size * 0.06), int(size * 0.06), int(size * 0.46), int(size * 0.94), cut, P.TITAN_MID, recessed=False)
        M.draw_chamfer_panel(f, int(size * 0.54), int(size * 0.06), int(size * 0.94), int(size * 0.94), cut, P.TITAN_MID, recessed=False)
        # Center vertical mechanical lock seam + brushed steel latch bars
        cx = size // 2
        M._draw_seam_v(f, cx, 0, size, width=max(3, size // 128), wrap=True)
        for ly in (int(size * 0.28), int(size * 0.72)):
            lh = max(8, size // 24)
            lw = max(14, size // 14)
            f[ly - lh:ly + lh, cx - lw:cx + lw, :3] = np.array(P.TITAN_STEEL, dtype=np.float32)
            M._draw_seam_h(f, ly - lh, cx - lw, cx + lw, width=max(1, size // 256))
            M._draw_seam_h(f, ly + lh, cx - lw, cx + lw, width=max(1, size // 256))
            M._draw_seam_v(f, cx, ly - lh, ly + lh, width=max(2, size // 180))
        for rx in (int(size * 0.12), int(size * 0.40), int(size * 0.60), int(size * 0.88)):
            for ry in (int(size * 0.12), int(size * 0.88)):
                M._draw_rivet(f, rx, ry, max(2, size // 108))
        arr = M._clamp_u8(f)
    elif kind == "armor_heavy":
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 2), rivets=False,
                          tileable=True, sub_panel_tint=0.03).astype(np.float32)
        half = size // 2
        pad, cut = max(10, half // 10), max(8, half // 12)
        for iy in range(2):
            for ix in range(2):
                M.draw_chamfer_panel(f, ix * half + pad, iy * half + pad,
                                     (ix + 1) * half - pad, (iy + 1) * half - pad,
                                     cut, P.TITAN_MID, recessed=False)
        arr = M._clamp_u8(f)
    elif kind == "pier_armor":
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 2), rivets=False,
                          tileable=True, horizontal=False, sub_panel_tint=0.03).astype(np.float32)
        cut = max(8, size // 28)
        M.draw_chamfer_panel(f, int(size * 0.08), int(size * 0.06), int(size * 0.92), int(size * 0.44), cut, P.TITAN_MID, recessed=False)
        M.draw_chamfer_panel(f, int(size * 0.08), int(size * 0.56), int(size * 0.92), int(size * 0.94), cut, P.TITAN_MID, recessed=False)
        M.draw_recessed_channel_neon(f, int(size * 0.14), int(size * 0.485), int(size * 0.86), int(size * 0.515),
                                     acc_rgb, acc_halo, segments=2)
        arr = M._clamp_u8(f)
    elif kind == "radiator":
        arr = M.vent_grille(size, seed, slats=12, base=P.TITAN_DARK, vertical=False)
    elif kind == "monolith":
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 2), rivets=False,
                          tileable=True, horizontal=False, sub_panel_tint=0.025).astype(np.float32)
        cut = max(8, size // 26)
        M.draw_chamfer_panel(f, int(size * 0.06), int(size * 0.06), int(size * 0.42), int(size * 0.94), cut, P.TITAN_MID, recessed=False)
        M.draw_chamfer_panel(f, int(size * 0.58), int(size * 0.06), int(size * 0.94), int(size * 0.94), cut, P.TITAN_MID, recessed=False)
        cx = size // 2
        w = max(4, size // 42)
        f[:, cx - w * 2:cx + w * 2, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
        M._add_glow_rect(f, cx - w // 2, int(size * 0.08), cx + w // 2, int(size * 0.92), P.CYAN_BRIGHT, P.CYAN_DEEP,
                         halo_rad=max(3, size // 48), intensity=0.88)
        arr = M._clamp_u8(f)
    elif kind == "tower_pedestal":
        f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=False,
                          tileable=True, sub_panel_tint=0.02).astype(np.float32)
        cut = max(10, size // 24)
        M.draw_chamfer_panel(f, int(size * 0.08), int(size * 0.22), int(size * 0.92), int(size * 0.92), cut, P.TITAN_MID, recessed=False)
        M.draw_recessed_channel_neon(f, int(size * 0.14), int(size * 0.09), int(size * 0.86), int(size * 0.125),
                                     P.CYAN_BRIGHT, P.CYAN_DEEP, segments=2)
        arr = M._clamp_u8(f)
    elif kind == "gravitia_vault":
        arr = _render_gravitia_vault(size, seed)
    elif kind == "dock_cradle":
        arr = _render_dock_cradle(size, seed)
    elif kind == "comms_panel":
        arr = _render_comms_panel(size, seed)
    elif kind == "aux_gauges":
        arr = _render_aux_gauges(size, seed)
    elif kind == "orbital_compass":
        arr = _render_orbital_compass(size, seed)
    elif kind == "alarm_matrix":
        arr = _render_alarm_matrix(size, seed, armed=(state == "armed"))
    elif kind == "abort_bar":
        arr = _render_abort_bar(size, seed)
    elif kind == "bezel":
        arr = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=True,
                            tileable=False, accent_edge="border", accent_rgb=acc_rgb,
                            accent_halo=acc_halo, sub_panel_tint=0.0)
    elif kind == "clamp":
        arr = M.panel_plate(size, seed, base=P.TITAN_STEEL, grid=(2, 2), rivets=True,
                            tileable=True, sub_panel_tint=0.03)
    elif kind == "braided_conduit":
        arr = M.braided_conduit(size, seed)
    elif kind == "capacitor":
        arr = _render_capacitor(size, seed)
    elif kind == "copper":
        arr = M.copper_inlay(size, seed, ribbed=False)
    elif kind == "copper_collar":
        arr = M.copper_inlay(size, seed, ribbed=True)
    elif kind == "rail_bevel":
        arr = M.panel_plate(size, seed, base=P.TITAN_MID, grid=(1, 2), rivets=False,
                            tileable=True, sub_panel_tint=0.03)
        f = arr.astype(np.float32)
        M._draw_seam_h(f, size // 4, 0, size, width=max(1, size // 64), wrap=True)
        M._draw_seam_h(f, 3 * size // 4, 0, size, width=max(1, size // 64), wrap=True)
        arr = M._clamp_u8(f)
    elif kind == "elbow_hinge":
        arr = M.panel_plate(size, seed, base=P.TITAN_STEEL, grid=(2, 2), rivets=True,
                            tileable=False, sub_panel_tint=0.03)
        f = arr.astype(np.float32)
        c = size // 2
        r = size // 5
        M._draw_rivet(f, c, c, r)
        arr = M._clamp_u8(f)
    elif kind == "vent":
        arr = M.vent_grille(size, seed, slats=8, base=P.TITAN_DARK)
    elif kind == "foot_cowl":
        arr = M.panel_plate(size, seed, base=P.TITAN_MID, grid=(2, 2), rivets=True,
                            tileable=True, sub_panel_tint=0.04)
    elif kind == "busbar":
        arr = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 4), rivets=False,
                            tileable=True, sub_panel_tint=0.02)
        f = arr.astype(np.float32)
        b0, b1 = int(size * 0.36), int(size * 0.64)
        f[b0:b1, :, :3] = np.array(P.COPPER_MID, dtype=np.float32)
        M._draw_seam_h(f, b0, 0, size, width=1, wrap=True)
        M._draw_seam_h(f, b1, 0, size, width=1, wrap=True)
        arr = M._clamp_u8(f)
    elif kind == "glass":
        arr = _render_glass(size)
    elif kind == "hazard":
        arr = M.hazard_stripe(size, seed, stripes=4)
    elif kind == "heatsink":
        arr = M.vent_grille(size, seed, slats=10, base=P.TITAN_VOID, vertical=True)
    elif kind == "piston":
        arr = _render_piston(size, seed)
    elif kind == "jog_wheel":
        arr = _render_jog_wheel(size, seed)
    elif kind == "keypad":
        arr = _render_keypad(size, seed)
    elif kind == "launch_cap":
        arr = _render_launch_cap(size, seed)
    elif kind == "launch_housing":
        arr = _render_launch_housing(size, seed)
    elif kind == "pillar_emitter":
        arr = M.panel_plate(size, seed, base=P.TITAN_MID, grid=(1, 2), rivets=True,
                            tileable=False, accent_edge="h_center",
                            accent_rgb=P.CYAN_BRIGHT, accent_halo=P.CYAN_DEEP)
    elif kind == "emitter_ring":
        arr = _render_emitter_ring(size, seed)
    elif kind == "reactor_shroud":
        arr = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 2), rivets=True,
                            tileable=True, accent_edge="h_center",
                            accent_rgb=P.CYAN_BRIGHT, accent_halo=P.CYAN_DEEP)
    elif kind == "rocker_module":
        # Dedicated clean molded tactical keycap (smooth anodized bevel + recessed center grip ridge — ZERO wall rivets!)
        f = M.brushed_titan(size, seed, base=P.TITAN_MID, horizontal=True, strength=2.6).astype(np.float32)
        m = max(6, size // 12)
        cut = max(4, size // 18)
        M.draw_chamfer_panel(f, m, m, size - m, size - m, cut, P.TITAN_STEEL, recessed=False)
        M.draw_chamfer_panel(f, m * 2, m * 2, size - m * 2, size - m * 2, max(3, cut // 2), P.TITAN_MID, recessed=True)
        M._apply_edge_ao(f, border=max(5, size // 16), strength=0.32)
        arr = M._clamp_u8(f)
    elif kind == "safety_plate":
        arr = _render_safety_plate(size, seed)
    elif kind == "subfloor_grille":
        arr = _render_subfloor_grille(size, seed)
    elif kind == "wrist_bolster":
        # Low-glare satin stealth elastomer pad with subtle dark micro-grip (NOT bright noisy stripes)
        f = M.brushed_titan(size, seed, base=P.TITAN_VOID, horizontal=True, strength=1.8).astype(np.float32)
        step = max(8, size // 12)
        for y in range(0, size, step):
            M._draw_seam_h(f, y, 0, size, width=1, wrap=True)
        arr = M._clamp_u8(f)
    elif kind == "zone_plate":
        # Ultra-clean dark satin deck zone inlay so physical controls on top stand out crisply
        f = M.brushed_titan(size, seed, base=P.TITAN_DARK, horizontal=True, strength=1.8).astype(np.float32)
        M._draw_seam_h(f, size // 2, 0, size, width=1, wrap=True)
        M._draw_seam_v(f, size // 2, 0, size, width=1, wrap=True)
        M.draw_recessed_channel_neon(f, int(size * 0.10), int(size * 0.08), int(size * 0.90), int(size * 0.12),
                                     acc_rgb, acc_halo, segments=2)
        arr = M._clamp_u8(f)
    else:
        raise ValueError(f"Unknown static texture kind: {kind}")

    return Image.fromarray(arr, mode="RGBA")


def render_animated(entry: dict) -> tuple[Image.Image, dict]:
    size = entry["size"]
    frames_n = entry.get("frames", 4)
    frametime = entry.get("frametime", 4)
    kind = entry["kind"]
    seed = entry["seed"]
    state = entry.get("state", "idle")
    acc_name = entry.get("accent", "cyan")
    st_rgb, st_halo = state_colors(state)
    acc_rgb, acc_halo = accent_colors(acc_name)

    frames = []
    for fi in range(frames_n):
        phase = (fi / float(frames_n)) * 2.0 * math.pi
        pulse = 0.72 + 0.28 * math.sin(phase)
        if kind == "accent_strip":
            frames.append(M.neon_strip(size, seed, core_rgb=st_rgb, halo_rgb=st_halo,
                                       pulse=pulse, phase_shift=phase))
        elif kind == "server_blade":
            frames.append(_render_server_blade_frame(size, seed, fi, frames_n, st_rgb, st_halo))
        elif kind == "rear_radar":
            frames.append(_render_rear_radar_frame(size, seed, fi, frames_n, st_rgb, st_halo))
        elif kind == "sub_screen":
            frames.append(_render_sub_screen_frame(size, seed, fi, frames_n, st_rgb, st_halo))
        elif kind == "flank_louver":
            glow_rgb = P.AMBER_BRIGHT if state == "armed" else P.CYAN_BRIGHT
            glow_halo = P.AMBER_DEEP if state == "armed" else P.CYAN_DEEP
            frames.append(M.vent_grille(size, seed, slats=8, base=P.TITAN_DARK,
                                        glow_rgb=glow_rgb, glow_halo=glow_halo,
                                        glow_strength=0.42 + 0.35 * (0.5 + 0.5 * math.sin(phase))))
        elif kind == "holo_lens":
            frames.append(_render_holo_lens_frame(size, seed, fi, frames_n))
        elif kind == "coolant":
            frames.append(_render_coolant_frame(size, seed, phase))
        elif kind == "coil":
            frames.append(_render_coil_frame(size, seed, phase, acc_rgb, acc_halo))
        elif kind == "plasma":
            frames.append(_render_plasma_frame(size, seed, phase))
        elif kind == "waveguide":
            frames.append(_render_waveguide_frame(size, seed, phase))
        else:
            raise ValueError(f"Unknown animated kind: {kind}")

    meta = {"animation": {"interpolate": True, "frametime": frametime}}
    return M.make_strip(frames), meta


# ---------------------------------------------------------------------------
# Specialized Hero / Instrument Texture Generators (clean military sci-fi)
# ---------------------------------------------------------------------------

def _render_gravitia_vault(size: int, seed: int) -> np.ndarray:
    """Symmetrical split-door Singularity Vault face (centered round violet seal)."""
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 1), rivets=True,
                      tileable=False, sub_panel_tint=0.02).astype(np.float32)
    cx, cy = size // 2, size // 2
    yy, xx = np.mgrid[0:size, 0:size]
    dist = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
    r_outer = size * 0.34
    r_inner = size * 0.25
    r_core = size * 0.13

    # Dark recessed circular seal housing
    ring_housing = (dist <= r_outer) & (dist >= r_inner * 0.85)
    f[ring_housing, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    # Crisp luminous violet orbital ring + 4 cardinal alignment notches
    ring_glow = np.exp(-((dist - (r_outer + r_inner) * 0.5) / (size * 0.018)) ** 2)
    core_glow = np.exp(-((dist - r_core) / (size * 0.014)) ** 2)
    glow = np.clip(ring_glow + core_glow * 0.85, 0.0, 1.0)
    for c in range(3):
        f[:, :, c] = f[:, :, c] * (1.0 - glow * 0.85) + P.GRAV_VIOLET[c] * glow

    # Clean vertical center seam (where the 2 vault doors part!)
    M._draw_seam_v(f, cx, 0, size, width=max(2, size // 128))
    return M._clamp_u8(f)


def _render_dock_cradle(size: int, seed: int) -> np.ndarray:
    """Clean machined split aerospace blast-gate & cartridge bay surface."""
    f = M.brushed_titan(size, seed, base=P.TITAN_DARK, horizontal=True, strength=2.6).astype(np.float32)
    cut = max(10, size // 22)
    m = int(size * 0.08)
    # Left & right symmetrical chamfered hatch plates meeting cleanly down center seam
    M.draw_chamfer_panel(f, m, m, size // 2 - max(4, size // 64), size - m, cut, P.TITAN_MID, recessed=False)
    M.draw_chamfer_panel(f, size // 2 + max(4, size // 64), m, size - m, size - m, cut, P.TITAN_MID, recessed=False)
    # Center recessed mechanical lock groove & subtle cyan guide ticks
    cx = size // 2
    M._draw_seam_v(f, cx, 0, size, width=max(3, size // 128))
    M.draw_recessed_channel_neon(f, int(size * 0.16), int(size * 0.47), int(size * 0.42), int(size * 0.53),
                                 P.CYAN_BRIGHT, P.CYAN_DEEP, segments=1)
    M.draw_recessed_channel_neon(f, int(size * 0.58), int(size * 0.47), int(size * 0.84), int(size * 0.53),
                                 P.CYAN_BRIGHT, P.CYAN_DEEP, segments=1)
    M._apply_edge_ao(f, border=max(6, size // 26), strength=0.30)
    return M._clamp_u8(f)


def _render_comms_panel(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 2), rivets=True,
                      tileable=False, sub_panel_tint=0.03).astype(np.float32)
    # Recessed dark speaker grille on upper half + 4 clean VU slot bays
    m = int(size * 0.14)
    for i in range(6):
        y = int(size * (0.14 + i * 0.055))
        f[y:y + max(2, size // 64), m:size - m, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    # Lower transceiver status strip
    M._add_glow_rect(f, m, int(size * 0.62), size - m, int(size * 0.66), P.CYAN_BRIGHT, P.CYAN_DEEP, halo_rad=max(3, size // 48))
    return M._clamp_u8(f)


def _render_aux_gauges(size: int, seed: int) -> np.ndarray:
    """Clean 3-channel telemetry bar bay matching HubRenderHelper's 3 live bars (left elbow)."""
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=True,
                      tileable=False, sub_panel_tint=0.0).astype(np.float32)
    m_y0, m_y1 = int(size * 0.14), int(size * 0.86)
    col_w = int(size * 0.16)
    centers = [int(size * 0.24), int(size * 0.50), int(size * 0.76)]
    for cx in centers:
        x0, x1 = cx - col_w // 2, cx + col_w // 2
        f[m_y0:m_y1, x0:x1, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
        M._draw_seam_v(f, x0, m_y0, m_y1, width=max(1, size // 128))
        M._draw_seam_v(f, x1, m_y0, m_y1, width=max(1, size // 128))
        # Subtle graduation scale ticks along side of trough
        for t in range(1, 8):
            ty = m_y0 + int((m_y1 - m_y0) * t / 8.0)
            f[ty:ty + max(1, size // 128), x1 + 2:min(size - 4, x1 + max(4, size // 42)), :3] = np.array(P.TITAN_EDGE, dtype=np.float32)
    return M._clamp_u8(f)


def _render_orbital_compass(size: int, seed: int) -> np.ndarray:
    """Precision circular tactical azimuth compass dial (right elbow)."""
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=True,
                      tileable=False, sub_panel_tint=0.0).astype(np.float32)
    im = Image.fromarray(M._clamp_u8(f), mode="RGBA")
    d = ImageDraw.Draw(im)
    cx, cy = size // 2, size // 2
    r_dial = int(size * 0.40)
    # Recessed dark dial disc
    d.ellipse([cx - r_dial, cy - r_dial, cx + r_dial, cy + r_dial], fill=(10, 16, 24, 255),
              outline=(*P.TITAN_EDGE, 255), width=max(2, size // 96))
    # Concentric range rings
    for frac in (0.35, 0.68, 0.92):
        rr = int(r_dial * frac)
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], outline=(*P.CYAN_DEEP, 255),
                  width=max(1, size // 180))
    # 12 azimuth degree ticks (cardinals highlighted in amber)
    for i in range(12):
        ang = i * (2.0 * math.pi / 12.0)
        card = (i % 3 == 0)
        r0 = r_dial * (0.76 if card else 0.84)
        r1 = r_dial * 0.96
        col = (*P.AMBER_BRIGHT, 255) if card else (*P.CYAN_BRIGHT, 255)
        w = max(2, size // (64 if card else 128))
        d.line([cx + r0 * math.cos(ang), cy + r0 * math.sin(ang),
                cx + r1 * math.cos(ang), cy + r1 * math.sin(ang)], fill=col, width=w)
    # Center pivot jewel
    rp = max(3, size // 36)
    d.ellipse([cx - rp, cy - rp, cx + rp, cy + rp], fill=(*P.AMBER_BRIGHT, 255))
    return np.asarray(im, dtype=np.uint8)


def _render_alarm_matrix(size: int, seed: int, armed: bool) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=True,
                      tileable=False, sub_panel_tint=0.0).astype(np.float32)
    m = int(size * 0.12)
    cols, rows = 4, 2
    gap = int(size * 0.04)
    cw = (size - 2 * m - (cols - 1) * gap) // cols
    ch = (size - 2 * m - (rows - 1) * gap) // rows
    for ry in range(rows):
        for rx in range(cols):
            x0 = m + rx * (cw + gap)
            y0 = m + ry * (ch + gap)
            f[y0:y0 + ch, x0:x0 + cw, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
            if armed:
                col, halo = (P.DANGER_RED, P.DANGER_DEEP) if (rx + ry) % 2 == 0 else (P.AMBER_BRIGHT, P.AMBER_DEEP)
                M._add_glow_rect(f, x0 + gap // 2, y0 + gap // 2, x0 + cw - gap // 2, y0 + ch - gap // 2,
                                 col, halo, halo_rad=max(2, size // 64), intensity=0.92)
            else:
                col, halo = (P.CYAN_BRIGHT, P.CYAN_DEEP) if ry == 0 else (P.TITAN_STEEL, P.TITAN_DARK)
                M._add_glow_rect(f, x0 + gap // 2, y0 + gap // 2, x0 + cw - gap // 2, y0 + ch - gap // 2,
                                 col, halo, halo_rad=max(2, size // 64), intensity=0.55 if ry == 0 else 0.35)
    return M._clamp_u8(f)


def _render_abort_bar(size: int, seed: int) -> np.ndarray:
    f = M.hazard_stripe(size, seed, stripes=4, c1=P.DANGER_RED, c2=P.TITAN_VOID).astype(np.float32)
    # Solid crimson top command face with hazard borders along top/bottom edges
    b = int(size * 0.22)
    f[b:size - b, :, :3] = np.array((168, 34, 46), dtype=np.float32)
    M._add_delta(f, M._periodic_brush(size, seed + 5, horizontal=True, strength=3.0))
    M._draw_seam_h(f, b, 0, size, width=max(1, size // 64))
    M._draw_seam_h(f, size - b, 0, size, width=max(1, size // 64))
    M._apply_edge_ao(f, border=max(4, size // 18), strength=0.30)
    return M._clamp_u8(f)


def _render_launch_cap(size: int, seed: int) -> np.ndarray:
    """Machined military crimson launch switch cap with concentric bevel."""
    f = M._new_rgba(size, (186, 36, 48))
    M._add_delta(f, M._periodic_brush(size, seed, horizontal=True, strength=3.2))
    yy, xx = np.mgrid[0:size, 0:size]
    cx, cy = size * 0.5, size * 0.5
    r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (size * 0.5)
    # Dome shading: bright center highlight, deep crimson rim
    shade = np.clip(1.18 - 0.45 * (r ** 1.6), 0.55, 1.18)
    f[:, :, :3] *= shade[:, :, None]
    # Inner targeting reticle ring
    ring = np.exp(-((r - 0.52) / 0.04) ** 2)
    for c in range(3):
        f[:, :, c] = f[:, :, c] * (1.0 - ring * 0.65) + P.AMBER_BRIGHT[c] * (ring * 0.65)
    M._apply_edge_ao(f, border=max(5, size // 14), strength=0.38)
    return M._clamp_u8(f)


def _render_launch_housing(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_MID, grid=(1, 1), rivets=True,
                      tileable=False, accent_edge="border",
                      accent_rgb=P.AMBER_BRIGHT, accent_halo=P.AMBER_DEEP).astype(np.float32)
    m = int(size * 0.18)
    f[m:size - m, m:size - m, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    return M._clamp_u8(f)


def _render_safety_plate(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=True,
                      tileable=False).astype(np.float32)
    # Central vertical lever channel
    x0, x1 = int(size * 0.40), int(size * 0.60)
    y0, y1 = int(size * 0.18), int(size * 0.82)
    f[y0:y1, x0:x1, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    # Top armed green bar / bottom safe red bar
    M._add_glow_rect(f, int(size * 0.22), int(size * 0.08), int(size * 0.78), int(size * 0.14),
                     P.READY_EMERALD, P.READY_DEEP, halo_rad=2)
    M._add_glow_rect(f, int(size * 0.22), int(size * 0.86), int(size * 0.78), int(size * 0.92),
                     P.DANGER_RED, P.DANGER_DEEP, halo_rad=2)
    return M._clamp_u8(f)


def _render_jog_wheel(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=False, tileable=False).astype(np.float32)
    yy, xx = np.mgrid[0:size, 0:size]
    cx, cy = size * 0.5, size * 0.5
    dist = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
    ang = np.arctan2(yy - cy, xx - cx)
    # Knurled radial grip outer ring
    knurl = np.sin(ang * 24.0) * 16.0
    in_outer = (dist <= size * 0.45) & (dist >= size * 0.34)
    in_inner = dist < size * 0.34
    f[in_outer, :3] = np.array(P.TITAN_STEEL, dtype=np.float32) + knurl[in_outer, None]
    f[in_inner, :3] = np.array(P.TITAN_MID, dtype=np.float32) * (0.85 + 0.25 * (1.0 - dist[in_inner, None] / (size * 0.34)))
    ring = np.exp(-((dist - size * 0.32) / 1.8) ** 2)
    for c in range(3):
        f[:, :, c] = f[:, :, c] * (1.0 - ring * 0.8) + P.CYAN_BRIGHT[c] * (ring * 0.8)
    return M._clamp_u8(f)


def _render_keypad(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=False, tileable=False).astype(np.float32)
    m = int(size * 0.10)
    gap = max(2, size // 32)
    cw = (size - 2 * m - 3 * gap) // 4
    ch = (size - 2 * m - 2 * gap) // 3
    for ry in range(3):
        for rx in range(4):
            x0 = m + rx * (cw + gap)
            y0 = m + ry * (ch + gap)
            f[y0:y0 + ch, x0:x0 + cw, :3] = np.array(P.TITAN_MID, dtype=np.float32)
            col = P.READY_EMERALD if (ry == 2 and rx == 3) else (P.AMBER_BRIGHT if (ry == 2 and rx == 0) else P.CYAN_BRIGHT)
            f[y0 + 2:y0 + 4, x0 + 3:x0 + cw - 3, :3] = np.array(col, dtype=np.float32)
    return M._clamp_u8(f)


def _render_piston(size: int, seed: int) -> np.ndarray:
    """Dark fluted titanium hydraulic actuator shaft (cylindrical vertical shading)."""
    f = M._new_rgba(size, P.TITAN_STEEL)
    xx = np.linspace(0.0, np.pi, size, dtype=np.float32)
    cyl = np.sin(xx) * 28.0 - 10.0
    f[:, :, :3] += cyl[None, :, None]
    # Two dark compression seal rings
    for ry in (int(size * 0.25), int(size * 0.72)):
        rh = max(3, size // 16)
        f[ry:ry + rh, :, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
        M._draw_seam_h(f, ry, 0, size, width=1, wrap=True)
        M._draw_seam_h(f, ry + rh, 0, size, width=1, wrap=True)
    return M._clamp_u8(f)


def _render_capacitor(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 1), rivets=True, tileable=False).astype(np.float32)
    for cx in (int(size * 0.28), int(size * 0.72)):
        w = int(size * 0.24)
        f[int(size * 0.14):int(size * 0.86), cx - w // 2:cx + w // 2, :3] = np.array(P.TITAN_STEEL, dtype=np.float32)
        M._add_glow_rect(f, cx - w // 4, int(size * 0.44), cx + w // 4, int(size * 0.56), P.AMBER_BRIGHT, P.AMBER_DEEP, halo_rad=2)
    return M._clamp_u8(f)


def _render_emitter_ring(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=True, tileable=False).astype(np.float32)
    yy, xx = np.mgrid[0:size, 0:size]
    dist = np.sqrt((xx - size * 0.5) ** 2 + (yy - size * 0.5) ** 2)
    f[dist < size * 0.34, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    ring = np.exp(-((dist - size * 0.30) / (size * 0.03)) ** 2)
    for c in range(3):
        f[:, :, c] = f[:, :, c] * (1.0 - ring * 0.9) + P.CYAN_BRIGHT[c] * (ring * 0.9)
    return M._clamp_u8(f)


def _render_subfloor_grille(size: int, seed: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(2, 2), rivets=False, tileable=True).astype(np.float32)
    step = max(8, size // 8)
    for y in range(2, size, step):
        f[y:y + step // 2, :, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    return M._clamp_u8(f)


def _render_glass(size: int) -> np.ndarray:
    f = M._new_rgba(size, (140, 210, 245), alpha=62)
    # Subtle diagonal specular highlight streak + frame rim
    yy, xx = np.mgrid[0:size, 0:size]
    streak = np.exp(-(((xx + yy) - size * 0.85) / (size * 0.14)) ** 2)
    f[:, :, :3] += streak[:, :, None] * 65.0
    f[:, :, 3] += streak * 45.0
    b = max(2, size // 32)
    f[:b, :, :] = [56, 214, 255, 165]
    f[-b:, :, :] = [56, 214, 255, 165]
    f[:, :b, :] = [56, 214, 255, 165]
    f[:, -b:, :] = [56, 214, 255, 165]
    return M._clamp_u8(f)


# ---------------------------------------------------------------------------
# Animated Strip Frame Renderers
# ---------------------------------------------------------------------------

def _render_server_blade_frame(size: int, seed: int, fi: int, fn: int,
                               st_rgb, st_halo) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 4), rivets=False,
                      tileable=False, sub_panel_tint=0.02).astype(np.float32)
    rows = 4
    rh = size // rows
    for r in range(rows):
        y0 = r * rh + int(rh * 0.25)
        y1 = r * rh + int(rh * 0.75)
        # Left rack vent slot
        f[y0:y1, int(size * 0.08):int(size * 0.62), :3] = np.array(P.TITAN_VOID, dtype=np.float32)
        # Right telemetry LEDs (subtle sequential activity)
        for led in range(3):
            lx0 = int(size * (0.68 + led * 0.08))
            lx1 = lx0 + int(size * 0.05)
            active = ((r + led + fi) % fn) in (0, 1)
            col = st_rgb if active else P.TITAN_STEEL
            M._add_glow_rect(f, lx0, y0 + 2, lx1, y1 - 2, col, st_halo if active else P.TITAN_DARK,
                             halo_rad=max(2, size // 64), intensity=0.95 if active else 0.35)
    return M._clamp_u8(f)


def _render_rear_radar_frame(size: int, seed: int, fi: int, fn: int,
                             st_rgb, st_halo) -> np.ndarray:
    f = M.emissive_screen_base(size, seed, accent=st_rgb, halo=st_halo)
    im = Image.fromarray(M._clamp_u8(f), mode="RGBA")
    d = ImageDraw.Draw(im)
    cx, cy = size // 2, size // 2
    rmax = int(size * 0.36)
    for frac in (0.35, 0.68, 1.0):
        rr = int(rmax * frac)
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], outline=(*st_halo, 255), width=max(1, size // 128))
    # Rotating radar sweep arm
    ang = (fi / float(fn)) * 2.0 * math.pi
    d.line([cx, cy, cx + int(rmax * math.cos(ang)), cy + int(rmax * math.sin(ang))],
           fill=(*st_rgb, 255), width=max(2, size // 64))
    # Target ping dot
    px, py = cx + int(rmax * 0.52), cy - int(rmax * 0.34)
    pr = max(3, size // 42)
    d.ellipse([px - pr, py - pr, px + pr, py + pr], fill=(*st_rgb, 255))
    return np.asarray(im, dtype=np.uint8)


def _render_sub_screen_frame(size: int, seed: int, fi: int, fn: int,
                             st_rgb, st_halo) -> np.ndarray:
    f = M.emissive_screen_base(size, seed, accent=st_rgb, halo=st_halo)
    m = int(size * 0.14)
    # Clean horizontal telemetry waveform
    xs = np.arange(m, size - m)
    phase = (fi / float(fn)) * 2.0 * math.pi
    for x in xs:
        t = (x - m) / float(max(1, size - 2 * m)) * 4.0 * math.pi
        y = int(size * 0.50 + math.sin(t + phase) * size * 0.16)
        f[max(m, y - 2):min(size - m, y + 3), x, :3] = np.array(st_rgb, dtype=np.float32)
    return M._clamp_u8(f)


def _render_holo_lens_frame(size: int, seed: int, fi: int, fn: int) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_DARK, grid=(1, 1), rivets=True, tileable=False).astype(np.float32)
    yy, xx = np.mgrid[0:size, 0:size]
    dist = np.sqrt((xx - size * 0.5) ** 2 + (yy - size * 0.5) ** 2) / (size * 0.5)
    pulse = 0.78 + 0.22 * math.sin((fi / float(fn)) * 2.0 * math.pi)
    f[dist < 0.78, :3] = np.array((8, 16, 26), dtype=np.float32)
    r1 = np.exp(-((dist - 0.66) / 0.045) ** 2)
    r2 = np.exp(-((dist - 0.38) / 0.055) ** 2) * pulse
    core = np.exp(-(dist / 0.18) ** 2) * pulse
    glow = np.clip(r1 + r2 + core, 0.0, 1.0)
    for c in range(3):
        f[:, :, c] = f[:, :, c] * (1.0 - glow * 0.85) + P.CYAN_BRIGHT[c] * glow
    return M._clamp_u8(f)


def _render_coolant_frame(size: int, seed: int, phase: float) -> np.ndarray:
    f = M.panel_plate(size, seed, base=P.TITAN_MID, grid=(1, 2), rivets=False, tileable=True).astype(np.float32)
    yy = np.linspace(0.0, 2.0 * np.pi, size, endpoint=False, dtype=np.float32)
    flow = 0.65 + 0.35 * np.sin(yy * 2.0 - phase)
    x0, x1 = int(size * 0.32), int(size * 0.68)
    f[:, x0:x1, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    M._add_glow_rect(f, int(size * 0.38), 0, int(size * 0.62), size, P.CYAN_BRIGHT, P.CYAN_DEEP, halo_rad=3)
    f[:, x0:x1, :3] *= flow[:, None, None]
    return M._clamp_u8(f)


def _render_coil_frame(size: int, seed: int, phase: float, acc_rgb, acc_halo) -> np.ndarray:
    f = M.vent_grille(size, seed, slats=6, base=P.TITAN_DARK,
                      glow_rgb=acc_rgb, glow_halo=acc_halo,
                      glow_strength=0.55 + 0.35 * math.sin(phase))
    return f


def _render_plasma_frame(size: int, seed: int, phase: float) -> np.ndarray:
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    tx = xx / float(size) * 2.0 * np.pi
    ty = yy / float(size) * 2.0 * np.pi
    field = 0.5 + 0.28 * np.sin(ty * 2.0 - phase) + 0.22 * np.cos(tx * 2.0 + ty + phase)
    f = np.zeros((size, size, 4), dtype=np.float32)
    f[:, :, 0] = 60 + 160 * field
    f[:, :, 1] = 180 + 75 * field
    f[:, :, 2] = 235 + 20 * field
    f[:, :, 3] = 215
    return M._clamp_u8(f)


def _render_waveguide_frame(size: int, seed: int, phase: float) -> np.ndarray:
    f = M.neon_strip(size, seed, core_rgb=P.CYAN_BRIGHT, halo_rgb=P.CYAN_DEEP,
                     pulse=0.88, phase_shift=phase)
    return f


def build_all(out_dir: Path, group: str | None = None, only: set[str] | None = None) -> int:
    spec = json.loads(SPEC_PATH.read_text(encoding="utf-8"))
    out_dir.mkdir(parents=True, exist_ok=True)
    count = 0
    for short, entry in spec["textures"].items():
        if group and entry["group"] != group:
            continue
        if only and short not in only:
            continue
        png_path = out_dir / f"orbital_console_{short}.png"
        meta_path = out_dir / f"orbital_console_{short}.png.mcmeta"
        if entry["group"] == "animated":
            img, meta = render_animated(entry)
            img.save(png_path, optimize=True)
            meta_path.write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")
        else:
            img = render_static(entry)
            img.save(png_path, optimize=True)
            if meta_path.exists():
                meta_path.unlink()
        count += 1
    return count


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--group", default="", choices=["", "primary", "secondary", "animated"])
    ap.add_argument("--only", default="", help="Comma-separated short names")
    ap.add_argument("--out-dir", default=str(DEFAULT_OUT))
    args = ap.parse_args()

    only_set = {s.strip() for s in args.only.split(",") if s.strip()} if args.only else None
    n = build_all(Path(args.out_dir), group=args.group or None, only=only_set)
    print(f"Generated {n} texture(s) into {args.out_dir}")


if __name__ == "__main__":
    main()

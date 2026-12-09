"""Destiny/Overwatch hard-surface v2 static texture library (height-field SDF PBR baker).

Generates all 63 static textures (14 Hero 1024^2, 13 Primary 512^2, 36 Secondary 256^2)
with unified 3-family material contrast:
  - Family A: Structural Gunmetal (dark chassis, recessed troughs)
  - Family B: Satin Aerospace Silver-Titanium (sculpted outer armor plates)
  - Family C: Stealth Composite / Carbon (ergonomic grips, gaskets, deep wells)
  - Family D: Warm Machined Copper / Brass (collars, clasps, busbars, hinges)
  - Family E: Crisp Emissive Indicators (cyan / amber / emerald / red / violet)
"""
from __future__ import annotations

import math
import numpy as np
from PIL import Image, ImageDraw

from . import pbrbake as B
from . import decals as D


def _em_for_accent(accent: str):
    return {
        "amber": B.EM_AMBER,
        "violet": B.EM_VIOLET,
        "emerald": B.EM_EMERALD,
        "red": B.EM_RED,
    }.get(accent, B.EM_CYAN)


def _em_for_state(state: str):
    if state == "armed":
        return B.EM_RED
    if state == "linked":
        return B.EM_EMERALD
    return B.EM_CYAN


# ---------------------------------------------------------------------------
# Hero 1024x1024 Textures
# ---------------------------------------------------------------------------

def swatch_top_deck(size: int = 1024, state: str = "idle", seed: int = 101) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 command bridge deck plate: Satin Silver-Titanium over dark Gunmetal frame."""
    em_pair = _em_for_state(state)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=True, seed=seed)

    c.add_chamfer_plate(0.03, 0.13, 0.97, 0.87, cut=0.055, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.14, 0.24, 0.86, 0.76, cut=0.042, target_h=0.34, mat=B.MAT_GUNMETAL, bevel=0.011)
    c.add_chamfer_plate(0.20, 0.30, 0.80, 0.70, cut=0.030, target_h=0.60, mat=B.MAT_SATIN_LIGHT, bevel=0.010, brush_vert=True)

    inner_mask = (c.xx >= size * 0.21) & (c.xx <= size * 0.79) & (c.yy >= size * 0.31) & (c.yy <= size * 0.69)
    c.carve_seam(np.where(inner_mask, c.xx - size * 0.50, 9999.0), depth=0.18, width_frac=0.004)
    c.carve_seam(np.where(inner_mask, c.yy - size * 0.50, 9999.0), depth=0.14, width_frac=0.0035)

    c.add_chamfer_plate(0.06, 0.42, 0.115, 0.58, cut=0.010, target_h=0.78, mat=B.MAT_COPPER_WARM, bevel=0.007)
    c.add_chamfer_plate(0.885, 0.42, 0.94, 0.58, cut=0.010, target_h=0.78, mat=B.MAT_COPPER_WARM, bevel=0.007)
    c.add_vent_louvers(0.16, 0.88, 0.42, 0.96, count=4, horizontal=True)
    c.add_vent_louvers(0.58, 0.88, 0.84, 0.96, count=4, horizontal=True)

    for bx in (0.09, 0.91):
        for by in (0.19, 0.81):
            c.add_bolt(bx, by, r=0.014, mat=B.MAT_SATIN_LIGHT)
    for bx in (0.24, 0.76):
        for by in (0.34, 0.66):
            c.add_bolt(bx, by, r=0.010, mat=B.MAT_GUNMETAL)
    for bx in (0.34, 0.66):
        for by in (0.17, 0.83):
            c.add_bolt(bx, by, r=0.010, mat=B.MAT_SATIN_LIGHT)

    for sx0, sx1 in ((0.06, 0.115), (0.885, 0.94)):
        c.add_chamfer_plate(sx0, 0.24, sx1, 0.38, cut=0.008, target_h=0.52, mat=B.MAT_GUNMETAL, bevel=0.006)
        c.add_chamfer_plate(sx0, 0.62, sx1, 0.76, cut=0.008, target_h=0.52, mat=B.MAT_GUNMETAL, bevel=0.006)

    c.add_emissive_bar(0.14, 0.055, 0.86, 0.082, em_pair=em_pair, segments=3, intensity=0.95)

    albedo, em = c.bake(slope_scale=16.5, ao_strength=0.66, edge_hi=0.50, grain_amp=0.026, scratch_count=22)
    albedo = D.draw_stencil(albedo, "CYS-01", 0.22, 0.715, h_frac=0.026, rgb=(220, 230, 242), alpha=185)
    tag2 = "ARMED // LIVE" if state == "armed" else ("LINKED // OK" if state == "linked" else "SEC-B // CMD")
    tag_col = (255, 110, 110) if state == "armed" else ((90, 235, 175) if state == "linked" else (228, 174, 64))
    albedo = D.draw_stencil(albedo, tag2, 0.56, 0.715, h_frac=0.022, rgb=tag_col, alpha=195)
    albedo = D.draw_chevrons(albedo, 0.46, 0.165, count=3, h_frac=0.024, rgb=(215, 224, 236), alpha=170)
    return albedo, em


def swatch_hull_zone(size: int = 1024, accent: str = "cyan", tag: str = "SEC-A",
                     seed: int = 106) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 wing hull fascia: two-tone Satin Silver-Titanium + Gunmetal + Copper latches."""
    em_pair = _em_for_accent(accent)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=True, seed=seed)

    c.add_chamfer_plate(0.02, 0.04, 0.98, 0.19, cut=0.025, target_h=0.40, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_emissive_bar(0.09, 0.095, 0.91, 0.132, em_pair=em_pair, segments=3, intensity=0.96)

    c.add_chamfer_plate(0.04, 0.24, 0.475, 0.93, cut=0.040, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.525, 0.24, 0.96, 0.93, cut=0.040, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.11, 0.34, 0.405, 0.66, cut=0.022, target_h=0.50, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.595, 0.34, 0.89, 0.66, cut=0.022, target_h=0.50, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_vent_louvers(0.11, 0.72, 0.405, 0.87, count=4, horizontal=True)
    c.add_vent_louvers(0.595, 0.72, 0.89, 0.87, count=4, horizontal=True)
    c.add_chamfer_plate(0.455, 0.40, 0.545, 0.49, cut=0.012, target_h=0.84, mat=B.MAT_COPPER_WARM, bevel=0.008)
    c.add_chamfer_plate(0.455, 0.69, 0.545, 0.78, cut=0.012, target_h=0.84, mat=B.MAT_COPPER_WARM, bevel=0.008)

    for bx in (0.09, 0.42, 0.58, 0.91):
        for by in (0.29, 0.88):
            c.add_bolt(bx, by, r=0.013, mat=B.MAT_SATIN_LIGHT)

    albedo, em = c.bake(slope_scale=15.5, ao_strength=0.68, edge_hi=0.50, grain_amp=0.021, scratch_count=16)
    albedo = D.draw_stencil(albedo, tag, 0.13, 0.37, h_frac=0.028, rgb=(225, 234, 245), alpha=190)
    albedo = D.draw_stencil(albedo, "ORBITAL-04", 0.61, 0.37, h_frac=0.022, rgb=(210, 222, 236), alpha=175)
    albedo = D.draw_hazard_band(albedo, 0.13, 0.60, 0.385, 0.635, stripes=8)
    return albedo, em


def swatch_front_armor(size: int = 1024, seed: int = 103) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 command bridge front fascia: armored satin brow + copper clasps + amber nav bar."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=True, seed=seed)
    c.add_chamfer_plate(0.04, 0.06, 0.96, 0.74, cut=0.045, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.14, 0.16, 0.86, 0.64, cut=0.032, target_h=0.40, mat=B.MAT_GUNMETAL, bevel=0.012)
    c.add_chamfer_plate(0.24, 0.26, 0.76, 0.54, cut=0.020, target_h=0.62, mat=B.MAT_SATIN_LIGHT, bevel=0.010, brush_vert=True)
    # Extra structural micro-ribs & vents to break up large flat bands
    c.add_vent_louvers(0.18, 0.08, 0.44, 0.14, count=3, horizontal=True)
    c.add_vent_louvers(0.56, 0.08, 0.82, 0.14, count=3, horizontal=True)
    c.add_chamfer_plate(0.07, 0.32, 0.125, 0.48, cut=0.010, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.008)
    c.add_chamfer_plate(0.875, 0.32, 0.93, 0.48, cut=0.010, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.008)
    c.add_chamfer_plate(0.05, 0.78, 0.95, 0.95, cut=0.024, target_h=0.42, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_emissive_bar(0.14, 0.84, 0.86, 0.88, em_pair=B.EM_AMBER, segments=4, intensity=0.94)
    for bx in (0.10, 0.90):
        for by in (0.12, 0.68):
            c.add_bolt(bx, by, r=0.014, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=16.0, ao_strength=0.66, edge_hi=0.50, grain_amp=0.030, scratch_count=22)
    albedo = D.draw_stencil(albedo, "CMD-BRIDGE", 0.28, 0.37, h_frac=0.032, rgb=(28, 34, 44), alpha=185)
    return albedo, em


def swatch_side_armor(size: int = 1024, seed: int = 102) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 heavy ribbed side armor with recessed cooling intake belt."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.18, tileable=True, seed=seed)
    c.add_chamfer_plate(0.04, 0.05, 0.96, 0.42, cut=0.036, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.013)
    c.add_chamfer_plate(0.04, 0.58, 0.96, 0.95, cut=0.036, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.013)
    # Recessed structural sub-pockets + stepped inner satin panels + central louver belt
    c.add_chamfer_plate(0.12, 0.12, 0.47, 0.35, cut=0.018, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.18, 0.17, 0.41, 0.30, cut=0.010, target_h=0.58, mat=B.MAT_SATIN_LIGHT, bevel=0.008)
    c.add_chamfer_plate(0.53, 0.12, 0.88, 0.35, cut=0.018, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.59, 0.17, 0.82, 0.30, cut=0.010, target_h=0.58, mat=B.MAT_SATIN_LIGHT, bevel=0.008)
    c.add_chamfer_plate(0.12, 0.65, 0.47, 0.88, cut=0.018, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.18, 0.70, 0.41, 0.83, cut=0.010, target_h=0.58, mat=B.MAT_SATIN_LIGHT, bevel=0.008)
    c.add_chamfer_plate(0.53, 0.65, 0.88, 0.88, cut=0.018, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.59, 0.70, 0.82, 0.83, cut=0.010, target_h=0.58, mat=B.MAT_SATIN_LIGHT, bevel=0.008)
    c.add_vent_louvers(0.06, 0.44, 0.94, 0.56, count=6, horizontal=False)
    c.add_chamfer_plate(0.45, 0.19, 0.55, 0.28, cut=0.010, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.008)
    c.add_chamfer_plate(0.45, 0.72, 0.55, 0.81, cut=0.010, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.008)
    for bx in (0.09, 0.50, 0.91):
        for by in (0.11, 0.36, 0.64, 0.89):
            c.add_bolt(bx, by, r=0.013, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=13.5, ao_strength=0.66, edge_hi=0.45, grain_amp=0.024, scratch_count=14)
    albedo = D.draw_stencil(albedo, "HULL-S1", 0.18, 0.20, h_frac=0.028, rgb=(220, 230, 242), alpha=185)
    return albedo, em


def swatch_desk_matte(size: int = 1024, seed: int = 108) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 tactical instrument deck surface: satin dark titanium tiles with sculpted relief."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=True, seed=seed)
    for iy in range(2):
        for ix in range(2):
            ox, oy = ix * 0.5, iy * 0.5
            c.add_chamfer_plate(ox + 0.025, oy + 0.025, ox + 0.475, oy + 0.475,
                                cut=0.028, target_h=0.58, mat=B.MAT_GUNMETAL, bevel=0.011)
            c.add_chamfer_plate(ox + 0.07, oy + 0.06, ox + 0.43, oy + 0.14,
                                cut=0.014, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.008)
            c.add_chamfer_plate(ox + 0.07, oy + 0.17, ox + 0.43, oy + 0.43,
                                cut=0.020, target_h=0.40, mat=B.MAT_CARBON_DARK, bevel=0.009)
            c.add_chamfer_plate(ox + 0.12, oy + 0.22, ox + 0.38, oy + 0.38,
                                cut=0.014, target_h=0.49, mat=B.MAT_GUNMETAL, bevel=0.007)
            c.add_bolt(ox + 0.055, oy + 0.445, r=0.010, mat=B.MAT_SATIN_LIGHT)
            c.add_bolt(ox + 0.445, oy + 0.445, r=0.010, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=16.5, ao_strength=0.65, edge_hi=0.48, grain_amp=0.028, scratch_count=18)
    albedo = D.draw_stencil(albedo, "DK-01", 0.09, 0.085, h_frac=0.022, rgb=(28, 34, 44), alpha=185)
    albedo = D.draw_stencil(albedo, "DK-02", 0.59, 0.085, h_frac=0.022, rgb=(28, 34, 44), alpha=185)
    return albedo, em


def swatch_keel_plate(size: int = 1024, seed: int = 111) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 load-bearing structural truss plate with stamped stiffening bays & ribs."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=True, seed=seed)
    for iy in range(2):
        for ix in range(2):
            ox, oy = ix * 0.5, iy * 0.5
            c.add_chamfer_plate(ox + 0.025, oy + 0.025, ox + 0.475, oy + 0.475,
                                cut=0.032, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.011)
            c.add_chamfer_plate(ox + 0.085, oy + 0.085, ox + 0.415, oy + 0.415,
                                cut=0.024, target_h=0.34, mat=B.MAT_GUNMETAL, bevel=0.010)
            # Single clean horizontal stiffening rib (crisp edges <= 25%)
            c.add_chamfer_plate(ox + 0.12, oy + 0.215, ox + 0.38, oy + 0.285,
                                cut=0.010, target_h=0.60, mat=B.MAT_BRUSHED_STEEL, bevel=0.009)
            for bx in (ox + 0.06, ox + 0.44):
                for by in (oy + 0.06, oy + 0.44):
                    c.add_bolt(bx, by, r=0.012, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=9.5, ao_strength=0.60, edge_hi=0.40, grain_amp=0.012, scratch_count=6)
    return albedo, em


def swatch_bulkhead(size: int = 1024, seed: int = 112) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 armored aerospace bulkhead: heavy interlocked silver-titanium blast doors + brass locks."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.18, tileable=True, seed=seed)
    c.add_chamfer_plate(0.03, 0.03, 0.47, 0.97, cut=0.042, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.012)
    c.add_chamfer_plate(0.53, 0.03, 0.97, 0.97, cut=0.042, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.012)
    for x0, x1 in ((0.10, 0.40), (0.60, 0.90)):
        c.add_chamfer_plate(x0, 0.12, x1, 0.44, cut=0.024, target_h=0.44, mat=B.MAT_GUNMETAL, bevel=0.011)
        c.add_chamfer_plate(x0, 0.56, x1, 0.88, cut=0.024, target_h=0.44, mat=B.MAT_GUNMETAL, bevel=0.011)
        c.add_chamfer_plate(x0 + 0.03, 0.25, x1 - 0.03, 0.31, cut=0.008, target_h=0.64, mat=B.MAT_SATIN_LIGHT, bevel=0.007)
        c.add_chamfer_plate(x0 + 0.03, 0.69, x1 - 0.03, 0.75, cut=0.008, target_h=0.64, mat=B.MAT_SATIN_LIGHT, bevel=0.007)
    for yc in (0.28, 0.72):
        c.add_chamfer_plate(0.41, yc - 0.06, 0.59, yc + 0.06, cut=0.016, target_h=0.86, mat=B.MAT_COPPER_WARM, bevel=0.009)
        c.carve_seam(c.xx - size * 0.50, depth=0.16, width_frac=0.004)
        c.add_bolt(0.445, yc, r=0.011, mat=B.MAT_SATIN_LIGHT)
        c.add_bolt(0.555, yc, r=0.011, mat=B.MAT_SATIN_LIGHT)
    for bx in (0.08, 0.42, 0.58, 0.92):
        for by in (0.08, 0.50, 0.92):
            c.add_bolt(bx, by, r=0.013, mat=B.MAT_SATIN_LIGHT)

    albedo, em = c.bake(slope_scale=14.5, ao_strength=0.66, edge_hi=0.48, grain_amp=0.018, scratch_count=14)
    albedo = D.draw_stencil(albedo, "LOCK", 0.16, 0.47, h_frac=0.030, rgb=(28, 34, 44), alpha=180)
    albedo = D.draw_stencil(albedo, "BHD-02", 0.64, 0.47, h_frac=0.030, rgb=(28, 34, 44), alpha=180)
    return albedo, em


def swatch_armor_heavy(size: int = 1024, seed: int = 201) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 dark structural gunmetal armor with sculpted chamfer reliefs & satin corner tabs."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=True, seed=seed)
    for iy in range(2):
        for ix in range(2):
            ox, oy = ix * 0.5, iy * 0.5
            c.add_chamfer_plate(ox + 0.025, oy + 0.025, ox + 0.475, oy + 0.475,
                                cut=0.032, target_h=0.62, mat=B.MAT_GUNMETAL, bevel=0.012)
            # Satin armor insert accent strip across top edge of each armor block
            c.add_chamfer_plate(ox + 0.075, oy + 0.065, ox + 0.425, oy + 0.165,
                                cut=0.016, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.008)
            # Recessed dark mechanical inspection bay
            c.add_chamfer_plate(ox + 0.095, oy + 0.21, ox + 0.405, oy + 0.405,
                                cut=0.020, target_h=0.38, mat=B.MAT_GUNMETAL_DARK, bevel=0.009)
            c.add_chamfer_plate(ox + 0.15, oy + 0.265, ox + 0.35, oy + 0.35,
                                cut=0.012, target_h=0.52, mat=B.MAT_GUNMETAL, bevel=0.007)
            c.add_bolt(ox + 0.06, oy + 0.44, r=0.011, mat=B.MAT_SATIN_LIGHT)
            c.add_bolt(ox + 0.44, oy + 0.44, r=0.011, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=16.5, ao_strength=0.68, edge_hi=0.50, grain_amp=0.026, scratch_count=18)
    return albedo, em


def swatch_gravitia_vault(size: int = 1024, seed: int = 207) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 SS-06 Gravitia Singularity Vault well floor with Dyson containment rings."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.16, tileable=False, seed=seed)
    # Outer satin-titanium octagon containment rim
    c.add_chamfer_plate(0.03, 0.03, 0.97, 0.97, cut=0.14, target_h=0.74, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.10, 0.10, 0.90, 0.90, cut=0.12, target_h=0.36, mat=B.MAT_GUNMETAL_DARK, bevel=0.012)
    # Circular stepped singularity crucible well
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.36), 0.56, bevel_frac=0.014, mat=B.MAT_GUNMETAL)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.30), 0.24, bevel_frac=0.012, mat=B.MAT_COMPOSITE)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.18), 0.42, bevel_frac=0.010, mat=B.MAT_GUNMETAL_DARK)
    # 4 cardinal machined copper gravitational clamps
    for x0, y0, x1, y1 in (
        (0.44, 0.06, 0.56, 0.16), (0.44, 0.84, 0.56, 0.94),
        (0.06, 0.44, 0.16, 0.56), (0.84, 0.44, 0.94, 0.56),
    ):
        c.add_chamfer_plate(x0, y0, x1, y1, cut=0.012, target_h=0.84, mat=B.MAT_COPPER_WARM, bevel=0.008)
    for bx in (0.14, 0.86):
        for by in (0.14, 0.86):
            c.add_bolt(bx, by, r=0.016, mat=B.MAT_SATIN_LIGHT)

    # Luminous concentric violet singularity emitter rings
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    dist = np.sqrt((xx - size * 0.5) ** 2 + (yy - size * 0.5) ** 2) / float(size)
    r1 = np.exp(-((dist - 0.33) / 0.008) ** 2)
    r2 = np.exp(-((dist - 0.22) / 0.006) ** 2)
    h1 = np.exp(-((dist - 0.33) / 0.022) ** 2)
    h2 = np.exp(-((dist - 0.22) / 0.018) ** 2)
    core_w = np.clip(r1 + r2, 0.0, 1.0)
    halo_w = np.clip(h1 * 0.85 + h2 * 0.70, 0.0, 1.0)
    for ch in range(3):
        c.emissive[:, :, ch] = np.clip(B.EM_VIOLET[0][ch] * core_w + B.EM_VIOLET[1][ch] * halo_w, 0, 255)
    c.emissive[:, :, 3] = np.clip((core_w + halo_w * 0.7) * 255.0, 0, 255)

    albedo, em = c.bake(slope_scale=15.0, ao_strength=0.68, edge_hi=0.50, grain_amp=0.024, scratch_count=14)
    albedo = D.draw_stencil(albedo, "SS-06", 0.405, 0.478, h_frac=0.042, rgb=(224, 178, 255), alpha=220)
    albedo = D.draw_hazard_band(albedo, 0.19, 0.86, 0.39, 0.895, stripes=6)
    albedo = D.draw_hazard_band(albedo, 0.61, 0.86, 0.81, 0.895, stripes=6)
    return albedo, em


def swatch_dock_cradle(size: int = 1024, seed: int = 208) -> tuple[np.ndarray, np.ndarray]:
    """Hero 1024x1024 Stellar Remote Docking Well floor with copper pogo rails & guide channels."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=False, seed=seed)
    c.add_chamfer_plate(0.03, 0.03, 0.97, 0.97, cut=0.045, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.013)
    c.add_chamfer_plate(0.11, 0.11, 0.89, 0.89, cut=0.032, target_h=0.30, mat=B.MAT_GUNMETAL_DARK, bevel=0.011)
    # Precision sliding rail tracks left & right
    c.add_chamfer_plate(0.15, 0.16, 0.25, 0.84, cut=0.012, target_h=0.62, mat=B.MAT_BRUSHED_STEEL, bevel=0.008, brush_vert=True)
    c.add_chamfer_plate(0.75, 0.16, 0.85, 0.84, cut=0.012, target_h=0.62, mat=B.MAT_BRUSHED_STEEL, bevel=0.008, brush_vert=True)
    # Recessed cartridge contact cradle in center
    c.add_chamfer_plate(0.30, 0.22, 0.70, 0.78, cut=0.022, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.009)
    # 5 copper gold-plated data contact pads across center bus
    for i in range(5):
        px0 = 0.35 + i * 0.064
        c.add_chamfer_plate(px0, 0.44, px0 + 0.042, 0.56, cut=0.006, target_h=0.76, mat=B.MAT_COPPER_WARM, bevel=0.006)
    c.add_emissive_bar(0.32, 0.145, 0.68, 0.178, em_pair=B.EM_CYAN, segments=2, intensity=0.95)
    c.add_emissive_bar(0.32, 0.822, 0.68, 0.855, em_pair=B.EM_CYAN, segments=2, intensity=0.95)
    for bx in (0.075, 0.925):
        for by in (0.075, 0.925):
            c.add_bolt(bx, by, r=0.015, mat=B.MAT_SATIN_LIGHT)

    albedo, em = c.bake(slope_scale=15.0, ao_strength=0.68, edge_hi=0.50, grain_amp=0.021, scratch_count=14)
    albedo = D.draw_stencil(albedo, "DOCK-BUS", 0.35, 0.27, h_frac=0.030, rgb=(220, 232, 245), alpha=195)
    albedo = D.draw_chevrons(albedo, 0.45, 0.65, count=3, h_frac=0.032, rgb=(62, 224, 255), alpha=200)
    return albedo, em


# ---------------------------------------------------------------------------
# Primary 512x512 Textures
# ---------------------------------------------------------------------------

def swatch_pier_armor(size: int = 512, accent: str = "cyan", tag: str = "P-01",
                      seed: int = 202) -> tuple[np.ndarray, np.ndarray]:
    em_pair = _em_for_accent(accent)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=True, seed=seed)
    c.add_chamfer_plate(0.06, 0.04, 0.94, 0.45, cut=0.04, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015, brush_vert=True)
    c.add_chamfer_plate(0.06, 0.55, 0.94, 0.96, cut=0.04, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015, brush_vert=True)
    c.add_chamfer_plate(0.16, 0.12, 0.84, 0.37, cut=0.022, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.011)
    c.add_chamfer_plate(0.16, 0.63, 0.84, 0.88, cut=0.022, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.011)
    c.add_emissive_bar(0.16, 0.482, 0.84, 0.518, em_pair=em_pair, segments=2, intensity=0.94)
    for bx in (0.12, 0.88):
        for by in (0.10, 0.39, 0.61, 0.90):
            c.add_bolt(bx, by, r=0.018, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=15.0, ao_strength=0.66, edge_hi=0.50, grain_amp=0.022, scratch_count=12)
    albedo = D.draw_stencil(albedo, tag, 0.22, 0.21, h_frac=0.048, rgb=(225, 235, 245), alpha=190)
    return albedo, em


def swatch_radiator(size: int = 512, seed: int = 204) -> tuple[np.ndarray, np.ndarray]:
    """Deep anodized cooling radiator fin bank with brushed metallic fin crowns."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.14, tileable=True, seed=seed)
    # Outer vertical structural clamping rails
    c.add_chamfer_plate(0.02, 0.02, 0.14, 0.98, cut=0.014, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.010)
    c.add_chamfer_plate(0.86, 0.02, 0.98, 0.98, cut=0.014, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.010)
    # 6 horizontal sculpted cooling fins (clean crisp silhouette, mip-safe!)
    c.add_vent_louvers(0.15, 0.05, 0.85, 0.95, count=6, horizontal=True)
    for by in (0.12, 0.50, 0.88):
        c.add_bolt(0.08, by, r=0.018, mat=B.MAT_SATIN_LIGHT)
        c.add_bolt(0.92, by, r=0.018, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=11.0, ao_strength=0.64, edge_hi=0.44, grain_amp=0.014, scratch_count=6)
    return albedo, em


def swatch_monolith(size: int = 512, seed: int = 205) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.18, tileable=True, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.42, 0.96, cut=0.032, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014, brush_vert=True)
    c.add_chamfer_plate(0.58, 0.04, 0.96, 0.96, cut=0.032, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014, brush_vert=True)
    c.add_chamfer_plate(0.11, 0.16, 0.35, 0.84, cut=0.020, target_h=0.45, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.65, 0.16, 0.89, 0.84, cut=0.020, target_h=0.45, mat=B.MAT_GUNMETAL, bevel=0.010)
    # Central vertical copper bridge + glowing cyan data channel
    c.add_chamfer_plate(0.43, 0.44, 0.57, 0.56, cut=0.014, target_h=0.82, mat=B.MAT_COPPER_WARM, bevel=0.009)
    c.add_emissive_bar(0.478, 0.08, 0.522, 0.40, em_pair=B.EM_CYAN, segments=1, intensity=0.95)
    c.add_emissive_bar(0.478, 0.60, 0.522, 0.92, em_pair=B.EM_CYAN, segments=1, intensity=0.95)
    albedo, em = c.bake(slope_scale=15.0, ao_strength=0.66, edge_hi=0.48, grain_amp=0.021, scratch_count=12)
    return albedo, em


def swatch_tower_pedestal(size: int = 512, seed: int = 206) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=True, seed=seed)
    c.add_chamfer_plate(0.06, 0.22, 0.94, 0.94, cut=0.045, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.16, 0.34, 0.84, 0.82, cut=0.028, target_h=0.44, mat=B.MAT_GUNMETAL, bevel=0.011)
    c.add_vent_louvers(0.22, 0.56, 0.78, 0.76, count=3, horizontal=True)
    c.add_chamfer_plate(0.06, 0.04, 0.94, 0.18, cut=0.022, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.012)
    c.add_emissive_bar(0.14, 0.09, 0.86, 0.13, em_pair=B.EM_CYAN, segments=2, intensity=0.94)
    for bx in (0.12, 0.88):
        for by in (0.28, 0.88):
            c.add_bolt(bx, by, r=0.016, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=8.2, ao_strength=0.55, edge_hi=0.38, grain_amp=0.010, scratch_count=3)
    albedo = D.draw_stencil(albedo, "EMIT-T", 0.24, 0.38, h_frac=0.040, rgb=(220, 232, 245), alpha=185)
    return albedo, em


def swatch_comms_panel(size: int = 512, seed: int = 209) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.04, target_h=0.70, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    # Recessed acoustic speaker grille + RF VU bar bay
    c.add_chamfer_plate(0.12, 0.12, 0.88, 0.52, cut=0.024, target_h=0.34, mat=B.MAT_COMPOSITE, bevel=0.010)
    c.add_vent_louvers(0.16, 0.18, 0.84, 0.46, count=2, horizontal=True)
    c.add_chamfer_plate(0.12, 0.58, 0.88, 0.88, cut=0.024, target_h=0.38, mat=B.MAT_GUNMETAL, bevel=0.012)
    c.add_emissive_bar(0.18, 0.72, 0.82, 0.78, em_pair=B.EM_CYAN, segments=2, intensity=0.95)
    for bx in (0.09, 0.91):
        for by in (0.09, 0.91):
            c.add_bolt(bx, by, r=0.016, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=7.5, ao_strength=0.54, edge_hi=0.36, grain_amp=0.010, scratch_count=2)
    albedo = D.draw_stencil(albedo, "RF-COM", 0.22, 0.61, h_frac=0.042, rgb=(225, 236, 246), alpha=205)
    return albedo, em


def swatch_aux_gauges(size: int = 512, seed: int = 210) -> tuple[np.ndarray, np.ndarray]:
    """3-channel recessed telemetry meter bed (no static baked fill bars — live bars are rendered by Java)."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.06, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.11, 0.11, 0.89, 0.89, cut=0.04, target_h=0.26, mat=B.MAT_COMPOSITE, bevel=0.012)
    # 3 clean dark recessed meter troughs (aligned to HubRenderHelper live bars)
    channels = [(0.19, 0.35), (0.42, 0.58), (0.65, 0.81)]
    for x0, x1 in channels:
        c.add_chamfer_plate(x0, 0.17, x1, 0.77, cut=0.010, target_h=0.14, mat=B.MAT_CARBON_DARK, bevel=0.008)
        # Subtle micro tick-scale rungs along trough edges (very dim so live Java bars pop cleanly)
        for step in range(5):
            ty = 0.23 + step * 0.12
            c.add_emissive_bar(x0 + 0.012, ty, x0 + 0.032, ty + 0.010, em_pair=B.EM_CYAN, segments=1, intensity=0.38)
            c.add_emissive_bar(x1 - 0.032, ty, x1 - 0.012, ty + 0.010, em_pair=B.EM_CYAN, segments=1, intensity=0.38)
    for bx in (0.095, 0.905):
        for by in (0.095, 0.905):
            c.add_bolt(bx, by, r=0.016, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=13.5, ao_strength=0.64, edge_hi=0.48, grain_amp=0.016, scratch_count=6)
    albedo = D.draw_stencil(albedo, "PWR", 0.215, 0.805, h_frac=0.036, rgb=(205, 224, 240), alpha=220)
    albedo = D.draw_stencil(albedo, "CAP", 0.445, 0.805, h_frac=0.036, rgb=(205, 224, 240), alpha=220)
    albedo = D.draw_stencil(albedo, "FLX", 0.675, 0.805, h_frac=0.036, rgb=(205, 224, 240), alpha=220)
    # Rotate 180 deg so stencil & top-of-gauge face upright toward the seated player
    return np.ascontiguousarray(np.rot90(albedo, 2)), np.ascontiguousarray(np.rot90(em, 2))


def swatch_orbital_compass(size: int = 512, seed: int = 211) -> tuple[np.ndarray, np.ndarray]:
    """Emissive orbital azimuth compass dial inside machined satin titanium & copper bezel (no static needle)."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.08, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.41), 0.78, bevel_frac=0.012, mat=B.MAT_COPPER_WARM)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.36), 0.24, bevel_frac=0.012, mat=B.MAT_COMPOSITE)
    for bx in (0.12, 0.88):
        for by in (0.12, 0.88):
            c.add_bolt(bx, by, r=0.018, mat=B.MAT_SATIN_LIGHT)

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    dx, dy = (xx - size * 0.5) / float(size), (yy - size * 0.5) / float(size)
    dist = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)
    ring1 = np.exp(-((dist - 0.32) / 0.007) ** 2)
    ring2 = np.exp(-((dist - 0.18) / 0.005) ** 2)
    ticks = np.exp(-((dist - 0.27) / 0.022) ** 2) * (np.cos(ang * 12.0) > 0.94).astype(np.float32)
    cross = ((np.abs(dx) < 0.0035) | (np.abs(dy) < 0.0035)) & (dist < 0.31) & (dist > 0.06)
    core = np.clip(ring1 + ring2 * 0.65 + ticks * 0.75 + cross.astype(np.float32) * 0.45, 0.0, 1.0)
    for ch in range(3):
        c.emissive[:, :, ch] = np.clip(B.EM_CYAN[0][ch] * core + B.EM_CYAN[1][ch] * core * 0.6, 0, 255)
    c.emissive[:, :, 3] = np.clip(core * 255.0, 0, 255)

    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.64, edge_hi=0.48, grain_amp=0.016, scratch_count=6)
    albedo = D.draw_stencil(albedo, "N", 0.484, 0.215, h_frac=0.044, rgb=(255, 196, 68), alpha=240)
    albedo = D.draw_stencil(albedo, "S", 0.484, 0.742, h_frac=0.038, rgb=(190, 232, 252), alpha=215)
    # Rotate 180 deg so N is at the top/far edge facing upright toward the seated player
    return np.ascontiguousarray(np.rot90(albedo, 2)), np.ascontiguousarray(np.rot90(em, 2))


def swatch_alarm_matrix(size: int = 512, state: str = "idle", seed: int = 212) -> tuple[np.ndarray, np.ndarray]:
    """6-cell aerospace annunciator matrix visor."""
    armed = (state == "armed")
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.03, 0.06, 0.97, 0.94, cut=0.035, target_h=0.70, mat=B.MAT_SATIN_TITAN, bevel=0.013)
    c.add_chamfer_plate(0.08, 0.14, 0.92, 0.86, cut=0.022, target_h=0.30, mat=B.MAT_COMPOSITE, bevel=0.010)
    for row in range(2):
        for col in range(3):
            x0, x1 = 0.11 + col * 0.27, 0.35 + col * 0.27
            y0, y1 = 0.19 + row * 0.34, 0.47 + row * 0.34
            c.add_chamfer_plate(x0, y0, x1, y1, cut=0.014, target_h=0.42, mat=B.MAT_GUNMETAL, bevel=0.008)
            if armed:
                ep = B.EM_RED if (row == 0 or col == 1) else B.EM_AMBER
                inten = 0.98
            else:
                ep = B.EM_CYAN if col == 0 else (B.EM_EMERALD if col == 1 else B.EM_VIOLET)
                inten = 0.86 if row == 0 else 0.55
            c.add_emissive_bar(x0 + 0.05, y0 + 0.10, x1 - 0.05, y1 - 0.10, em_pair=ep, segments=1, intensity=inten)
    albedo, em = c.bake(slope_scale=6.5, ao_strength=0.52, edge_hi=0.34, grain_amp=0.009, scratch_count=2)
    return albedo, em


def swatch_carbon(size: int = 512, seed: int = 109) -> tuple[np.ndarray, np.ndarray]:
    """Crisp anisotropic carbon-fiber twill weave with satin trim channel (zero seam, zero noise!)."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_CARBON_DARK, base_h=0.36, tileable=True, seed=seed)
    # Smooth periodic diagonal carbon-fiber weave (10 cells across 512 -> crisp silky sheen, not noisy!)
    u = (c.xx / size) * 10.0 * 2.0 * math.pi
    v = (c.yy / size) * 10.0 * 2.0 * math.pi
    diag = 0.5 + 0.5 * np.sin(u + v)
    cross = 0.5 + 0.5 * np.cos(u - v)
    weave = (0.65 * diag + 0.35 * cross).astype(np.float32)
    c.H = 0.30 + 0.22 * weave
    c.albedo[:, :, 0] = 22.0 + 18.0 * weave
    c.albedo[:, :, 1] = 27.0 + 20.0 * weave
    c.albedo[:, :, 2] = 34.0 + 24.0 * weave
    c.roughness[:] = 0.44 - 0.10 * weave
    c.metallic[:] = 0.45
    # Inset satin aerospace binding rails (strictly inside 0.04..0.96 -> 0 tile seam!)
    c.add_chamfer_plate(0.05, 0.05, 0.95, 0.14, cut=0.016, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.010)
    c.add_chamfer_plate(0.05, 0.86, 0.95, 0.95, cut=0.016, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.010)
    albedo, em = c.bake(slope_scale=8.5, ao_strength=0.58, edge_hi=0.40, grain_amp=0.012, scratch_count=4)
    return albedo, em


def swatch_brushed_metal(size: int = 512, seed: int = 110) -> tuple[np.ndarray, np.ndarray]:
    """Primary 512x512 CNC-machined aerospace brushed titanium trim & actuator metal."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_BRUSHED_STEEL, base_h=0.52, tileable=True, seed=seed)
    c.add_chamfer_plate(0.03, 0.04, 0.97, 0.46, cut=0.025, target_h=0.70, mat=B.MAT_SATIN_LIGHT, bevel=0.014)
    c.add_chamfer_plate(0.03, 0.54, 0.97, 0.96, cut=0.025, target_h=0.70, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.10, 0.19, 0.90, 0.31, cut=0.015, target_h=0.38, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.10, 0.69, 0.90, 0.81, cut=0.015, target_h=0.38, mat=B.MAT_GUNMETAL, bevel=0.010)
    for bx in (0.07, 0.93):
        for by in (0.25, 0.75):
            c.add_bolt(bx, by, r=0.018, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=15.0, ao_strength=0.60, edge_hi=0.52, grain_amp=0.026, scratch_count=16)
    return albedo, em


def swatch_bottom_plate(size: int = 512, seed: int = 104) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.20, tileable=True, seed=seed)
    for iy in range(2):
        for ix in range(2):
            ox, oy = ix * 0.5, iy * 0.5
            c.add_chamfer_plate(ox + 0.03, oy + 0.03, ox + 0.47, oy + 0.47,
                                cut=0.032, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.012)
            c.add_chamfer_plate(ox + 0.11, oy + 0.11, ox + 0.39, oy + 0.39,
                                cut=0.022, target_h=0.32, mat=B.MAT_GUNMETAL_DARK, bevel=0.010)
            c.add_bolt(ox + 0.075, oy + 0.075, r=0.014, mat=B.MAT_SATIN_LIGHT)
            c.add_bolt(ox + 0.425, oy + 0.425, r=0.014, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=11.5, ao_strength=0.62, edge_hi=0.44, grain_amp=0.015, scratch_count=8)
    return albedo, em


# ---------------------------------------------------------------------------
# Secondary 256x256 Hardware, Button, Trim & Mechanical Textures
# ---------------------------------------------------------------------------

def swatch_launch_cap(size: int = 256, seed: int = 421) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.18, tileable=False, seed=seed)
    c.add_chamfer_plate(0.05, 0.05, 0.95, 0.95, cut=0.12, target_h=0.72, mat=B.MAT_LACQUER_CRIMSON, bevel=0.015)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.34), 0.48, bevel_frac=0.013, mat=((142, 26, 34), 0.36, 0.30))
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.20), 0.76, bevel_frac=0.012, mat=B.MAT_LACQUER_CRIMSON)
    for bx in (0.14, 0.86):
        for by in (0.14, 0.86):
            c.add_bolt(bx, by, r=0.022, mat=B.MAT_SATIN_LIGHT)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    dist = np.sqrt((xx - size * 0.5) ** 2 + (yy - size * 0.5) ** 2) / float(size)
    ring_core = np.exp(-((dist - 0.27) / 0.008) ** 2)
    ring_halo = np.exp(-((dist - 0.27) / 0.019) ** 2)
    for ch in range(3):
        c.emissive[:, :, ch] = np.clip(B.EM_AMBER[0][ch] * ring_core + B.EM_AMBER[1][ch] * ring_halo * 0.80, 0, 255)
    c.emissive[:, :, 3] = np.clip((ring_core + ring_halo * 0.65) * 255.0, 0, 255)
    albedo, em = c.bake(slope_scale=6.8, ao_strength=0.54, edge_hi=0.38, grain_amp=0.011, scratch_count=4)
    albedo = D.draw_stencil(albedo, "FIRE", 0.36, 0.46, h_frac=0.085, rgb=(255, 240, 220), alpha=225)
    return albedo, em


def swatch_launch_housing(size: int = 256, seed: int = 422) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.10, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.016)
    c.add_chamfer_plate(0.16, 0.16, 0.84, 0.84, cut=0.07, target_h=0.32, mat=B.MAT_COMPOSITE, bevel=0.014)
    for bx in (0.12, 0.88):
        for by in (0.12, 0.88):
            c.add_bolt(bx, by, r=0.024, mat=B.MAT_COPPER_WARM)
    albedo, em = c.bake(slope_scale=13.0, ao_strength=0.64, edge_hi=0.48, grain_amp=0.018, scratch_count=6)
    albedo = D.draw_hazard_band(albedo, 0.18, 0.06, 0.82, 0.11, stripes=8)
    albedo = D.draw_hazard_band(albedo, 0.18, 0.89, 0.82, 0.94, stripes=8)
    return albedo, em


def swatch_abort_bar(size: int = 256, seed: int = 401) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.18, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.08, 0.96, 0.92, cut=0.05, target_h=0.72, mat=B.MAT_LACQUER_CRIMSON, bevel=0.016)
    c.add_chamfer_plate(0.10, 0.22, 0.90, 0.78, cut=0.03, target_h=0.56, mat=((142, 26, 34), 0.36, 0.32), bevel=0.012)
    c.add_chamfer_plate(0.04, 0.24, 0.10, 0.76, cut=0.012, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.008)
    c.add_chamfer_plate(0.90, 0.24, 0.96, 0.76, cut=0.012, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.008)
    albedo, em = c.bake(slope_scale=10.0, ao_strength=0.58, edge_hi=0.42, grain_amp=0.014, scratch_count=5)
    albedo = D.draw_stencil(albedo, "ABORT", 0.30, 0.44, h_frac=0.12, rgb=(255, 240, 230), alpha=225)
    return albedo, em


def swatch_bezel(size: int = 256, accent: str = "cyan", seed: int = 402) -> tuple[np.ndarray, np.ndarray]:
    em_pair = _em_for_accent(accent)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.03, 0.03, 0.97, 0.97, cut=0.05, target_h=0.70, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.11, 0.11, 0.89, 0.89, cut=0.035, target_h=0.34, mat=B.MAT_GUNMETAL, bevel=0.012)
    c.add_emissive_bar(0.16, 0.055, 0.84, 0.085, em_pair=em_pair, segments=2, intensity=0.92)
    for bx in (0.08, 0.92):
        for by in (0.08, 0.92):
            c.add_bolt(bx, by, r=0.020, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=13.5, ao_strength=0.64, edge_hi=0.48, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_clamp(size: int = 256, seed: int = 403) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=True, seed=seed)
    c.add_chamfer_plate(0.06, 0.06, 0.94, 0.94, cut=0.06, target_h=0.72, mat=B.MAT_SATIN_LIGHT, bevel=0.016)
    c.add_chamfer_plate(0.20, 0.24, 0.80, 0.76, cut=0.03, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.012)
    c.add_chamfer_plate(0.34, 0.34, 0.66, 0.66, cut=0.02, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.010)
    for bx in (0.14, 0.86):
        for by in (0.14, 0.86):
            c.add_bolt(bx, by, r=0.024, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=13.5, ao_strength=0.62, edge_hi=0.50, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_braided_conduit(size: int = 256, seed: int = 404) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.30, tileable=True, seed=seed)
    # Periodic braided armored hose mesh
    u = (c.xx / size) * 8.0 * np.pi * 2.0
    v = (c.yy / size) * 8.0 * np.pi * 2.0
    braid = 0.5 + 0.5 * np.cos(u + v) * np.cos(u - v)
    c.H = 0.24 + 0.48 * braid.astype(np.float32)
    c.albedo[:, :, 0] = 28.0 + 34.0 * braid
    c.albedo[:, :, 1] = 34.0 + 38.0 * braid
    c.albedo[:, :, 2] = 42.0 + 44.0 * braid
    c.roughness[:] = 0.42
    c.metallic[:] = 0.76
    # Transverse copper cable tie (inset from x=0/1 to keep zero horizontal seam!)
    c.add_chamfer_plate(0.04, 0.44, 0.96, 0.56, cut=0.015, target_h=0.82, mat=B.MAT_COPPER_WARM, bevel=0.012)
    albedo, em = c.bake(slope_scale=9.5, ao_strength=0.58, edge_hi=0.44, grain_amp=0.014, scratch_count=4)
    return albedo, em


def swatch_capacitor(size: int = 256, seed: int = 405) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.05, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.10, 0.14, 0.90, 0.86, cut=0.03, target_h=0.38, mat=B.MAT_GUNMETAL, bevel=0.012)
    for cx in (0.26, 0.50, 0.74):
        c.apply_sdf_plate(c.sdf_circle(cx, 0.50, 0.11), 0.78, bevel_frac=0.012, mat=B.MAT_COPPER_WARM)
        c.apply_sdf_plate(c.sdf_circle(cx, 0.50, 0.055), 0.45, bevel_frac=0.008, mat=B.MAT_COMPOSITE)
    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.66, edge_hi=0.48, grain_amp=0.018, scratch_count=8)
    albedo = D.draw_stencil(albedo, "HV-CAP", 0.34, 0.18, h_frac=0.055, rgb=(225, 234, 245), alpha=195)
    return albedo, em


def swatch_copper(size: int = 256, ribbed: bool = False, seed: int = 406) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COPPER_DARK, base_h=0.24, tileable=True, seed=seed)
    if ribbed:
        for i in range(4):
            y0 = 0.04 + i * 0.24
            c.add_chamfer_plate(0.03, y0, 0.97, y0 + 0.18, cut=0.018, target_h=0.76, mat=B.MAT_COPPER_WARM, bevel=0.012)
    else:
        c.add_chamfer_plate(0.05, 0.05, 0.95, 0.95, cut=0.05, target_h=0.74, mat=B.MAT_COPPER_WARM, bevel=0.015)
        c.add_chamfer_plate(0.18, 0.18, 0.82, 0.82, cut=0.03, target_h=0.52, mat=B.MAT_COPPER_DARK, bevel=0.012)
        for bx in (0.12, 0.88):
            for by in (0.12, 0.88):
                c.add_bolt(bx, by, r=0.022, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=13.5, ao_strength=0.60, edge_hi=0.52, grain_amp=0.020, scratch_count=8)
    return albedo, em


def swatch_rail_bevel(size: int = 256, seed: int = 427) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=True, seed=seed)
    c.add_chamfer_plate(0.03, 0.06, 0.97, 0.44, cut=0.022, target_h=0.70, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.03, 0.56, 0.97, 0.94, cut=0.022, target_h=0.62, mat=B.MAT_GUNMETAL, bevel=0.014)
    c.add_chamfer_plate(0.12, 0.19, 0.88, 0.31, cut=0.014, target_h=0.40, mat=B.MAT_GUNMETAL_DARK, bevel=0.010)
    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.64, edge_hi=0.50, grain_amp=0.020, scratch_count=8)
    return albedo, em


def swatch_elbow_hinge(size: int = 256, seed: int = 409) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.05, 0.05, 0.95, 0.95, cut=0.10, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.016)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.34), 0.78, bevel_frac=0.014, mat=B.MAT_COPPER_WARM)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.24), 0.52, bevel_frac=0.012, mat=B.MAT_GUNMETAL)
    c.add_bolt(0.50, 0.50, r=0.11, mat=B.MAT_SATIN_LIGHT)
    for bx in (0.14, 0.86):
        for by in (0.14, 0.86):
            c.add_bolt(bx, by, r=0.022, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.64, edge_hi=0.50, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_vent(size: int = 256, slats: int = 7, seed: int = 411) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.14, tileable=True, seed=seed)
    c.add_chamfer_plate(0.02, 0.02, 0.12, 0.98, cut=0.012, target_h=0.66, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.88, 0.02, 0.98, 0.98, cut=0.012, target_h=0.66, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_vent_louvers(0.13, 0.04, 0.87, 0.96, count=slats, horizontal=True)
    albedo, em = c.bake(slope_scale=15.0, ao_strength=0.68, edge_hi=0.50, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_foot_cowl(size: int = 256, seed: int = 412) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=True, seed=seed)
    c.add_chamfer_plate(0.05, 0.05, 0.95, 0.95, cut=0.05, target_h=0.62, mat=B.MAT_GUNMETAL, bevel=0.014)
    c.add_chamfer_plate(0.14, 0.16, 0.86, 0.34, cut=0.02, target_h=0.74, mat=B.MAT_SATIN_TITAN, bevel=0.010)
    c.add_chamfer_plate(0.14, 0.44, 0.86, 0.84, cut=0.025, target_h=0.38, mat=B.MAT_GUNMETAL_DARK, bevel=0.011)
    for bx in (0.11, 0.89):
        for by in (0.11, 0.89):
            c.add_bolt(bx, by, r=0.022, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=14.5, ao_strength=0.66, edge_hi=0.48, grain_amp=0.020, scratch_count=8)
    return albedo, em


def swatch_busbar(size: int = 256, seed: int = 413) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=True, seed=seed)
    c.add_chamfer_plate(0.02, 0.06, 0.98, 0.28, cut=0.016, target_h=0.64, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.02, 0.72, 0.98, 0.94, cut=0.016, target_h=0.64, mat=B.MAT_GUNMETAL, bevel=0.010)
    c.add_chamfer_plate(0.02, 0.34, 0.98, 0.66, cut=0.016, target_h=0.78, mat=B.MAT_COPPER_WARM, bevel=0.012)
    c.carve_seam(c.yy - size * 0.50, depth=0.14, width_frac=0.012)
    albedo, em = c.bake(slope_scale=13.5, ao_strength=0.62, edge_hi=0.50, grain_amp=0.018, scratch_count=8)
    return albedo, em


def swatch_glass(size: int = 256) -> np.ndarray:
    """Smoked sapphire armored canopy glass (semi-transparent RGBA)."""
    arr = np.zeros((size, size, 4), dtype=np.uint8)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    # Soft smoked tint + crisp specular diagonal sheen
    sheen = np.exp(-(((xx + yy) - 0.78) / 0.09) ** 2) * 0.55 + np.exp(-(((xx + yy) - 0.52) / 0.04) ** 2) * 0.35
    edge = np.maximum(np.maximum(0.06 - xx, xx - 0.94), np.maximum(0.06 - yy, yy - 0.94)) > 0.0
    arr[:, :, 0] = np.clip(48 + sheen * 175 + edge * 95, 0, 255).astype(np.uint8)
    arr[:, :, 1] = np.clip(92 + sheen * 160 + edge * 85, 0, 255).astype(np.uint8)
    arr[:, :, 2] = np.clip(128 + sheen * 125 + edge * 75, 0, 255).astype(np.uint8)
    arr[:, :, 3] = np.clip(78 + sheen * 85 + edge * 145, 0, 255).astype(np.uint8)
    return arr


def swatch_hazard(size: int = 256, seed: int = 415) -> tuple[np.ndarray, np.ndarray]:
    """Recessed clean military hazard caution band framed in gunmetal."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=True, seed=seed)
    c.add_chamfer_plate(0.0, 0.0, 1.0, 0.14, cut=0.0, target_h=0.68, mat=B.MAT_GUNMETAL, bevel=0.012)
    c.add_chamfer_plate(0.0, 0.86, 1.0, 1.0, cut=0.0, target_h=0.68, mat=B.MAT_GUNMETAL, bevel=0.012)
    albedo, em = c.bake(slope_scale=12.0, ao_strength=0.58, edge_hi=0.44, grain_amp=0.016, scratch_count=4)
    albedo = D.draw_hazard_band(albedo, 0.0, 0.16, 1.0, 0.84, stripes=4)
    return albedo, em


def swatch_piston(size: int = 256, seed: int = 417) -> tuple[np.ndarray, np.ndarray]:
    """Hydraulic shock rod: satin chrome shaft + dark housing sleeve + copper gland seal."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.25, tileable=True, seed=seed)
    # Central bright vertical chrome shaft
    c.add_chamfer_plate(0.24, 0.0, 0.76, 1.0, cut=0.0, target_h=0.74, mat=B.MAT_SATIN_LIGHT, bevel=0.018, brush_vert=True)
    # Dark outer housing cylinder collars top & bottom
    c.add_chamfer_plate(0.08, 0.0, 0.92, 0.24, cut=0.016, target_h=0.84, mat=B.MAT_GUNMETAL, bevel=0.014)
    c.add_chamfer_plate(0.08, 0.76, 0.92, 1.0, cut=0.016, target_h=0.84, mat=B.MAT_GUNMETAL, bevel=0.014)
    # Copper wiper seals
    c.add_chamfer_plate(0.12, 0.24, 0.88, 0.34, cut=0.010, target_h=0.88, mat=B.MAT_COPPER_WARM, bevel=0.010)
    c.add_chamfer_plate(0.12, 0.66, 0.88, 0.76, cut=0.010, target_h=0.88, mat=B.MAT_COPPER_WARM, bevel=0.010)
    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.62, edge_hi=0.52, grain_amp=0.020, scratch_count=8)
    return albedo, em


def swatch_jog_wheel(size: int = 256, seed: int = 418) -> tuple[np.ndarray, np.ndarray]:
    """CNC-knurled aerospace shuttle wheel dial with concentric lathe sheen & cyan index dot."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=False, seed=seed)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.45), 0.74, bevel_frac=0.016, mat=B.MAT_SATIN_TITAN)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.36), 0.48, bevel_frac=0.014, mat=B.MAT_GUNMETAL)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.24), 0.78, bevel_frac=0.014, mat=B.MAT_SATIN_LIGHT)
    # Finger dimple near top of dial
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.34, 0.065), 0.46, bevel_frac=0.012, mat=B.MAT_GUNMETAL_DARK)
    # Subtle radial knurl notches on outer rim
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    dx, dy = (xx - size * 0.5) / float(size), (yy - size * 0.5) / float(size)
    dist = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)
    knurl = ((dist > 0.38) & (dist < 0.44)).astype(np.float32) * (0.5 + 0.5 * np.cos(ang * 24.0))
    c.H += knurl * 0.08
    # Cyan zero-index marker at 12 o'clock
    dot = np.exp(-((dx) ** 2 + (dy + 0.30) ** 2) / (0.022 ** 2))
    for ch in range(3):
        c.emissive[:, :, ch] = np.clip(B.EM_CYAN[0][ch] * dot, 0, 255)
    c.emissive[:, :, 3] = np.clip(dot * 255.0, 0, 255)
    albedo, em = c.bake(slope_scale=13.0, ao_strength=0.60, edge_hi=0.50, grain_amp=0.016, scratch_count=6)
    return albedo, em


def swatch_keypad(size: int = 256, seed: int = 419) -> tuple[np.ndarray, np.ndarray]:
    """Dark recessed 4x3 tactical coordinate/Omega keypad bed with milled wells."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=False, seed=seed)
    c.add_chamfer_plate(0.03, 0.03, 0.97, 0.97, cut=0.04, target_h=0.66, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.09, 0.09, 0.91, 0.91, cut=0.025, target_h=0.32, mat=B.MAT_COMPOSITE, bevel=0.012)
    for row in range(4):
        for col in range(3):
            x0, x1 = 0.13 + col * 0.26, 0.34 + col * 0.26
            y0, y1 = 0.13 + row * 0.195, 0.29 + row * 0.195
            c.add_chamfer_plate(x0, y0, x1, y1, cut=0.014, target_h=0.52, mat=B.MAT_GUNMETAL, bevel=0.010)
    albedo, em = c.bake(slope_scale=13.5, ao_strength=0.64, edge_hi=0.48, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_pillar_emitter(size: int = 256, seed: int = 424) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.36, 0.96, cut=0.025, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014, brush_vert=True)
    c.add_chamfer_plate(0.64, 0.04, 0.96, 0.96, cut=0.025, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014, brush_vert=True)
    c.add_chamfer_plate(0.38, 0.10, 0.62, 0.90, cut=0.018, target_h=0.32, mat=B.MAT_COMPOSITE, bevel=0.010)
    c.add_emissive_bar(0.45, 0.16, 0.55, 0.84, em_pair=B.EM_CYAN, segments=3, intensity=0.96)
    c.add_chamfer_plate(0.32, 0.04, 0.68, 0.14, cut=0.012, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.010)
    c.add_chamfer_plate(0.32, 0.86, 0.68, 0.96, cut=0.012, target_h=0.80, mat=B.MAT_COPPER_WARM, bevel=0.010)
    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.66, edge_hi=0.48, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_emitter_ring(size: int = 256, seed: int = 425) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.12, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.40), 0.78, bevel_frac=0.014, mat=B.MAT_COPPER_WARM)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.32), 0.24, bevel_frac=0.012, mat=B.MAT_COMPOSITE)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    dist = np.sqrt((xx - size * 0.5) ** 2 + (yy - size * 0.5) ** 2) / float(size)
    ring = np.exp(-((dist - 0.26) / 0.018) ** 2)
    halo = np.exp(-((dist - 0.26) / 0.042) ** 2)
    for ch in range(3):
        c.emissive[:, :, ch] = np.clip(B.EM_CYAN[0][ch] * ring + B.EM_CYAN[1][ch] * halo * 0.85, 0, 255)
    c.emissive[:, :, 3] = np.clip((ring + halo * 0.7) * 255.0, 0, 255)
    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.64, edge_hi=0.48, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_reactor_shroud(size: int = 256, seed: int = 428) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=True, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.06, target_h=0.70, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.14, 0.16, 0.86, 0.84, cut=0.035, target_h=0.38, mat=B.MAT_GUNMETAL, bevel=0.012)
    c.add_chamfer_plate(0.24, 0.44, 0.76, 0.56, cut=0.014, target_h=0.78, mat=B.MAT_COPPER_WARM, bevel=0.010)
    for bx in (0.10, 0.90):
        for by in (0.10, 0.90):
            c.add_bolt(bx, by, r=0.022, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=14.5, ao_strength=0.66, edge_hi=0.50, grain_amp=0.020, scratch_count=8)
    return albedo, em


def swatch_rocker_module(size: int = 256, seed: int = 429) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=False, seed=seed)
    c.add_chamfer_plate(0.05, 0.05, 0.95, 0.95, cut=0.05, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.14, 0.14, 0.86, 0.86, cut=0.03, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.012)
    # Raised tactile center ridge on rocker keycap
    c.add_chamfer_plate(0.22, 0.42, 0.78, 0.58, cut=0.015, target_h=0.78, mat=B.MAT_BRUSHED_STEEL, bevel=0.010)
    albedo, em = c.bake(slope_scale=13.0, ao_strength=0.62, edge_hi=0.50, grain_amp=0.016, scratch_count=4)
    return albedo, em


def swatch_safety_plate(size: int = 256, seed: int = 430) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.04, 0.04, 0.96, 0.96, cut=0.06, target_h=0.70, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    # Recessed lever throw channel in center
    c.add_chamfer_plate(0.36, 0.16, 0.64, 0.84, cut=0.022, target_h=0.20, mat=B.MAT_COMPOSITE, bevel=0.012)
    c.add_emissive_bar(0.14, 0.16, 0.28, 0.24, em_pair=B.EM_RED, segments=1, intensity=0.92)
    c.add_emissive_bar(0.14, 0.76, 0.28, 0.84, em_pair=B.EM_EMERALD, segments=1, intensity=0.92)
    for bx in (0.12, 0.88):
        for by in (0.12, 0.88):
            c.add_bolt(bx, by, r=0.022, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=14.0, ao_strength=0.64, edge_hi=0.50, grain_amp=0.018, scratch_count=6)
    albedo = D.draw_stencil(albedo, "ARM", 0.68, 0.17, h_frac=0.068, rgb=(220, 48, 56), alpha=220)
    albedo = D.draw_stencil(albedo, "SAF", 0.68, 0.77, h_frac=0.068, rgb=(38, 178, 122), alpha=220)
    return albedo, em


def swatch_subfloor_grille(size: int = 256, seed: int = 431) -> tuple[np.ndarray, np.ndarray]:
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.14, tileable=True, seed=seed)
    for iy in range(4):
        for ix in range(4):
            ox, oy = ix * 0.25, iy * 0.25
            c.add_chamfer_plate(ox + 0.02, oy + 0.02, ox + 0.23, oy + 0.23,
                                cut=0.02, target_h=0.64, mat=B.MAT_GUNMETAL, bevel=0.010)
            c.add_chamfer_plate(ox + 0.055, oy + 0.075, ox + 0.195, oy + 0.175,
                                cut=0.012, target_h=0.22, mat=B.MAT_COMPOSITE, bevel=0.008)
    albedo, em = c.bake(slope_scale=14.5, ao_strength=0.68, edge_hi=0.48, grain_amp=0.018, scratch_count=6)
    return albedo, em


def swatch_wrist_bolster(size: int = 256, seed: int = 433) -> tuple[np.ndarray, np.ndarray]:
    """Stealth ergonomic rubberized composite palm-rest pad with micro-ribbed grip."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.35, tileable=True, seed=seed)
    c.add_chamfer_plate(0.02, 0.06, 0.98, 0.94, cut=0.03, target_h=0.62, mat=B.MAT_CARBON_DARK, bevel=0.018)
    # Subtle longitudinal ergonomic grip ribs
    for i in range(5):
        y0 = 0.16 + i * 0.145
        c.add_chamfer_plate(0.08, y0, 0.92, y0 + 0.08, cut=0.012, target_h=0.72, mat=B.MAT_GUNMETAL_DARK, bevel=0.010)
    albedo, em = c.bake(slope_scale=11.0, ao_strength=0.60, edge_hi=0.36, grain_amp=0.020, scratch_count=4)
    return albedo, em


def swatch_zone_plate(size: int = 256, accent: str = "cyan", seed: int = 434) -> tuple[np.ndarray, np.ndarray]:
    em_pair = _em_for_accent(accent)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.18, tileable=True, seed=seed)
    c.add_chamfer_plate(0.03, 0.03, 0.97, 0.97, cut=0.04, target_h=0.58, mat=B.MAT_GUNMETAL, bevel=0.013)
    c.add_chamfer_plate(0.10, 0.10, 0.90, 0.90, cut=0.03, target_h=0.38, mat=B.MAT_GUNMETAL_DARK, bevel=0.011)
    c.add_chamfer_plate(0.18, 0.18, 0.82, 0.82, cut=0.02, target_h=0.50, mat=B.MAT_GUNMETAL, bevel=0.009)
    # Subtle zone color datum ticks
    c.add_emissive_bar(0.36, 0.055, 0.64, 0.082, em_pair=em_pair, segments=2, intensity=0.86)
    for bx in (0.08, 0.92):
        for by in (0.08, 0.92):
            c.add_bolt(bx, by, r=0.018, mat=B.MAT_SATIN_LIGHT)
    albedo, em = c.bake(slope_scale=15.0, ao_strength=0.66, edge_hi=0.48, grain_amp=0.022, scratch_count=8)
    return albedo, em


def render_static_v2(entry: dict) -> Image.Image:
    """Dispatch any static texture entry from texture_spec.json to its v2 PBR recipe."""
    size = int(entry["size"])
    kind = entry["kind"]
    seed = int(entry["seed"])
    state = entry.get("state", "idle")
    accent = entry.get("accent", "cyan")
    tag = entry.get("tag", "SEC-A")

    if kind == "glass":
        return Image.fromarray(swatch_glass(size))

    dispatch = {
        "top_deck":        lambda: swatch_top_deck(size, state=state, seed=seed),
        "hull_zone":       lambda: swatch_hull_zone(size, accent=accent, tag=tag, seed=seed),
        "front_armor":     lambda: swatch_front_armor(size, seed=seed),
        "side_armor":      lambda: swatch_side_armor(size, seed=seed),
        "desk_matte":      lambda: swatch_desk_matte(size, seed=seed),
        "keel_plate":      lambda: swatch_keel_plate(size, seed=seed),
        "bulkhead":        lambda: swatch_bulkhead(size, seed=seed),
        "armor_heavy":     lambda: swatch_armor_heavy(size, seed=seed),
        "gravitia_vault":  lambda: swatch_gravitia_vault(size, seed=seed),
        "dock_cradle":     lambda: swatch_dock_cradle(size, seed=seed),
        "pier_armor":      lambda: swatch_pier_armor(size, accent=accent, tag=tag, seed=seed),
        "radiator":        lambda: swatch_radiator(size, seed=seed),
        "monolith":        lambda: swatch_monolith(size, seed=seed),
        "tower_pedestal":  lambda: swatch_tower_pedestal(size, seed=seed),
        "comms_panel":     lambda: swatch_comms_panel(size, seed=seed),
        "aux_gauges":      lambda: swatch_aux_gauges(size, seed=seed),
        "orbital_compass": lambda: swatch_orbital_compass(size, seed=seed),
        "alarm_matrix":    lambda: swatch_alarm_matrix(size, state=state, seed=seed),
        "carbon":          lambda: swatch_carbon(size, seed=seed),
        "brushed_metal":   lambda: swatch_brushed_metal(size, seed=seed),
        "bottom_plate":    lambda: swatch_bottom_plate(size, seed=seed),
        "launch_cap":      lambda: swatch_launch_cap(size, seed=seed),
        "launch_housing":  lambda: swatch_launch_housing(size, seed=seed),
        "abort_bar":       lambda: swatch_abort_bar(size, seed=seed),
        "bezel":           lambda: swatch_bezel(size, accent=accent, seed=seed),
        "clamp":           lambda: swatch_clamp(size, seed=seed),
        "braided_conduit": lambda: swatch_braided_conduit(size, seed=seed),
        "capacitor":       lambda: swatch_capacitor(size, seed=seed),
        "copper":          lambda: swatch_copper(size, ribbed=False, seed=seed),
        "copper_collar":   lambda: swatch_copper(size, ribbed=True, seed=seed),
        "rail_bevel":      lambda: swatch_rail_bevel(size, seed=seed),
        "elbow_hinge":     lambda: swatch_elbow_hinge(size, seed=seed),
        "vent":            lambda: swatch_vent(size, slats=7, seed=seed),
        "heatsink":        lambda: swatch_vent(size, slats=11, seed=seed),
        "foot_cowl":       lambda: swatch_foot_cowl(size, seed=seed),
        "busbar":          lambda: swatch_busbar(size, seed=seed),
        "hazard":          lambda: swatch_hazard(size, seed=seed),
        "piston":          lambda: swatch_piston(size, seed=seed),
        "jog_wheel":       lambda: swatch_jog_wheel(size, seed=seed),
        "keypad":          lambda: swatch_keypad(size, seed=seed),
        "pillar_emitter":  lambda: swatch_pillar_emitter(size, seed=seed),
        "emitter_ring":    lambda: swatch_emitter_ring(size, seed=seed),
        "reactor_shroud":  lambda: swatch_reactor_shroud(size, seed=seed),
        "rocker_module":   lambda: swatch_rocker_module(size, seed=seed),
        "safety_plate":    lambda: swatch_safety_plate(size, seed=seed),
        "subfloor_grille": lambda: swatch_subfloor_grille(size, seed=seed),
        "wrist_bolster":   lambda: swatch_wrist_bolster(size, seed=seed),
        "zone_plate":      lambda: swatch_zone_plate(size, accent=accent, seed=seed),
    }
    if kind not in dispatch:
        raise ValueError(f"Unknown static texture kind in matlib_v2: {kind}")
    albedo, _em = dispatch[kind]()
    # Save opaque static textures as RGB (cuts PNG size ~25% with zero quality loss)
    return Image.fromarray(albedo[:, :, :3])

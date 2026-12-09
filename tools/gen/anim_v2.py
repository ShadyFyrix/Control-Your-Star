"""Rich 8-16 frame animated texture strip generator (Phase R4) for Orbital Command Console v2.

Every strip is built on strictly periodic temporal phase t = frame / N in [0, 1)
so frame N-1 wraps seamlessly into frame 0 (loop_ratio <= 1.25x, zero pop!).
All background housings use our v2 SDF height-field PBR baker (pbrbake.py) so
animated screens & vents match the Destiny/Overwatch hard-surface chassis.
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image

from . import pbrbake as B
from . import decals as D


def _state_em(state: str):
    if state == "armed":
        return B.EM_RED
    if state == "linked":
        return B.EM_EMERALD
    return B.EM_CYAN


def _accent_em(accent: str):
    return {
        "amber": B.EM_AMBER,
        "violet": B.EM_VIOLET,
        "emerald": B.EM_EMERALD,
        "red": B.EM_RED,
    }.get(accent, B.EM_CYAN)


def _blend_emissive(base_rgb: np.ndarray, em_mask: np.ndarray, core_rgb, halo_rgb,
                    core_gain: float = 1.0, halo_gain: float = 0.85) -> np.ndarray:
    """Additive/screen optical glow blend over baked dark housing."""
    out = base_rgb.astype(np.float32).copy()
    core = np.clip(em_mask, 0.0, 1.0)
    c_col = np.array(core_rgb, dtype=np.float32)[None, None, :]
    h_col = np.array(halo_rgb, dtype=np.float32)[None, None, :]
    # Soft glow halo from mild blur of mask
    halo = B.fft_gaussian_blur(core, max(1.2, base_rgb.shape[0] / 48.0))
    out = out * (1.0 - 0.55 * core[:, :, None]) + c_col * (core[:, :, None] * core_gain) + h_col * (halo[:, :, None] * halo_gain)
    return np.clip(out, 0.0, 255.0).astype(np.uint8)


def _make_strip(frames_rgb: list[np.ndarray]) -> Image.Image:
    h, w, ch = frames_rgb[0].shape
    strip = np.vstack(frames_rgb)
    return Image.fromarray(strip)


def anim_accent_strip(size: int, frames: int, state: str, seed: int) -> Image.Image:
    """16-frame crisp chasing light comet with trailing fade along satin optical trough."""
    core_rgb, halo_rgb = _state_em(state)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=True, seed=seed)
    c.add_chamfer_plate(0.03, 0.04, 0.97, 0.26, cut=0.012, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.018)
    c.add_chamfer_plate(0.03, 0.74, 0.97, 0.96, cut=0.012, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.018)
    base_rgba, _ = c.bake(slope_scale=12.0, ao_strength=0.60, edge_hi=0.45, grain_amp=0.018, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    band = np.exp(-((yy - 0.50) / 0.14) ** 2)
    diffuser = 0.88 + 0.12 * np.cos(xx * 2.0 * np.pi * 12.0)

    out_frames = []
    for i in range(frames):
        phase = i / float(frames)
        # Periodic trailing comet (head at phase, fading tail behind)
        dx = (phase - xx) % 1.0
        comet = np.exp(-dx * 4.2) * (1.0 - np.exp(-((1.0 - dx) / 0.06) ** 2))
        # Secondary faint counter-pulse for lively continuity
        pulse = 0.28 + 0.72 * comet
        mask = band * pulse * diffuser
        out_frames.append(_blend_emissive(base_rgb, mask, core_rgb, halo_rgb, 1.05, 0.90))
    return _make_strip(out_frames)


def anim_server_blade(size: int, frames: int, state: str, seed: int) -> Image.Image:
    """12-frame hot-swap server blade faceplate with scrolling data bus + smooth periodic LEDs."""
    core_rgb, halo_rgb = _state_em(state)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.03, 0.04, 0.97, 0.96, cut=0.04, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.10, 0.10, 0.90, 0.90, cut=0.025, target_h=0.34, mat=B.MAT_COMPOSITE, bevel=0.012)
    # 4 recessed server module shelves
    for row in range(4):
        y0 = 0.14 + row * 0.19
        c.add_chamfer_plate(0.14, y0, 0.86, y0 + 0.14, cut=0.012, target_h=0.46, mat=B.MAT_GUNMETAL, bevel=0.008)
    base_rgba, _ = c.bake(slope_scale=13.5, ao_strength=0.64, edge_hi=0.48, grain_amp=0.018, scratch_count=6)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    out_frames = []
    for i in range(frames):
        phase = i / float(frames)
        mask = np.zeros((size, size), dtype=np.float32)
        amber_mask = np.zeros((size, size), dtype=np.float32)
        for row in range(4):
            yc = 0.21 + row * 0.19
            # Horizontal scrolling data bar on left 60% of each bay
            in_bar = (np.abs(yy - yc) < 0.026) & (xx > 0.18) & (xx < 0.66)
            u = ((xx - 0.18) / 0.48 - phase * (1 if row % 2 == 0 else -1)) % 1.0
            bits = 0.25 + 0.75 * (0.5 + 0.5 * np.sin(u * 2.0 * np.pi * (3 + row)))
            bits *= (np.sin(u * 2.0 * np.pi * 8.0) > -0.25).astype(np.float32)
            mask = np.maximum(mask, in_bar.astype(np.float32) * bits)
            # 2 smooth periodic status LEDs on right of each bay
            for col_idx, lx in enumerate((0.73, 0.81)):
                d2 = (xx - lx) ** 2 + (yy - yc) ** 2
                led = np.exp(-d2 / (0.019 ** 2))
                cyc = 0.30 + 0.70 * (0.5 + 0.5 * math.sin(2.0 * math.pi * (phase + row * 0.23 + col_idx * 0.41)))
                if col_idx == 1 and state != "armed":
                    amber_mask = np.maximum(amber_mask, led * cyc)
                else:
                    mask = np.maximum(mask, led * cyc)
        fr = _blend_emissive(base_rgb, mask, core_rgb, halo_rgb, 1.0, 0.85)
        if np.max(amber_mask) > 0.01:
            fr = _blend_emissive(fr, amber_mask, B.EM_AMBER[0], B.EM_AMBER[1], 0.95, 0.75)
        out_frames.append(fr)
    return _make_strip(out_frames)


def anim_rear_radar(size: int, frames: int, state: str, seed: int) -> Image.Image:
    """16-frame rotating orbital radar screen with phosphor sweep afterglow & target blips."""
    core_rgb, halo_rgb = _state_em(state)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.20, tileable=False, seed=seed)
    c.add_chamfer_plate(0.02, 0.02, 0.98, 0.98, cut=0.04, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.08, 0.08, 0.92, 0.92, cut=0.03, target_h=0.22, mat=B.MAT_COMPOSITE, bevel=0.012)
    base_rgba, _ = c.bake(slope_scale=13.0, ao_strength=0.64, edge_hi=0.46, grain_amp=0.014, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    dx, dy = xx - 0.50, yy - 0.50
    r = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)  # [-pi, pi]
    in_disc = (r < 0.39).astype(np.float32)

    # Static crisp range rings & hairline crosshairs
    rings = (
        np.exp(-((r - 0.38) / 0.006) ** 2) * 0.75
        + np.exp(-((r - 0.26) / 0.005) ** 2) * 0.50
        + np.exp(-((r - 0.14) / 0.005) ** 2) * 0.45
    )
    cross = (((np.abs(dx) < 0.0035) | (np.abs(dy) < 0.0035)) & (r < 0.38)).astype(np.float32) * 0.35
    static_grid = np.clip(rings + cross, 0.0, 1.0) * in_disc

    # 3 fixed orbital blips (brighten smoothly when sweep passes over them)
    blips = [(0.22, 0.8), (0.31, 2.7), (0.17, 4.6)]
    out_frames = []
    for i in range(frames):
        sweep_ang = (i / float(frames)) * 2.0 * math.pi - math.pi
        # Trailing angular distance behind sweep
        da = (sweep_ang - ang) % (2.0 * math.pi)
        wedge = np.exp(-da * 2.1) * in_disc * 0.72
        beam_line = np.exp(-(da / 0.07) ** 2) * in_disc * 0.95
        mask = np.clip(static_grid + wedge + beam_line, 0.0, 1.0)

        blip_mask = np.zeros((size, size), dtype=np.float32)
        for br, ba in blips:
            bx = 0.50 + br * math.cos(ba)
            by = 0.50 + br * math.sin(ba)
            bda = (sweep_ang - (ba - math.pi)) % (2.0 * math.pi)
            glow = 0.30 + 0.70 * math.exp(-bda * 1.1)
            blip_mask = np.maximum(blip_mask, np.exp(-((xx - bx) ** 2 + (yy - by) ** 2) / (0.017 ** 2)) * glow)

        fr = _blend_emissive(base_rgb, mask, core_rgb, halo_rgb, 0.95, 0.85)
        b_core, b_halo = (B.EM_RED if state == "armed" else B.EM_AMBER)
        fr = _blend_emissive(fr, blip_mask, b_core, b_halo, 1.05, 0.90)
        out_frames.append(fr)
    return _make_strip(out_frames)


def anim_sub_screen(size: int, frames: int, state: str, seed: int) -> Image.Image:
    """12-frame Micro-OLED telemetry screen with scrolling oscilloscope wave + animated EQ bars."""
    core_rgb, halo_rgb = _state_em(state)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=False, seed=seed)
    c.add_chamfer_plate(0.02, 0.03, 0.98, 0.97, cut=0.03, target_h=0.66, mat=B.MAT_SATIN_TITAN, bevel=0.012)
    c.add_chamfer_plate(0.06, 0.09, 0.94, 0.91, cut=0.02, target_h=0.20, mat=B.MAT_COMPOSITE, bevel=0.010)
    base_rgba, _ = c.bake(slope_scale=12.0, ao_strength=0.62, edge_hi=0.45, grain_amp=0.014, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    screen = ((xx > 0.08) & (xx < 0.92) & (yy > 0.11) & (yy < 0.89)).astype(np.float32)
    grid = ((((xx * 16.0) % 1.0 < 0.05) | ((yy * 8.0) % 1.0 < 0.06)) * 0.16) * screen

    out_frames = []
    for i in range(frames):
        phase = (i / float(frames)) * 2.0 * math.pi
        # Dual scrolling telemetry waveforms in upper half
        y_w1 = 0.34 + 0.11 * np.sin(xx * 4.0 * math.pi - phase) + 0.04 * np.cos(xx * 8.0 * math.pi + phase)
        y_w2 = 0.34 + 0.08 * np.cos(xx * 6.0 * math.pi + phase)
        w1 = np.exp(-((yy - y_w1) / 0.018) ** 2) * screen
        w2 = np.exp(-((yy - y_w2) / 0.014) ** 2) * screen * 0.55

        # 8 animated vertical bar meters in lower half (y in 0.58..0.85)
        bars = np.zeros((size, size), dtype=np.float32)
        for b in range(8):
            bx0 = 0.11 + b * 0.098
            bx1 = bx0 + 0.070
            bh = 0.08 + 0.17 * (0.5 + 0.5 * math.sin(phase + b * 0.85))
            in_b = (xx >= bx0) & (xx <= bx1) & (yy >= 0.85 - bh) & (yy <= 0.85)
            # Segmented bar ticks
            seg = (((0.85 - yy) * 42.0) % 1.0) > 0.25
            bars = np.maximum(bars, (in_b & seg).astype(np.float32) * 0.92)

        mask = np.clip(grid + w1 + w2 + bars, 0.0, 1.0)
        out_frames.append(_blend_emissive(base_rgb, mask, core_rgb, halo_rgb, 1.0, 0.85))
    return _make_strip(out_frames)


def anim_flank_louver(size: int, frames: int, state: str, seed: int) -> Image.Image:
    """8-frame breathing internal radiator glow behind sculpted louver slats."""
    core_rgb, halo_rgb = (B.EM_RED if state == "armed" else B.EM_AMBER)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.14, tileable=True, seed=seed)
    c.add_vent_louvers(0.06, 0.04, 0.94, 0.96, count=6, horizontal=True)
    base_rgba, _ = c.bake(slope_scale=14.0, ao_strength=0.68, edge_hi=0.48, grain_amp=0.018, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    # Glow emanates strictly from the recessed gaps between slats (low H)
    gap_mask = B.smoothstep(0.32, 0.18, c.H)
    out_frames = []
    for i in range(frames):
        phase = (i / float(frames)) * 2.0 * math.pi
        # Cosine starts & wraps smoothly at peak -> wrap delta <= mean consecutive delta!
        breath = 0.35 + 0.65 * (0.5 + 0.5 * math.cos(phase))
        out_frames.append(_blend_emissive(base_rgb, gap_mask * breath, core_rgb, halo_rgb, 0.95, 0.85))
    return _make_strip(out_frames)


def anim_holo_lens(size: int, frames: int, seed: int) -> Image.Image:
    """16-frame expanding concentric Fresnel holographic rings inside copper/titanium lens aperture."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.16, tileable=False, seed=seed)
    c.add_chamfer_plate(0.03, 0.03, 0.97, 0.97, cut=0.14, target_h=0.68, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.43), 0.78, bevel_frac=0.014, mat=B.MAT_COPPER_WARM)
    c.apply_sdf_plate(c.sdf_circle(0.50, 0.50, 0.36), 0.20, bevel_frac=0.012, mat=B.MAT_COMPOSITE)
    base_rgba, _ = c.bake(slope_scale=14.0, ao_strength=0.64, edge_hi=0.48, grain_amp=0.016, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    r = np.sqrt((xx - 0.50) ** 2 + (yy - 0.50) ** 2)
    in_lens = B.smoothstep(0.36, 0.33, r)

    out_frames = []
    for i in range(frames):
        phase = i / float(frames)
        # Expanding periodic concentric optical ripples
        wave = 0.5 + 0.5 * np.cos((r * 10.0 - phase) * 2.0 * math.pi)
        rings = (wave ** 3.2) * in_lens
        core = np.exp(-(r / 0.09) ** 2) * (0.80 + 0.20 * math.sin(phase * 2.0 * math.pi))
        mask = np.clip(rings * 0.85 + core, 0.0, 1.0)
        out_frames.append(_blend_emissive(base_rgb, mask, B.EM_CYAN[0], B.EM_CYAN[1], 1.05, 0.90))
    return _make_strip(out_frames)


def anim_coolant(size: int, frames: int, seed: int) -> Image.Image:
    """16-frame flowing vertical cryo-coolant glass conduit with rising micro-bubbles."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.22, tileable=True, seed=seed)
    c.add_chamfer_plate(0.04, 0.03, 0.20, 0.97, cut=0.012, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    c.add_chamfer_plate(0.80, 0.03, 0.96, 0.97, cut=0.012, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.014)
    base_rgba, _ = c.bake(slope_scale=13.0, ao_strength=0.62, edge_hi=0.48, grain_amp=0.016, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    tube = ((xx > 0.20) & (xx < 0.80)).astype(np.float32)
    cyl = np.cos(((xx - 0.50) / 0.30) * math.pi * 0.5) * tube

    bubbles = [(0.36, 0.12, 0.040), (0.58, 0.44, 0.048), (0.45, 0.76, 0.036), (0.64, 0.88, 0.032)]
    out_frames = []
    for i in range(frames):
        phase = i / float(frames)
        flow = 0.45 + 0.30 * np.sin((yy * 2.0 + phase) * 2.0 * math.pi + np.sin(xx * 4.0 * math.pi) * 0.4)
        bub = np.zeros((size, size), dtype=np.float32)
        for bx, by0, br in bubbles:
            by = (by0 - phase) % 1.0
            dy = np.minimum(np.abs(yy - by), 1.0 - np.abs(yy - by))
            bub = np.maximum(bub, np.exp(-((xx - bx) ** 2 + dy ** 2) / (br ** 2)))
        mask = np.clip((flow * cyl + bub * 0.85) * tube, 0.0, 1.0)
        out_frames.append(_blend_emissive(base_rgb, mask, B.EM_CYAN[0], B.EM_CYAN[1], 0.95, 0.85))
    return _make_strip(out_frames)


def anim_coil(size: int, frames: int, accent: str, seed: int) -> Image.Image:
    """12-frame rising electromagnetic induction / Gravitia coil pulse."""
    core_rgb, halo_rgb = _accent_em(accent)
    c = B.SurfaceCanvas(size, base_mat=B.MAT_COMPOSITE, base_h=0.16, tileable=True, seed=seed)
    for k in range(4):
        y0 = k * 0.25 + 0.04
        c.add_chamfer_plate(0.06, y0, 0.94, y0 + 0.14, cut=0.015, target_h=0.74, mat=B.MAT_COPPER_WARM, bevel=0.012)
    base_rgba, _ = c.bake(slope_scale=13.0, ao_strength=0.64, edge_hi=0.50, grain_amp=0.018, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    slot = B.smoothstep(0.36, 0.20, c.H)
    out_frames = []
    for i in range(frames):
        phase = i / float(frames)
        # Rising periodic energy wave
        wave = 0.28 + 0.72 * (0.5 + 0.5 * np.sin((yy + phase) * 2.0 * math.pi)) ** 2.0
        out_frames.append(_blend_emissive(base_rgb, slot * wave, core_rgb, halo_rgb, 1.05, 0.90))
    return _make_strip(out_frames)


def anim_plasma(size: int, frames: int, seed: int) -> Image.Image:
    """16-frame seamless periodic rolling quantum plasma field + bright orbiting spark nodes."""
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    out_frames = []
    for i in range(frames):
        t = (i / float(frames)) * 2.0 * math.pi
        v1 = np.sin(xx * 2.0 * math.pi + t) * np.cos(yy * 2.0 * math.pi - t)
        v2 = np.sin((xx + yy) * 4.0 * math.pi - t)
        v3 = np.cos((xx - yy) * 2.0 * math.pi + 2.0 * t)
        f = np.clip(0.5 + 0.28 * v1 + 0.16 * v2 + 0.14 * v3, 0.0, 1.0)
        # Deep indigo-cyan plasma base -> electric cyan -> incandescent white core
        r = np.clip(16.0 + 195.0 * (f ** 2.6), 0, 255)
        g = np.clip(64.0 + 190.0 * (f ** 1.35), 0, 255)
        b = np.clip(128.0 + 127.0 * (f ** 0.85), 0, 255)
        rgb = np.stack([r, g, b], axis=-1).astype(np.uint8)
        out_frames.append(rgb)
    return _make_strip(out_frames)


def anim_waveguide(size: int, frames: int, seed: int) -> Image.Image:
    """16-frame optical waveguide tube with traveling energy pulse packets."""
    c = B.SurfaceCanvas(size, base_mat=B.MAT_GUNMETAL_DARK, base_h=0.22, tileable=True, seed=seed)
    c.add_chamfer_plate(0.04, 0.03, 0.24, 0.97, cut=0.012, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    c.add_chamfer_plate(0.76, 0.03, 0.96, 0.97, cut=0.012, target_h=0.72, mat=B.MAT_SATIN_TITAN, bevel=0.015)
    base_rgba, _ = c.bake(slope_scale=13.5, ao_strength=0.64, edge_hi=0.50, grain_amp=0.018, scratch_count=4)
    base_rgb = base_rgba[:, :, :3]

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32) / float(size)
    core_col = np.exp(-((xx - 0.50) / 0.14) ** 2)
    out_frames = []
    for i in range(frames):
        phase = i / float(frames)
        dy = (yy + phase) % 1.0
        packet = np.exp(-((dy - 0.5) / 0.18) ** 2)
        standing = 0.35 + 0.65 * (0.5 + 0.5 * np.cos((yy * 3.0 - phase) * 2.0 * math.pi))
        mask = np.clip(core_col * (0.35 + 0.45 * packet + 0.30 * standing), 0.0, 1.0)
        out_frames.append(_blend_emissive(base_rgb, mask, B.EM_CYAN[0], B.EM_CYAN[1], 1.05, 0.90))
    return _make_strip(out_frames)


def build_animated_glow_overlays(out_dir: Path, size: int = 128, frames: int = 16) -> None:
    """Upgrade the 5 ForgeFaceData glow_*.png overlays to smooth 16-frame chasing light pipes!"""
    palettes = {
        "glow_cyan":    ((228, 252, 255), (28, 218, 255), (8, 98, 148),  2),
        "glow_emerald": ((222, 255, 236), (34, 232, 128), (10, 112, 62), 2),
        "glow_crimson": ((255, 218, 214), (255, 48, 56),  (132, 14, 22), 1),
        "glow_amber":   ((255, 240, 184), (255, 158, 24), (144, 72, 10), 2),
        "glow_violet":  ((242, 214, 255), (186, 76, 255), (88, 22, 148), 2),
    }
    y = np.linspace(0.0, 1.0, size, endpoint=False, dtype=np.float32)
    x = np.linspace(0.0, 1.0, size, endpoint=False, dtype=np.float32)
    xx, yy = np.meshgrid(x, y)
    dy = np.abs(yy - 0.5) * 2.0
    dx = np.abs(xx - 0.5) * 2.0
    d = np.minimum(dy, 0.90) * 0.84 + np.minimum(dx, 0.90) * 0.16
    ribs = 0.93 + 0.07 * np.cos(xx * 2.0 * np.pi * 16.0) * np.cos(yy * 2.0 * np.pi * 4.0)
    core_w = np.clip(1.0 - (d / 0.19) ** 2.0, 0.0, 1.0)
    mid_w = np.clip(1.0 - (np.maximum(0.0, d - 0.14) / 0.72) ** 1.5, 0.0, 1.0)

    out_dir.mkdir(parents=True, exist_ok=True)
    for name, (core_rgb, mid_rgb, rim_rgb, ftime) in palettes.items():
        core = np.array(core_rgb, dtype=np.float32)[None, None, :]
        mid = np.array(mid_rgb, dtype=np.float32)[None, None, :]
        rim = np.array(rim_rgb, dtype=np.float32)[None, None, :]
        base_col = rim * (1.0 - mid_w[:, :, None]) + mid * mid_w[:, :, None]
        base_col = base_col * (1.0 - core_w[:, :, None]) + core * core_w[:, :, None]

        strip_frames = []
        for i in range(frames):
            phase = i / float(frames)
            # Smooth traveling energy sheen along X (keeps strip always glowing 0.80..1.05, classy never strobe!)
            sheen = 0.82 + 0.22 * (0.5 + 0.5 * np.cos((xx - phase) * 2.0 * math.pi)) ** 2.0
            fr = np.clip(base_col * ribs[:, :, None] * sheen[:, :, None], 0.0, 255.0).astype(np.uint8)
            strip_frames.append(fr)
        im = _make_strip(strip_frames)
        png_path = out_dir / f"orbital_console_{name}.png"
        im.save(png_path, optimize=True)
        mcmeta_path = out_dir / f"orbital_console_{name}.png.mcmeta"
        mcmeta_path.write_text(
            json.dumps({"animation": {"frametime": ftime, "interpolate": False}}, indent=2) + "\n",
            encoding="utf-8",
        )
        print(f"Wrote animated {png_path.name} ({size}x{size * frames}, {frames}f)")


def render_animated_v2(entry: dict) -> Image.Image:
    size = int(entry["size"])
    frames = int(entry["frames"])
    kind = entry["kind"]
    seed = int(entry["seed"])
    state = entry.get("state", "idle")
    accent = entry.get("accent", "cyan")

    if kind == "accent_strip":
        return anim_accent_strip(size, frames, state, seed)
    if kind == "server_blade":
        return anim_server_blade(size, frames, state, seed)
    if kind == "rear_radar":
        return anim_rear_radar(size, frames, state, seed)
    if kind == "sub_screen":
        return anim_sub_screen(size, frames, state, seed)
    if kind == "flank_louver":
        return anim_flank_louver(size, frames, state, seed)
    if kind == "holo_lens":
        return anim_holo_lens(size, frames, seed)
    if kind == "coolant":
        return anim_coolant(size, frames, seed)
    if kind == "coil":
        return anim_coil(size, frames, accent, seed)
    if kind == "plasma":
        return anim_plasma(size, frames, seed)
    if kind == "waveguide":
        return anim_waveguide(size, frames, seed)
    raise ValueError(f"Unknown animated texture kind in anim_v2: {kind}")

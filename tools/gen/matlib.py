"""Seeded procedural aerospace sci-fi material library (max 3-frequency rule).

All functions return NumPy uint8 RGBA arrays of shape (size, size, 4).
Tiling materials use strictly periodic coordinate math so opposite edges wrap seamlessly.
"""
from __future__ import annotations

import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from . import palette as P


def _rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed & 0xFFFFFFFF)


def _clamp_u8(arr: np.ndarray) -> np.ndarray:
    return np.clip(np.rint(arr), 0, 255).astype(np.uint8)


def _new_rgba(size: int, rgb: tuple[int, int, int], alpha: int = 255) -> np.ndarray:
    out = np.empty((size, size, 4), dtype=np.float32)
    out[:, :, 0] = rgb[0]
    out[:, :, 1] = rgb[1]
    out[:, :, 2] = rgb[2]
    out[:, :, 3] = alpha
    return out


def _periodic_brush(size: int, seed: int, horizontal: bool = True, strength: float = 3.2) -> np.ndarray:
    """Smooth, strictly periodic directional brushed-metal streaks (zero static grain)."""
    rng = _rng(seed)
    n_harm = 18
    t = np.linspace(0.0, 2.0 * np.pi, size, endpoint=False, dtype=np.float32)
    profile = np.zeros(size, dtype=np.float32)
    for k in range(1, n_harm + 1):
        amp = (1.0 / (k ** 0.72)) * float(rng.uniform(0.4, 1.0))
        phase = float(rng.uniform(0.0, 2.0 * np.pi))
        profile += amp * np.sin(k * t + phase)
    profile = profile / (np.std(profile) + 1e-6) * strength

    # Gentle cross-axis modulation (very low freq, periodic)
    cross = np.zeros(size, dtype=np.float32)
    for k in range(1, 5):
        cross += (1.0 / k) * np.sin(k * t + float(rng.uniform(0.0, 2.0 * np.pi)))
    cross = 0.85 + 0.15 * (cross / (np.max(np.abs(cross)) + 1e-6))

    if horizontal:
        field = profile[:, None] * cross[None, :]
    else:
        field = cross[:, None] * profile[None, :]
    return field


def _add_delta(img: np.ndarray, delta: np.ndarray) -> None:
    img[:, :, :3] += delta[:, :, None]


def _draw_seam_h(img: np.ndarray, y: int, x0: int, x1: int, width: int = 2, wrap: bool = False) -> None:
    s = img.shape[0]
    w = max(1, width)
    for dy in range(w):
        yy = (y + dy) % s if wrap else y + dy
        if 0 <= yy < s:
            img[yy, x0:x1, :3] = img[yy, x0:x1, :3] * 0.42 + np.array(P.TITAN_VOID, dtype=np.float32) * 0.58
    # Crisp specular lower lip
    hl = (y + w) % s if wrap else y + w
    if 0 <= hl < s:
        img[hl, x0:x1, :3] = np.minimum(255.0, img[hl, x0:x1, :3] + 16.0)
    # Soft upper shadow
    sh = (y - 1) % s if wrap else y - 1
    if 0 <= sh < s:
        img[sh, x0:x1, :3] = img[sh, x0:x1, :3] * 0.78


def _draw_seam_v(img: np.ndarray, x: int, y0: int, y1: int, width: int = 2, wrap: bool = False) -> None:
    s = img.shape[0]
    w = max(1, width)
    for dx in range(w):
        xx = (x + dx) % s if wrap else x + dx
        if 0 <= xx < s:
            img[y0:y1, xx, :3] = img[y0:y1, xx, :3] * 0.42 + np.array(P.TITAN_VOID, dtype=np.float32) * 0.58
    hl = (x + w) % s if wrap else x + w
    if 0 <= hl < s:
        img[y0:y1, hl, :3] = np.minimum(255.0, img[y0:y1, hl, :3] + 14.0)
    sh = (x - 1) % s if wrap else x - 1
    if 0 <= sh < s:
        img[y0:y1, sh, :3] = img[y0:y1, sh, :3] * 0.78


def _draw_rivet(img: np.ndarray, cx: int, cy: int, r: int) -> None:
    s = img.shape[0]
    r = max(1, r)
    yy, xx = np.ogrid[max(0, cy - r - 2):min(s, cy + r + 3), max(0, cx - r - 2):min(s, cx + r + 3)]
    d2 = (xx - cx) ** 2 + (yy - cy) ** 2
    sub = img[max(0, cy - r - 2):min(s, cy + r + 3), max(0, cx - r - 2):min(s, cx + r + 3), :3]
    # Dark countersunk ring
    ring = (d2 <= (r + 1.2) ** 2) & (d2 > (r * 0.65) ** 2)
    core = d2 <= (r * 0.65) ** 2
    sub[ring] = np.array(P.TITAN_VOID, dtype=np.float32)
    sub[core] = np.array(P.TITAN_STEEL, dtype=np.float32)
    # Specular highlight top-left
    if 0 <= cy - 1 < s and 0 <= cx - 1 < s:
        img[cy - 1, cx - 1, :3] = np.array(P.TITAN_EDGE, dtype=np.float32)


def _add_glow_rect(img: np.ndarray, x0: int, y0: int, x1: int, y1: int,
                   core_rgb: tuple[int, int, int], halo_rgb: tuple[int, int, int],
                   halo_rad: int = 4, intensity: float = 1.0) -> None:
    s = img.shape[0]
    mask = Image.new("L", (s, s), 0)
    d = ImageDraw.Draw(mask)
    d.rectangle([x0, y0, max(x0, x1 - 1), max(y0, y1 - 1)], fill=255)
    blur = mask.filter(ImageFilter.GaussianBlur(radius=max(1, halo_rad)))
    b = (np.asarray(blur, dtype=np.float32) / 255.0) * 0.62 * intensity
    m = (np.asarray(mask, dtype=np.float32) / 255.0) * intensity
    for c in range(3):
        img[:, :, c] = img[:, :, c] * (1.0 - b * 0.45) + halo_rgb[c] * b
        img[:, :, c] = img[:, :, c] * (1.0 - m) + core_rgb[c] * m


def _apply_edge_ao(img: np.ndarray, border: int, strength: float = 0.28) -> None:
    """Non-tiling edge ambient occlusion + subtle chamfer highlight."""
    s = img.shape[0]
    b = max(2, border)
    yy, xx = np.mgrid[0:s, 0:s]
    dist = np.minimum(np.minimum(xx, s - 1 - xx), np.minimum(yy, s - 1 - yy)).astype(np.float32)
    ao = np.clip(dist / b, 0.0, 1.0)
    factor = (1.0 - strength) + strength * ao
    img[:, :, :3] *= factor[:, :, None]
    # Thin metallic bevel catchlight 1..2 px inside border
    inner = max(1, b // 4)
    img[inner:inner + 1, inner:s - inner, :3] = np.minimum(255.0, img[inner:inner + 1, inner:s - inner, :3] + 18.0)
    img[inner:s - inner, inner:inner + 1, :3] = np.minimum(255.0, img[inner:s - inner, inner:inner + 1, :3] + 14.0)


def draw_chamfer_panel(img: np.ndarray, x0: int, y0: int, x1: int, y1: int,
                       cut: int, fill_rgb: tuple[int, int, int],
                       recessed: bool = False) -> None:
    """Draws a crisp 45-degree chamfered aerospace polygon plate with top-left highlight & bottom-right shadow."""
    s = img.shape[0]
    poly = [
        (x0 + cut, y0), (x1 - cut, y0),
        (x1, y0 + cut), (x1, y1 - cut),
        (x1 - cut, y1), (x0 + cut, y1),
        (x0, y1 - cut), (x0, y0 + cut),
    ]
    mask_im = Image.new("L", (s, s), 0)
    d = ImageDraw.Draw(mask_im)
    d.polygon(poly, fill=255)
    m = np.asarray(mask_im) > 127
    # Blend fill smoothly with existing subtle brushed grain
    grain = img[:, :, :3] - np.mean(img[:, :, :3], axis=(0, 1), keepdims=True)
    for c in range(3):
        img[:, :, c] = np.where(m, fill_rgb[c] + grain[:, :, c] * 0.65, img[:, :, c])

    # Crisp bevel outline: outer dark groove + inner subtle catchlight
    edge_im = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ed = ImageDraw.Draw(edge_im)
    top_col = (*P.TITAN_VOID, 210) if recessed else (*P.TITAN_EDGE, 165)
    bot_col = (*P.TITAN_EDGE, 140) if recessed else (*P.TITAN_VOID, 225)
    w = max(2, s // 170)
    # Top + left + top-left chamfer
    ed.line([poly[7], poly[0], poly[1], poly[2]], fill=top_col, width=w)
    ed.line([poly[6], poly[7]], fill=top_col, width=w)
    # Bottom + right + bottom-right chamfer
    ed.line([poly[2], poly[3], poly[4], poly[5], poly[6]], fill=bot_col, width=w)
    ov = np.asarray(edge_im, dtype=np.float32)
    a = ov[:, :, 3:4] / 255.0
    img[:, :, :3] = img[:, :, :3] * (1.0 - a) + ov[:, :, :3] * a


def draw_recessed_channel_neon(img: np.ndarray, x0: int, y0: int, x1: int, y1: int,
                               core_rgb: tuple[int, int, int], halo_rgb: tuple[int, int, int],
                               segments: int = 3) -> None:
    """Machined dark titanium recessed trough holding segmented tactical neon bars with retaining clips."""
    s = img.shape[0]
    pad = max(2, (y1 - y0) // 3)
    # Dark anodized channel bed
    img[max(0, y0 - pad):min(s, y1 + pad), x0:x1, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    _draw_seam_h(img, max(0, y0 - pad), x0, x1, width=max(1, s // 256))
    _draw_seam_h(img, min(s - 1, y1 + pad), x0, x1, width=max(1, s // 256))

    span = x1 - x0
    clip_w = max(4, span // 26)
    seg_w = (span - (segments - 1) * clip_w) // segments
    hrad = max(2, (y1 - y0) // 2 + 2)
    for i in range(segments):
        sx0 = x0 + i * (seg_w + clip_w) + 2
        sx1 = min(x1 - 2, sx0 + seg_w - 4)
        if sx1 > sx0:
            _add_glow_rect(img, sx0, y0, sx1, y1, core_rgb, halo_rgb, halo_rad=hrad, intensity=0.92)
        if i < segments - 1:
            cx0 = sx1 + 2
            cx1 = cx0 + clip_w
            img[max(0, y0 - pad):min(s, y1 + pad), cx0:min(x1, cx1), :3] = np.array(P.TITAN_STEEL, dtype=np.float32)


def brushed_titan(size: int, seed: int, base=P.TITAN_DARK, horizontal: bool = True,
                  strength: float = 3.2) -> np.ndarray:
    img = _new_rgba(size, base)
    _add_delta(img, _periodic_brush(size, seed, horizontal=horizontal, strength=strength))
    return _clamp_u8(img)


def panel_plate(size: int, seed: int, base=P.TITAN_DARK, grid: tuple[int, int] = (2, 2),
                rivets: bool = True, tileable: bool = True,
                accent_edge: str | None = None, accent_rgb=P.CYAN_BRIGHT,
                accent_halo=P.CYAN_DEEP, horizontal: bool = True,
                sub_panel_tint: float = 0.06) -> np.ndarray:
    """Clean aerospace armor plate with recessed seams, subtle panel tonal shift, and corner rivets."""
    img = _new_rgba(size, base)
    _add_delta(img, _periodic_brush(size, seed, horizontal=horizontal, strength=2.8))

    gx, gy = grid
    rng = _rng(seed + 17)
    cw, ch = size // gx, size // gy
    seam_w = max(1, size // 128)
    rivet_r = max(1, size // 96)
    rivet_off = max(4, size // 28)

    # Subtle tonal differentiation per sub-panel (clean architectural feel, zero speckle)
    for iy in range(gy):
        for ix in range(gx):
            shift = float(rng.uniform(-sub_panel_tint, sub_panel_tint)) * 255.0
            y0, y1 = iy * ch, (iy + 1) * ch if iy < gy - 1 else size
            x0, x1 = ix * cw, (ix + 1) * cw if ix < gx - 1 else size
            img[y0:y1, x0:x1, :3] += shift

    # Draw recessed seams
    for iy in range(gy):
        y = iy * ch
        if iy > 0 or tileable:
            _draw_seam_h(img, y, 0, size, width=seam_w, wrap=tileable)
    for ix in range(gx):
        x = ix * cw
        if ix > 0 or tileable:
            _draw_seam_v(img, x, 0, size, width=seam_w, wrap=tileable)

    if rivets:
        for iy in range(gy):
            for ix in range(gx):
                x0, x1 = ix * cw, (ix + 1) * cw
                y0, y1 = iy * ch, (iy + 1) * ch
                for rx in (x0 + rivet_off, x1 - rivet_off):
                    for ry in (y0 + rivet_off, y1 - rivet_off):
                        if 0 <= rx < size and 0 <= ry < size:
                            _draw_rivet(img, rx, ry, rivet_r)

    if not tileable:
        _apply_edge_ao(img, border=max(6, size // 24), strength=0.30)

    if accent_edge:
        strip = max(2, size // 42)
        pad = max(4, size // 18) if not tileable else 0
        hrad = max(3, size // 48)
        if accent_edge == "top":
            _add_glow_rect(img, pad, strip, size - pad, strip * 2 + 1, accent_rgb, accent_halo, hrad)
        elif accent_edge == "bottom":
            _add_glow_rect(img, pad, size - strip * 2 - 1, size - pad, size - strip, accent_rgb, accent_halo, hrad)
        elif accent_edge == "h_center":
            cy = size // 2
            _add_glow_rect(img, pad, cy - strip // 2, size - pad, cy + (strip + 1) // 2, accent_rgb, accent_halo, hrad)
        elif accent_edge == "border":
            m = max(4, size // 24)
            _add_glow_rect(img, m, m, size - m, m + strip, accent_rgb, accent_halo, hrad)
            _add_glow_rect(img, m, size - m - strip, size - m, size - m, accent_rgb, accent_halo, hrad)
            _add_glow_rect(img, m, m, m + strip, size - m, accent_rgb, accent_halo, hrad)
            _add_glow_rect(img, size - m - strip, m, size - m, size - m, accent_rgb, accent_halo, hrad)

    return _clamp_u8(img)


def carbon_weave(size: int, seed: int, base=P.TITAN_VOID) -> np.ndarray:
    """Clean periodic 2x2 twill carbon-fiber weave (zero aliasing, zero harsh contrast)."""
    img = _new_rgba(size, base)
    cell = max(8, size // 32)  # 16px per weave tile at 512 -> crisp & legible
    yy, xx = np.mgrid[0:size, 0:size]
    # Periodic 2x2 diagonal twill phase
    ix = (xx // (cell // 2)) % 4
    iy = (yy // (cell // 2)) % 4
    warp = ((ix + iy) % 4) < 2
    u = ((xx % (cell // 2)) / float(cell // 2)) * np.pi
    v = ((yy % (cell // 2)) / float(cell // 2)) * np.pi
    sheen_w = np.sin(u) * 0.72 + np.sin(v) * 0.28
    sheen_f = np.sin(v) * 0.72 + np.sin(u) * 0.28
    sheen = np.where(warp, sheen_w * 15.0 + 4.0, sheen_f * 9.0 + 1.0)
    _add_delta(img, sheen)
    # Subtle micro-sheen variation
    _add_delta(img, _periodic_brush(size, seed, horizontal=True, strength=1.2))
    return _clamp_u8(img)


def vent_grille(size: int, seed: int, slats: int = 8, base=P.TITAN_DARK,
                glow_rgb=None, glow_halo=None, glow_strength: float = 0.0,
                vertical: bool = False) -> np.ndarray:
    """Precision machined cooling louver grille (tileable)."""
    img = _new_rgba(size, base)
    _add_delta(img, _periodic_brush(size, seed, horizontal=not vertical, strength=2.2))
    step = size // slats
    slot_h = max(2, int(step * 0.42))
    for i in range(slats):
        y0 = i * step + (step - slot_h) // 2
        y1 = y0 + slot_h
        if not vertical:
            img[y0:y1, :, :3] = np.array(P.TITAN_VOID, dtype=np.float32) * 0.75
            if y1 < size:
                img[y1:min(size, y1 + max(1, size // 128)), :, :3] += 18.0
            if glow_rgb and glow_strength > 0.01:
                g0 = y0 + slot_h // 4
                g1 = max(g0 + 1, y1 - slot_h // 4)
                _add_glow_rect(img, 0, g0, size, g1, glow_rgb, glow_halo or glow_rgb,
                               halo_rad=max(2, size // 64), intensity=glow_strength)
        else:
            img[:, y0:y1, :3] = np.array(P.TITAN_VOID, dtype=np.float32) * 0.75
            if y1 < size:
                img[:, y1:min(size, y1 + max(1, size // 128)), :3] += 18.0
            if glow_rgb and glow_strength > 0.01:
                g0 = y0 + slot_h // 4
                g1 = max(g0 + 1, y1 - slot_h // 4)
                _add_glow_rect(img, g0, 0, g1, size, glow_rgb, glow_halo or glow_rgb,
                               halo_rad=max(2, size // 64), intensity=glow_strength)
    return _clamp_u8(img)


def hazard_stripe(size: int, seed: int, stripes: int = 4,
                  c1=P.AMBER_BRIGHT, c2=P.TITAN_VOID) -> np.ndarray:
    """Clean, crisp 45-degree military warning stripe (strictly tileable)."""
    img = _new_rgba(size, c2)
    yy, xx = np.mgrid[0:size, 0:size]
    period = size / float(stripes)
    phase = ((xx + yy) % period) / period
    mask = phase < 0.48
    # Slightly muted military amber (not neon banana yellow)
    amber = (int(c1[0] * 0.88), int(c1[1] * 0.84), int(c1[2] * 0.75))
    img[mask, :3] = np.array(amber, dtype=np.float32)
    # Subtle brushed metallic finish across stripes
    _add_delta(img, _periodic_brush(size, seed, horizontal=True, strength=2.6))
    return _clamp_u8(img)


def copper_inlay(size: int, seed: int, ribbed: bool = True) -> np.ndarray:
    """Restrained brushed dark copper/bronze trim for collars & clamps (strictly tileable)."""
    img = _new_rgba(size, P.COPPER_MID)
    _add_delta(img, _periodic_brush(size, seed, horizontal=True, strength=4.5))
    if ribbed:
        step = max(8, size // 8)
        for y in range(step // 2, size, step):
            _draw_seam_h(img, y, 0, size, width=max(1, size // 96), wrap=True)
    return _clamp_u8(img)


def braided_conduit(size: int, seed: int) -> np.ndarray:
    """Clean dark braided cable sheathing with subtle titanium & copper wire weave."""
    img = _new_rgba(size, P.TITAN_VOID)
    yy, xx = np.mgrid[0:size, 0:size]
    k = max(4, size // 16)
    s1 = np.sin(2.0 * np.pi * (xx + yy) / k)
    s2 = np.sin(2.0 * np.pi * (xx - yy) / k)
    braid = np.maximum(s1, s2) * 16.0 + 10.0
    _add_delta(img, braid)
    # Cylindrical shading across X for tubular feel (periodic)
    cyl = np.sin(np.pi * xx / float(size)) * 14.0
    _add_delta(img, cyl)
    # Two thin copper retaining bands
    bw = max(2, size // 32)
    for by in (size // 4, 3 * size // 4):
        img[by:by + bw, :, :3] = np.array(P.COPPER_MID, dtype=np.float32)
        _draw_seam_h(img, by, 0, size, width=1, wrap=True)
        _draw_seam_h(img, by + bw, 0, size, width=1, wrap=True)
    return _clamp_u8(img)


def neon_strip(size: int, seed: int, core_rgb=P.CYAN_BRIGHT, halo_rgb=P.CYAN_DEEP,
               pulse: float = 1.0, phase_shift: float = 0.0) -> np.ndarray:
    """Clean recessed optical conduit strip with animated energy pulse."""
    img = _new_rgba(size, P.TITAN_DARK)
    _add_delta(img, _periodic_brush(size, seed, horizontal=True, strength=2.0))
    # Horizontal titanium channel housing
    c0, c1 = int(size * 0.28), int(size * 0.72)
    img[c0:c1, :, :3] = np.array(P.TITAN_VOID, dtype=np.float32)
    _draw_seam_h(img, c0, 0, size, width=max(1, size // 128), wrap=True)
    _draw_seam_h(img, c1, 0, size, width=max(1, size // 128), wrap=True)

    # Smooth travelling pulse modulation along X (periodic)
    xx = np.linspace(0.0, 2.0 * np.pi, size, endpoint=False, dtype=np.float32)
    wave = 0.72 + 0.28 * np.sin(xx + phase_shift)
    n0, n1 = int(size * 0.36), int(size * 0.64)
    _add_glow_rect(img, 0, n0, size, n1, core_rgb, halo_rgb,
                   halo_rad=max(3, size // 28), intensity=pulse)
    img[c0:c1, :, :3] *= (0.78 + 0.22 * wave[None, :, None])
    return _clamp_u8(img)


def emissive_screen_base(size: int, seed: int, accent=P.CYAN_BRIGHT, halo=P.CYAN_DEEP) -> np.ndarray:
    """Clean aerospace recessed display bezel with subtle scan grid."""
    img = _new_rgba(size, P.TITAN_DARK)
    _add_delta(img, _periodic_brush(size, seed, horizontal=True, strength=2.0))
    m = max(4, size // 14)
    # Recessed OLED glass well
    img[m:size - m, m:size - m, :3] = np.array((9, 15, 24), dtype=np.float32)
    _draw_seam_h(img, m, m, size - m, width=max(1, size // 128))
    _draw_seam_h(img, size - m, m, size - m, width=max(1, size // 128))
    _draw_seam_v(img, m, m, size - m, width=max(1, size // 128))
    _draw_seam_v(img, size - m, m, size - m, width=max(1, size // 128))
    # Subtle grid lines inside well
    step = max(8, (size - 2 * m) // 8)
    for g in range(m + step, size - m, step):
        img[g, m + 2:size - m - 2, :3] += np.array(halo, dtype=np.float32) * 0.16
        img[m + 2:size - m - 2, g, :3] += np.array(halo, dtype=np.float32) * 0.16
    _apply_edge_ao(img, border=max(4, m // 2), strength=0.28)
    return img


def make_strip(frames: list[np.ndarray]) -> Image.Image:
    """Stack square RGBA frames vertically into a Minecraft animated texture strip."""
    w = frames[0].shape[0]
    h = w * len(frames)
    out = np.vstack(frames)
    assert out.shape == (h, w, 4)
    return Image.fromarray(out, mode="RGBA")

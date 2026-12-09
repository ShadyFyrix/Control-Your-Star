"""Height-field SDF & baked PBR-lighting engine for Destiny/Overwatch hard-surface textures.

Workflow:
  1. Build a multi-layer Canvas(size, tileable) holding:
       - H         : float32 height field in [0..1]
       - albedo    : float32 RGB base color per material family (Gunmetal A / Satin Silver B / Composite C / Brass D)
       - roughness : float32 in [0.15..0.95] (controls specular bevel catchlight & brushed sheen)
       - metallic  : float32 in [0..1]
       - emissive  : float32 RGBA (separate glow overlay channel)
  2. Bake directional lighting:
       - Sobel normals from H
       - Key light (top-left) + cool sky hemisphere fill + warm bounce + Blinn-Phong specular on bevels
       - Two-scale periodic FFT Ambient Occlusion inside seams, crevices, and stepped overlaps
       - Positive curvature metallic edge highlight & subtle cavity darkening
       - Strictly periodic anisotropic brushed metal grain + subtle machined micro-scratches
"""
from __future__ import annotations

import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

# ---------------------------------------------------------------------------
# Hard-Surface Material Families (Destiny / Overwatch clean aerospace palette)
# ---------------------------------------------------------------------------
# Family A: Structural Gunmetal (L* 14..24) — chassis, recessed bays, frames
MAT_GUNMETAL_DARK  = ((28, 34, 44),   0.52, 0.72)
MAT_GUNMETAL       = ((42, 50, 62),   0.46, 0.78)
# Family B: Satin Aerospace Silver-Titanium (L* 40..58) — main sculpted armor plates!
MAT_SATIN_TITAN    = ((116, 126, 140), 0.30, 0.85)
MAT_SATIN_LIGHT    = ((148, 158, 172), 0.24, 0.88)
MAT_BRUSHED_STEEL  = ((132, 142, 156), 0.26, 0.90)
# Family C: Stealth Composite / Rubber (L* 8..14) — grips, gaskets, deep wells
MAT_COMPOSITE      = ((20, 24, 30),   0.85, 0.12)
MAT_CARBON_DARK    = ((24, 29, 36),   0.72, 0.25)
# Family D: Warm Machined Brass / Copper (L* 46..62) — collars, latches, pins
MAT_COPPER_WARM    = ((184, 128, 76), 0.28, 0.92)
MAT_COPPER_DARK    = ((126, 84, 48),  0.38, 0.86)
# Semantic Painted Armor Accents (matte satin military lacquer)
MAT_LACQUER_CRIMSON = ((176, 40, 50), 0.32, 0.35)
MAT_LACQUER_AMBER   = ((208, 144, 36), 0.34, 0.30)

# Emissive cores (bright core + saturated halo)
EM_CYAN    = ((195, 248, 255), (42, 214, 255))
EM_AMBER   = ((255, 240, 195), (255, 172, 38))
EM_EMERALD = ((205, 255, 232), (38, 232, 158))
EM_RED     = ((255, 210, 215), (255, 68, 82))
EM_VIOLET  = ((236, 214, 255), (176, 96, 255))


def _rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed & 0xFFFFFFFF)


def smoothstep(edge0: float, edge1: float, x: np.ndarray) -> np.ndarray:
    t = np.clip((x - edge0) / max(1e-6, edge1 - edge0), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def fft_gaussian_blur(field: np.ndarray, sigma: float) -> np.ndarray:
    """Strictly periodic Gaussian blur via 2D FFT (zero wrap seams, very fast at 1024x1024)."""
    if sigma < 0.35:
        return field.copy()
    h, w = field.shape
    fy = np.fft.fftfreq(h)[:, None]
    fx = np.fft.rfftfreq(w)[None, :]
    kernel = np.exp(-2.0 * (np.pi ** 2) * (sigma ** 2) * (fx * fx + fy * fy))
    out = np.fft.irfft2(np.fft.rfft2(field) * kernel, s=(h, w))
    return out.astype(np.float32)


def periodic_aniso_grain(size: int, seed: int, sx: float = 1.6, sy: float = 18.0,
                         amp: float = 0.024) -> np.ndarray:
    """Strictly periodic silky anodized brushed-metal grain (clean Destiny/Overwatch satin)."""
    rng = _rng(seed)
    white = rng.standard_normal((size, size)).astype(np.float32)
    fy = np.fft.fftfreq(size)[:, None] * size
    fx = np.fft.rfftfreq(size)[None, :] * size
    # Smooth band-pass directional filter: silky micro-streaks, zero harsh pixel chatter
    filt = np.exp(-0.5 * ((fx / max(1.0, size / (sx * 10.0))) ** 2 + (fy / max(1.0, size / (sy * 10.0))) ** 2))
    filt *= (1.0 - np.exp(-0.5 * ((fx / 2.2) ** 2 + (fy / 2.2) ** 2)))
    g = np.fft.irfft2(np.fft.rfft2(white) * filt, s=(size, size)).astype(np.float32)
    g /= (float(np.std(g)) + 1e-6)
    return g * amp


def periodic_fine_scratches(size: int, seed: int, count: int = 28, horizontal: bool = True,
                            strength: float = 0.045) -> np.ndarray:
    """Subtle directional machined micro-scratches (clean hard-surface, never dirty)."""
    rng = _rng(seed + 91)
    im = Image.new("L", (size, size), 128)
    d = ImageDraw.Draw(im)
    for _ in range(count):
        x0 = int(rng.integers(0, size))
        y0 = int(rng.integers(0, size))
        length = int(rng.integers(size // 18, size // 5))
        drift = int(rng.integers(-max(2, size // 128), max(3, size // 128)))
        val = int(128 + rng.choice([-1, 1]) * rng.integers(32, 72))
        if horizontal:
            x1, y1 = x0 + length, y0 + drift
        else:
            x1, y1 = x0 + drift, y0 + length
        for ox in (-size, 0, size):
            for oy in (-size, 0, size):
                d.line([(x0 + ox, y0 + oy), (x1 + ox, y1 + oy)], fill=val, width=1)
    arr = (np.asarray(im, dtype=np.float32) - 128.0) / 128.0
    return fft_gaussian_blur(arr, 0.6) * strength


class SurfaceCanvas:
    """Multi-channel height-field canvas for constructing layered hard-surface aerospace plates."""

    def __init__(self, size: int, base_mat=MAT_GUNMETAL, base_h: float = 0.45,
                 tileable: bool = True, seed: int = 1):
        self.size = size
        self.tileable = tileable
        self.seed = seed
        self.yy, self.xx = np.mgrid[0:size, 0:size].astype(np.float32)
        self.H = np.full((size, size), base_h, dtype=np.float32)
        self.albedo = np.empty((size, size, 3), dtype=np.float32)
        self.albedo[:, :, 0] = base_mat[0][0]
        self.albedo[:, :, 1] = base_mat[0][1]
        self.albedo[:, :, 2] = base_mat[0][2]
        self.roughness = np.full((size, size), base_mat[1], dtype=np.float32)
        self.metallic = np.full((size, size), base_mat[2], dtype=np.float32)
        self.emissive = np.zeros((size, size, 4), dtype=np.float32)
        self.brush_dir = np.zeros((size, size), dtype=np.float32)  # 0=horiz, 1=vert

    def _px(self, frac: float) -> float:
        return frac * self.size

    def sdf_chamfer_rect(self, x0: float, y0: float, x1: float, y1: float, cut: float) -> np.ndarray:
        """Exact signed distance (in px, negative inside) to an octagonal chamfered rectangle."""
        cx = (x0 + x1) * 0.5 * self.size
        cy = (y0 + y1) * 0.5 * self.size
        hx = (x1 - x0) * 0.5 * self.size
        hy = (y1 - y0) * 0.5 * self.size
        c = cut * self.size
        dx = np.abs(self.xx - cx)
        dy = np.abs(self.yy - cy)
        if self.tileable:
            dx = np.minimum(dx, self.size - dx)
            dy = np.minimum(dy, self.size - dy)
        # Box SDF
        qx = dx - hx
        qy = dy - hy
        d_box = np.sqrt(np.maximum(qx, 0.0) ** 2 + np.maximum(qy, 0.0) ** 2) + np.minimum(np.maximum(qx, qy), 0.0)
        # 45-degree chamfer plane SDF
        d_diag = (dx + dy - (hx + hy - c)) * 0.70710678
        return np.maximum(d_box, d_diag)

    def sdf_circle(self, cx: float, cy: float, r: float) -> np.ndarray:
        dx = np.abs(self.xx - cx * self.size)
        dy = np.abs(self.yy - cy * self.size)
        if self.tileable:
            dx = np.minimum(dx, self.size - dx)
            dy = np.minimum(dy, self.size - dy)
        return np.sqrt(dx * dx + dy * dy) - r * self.size

    def sdf_capsule(self, ax: float, ay: float, bx: float, by: float, r: float) -> np.ndarray:
        pax = self.xx - ax * self.size
        pay = self.yy - ay * self.size
        bax = (bx - ax) * self.size
        bay = (by - ay) * self.size
        denom = bax * bax + bay * bay + 1e-8
        h = np.clip((pax * bax + pay * bay) / denom, 0.0, 1.0)
        dx = pax - bax * h
        dy = pay - bay * h
        return np.sqrt(dx * dx + dy * dy) - r * self.size

    def apply_sdf_plate(self, sdf: np.ndarray, target_h: float, bevel_frac: float = 0.012,
                        mat=None, brush_vert: bool = False, mode: str = "replace") -> None:
        """Blend a sculpted beveled plate into height + material channels."""
        bevel = max(1.5, bevel_frac * self.size)
        # Smooth ramp from outside (sdf > 0) to flat plateau (sdf < -bevel)
        w = 1.0 - smoothstep(-bevel, 0.8, sdf)
        if mode == "replace":
            self.H = self.H * (1.0 - w) + target_h * w
        elif mode == "add":
            self.H = np.clip(self.H + target_h * w, 0.0, 1.0)
        elif mode == "max":
            self.H = np.maximum(self.H, self.H * (1.0 - w) + target_h * w)
        elif mode == "min":
            self.H = np.minimum(self.H, self.H * (1.0 - w) + target_h * w)

        if mat is not None:
            mw = 1.0 - smoothstep(-bevel * 0.55, 0.4, sdf)
            for c in range(3):
                self.albedo[:, :, c] = self.albedo[:, :, c] * (1.0 - mw) + mat[0][c] * mw
            self.roughness = self.roughness * (1.0 - mw) + mat[1] * mw
            self.metallic = self.metallic * (1.0 - mw) + mat[2] * mw
            if brush_vert:
                self.brush_dir = self.brush_dir * (1.0 - mw) + mw

    def carve_seam(self, sdf_line: np.ndarray, depth: float = 0.24, width_frac: float = 0.005,
                   dark_mat=MAT_COMPOSITE) -> None:
        """Carve a crisp V-shaped architectural panel seam into the height field."""
        hw = max(1.2, width_frac * self.size)
        groove = np.clip(1.0 - np.abs(sdf_line) / hw, 0.0, 1.0)
        groove = groove * groove * (3.0 - 2.0 * groove)
        self.H = np.clip(self.H - depth * groove, 0.0, 1.0)
        if dark_mat is not None:
            m = np.clip(groove * 0.85, 0.0, 1.0)
            for c in range(3):
                self.albedo[:, :, c] = self.albedo[:, :, c] * (1.0 - m) + dark_mat[0][c] * m
            self.roughness = self.roughness * (1.0 - m) + 0.78 * m

    def add_chamfer_plate(self, x0: float, y0: float, x1: float, y1: float, cut: float,
                          target_h: float, mat, bevel: float = 0.014,
                          seam_outline: bool = True, brush_vert: bool = False) -> None:
        sdf = self.sdf_chamfer_rect(x0, y0, x1, y1, cut)
        if seam_outline:
            self.carve_seam(sdf, depth=0.14, width_frac=max(0.004, bevel * 0.45))
        self.apply_sdf_plate(sdf, target_h, bevel_frac=bevel, mat=mat, brush_vert=brush_vert)

    def add_bolt(self, cx: float, cy: float, r: float = 0.016, mat=MAT_SATIN_LIGHT) -> None:
        """Countersunk recessed socket + raised chamfered aerospace hex-bolt head."""
        d_well = self.sdf_circle(cx, cy, r * 1.45)
        self.apply_sdf_plate(d_well, max(0.08, float(self.H[int(cy * self.size) % self.size, int(cx * self.size) % self.size]) - 0.24),
                             bevel_frac=r * 0.35, mat=MAT_COMPOSITE)
        d_head = self.sdf_circle(cx, cy, r * 0.92)
        base_h = float(self.H[int(cy * self.size) % self.size, int(cx * self.size) % self.size])
        self.apply_sdf_plate(d_head, min(0.96, base_h + 0.22), bevel_frac=r * 0.32, mat=mat)
        # Tiny recessed center Torx/hex socket dimple
        d_dimple = self.sdf_circle(cx, cy, r * 0.36)
        self.apply_sdf_plate(d_dimple, max(0.05, base_h + 0.04), bevel_frac=r * 0.16, mat=MAT_GUNMETAL_DARK)

    def add_vent_louvers(self, x0: float, y0: float, x1: float, y1: float, count: int = 6,
                         horizontal: bool = True) -> None:
        """Recessed vent bay with sculpted tilted louver slats."""
        sdf_bay = self.sdf_chamfer_rect(x0, y0, x1, y1, cut=min(x1 - x0, y1 - y0) * 0.12)
        self.apply_sdf_plate(sdf_bay, 0.16, bevel_frac=0.008, mat=MAT_COMPOSITE)
        pad = 0.008
        if horizontal:
            step = (y1 - y0 - 2 * pad) / count
            for i in range(count):
                sy0 = y0 + pad + i * step + step * 0.22
                sy1 = y0 + pad + (i + 1) * step - step * 0.18
                s = self.sdf_chamfer_rect(x0 + pad, sy0, x1 - pad, sy1, cut=0.003)
                self.apply_sdf_plate(s, 0.44, bevel_frac=0.005, mat=MAT_GUNMETAL)
        else:
            step = (x1 - x0 - 2 * pad) / count
            for i in range(count):
                sx0 = x0 + pad + i * step + step * 0.22
                sx1 = x0 + pad + (i + 1) * step - step * 0.18
                s = self.sdf_chamfer_rect(sx0, y0 + pad, sx1, y1 - pad, cut=0.003)
                self.apply_sdf_plate(s, 0.44, bevel_frac=0.005, mat=MAT_GUNMETAL)

    def add_emissive_bar(self, x0: float, y0: float, x1: float, y1: float,
                         em_pair=EM_CYAN, segments: int = 1, intensity: float = 1.0,
                         recess_housing: bool = True) -> None:
        """Machined dark trough + white-hot core + colored bloom halo (written to BOTH albedo & emissive mask)."""
        if recess_housing:
            pad = min(0.010, max(0.004, min(x1 - x0, y1 - y0) * 0.45))
            sdf_h = self.sdf_chamfer_rect(x0 - pad, y0 - pad, x1 + pad, y1 + pad, cut=pad * 0.6)
            self.apply_sdf_plate(sdf_h, 0.18, bevel_frac=0.005, mat=MAT_COMPOSITE)

        core_rgb, halo_rgb = em_pair
        mask_im = Image.new("L", (self.size, self.size), 0)
        d = ImageDraw.Draw(mask_im)
        span = x1 - x0
        gap = (span * 0.055) if segments > 1 else 0.0
        seg_w = (span - gap * (segments - 1)) / segments
        for i in range(segments):
            sx0 = int((x0 + i * (seg_w + gap)) * self.size)
            sx1 = int((x0 + i * (seg_w + gap) + seg_w) * self.size)
            sy0 = int(y0 * self.size)
            sy1 = int(y1 * self.size)
            d.rectangle([sx0, sy0, max(sx0, sx1 - 1), max(sy0, sy1 - 1)], fill=255)
            if recess_housing and i < segments - 1:
                cx0 = x0 + i * (seg_w + gap) + seg_w
                cx1 = cx0 + gap
                sc = self.sdf_chamfer_rect(cx0, y0 - 0.005, cx1, y1 + 0.005, cut=0.002)
                self.apply_sdf_plate(sc, 0.56, bevel_frac=0.004, mat=MAT_SATIN_TITAN)

        core_m = np.asarray(mask_im, dtype=np.float32) / 255.0
        rad_tight = max(2, int(self.size * 0.008))
        rad_wide = max(4, int(self.size * 0.020))
        h1 = np.asarray(mask_im.filter(ImageFilter.GaussianBlur(radius=rad_tight)), dtype=np.float32) / 255.0
        h2 = np.asarray(mask_im.filter(ImageFilter.GaussianBlur(radius=rad_wide)), dtype=np.float32) / 255.0

        # Composite onto emissive RGBA buffer
        glow_a = np.clip((core_m * 1.0 + h1 * 0.72 + h2 * 0.35) * intensity, 0.0, 1.0)
        for c in range(3):
            col = halo_rgb[c] * (h1 * 0.85 + h2 * 0.45) + core_rgb[c] * core_m
            self.emissive[:, :, c] = np.clip(np.maximum(self.emissive[:, :, c], col * intensity), 0.0, 255.0)
        self.emissive[:, :, 3] = np.clip(np.maximum(self.emissive[:, :, 3], glow_a * 255.0), 0.0, 255.0)

    def bake(self, slope_scale: float = 16.0, ao_strength: float = 0.62,
             edge_hi: float = 0.48, grain_amp: float = 0.042,
             scratch_count: int = 24, bake_emissive_into_albedo: bool = True) -> tuple[np.ndarray, np.ndarray]:
        """Bake height field + material maps into final crisp hard-surface RGBA albedo + separate emissive RGBA."""
        s = self.size
        H = self.H

        # 1. Surface normals via periodic Sobel
        Hp = np.pad(H, 1, mode="wrap" if self.tileable else "edge")
        gx = (-Hp[:-2, :-2] + Hp[:-2, 2:]
              - 2.0 * Hp[1:-1, :-2] + 2.0 * Hp[1:-1, 2:]
              - Hp[2:, :-2] + Hp[2:, 2:]) * 0.125 * slope_scale
        gy = (-Hp[:-2, :-2] - 2.0 * Hp[:-2, 1:-1] - Hp[:-2, 2:]
              + Hp[2:, :-2] + 2.0 * Hp[2:, 1:-1] + Hp[2:, 2:]) * 0.125 * slope_scale
        nx, ny, nz = -gx, -gy, np.ones_like(H)
        inv_len = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
        nx *= inv_len
        ny *= inv_len
        nz *= inv_len

        # 2. Directional lighting (key top-left, cool sky hemisphere fill, subtle bottom-right rim)
        kx, ky, kz = -0.54, -0.60, 0.59
        fx, fy, fz = 0.42, 0.56, 0.71
        ndl_key = np.clip(nx * kx + ny * ky + nz * kz, 0.0, 1.0)
        ndl_fill = np.clip(nx * fx + ny * fy + nz * fz, 0.0, 1.0)

        # Blinn-Phong specular highlight on angled bevels (view dir = (0, 0, 1))
        hx, hy, hz = kx, ky, kz + 1.0
        hl = math.sqrt(hx * hx + hy * hy + hz * hz)
        hx /= hl; hy /= hl; hz /= hl
        ndh = np.clip(nx * hx + ny * hy + nz * hz, 0.0, 1.0)
        shininess = np.clip(6.0 + (1.0 - self.roughness) * 34.0, 6.0, 42.0)
        spec = (ndh ** shininess) * (1.0 - self.roughness) * (0.45 + 0.55 * self.metallic)

        # Subtle vertical aerospace sky-gradient sheen across raised satin plates (breaks flatness!)
        if not self.tileable:
            sky_grad = (1.0 - self.yy / float(s)) * 0.14 - 0.06
        else:
            sky_grad = 0.06 * np.sin(2.0 * np.pi * self.yy / float(s)) * (1.0 - self.roughness)

        # 3. Two-scale periodic FFT Ambient Occlusion (deep contact shadows in seams & pockets)
        sig_sm = max(1.5, s * 0.008)
        sig_lg = max(5.0, s * 0.026)
        h_sm = fft_gaussian_blur(H, sig_sm)
        h_lg = fft_gaussian_blur(H, sig_lg)
        ao_sm = np.clip((h_sm - H) * 3.8, 0.0, 1.0)
        ao_lg = np.clip((h_lg - H) * 2.1, 0.0, 1.0)
        ao = np.clip((ao_sm * 0.65 + ao_lg * 0.45) * ao_strength, 0.0, 0.78)

        # 4. Curvature edge highlight (convex chamfers catch light; concave grooves darken)
        curv = H - h_sm
        convex = np.clip(curv * 6.5, 0.0, 1.0)
        concave = np.clip(-curv * 5.5, 0.0, 1.0)
        # Directional bias so top-left convex edges gleam strongest
        dir_catch = 0.55 + 0.45 * np.clip(nx * (-0.707) + ny * (-0.707) + 0.35, 0.0, 1.0)
        edge_boost = convex * dir_catch * edge_hi * (1.15 - self.roughness * 0.65) * 255.0

        # 5. Strictly periodic brushed metallic grain + subtle machined micro-scratches
        gh = periodic_aniso_grain(s, self.seed + 3, sx=1.0, sy=12.0, amp=grain_amp)
        gv = periodic_aniso_grain(s, self.seed + 7, sx=12.0, sy=1.0, amp=grain_amp)
        grain = gh * (1.0 - self.brush_dir) + gv * self.brush_dir
        scratches = periodic_fine_scratches(s, self.seed + 11, count=scratch_count,
                                            horizontal=True, strength=0.032) * (1.0 - self.roughness * 0.7)

        # 6. Combine lighting channels (warm-neutral key, cool-slate fill)
        key_rgb = np.array([1.03, 1.02, 1.00], dtype=np.float32)
        fill_rgb = np.array([0.84, 0.92, 1.04], dtype=np.float32)
        lit = (
            0.34
            + ndl_key[:, :, None] * 0.68 * key_rgb[None, None, :]
            + ndl_fill[:, :, None] * 0.24 * fill_rgb[None, None, :]
            + sky_grad[:, :, None]
        )
        # Apply AO + cavity darkening + brushed grain + micro-scratches
        base_lit = self.albedo * lit * (1.0 - ao[:, :, None]) * (1.0 - concave[:, :, None] * 0.22)
        base_lit *= (1.0 + grain[:, :, None] + scratches[:, :, None])
        # Add crisp specular highlight + metallic edge catchlight
        spec_rgb = (self.albedo * 0.45 + 145.0) * spec[:, :, None] * 0.62
        edge_rgb = (self.albedo * 0.35 + 165.0) * (edge_boost[:, :, None] / 255.0)
        rgb = base_lit + spec_rgb + edge_rgb

        # Optional non-tiling subtle outer panel chamfer AO
        if not self.tileable:
            b = max(4, s // 32)
            dist = np.minimum(np.minimum(self.xx, s - 1 - self.xx), np.minimum(self.yy, s - 1 - self.yy))
            edge_ao = 0.72 + 0.28 * np.clip(dist / float(b), 0.0, 1.0)
            rgb *= edge_ao[:, :, None]

        # Composite emissive glow onto albedo as well (gives ambient spill even when seen without overlay)
        em_out = np.clip(np.rint(self.emissive), 0, 255).astype(np.uint8)
        if bake_emissive_into_albedo and np.max(self.emissive[:, :, 3]) > 1.0:
            ea = self.emissive[:, :, 3:4] / 255.0
            rgb = rgb * (1.0 - ea * 0.55) + self.emissive[:, :, :3] * ea

        out = np.empty((s, s, 4), dtype=np.uint8)
        out[:, :, :3] = np.clip(np.rint(rgb), 0, 255).astype(np.uint8)
        out[:, :, 3] = 255
        return out, em_out

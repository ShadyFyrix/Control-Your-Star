"""Generates ForgeFaceData emissive glow overlay textures (glow_*.png).

Designed specifically for Minecraft 1.20.1 `render_type: minecraft:cutout` +
`forge_data: {block_light: 15, sky_light: 15, ambient_occlusion: false}`:
  - Uses full-opacity (alpha=255) optical light-bar diffuser strips with an
    incandescent near-white core, vivid saturated mid-band, rich colored rim,
    and subtle machined micro-diffuser segmentation so there is ZERO jagged
    cutout clipping and maximum glowing realism at night.
"""
from __future__ import annotations

from pathlib import Path
import numpy as np
from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent.parent
TEX_DIR = REPO_ROOT / "src/main/resources/assets/control_your_star/textures/block"

GLOW_PALETTES = {
    "glow_cyan":    ((228, 252, 255), (28, 218, 255), (8, 98, 148)),
    "glow_emerald": ((222, 255, 236), (34, 232, 128), (10, 112, 62)),
    "glow_crimson": ((255, 218, 214), (255, 48, 56),  (132, 14, 22)),
    "glow_amber":   ((255, 240, 184), (255, 158, 24), (144, 72, 10)),
    "glow_violet":  ((242, 214, 255), (186, 76, 255), (88, 22, 148)),
}


def make_glow_bar(size: int, core_rgb, mid_rgb, rim_rgb) -> Image.Image:
    """Create a crisp optical light-pipe diffuser texture (tileable along U and V)."""
    y = np.linspace(0.0, 1.0, size, endpoint=False, dtype=np.float32)
    x = np.linspace(0.0, 1.0, size, endpoint=False, dtype=np.float32)
    xx, yy = np.meshgrid(x, y)

    # Symmetric optical light-tube profile: tight hot core + rich saturated mid-band
    dy = np.abs(yy - 0.5) * 2.0  # 0 at center, 1 at edge
    dx = np.abs(xx - 0.5) * 2.0
    d = np.minimum(dy, 0.90) * 0.84 + np.minimum(dx, 0.90) * 0.16

    # Fine periodic optical diffuser ribs (tileable)
    ribs = 0.93 + 0.07 * np.cos(xx * 2.0 * np.pi * 16.0) * np.cos(yy * 2.0 * np.pi * 4.0)

    core_w = np.clip(1.0 - (d / 0.19) ** 2.0, 0.0, 1.0)
    mid_w = np.clip(1.0 - (np.maximum(0.0, d - 0.14) / 0.72) ** 1.5, 0.0, 1.0)

    core = np.array(core_rgb, dtype=np.float32)[None, None, :]
    mid = np.array(mid_rgb, dtype=np.float32)[None, None, :]
    rim = np.array(rim_rgb, dtype=np.float32)[None, None, :]

    col = rim * (1.0 - mid_w[:, :, None]) + mid * mid_w[:, :, None]
    col = col * (1.0 - core_w[:, :, None]) + core * core_w[:, :, None]
    col = np.clip(col * ribs[:, :, None], 0.0, 255.0).astype(np.uint8)

    rgba = np.zeros((size, size, 4), dtype=np.uint8)
    rgba[:, :, :3] = col
    rgba[:, :, 3] = 255
    return Image.fromarray(rgba, mode="RGBA")


def build_all_glow(out_dir: Path = TEX_DIR, size: int = 128) -> None:
    out_dir.mkdir(parents=True, exist_ok=True)
    for name, (core, mid, rim) in GLOW_PALETTES.items():
        im = make_glow_bar(size, core, mid, rim)
        p = out_dir / f"orbital_console_{name}.png"
        im.save(p, optimize=True)
        print(f"Wrote {p.name} ({size}x{size})")


if __name__ == "__main__":
    build_all_glow()

"""Automated validator for Orbital Command Console block textures.

Checks:
  1. Power-of-two width & valid height (square for static, height == width * frames for animated).
  2. Animated PNGs have valid .mcmeta and vice versa.
  3. Non-flat image (RGB standard deviation above threshold; no solid color fills).
  4. Minimum luminance contrast.
  5. Tileability seam check on designated tiling materials.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
import numpy as np
from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
TEX_DIR = REPO_ROOT / "src/main/resources/assets/control_your_star/textures/block"
SPEC_PATH = REPO_ROOT / "tools/gen/texture_spec.json"


def is_pow2(n: int) -> bool:
    return n > 0 and (n & (n - 1)) == 0


def seam_score(arr: np.ndarray) -> float:
    """Mean abs RGB diff across horizontal and vertical wrap seams (lower is smoother)."""
    rgb = arr[:, :, :3].astype(np.float32)
    h_diff = np.mean(np.abs(rgb[:, 0, :] - rgb[:, -1, :]))
    v_diff = np.mean(np.abs(rgb[0, :, :] - rgb[-1, :, :]))
    return float(max(h_diff, v_diff))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", default="", help="Comma-separated short names (without orbital_console_)")
    args = ap.parse_args()

    spec_tileable = set()
    if SPEC_PATH.exists():
        spec = json.loads(SPEC_PATH.read_text(encoding="utf-8"))
        for k, v in spec.get("textures", {}).items():
            if v.get("tileable"):
                spec_tileable.add(k)

    filter_set = {s.strip() for s in args.only.split(",") if s.strip()} if args.only else None
    pngs = sorted(TEX_DIR.glob("orbital_console_*.png"))

    errors = []
    warnings = []
    checked = 0

    for p in pngs:
        short = p.stem.replace("orbital_console_", "", 1)
        if filter_set and short not in filter_set:
            continue
        checked += 1
        im = Image.open(p).convert("RGBA")
        w, h = im.size
        mcmeta = Path(str(p) + ".mcmeta")
        has_meta = mcmeta.exists()

        if not is_pow2(w):
            errors.append(f"{p.name}: width {w} is not power-of-two")
        if has_meta:
            if h % w != 0 or h < w * 2:
                errors.append(f"{p.name}: animated strip {w}x{h} invalid (expected height = width * frames, frames>=2)")
            try:
                md = json.loads(mcmeta.read_text(encoding="utf-8"))
                ft = md.get("animation", {}).get("frametime", 0)
                if not isinstance(ft, int) or ft < 1:
                    errors.append(f"{mcmeta.name}: invalid frametime {ft}")
            except Exception as exc:
                errors.append(f"{mcmeta.name}: invalid JSON ({exc})")
        else:
            if w != h:
                errors.append(f"{p.name}: non-animated texture {w}x{h} is not square (missing .mcmeta?)")

        arr = np.asarray(im)
        # Inspect first frame if animated
        frame = arr[:w, :w, :]
        rgb = frame[:, :, :3].astype(np.float32)
        std = float(np.std(rgb))
        lum = 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]
        p98, p02 = float(np.percentile(lum, 98)), float(np.percentile(lum, 2))
        contrast = p98 - p02

        if std < 2.5:
            errors.append(f"{p.name}: nearly flat color (std={std:.2f})")
        if contrast < 8.0 and short != "glass":
            errors.append(f"{p.name}: too low contrast (p98-p02={contrast:.1f})")

        if short in spec_tileable:
            sc = seam_score(frame)
            if sc > 24.0:
                errors.append(f"{p.name}: tileable seam discontinuity too high ({sc:.1f} > 24.0)")
            elif sc > 14.0:
                warnings.append(f"{p.name}: mild tile seam ({sc:.1f})")

    # Orphan .mcmeta check
    for m in sorted(TEX_DIR.glob("orbital_console_*.png.mcmeta")):
        if not Path(str(m)[:-7]).exists():
            errors.append(f"{m.name}: orphan .mcmeta without PNG")

    print(f"Validated {checked} textures: {len(errors)} errors, {len(warnings)} warnings")
    for w in warnings[:10]:
        print("  WARN:", w)
    for e in errors[:20]:
        print("  ERR :", e)
    sys.exit(0 if not errors else 1)


if __name__ == "__main__":
    main()

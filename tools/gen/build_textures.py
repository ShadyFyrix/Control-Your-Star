"""Hard-surface v2 procedural PBR texture generator for Orbital Command Console (v1.1.0).

Reads tools/gen/texture_spec.json and builds:
  - 14 Hero 1024x1024 SDF height-field PBR-baked textures (matlib_v2)
  - 13 Primary 512x512 SDF height-field PBR-baked textures (matlib_v2)
  - 36 Secondary 256x256 hardware/button/trim textures (matlib_v2)
  - 19 Animated 8-16 frame strips + .mcmeta (anim_v2)
  -  5 Animated 16-frame ForgeFaceData glow_*.png strips + .mcmeta (anim_v2)

Usage:
  python tools/gen/build_textures.py                       # build all 87 textures
  python tools/gen/build_textures.py --group hero          # build 14 hero 1024x1024 only
  python tools/gen/build_textures.py --group animated      # build 19 animated + 5 glow strips
  python tools/gen/build_textures.py --only top,carbon     # build specific textures
"""
from __future__ import annotations

import argparse
import json
import sys
import time
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from tools.gen import matlib_v2 as M2
from tools.gen import anim_v2 as A2

SPEC_PATH = REPO_ROOT / "tools/gen/texture_spec.json"
DEFAULT_OUT = REPO_ROOT / "src/main/resources/assets/control_your_star/textures/block"


def write_mcmeta(png_path: Path, frametime: int, interpolate: bool) -> None:
    meta_path = Path(str(png_path) + ".mcmeta")
    meta = {"animation": {"frametime": int(frametime), "interpolate": bool(interpolate)}}
    meta_path.write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--group", default="", help="Filter group: hero, primary, secondary, animated")
    ap.add_argument("--only", default="", help="Comma-separated texture short names")
    ap.add_argument("--out-dir", default=str(DEFAULT_OUT))
    ap.add_argument("--skip-glow", action="store_true")
    args = ap.parse_args()

    spec = json.loads(SPEC_PATH.read_text(encoding="utf-8"))
    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    only = {s.strip() for s in args.only.split(",") if s.strip()} if args.only else None

    t0 = time.perf_counter()
    built = 0
    total_bytes = 0

    for name, entry in spec["textures"].items():
        if args.group and entry.get("group") != args.group:
            continue
        if only and name not in only:
            continue

        png_path = out_dir / f"orbital_console_{name}.png"
        if entry.get("group") == "animated":
            im = A2.render_animated_v2(entry)
            im.save(png_path, optimize=True)
            write_mcmeta(png_path, entry.get("frametime", 2), entry.get("interpolate", False))
        else:
            im = M2.render_static_v2(entry)
            im.save(png_path, optimize=True)

        sz = png_path.stat().st_size
        total_bytes += sz
        built += 1
        print(f"  [{built:2d}] {png_path.name:44s} {im.size[0]:4d}x{im.size[1]:<4d}  {sz/1024:6.1f} KB")

    if not args.skip_glow and (not args.group or args.group == "animated") and not only:
        A2.build_animated_glow_overlays(out_dir, size=128, frames=16)

    elapsed = time.perf_counter() - t0
    print(f"\nBuilt {built} textures in {elapsed:.1f}s (total PNG disk size: {total_bytes / (1024*1024):.2f} MB)")


if __name__ == "__main__":
    main()

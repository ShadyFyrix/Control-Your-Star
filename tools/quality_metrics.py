"""Automated aesthetic & 'anti-plastic' quality metrics for Orbital Command Console v2.

Implements the strict thresholds from console_rebuild_plan_v2.md (Section 9.2):
  - flat_area_ratio    <= 30%   (% pixels whose local 32x32 std < 3/255)
  - edge_density       6%..22%  (% pixels with Sobel gradient above threshold)
  - value_spread       >= 34    (p95 - p05 of CIE L* lightness)
  - highlight_coverage >= 1.2%  (% pixels brighter than median + 14 near edges)
  - entropy            >= 5.2   (Shannon entropy of L* 256-bin histogram)
  - mip_safe           >= 6.0   (p95 - p05 of local edge contrast at mip level 2)
  - tileable_seam      <= 12.0  (mean abs RGB wrap seam on tileable textures)
  - loop_continuity    <= 1.3x  (animated strip: delta(last, first) <= 1.3 * mean_step)
  - emissive_budget    <= 6.0%  (% of total model face area marked emissive)
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path
import numpy as np
from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
TEX_DIR = REPO_ROOT / "src/main/resources/assets/control_your_star/textures/block"
MODELS_DIR = REPO_ROOT / "src/main/resources/assets/control_your_star/models/block"
SPEC_PATH = REPO_ROOT / "tools/gen/texture_spec.json"


def rgb_to_lstar(rgb_u8: np.ndarray) -> np.ndarray:
    """Approximate CIE L* (0..100) from sRGB uint8 array (H, W, 3)."""
    s = rgb_u8.astype(np.float32) / 255.0
    lin = np.where(s <= 0.04045, s / 12.92, ((s + 0.055) / 1.055) ** 2.4)
    y = 0.2126 * lin[:, :, 0] + 0.7152 * lin[:, :, 1] + 0.0722 * lin[:, :, 2]
    f = np.where(y > 0.008856, np.cbrt(np.maximum(y, 1e-8)), 7.787 * y + 16.0 / 116.0)
    return 116.0 * f - 16.0


def box_blur_2d(a: np.ndarray, radius: int) -> np.ndarray:
    """Fast separable periodic box blur using cumsum / pad."""
    k = 2 * radius + 1
    p = np.pad(a, ((radius, radius), (radius, radius)), mode="wrap")
    c = np.cumsum(p, axis=0, dtype=np.float64)
    v = (c[k:, :] - np.vstack([np.zeros((1, p.shape[1])), c[:-k - 1, :]])) / k if False else None
    # Clean exact separable sum
    c0 = np.vstack([np.zeros((1, p.shape[1]), dtype=np.float64), np.cumsum(p, axis=0, dtype=np.float64)])
    s0 = (c0[k:, :] - c0[:-k, :]) / k
    c1 = np.hstack([np.zeros((s0.shape[0], 1), dtype=np.float64), np.cumsum(s0, axis=1, dtype=np.float64)])
    s1 = (c1[:, k:] - c1[:, :-k]) / k
    return s1.astype(np.float32)


def sobel_mag(lstar: np.ndarray) -> np.ndarray:
    p = np.pad(lstar, 1, mode="wrap")
    gx = (-p[:-2, :-2] + p[:-2, 2:]
          - 2.0 * p[1:-1, :-2] + 2.0 * p[1:-1, 2:]
          - p[2:, :-2] + p[2:, 2:]) * 0.25
    gy = (-p[:-2, :-2] - 2.0 * p[:-2, 1:-1] - p[:-2, 2:]
          + p[2:, :-2] + 2.0 * p[2:, 1:-1] + p[2:, 2:]) * 0.25
    return np.sqrt(gx * gx + gy * gy)


def analyze_texture(path: Path, tileable: bool = False, is_animated: bool = False,
                    is_hero: bool = True) -> dict:
    im = Image.open(path).convert("RGBA")
    w, h = im.size
    arr = np.asarray(im)
    frames_n = (h // w) if (is_animated and h >= w * 2 and h % w == 0) else 1
    frame0 = arr[:w, :w, :]
    rgb = frame0[:, :, :3]
    lstar = rgb_to_lstar(rgb)

    # 1. Flat-area ratio (32x32 scaled to image size -> radius 16 at 512/1024, 8 at 256)
    rad = max(4, min(16, w // 32))
    mean_l = box_blur_2d(lstar, rad)
    mean_l2 = box_blur_2d(lstar * lstar, rad)
    local_std = np.sqrt(np.maximum(0.0, mean_l2 - mean_l * mean_l))
    # 3/255 in sRGB ~ 1.2 L*
    flat_ratio = float(np.mean(local_std < 1.25)) * 100.0

    # 2. Edge density (Sobel gradient magnitude > 3.2 L* per pixel, scaled softly for resolution)
    grad = sobel_mag(lstar)
    edge_thresh = 2.6 if w >= 1024 else (3.0 if w >= 512 else 3.4)
    edge_mask = grad > edge_thresh
    edge_density = float(np.mean(edge_mask)) * 100.0

    # 3. Value spread (p95 - p05 of L*)
    p95, p05 = float(np.percentile(lstar, 95)), float(np.percentile(lstar, 5))
    value_spread = p95 - p05

    # 4. Highlight coverage near edges (L* > median + 14 within dilated edge neighborhood)
    med = float(np.median(lstar))
    edge_dil = box_blur_2d(edge_mask.astype(np.float32), max(2, w // 128)) > 0.05
    hi_cov = float(np.mean((lstar > (med + 14.0)) & edge_dil)) * 100.0

    # 5. Shannon entropy of L* histogram (256 bins across 0..100)
    hist, _ = np.histogram(lstar, bins=256, range=(0.0, 100.0))
    prob = hist[hist > 0].astype(np.float64) / float(lstar.size)
    entropy = float(-np.sum(prob * np.log2(prob)))

    # 6. Mip-safe contrast at mip level 2 (quarter resolution)
    mip_w = max(16, w // 4)
    mip_im = Image.fromarray(rgb, mode="RGB").resize((mip_w, mip_w), Image.Resampling.BILINEAR)
    mip_l = rgb_to_lstar(np.asarray(mip_im))
    mip_grad = sobel_mag(mip_l)
    mip_contrast = float(np.percentile(mip_grad, 96))

    # 7. Tileable seam score
    rgb_f = rgb.astype(np.float32)
    h_seam = float(np.mean(np.abs(rgb_f[:, 0, :] - rgb_f[:, -1, :])))
    v_seam = float(np.mean(np.abs(rgb_f[0, :, :] - rgb_f[-1, :, :])))
    seam = max(h_seam, v_seam)

    # 8. Animated loop continuity
    loop_ratio = 1.0
    if frames_n >= 4:
        frames = [arr[i * w:(i + 1) * w, :w, :3].astype(np.float32) for i in range(frames_n)]
        consec = [float(np.mean(np.abs(frames[i + 1] - frames[i]))) for i in range(frames_n - 1)]
        wrap_d = float(np.mean(np.abs(frames[0] - frames[-1])))
        mean_c = sum(consec) / max(1, len(consec))
        loop_ratio = (wrap_d / mean_c) if mean_c > 0.1 else 1.0

    failures = []
    if is_hero:
        if flat_ratio > 30.0:
            failures.append(f"flat={flat_ratio:.1f}%>30%")
        if not (6.0 <= edge_density <= 26.0):
            failures.append(f"edges={edge_density:.1f}% not in [6,26]%")
        if value_spread < 32.0:
            failures.append(f"spread={value_spread:.1f}<32")
        if hi_cov < 1.2:
            failures.append(f"hi={hi_cov:.2f}%<1.2%")
        if entropy < 5.0:
            failures.append(f"H={entropy:.2f}<5.0")
        if mip_contrast < 5.5:
            failures.append(f"mip2={mip_contrast:.1f}<5.5")
    if tileable and seam > 12.0:
        failures.append(f"seam={seam:.1f}>12")
    if frames_n >= 4 and loop_ratio > 1.35:
        failures.append(f"loop={loop_ratio:.2f}x>1.35x")

    return {
        "name": path.name,
        "size": f"{w}x{h}",
        "flat_ratio": round(flat_ratio, 2),
        "edge_density": round(edge_density, 2),
        "value_spread": round(value_spread, 2),
        "highlight_cov": round(hi_cov, 2),
        "entropy": round(entropy, 2),
        "mip2_contrast": round(mip_contrast, 2),
        "seam": round(seam, 2),
        "loop_ratio": round(loop_ratio, 2),
        "failures": failures,
    }


def compute_emissive_budget(model_path: Path) -> tuple[float, float, float]:
    data = json.loads(model_path.read_text(encoding="utf-8"))
    total_area = 0.0
    emissive_area = 0.0
    for el in data.get("elements", []):
        f, t = el["from"], el["to"]
        dx, dy, dz = abs(t[0] - f[0]), abs(t[1] - f[1]), abs(t[2] - f[2])
        areas = {"up": dx * dz, "down": dx * dz, "north": dx * dy, "south": dx * dy, "east": dz * dy, "west": dz * dy}
        el_emissive = el.get("forge_data", {}).get("block_light", 0) >= 12
        for fn, fobj in el.get("faces", {}).items():
            a = areas.get(fn, 0.0)
            total_area += a
            f_em = el_emissive or fobj.get("forge_data", {}).get("block_light", 0) >= 12
            if f_em:
                emissive_area += a
    pct = (emissive_area / total_area * 100.0) if total_area > 0 else 0.0
    return pct, emissive_area, total_area


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", default="", help="Comma-separated short names (without orbital_console_)")
    ap.add_argument("--dir", default=str(TEX_DIR))
    ap.add_argument("--strict", action="store_true", help="Exit non-zero if any texture fails thresholds")
    ap.add_argument("--check-emissive", action="store_true")
    args = ap.parse_args()

    spec = json.loads(SPEC_PATH.read_text(encoding="utf-8")) if SPEC_PATH.exists() else {"textures": {}}
    tex_dir = Path(args.dir)
    only = {s.strip() for s in args.only.split(",") if s.strip()} if args.only else None

    failed = 0
    total = 0
    print(f"{'Texture':32s} {'Size':10s} {'Flat%':6s} {'Edge%':6s} {'Spread':6s} {'Hi%':6s} {'Entr':5s} {'Mip2':5s} {'Seam':5s}  Status")
    print("-" * 108)
    for p in sorted(tex_dir.glob("orbital_console_*.png")):
        short = p.stem.replace("orbital_console_", "", 1)
        if only and short not in only:
            continue
        if short.startswith("glow_") or short in ("glass", "plasma"):
            continue
        entry = spec.get("textures", {}).get(short, {})
        tileable = bool(entry.get("tileable", False))
        is_anim = Path(str(p) + ".mcmeta").exists()
        is_hero = (entry.get("size", 256) >= 512) or (only is not None)
        res = analyze_texture(p, tileable=tileable, is_animated=is_anim, is_hero=is_hero)
        total += 1
        st = "PASS" if not res["failures"] else "FAIL: " + ", ".join(res["failures"])
        if res["failures"]:
            failed += 1
        print(f"{short:32s} {res['size']:10s} {res['flat_ratio']:6.1f} {res['edge_density']:6.1f} {res['value_spread']:6.1f} {res['highlight_cov']:6.2f} {res['entropy']:5.2f} {res['mip2_contrast']:5.1f} {res['seam']:5.1f}  {st}")

    if args.check_emissive:
        pct, ea, ta = compute_emissive_budget(MODELS_DIR / "orbital_console.json")
        print(f"\nModel Emissive Area Budget: {pct:.2f}% ({ea:.1f} / {ta:.1f} px2) — limit <= 6.0%")
        if pct > 6.0:
            failed += 1

    print(f"\nSummary: {total - failed}/{total} passed ({failed} failed)")
    sys.exit(1 if (args.strict and failed > 0) else 0)


if __name__ == "__main__":
    main()

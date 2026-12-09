"""Software Z-buffered textured 3D preview renderer with Minecraft shading & night emissive bloom.

Renders orbital_console.json using the actual PNG textures on disk (nearest-neighbor sampling,
Minecraft directional face shading 1.00 / 0.82 / 0.66 / 0.45, ForgeFaceData emissive glow pass
with additive Gaussian bloom, and optional --night lighting mode).
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

REPO_ROOT = Path(__file__).resolve().parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from tools.validate_model import box_face_quads

ASSETS_DIR = REPO_ROOT / "src/main/resources/assets/control_your_star"
MODELS_DIR = ASSETS_DIR / "models/block"
TEX_DIR = ASSETS_DIR / "textures/block"


def load_texture_cache(model: dict, tex_override_dir: Path | None = None) -> dict[str, np.ndarray]:
    cache: dict[str, np.ndarray] = {}
    for k, v in model.get("textures", {}).items():
        if not isinstance(v, str) or ":" not in v:
            continue
        ns, rel = v.split(":", 1)
        if ns != "control_your_star" or not rel.startswith("block/"):
            continue
        stem = rel.split("/", 1)[1]
        p = (tex_override_dir / f"{stem}.png") if (tex_override_dir and (tex_override_dir / f"{stem}.png").exists()) else (TEX_DIR / f"{stem}.png")
        if not p.exists():
            continue
        im = Image.open(p).convert("RGBA")
        w, h = im.size
        if h > w and (h % w == 0):
            im = im.crop((0, 0, w, w))
            h = w
        # Simulate Minecraft mipmap filtering for high-res 512/1024 textures so narrow bevels don't sparkle
        if w > 256:
            im = im.resize((256, 256), Image.Resampling.LANCZOS)
        cache[f"#{k}"] = np.asarray(im, dtype=np.uint8)
    return cache


def mc_face_shade(normal: tuple[float, float, float]) -> float:
    nx, ny, nz = normal
    # Vanilla Minecraft directional shading: up 1.0, N/S 0.82, E/W 0.66, down 0.45
    if ny >= 0.0:
        up_w = ny * ny
        z_w = nz * nz
        x_w = nx * nx
        return 1.00 * up_w + 0.82 * z_w + 0.66 * x_w
    down_w = ny * ny
    z_w = nz * nz
    x_w = nx * nx
    return 0.45 * down_w + 0.82 * z_w + 0.66 * x_w


def rasterize_tri(
    fb: np.ndarray,
    em_fb: np.ndarray,
    zbuf: np.ndarray,
    p0, p1, p2,
    uv0, uv1, uv2,
    tex: np.ndarray,
    shade: float,
    emissive: bool,
    ambient_mul: float,
) -> None:
    h, w, _ = fb.shape
    x0, y0, z0 = p0
    x1, y1, z1 = p1
    x2, y2, z2 = p2
    min_x = max(0, int(math.floor(min(x0, x1, x2))))
    max_x = min(w - 1, int(math.ceil(max(x0, x1, x2))))
    min_y = max(0, int(math.floor(min(y0, y1, y2))))
    max_y = min(h - 1, int(math.ceil(max(y0, y1, y2))))
    if min_x > max_x or min_y > max_y:
        return

    denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
    if abs(denom) < 1e-6:
        return
    inv_d = 1.0 / denom

    xs = np.arange(min_x, max_x + 1, dtype=np.float32) + 0.5
    ys = np.arange(min_y, max_y + 1, dtype=np.float32) + 0.5
    gx, gy = np.meshgrid(xs, ys)

    w0 = ((y1 - y2) * (gx - x2) + (x2 - x1) * (gy - y2)) * inv_d
    w1 = ((y2 - y0) * (gx - x2) + (x0 - x2) * (gy - y2)) * inv_d
    w2 = 1.0 - w0 - w1
    mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
    if not np.any(mask):
        return

    # Perspective-correct interpolation via 1/z
    iz0, iz1, iz2 = 1.0 / z0, 1.0 / z1, 1.0 / z2
    iz = w0 * iz0 + w1 * iz1 + w2 * iz2
    z = 1.0 / np.maximum(iz, 1e-6)

    sub_z = zbuf[min_y:max_y + 1, min_x:max_x + 1]
    vis = mask & (z < sub_z)
    if not np.any(vis):
        return

    u = ((w0 * uv0[0] * iz0 + w1 * uv1[0] * iz1 + w2 * uv2[0] * iz2) * z)
    v = ((w0 * uv0[1] * iz0 + w1 * uv1[1] * iz1 + w2 * uv2[1] * iz2) * z)

    th, tw, _ = tex.shape
    tu = np.clip((u * (tw - 1)).astype(np.int32), 0, tw - 1)
    tv = np.clip((v * (th - 1)).astype(np.int32), 0, th - 1)
    rgba = tex[tv, tu]
    alpha = rgba[:, :, 3]
    vis = vis & (alpha >= 20)
    if not np.any(vis):
        return

    sub_z[vis] = z[vis]
    rgb = rgba[:, :, :3].astype(np.float32)
    if emissive:
        lit = rgb
        sub_em = em_fb[min_y:max_y + 1, min_x:max_x + 1]
        a_f = (alpha[vis].astype(np.float32) / 255.0)[:, None]
        sub_em[vis] = np.maximum(sub_em[vis], lit[vis] * a_f)
    else:
        lit = rgb * (shade * ambient_mul)

    sub_fb = fb[min_y:max_y + 1, min_x:max_x + 1]
    a_f = (alpha[vis].astype(np.float32) / 255.0)[:, None]
    sub_fb[vis] = sub_fb[vis] * (1.0 - a_f) + lit[vis] * a_f


def render_textured_view(
    model: dict,
    tex_cache: dict[str, np.ndarray],
    cam_pos,
    target,
    fov_deg: float,
    width: int,
    height: int,
    title: str,
    night: bool = False,
) -> Image.Image:
    cam = np.array(cam_pos, dtype=np.float64)
    tgt = np.array(target, dtype=np.float64)
    fwd = tgt - cam
    fwd /= np.linalg.norm(fwd)
    world_up = np.array([0.0, 1.0, 0.0])
    if abs(np.dot(fwd, world_up)) > 0.99:
        world_up = np.array([0.0, 0.0, 1.0])
    right = np.cross(fwd, world_up)
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    f_len = (height * 0.5) / math.tan(math.radians(fov_deg * 0.5))

    bg = (7, 10, 16) if night else (28, 36, 48)
    fb = np.zeros((height, width, 3), dtype=np.float32)
    fb[:, :, 0], fb[:, :, 1], fb[:, :, 2] = bg
    em_fb = np.zeros((height, width, 3), dtype=np.float32)
    zbuf = np.full((height, width), 1e9, dtype=np.float32)
    ambient_mul = 0.24 if night else 1.05
    fallback_tex = np.full((8, 8, 4), (110, 120, 135, 255), dtype=np.uint8)

    for el in model.get("elements", []):
        el_shade = el.get("shade", True)
        el_em = el.get("forge_data", {}).get("block_light", 0) >= 12
        faces_spec = el.get("faces", {})
        for fn, quad, n, _d in box_face_quads(el):
            fobj = faces_spec.get(fn)
            if not fobj:
                continue
            center = np.mean(np.array(quad, dtype=np.float64), axis=0)
            if float(np.dot(np.array(n), cam - center)) <= 0.0:
                continue
            pts = []
            ok = True
            for p in quad:
                v = np.array(p, dtype=np.float64) - cam
                cx = float(np.dot(v, right))
                cy = float(np.dot(v, up))
                cz = float(np.dot(v, fwd))
                if cz <= 0.35:
                    ok = False
                    break
                pts.append((width * 0.5 + (cx / cz) * f_len, height * 0.5 - (cy / cz) * f_len, cz))
            if not ok:
                continue

            uv = fobj.get("uv", [0.0, 0.0, 16.0, 16.0])
            u0, v0, u1, v1 = uv[0] / 16.0, uv[1] / 16.0, uv[2] / 16.0, uv[3] / 16.0
            q_uvs = [(u0, v0), (u0, v1), (u1, v1), (u1, v0)]
            rot_deg = fobj.get("rotation", 0)
            if rot_deg == 90:
                q_uvs = [q_uvs[3], q_uvs[0], q_uvs[1], q_uvs[2]]
            elif rot_deg == 180:
                q_uvs = [q_uvs[2], q_uvs[3], q_uvs[0], q_uvs[1]]
            elif rot_deg == 270:
                q_uvs = [q_uvs[1], q_uvs[2], q_uvs[3], q_uvs[0]]

            tex = tex_cache.get(fobj.get("texture", ""), fallback_tex)
            emissive = el_em or (not el_shade) or (fobj.get("forge_data", {}).get("block_light", 0) >= 12)
            shade = 1.0 if emissive else mc_face_shade(n)
            rasterize_tri(fb, em_fb, zbuf, pts[0], pts[1], pts[2], q_uvs[0], q_uvs[1], q_uvs[2], tex, shade, emissive, ambient_mul)
            rasterize_tri(fb, em_fb, zbuf, pts[0], pts[2], pts[3], q_uvs[0], q_uvs[2], q_uvs[3], tex, shade, emissive, ambient_mul)

    # Additive Gaussian bloom for emissive surfaces
    if np.max(em_fb) > 1.0:
        em_im = Image.fromarray(np.clip(em_fb, 0, 255).astype(np.uint8), mode="RGB")
        bloom1 = np.asarray(em_im.filter(ImageFilter.GaussianBlur(radius=4)), dtype=np.float32)
        bloom2 = np.asarray(em_im.filter(ImageFilter.GaussianBlur(radius=10)), dtype=np.float32)
        fb = fb + bloom1 * (0.75 if night else 0.40) + bloom2 * (0.45 if night else 0.22)

    out = Image.fromarray(np.clip(fb, 0, 255).astype(np.uint8), mode="RGB")
    d = ImageDraw.Draw(out)
    d.rectangle([0, 0, width - 1, height - 1], outline=(56, 214, 255) if night else (58, 72, 92), width=2)
    d.rectangle([8, 8, 305, 34], fill=(10, 14, 20), outline=(56, 214, 255))
    d.text((16, 15), title, fill=(235, 244, 252))
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default=str(MODELS_DIR / "orbital_console.json"))
    ap.add_argument("--out", default=str(REPO_ROOT / "tools/preview/textured_8view.png"))
    ap.add_argument("--night", action="store_true", help="Include night-mode views")
    ap.add_argument("--tex-dir", default="")
    args = ap.parse_args()

    model = json.loads(Path(args.model).read_text(encoding="utf-8"))
    tex_cache = load_texture_cache(model, Path(args.tex_dir) if args.tex_dir else None)

    views = [
        ((38.0, 28.0, -24.0),  (8.0, 10.5, 9.5),  44.0, "1. ISO FRONT-LEFT (DAY)", False),
        ((-22.0, 28.0, -24.0), (8.0, 10.5, 9.5),  44.0, "2. ISO FRONT-RIGHT (DAY)", False),
        ((34.0, 25.0, 40.0),   (8.0, 10.0, 11.5), 44.0, "3. ISO REAR (MAINFRAME)", False),
        ((8.0, 26.0, -13.0),   (8.0, 14.0, 8.0),  46.0, "4. POV: TABLE CLOSE-UP", False),
        ((32.0, 22.0, -7.0),   (24.2, 14.7, 2.2), 36.0, "5. ZONE A DOCK CLOSE-UP", False),
        ((8.0, 62.0, 4.0),     (8.0, 12.0, 8.2),  46.0, "6. TOP-DOWN PLAN", False),
        ((38.0, 28.0, -24.0),  (8.0, 10.5, 9.5),  44.0, "7. ISO FRONT (NIGHT EMISSIVE)", True),
        ((8.0, 26.0, -13.0),   (8.0, 14.0, 8.0),  46.0, "8. DESK CLOSE-UP (NIGHT)", True),
    ]
    w, h = 520, 340
    sheet = Image.new("RGB", (w * 4, h * 2), (10, 14, 20))
    for i, (cam, tgt, fov, title, is_night) in enumerate(views):
        im = render_textured_view(model, tex_cache, cam, tgt, fov, w, h, title, night=is_night or args.night)
        sheet.paste(im, ((i % 4) * w, (i // 4) * h))

    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    print(f"Saved textured 8-view sheet to {out_path}")


if __name__ == "__main__":
    main()

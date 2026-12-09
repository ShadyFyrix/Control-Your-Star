"""Software 3D flat-shaded preview renderer for Gate A geometry review.

Renders 6 orthographic/perspective views of orbital_console.json (flat-shaded by group
with crisp edge wireframes and directional lighting — NO textures) into a single
high-res contact sheet plus individual PNGs so massing, silhouette, and proportions
can be reviewed clearly before generating textures.
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

REPO_ROOT = Path(__file__).resolve().parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from tools.validate_model import box_face_quads, vec_dot, vec_norm, vec_sub

GROUP_COLORS = {
    "base":        (68, 78, 94),
    "reactor":     (58, 128, 168),
    "desk_center": (92, 104, 122),
    "desk_left":   (76, 114, 134),
    "desk_right":  (98, 92, 134),
    "elbow":       (146, 116, 86),
    "tower":       (72, 136, 158),
    "wing_emit":   (66, 146, 166),
    "rear":        (82, 92, 108),
    "cabling":     (128, 96, 72),
    "detail":      (184, 138, 66),
}


def group_of(name: str) -> str:
    if "/" in name:
        return name.split("/", 1)[0]
    p = name.split("_")[0]
    if p in ("pier", "subfloor"):
        return "base"
    if p in ("wing", "z1"):
        return "desk_left"
    if p in ("z3",):
        return "desk_right"
    if p in ("center", "z2"):
        return "desk_center"
    return p


def render_view(model: dict, cam_pos, target, fov_deg: float, width: int, height: int,
                title: str) -> Image.Image:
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

    f = (height * 0.5) / math.tan(math.radians(fov_deg * 0.5))
    light_dir = np.array([-0.42, 0.78, -0.46])
    light_dir /= np.linalg.norm(light_dir)

    polys = []
    for idx, el in enumerate(model.get("elements", [])):
        name = el.get("name", f"el_{idx}")
        base_col = GROUP_COLORS.get(group_of(name), (105, 115, 130))
        for fn, quad, n, _d in box_face_quads(el):
            pts_cam = []
            z_vals = []
            for p in quad:
                v = np.array(p, dtype=np.float64) - cam
                cx = float(np.dot(v, right))
                cy = float(np.dot(v, up))
                cz = float(np.dot(v, fwd))
                if cz <= 0.5:
                    z_vals = []
                    break
                sx = width * 0.5 + (cx / cz) * f
                sy = height * 0.5 - (cy / cz) * f
                pts_cam.append((sx, sy))
                z_vals.append(cz)
            if not z_vals:
                continue
            # Backface cull in world space
            center = np.mean(np.array(quad, dtype=np.float64), axis=0)
            view_vec = cam - center
            if float(np.dot(np.array(n), view_vec)) <= 0.0:
                continue
            ndl = max(0.0, float(np.dot(np.array(n), light_dir)))
            hem = 0.5 + 0.5 * float(n[1])
            shade = 0.36 + 0.48 * ndl + 0.20 * hem
            col = tuple(int(max(12, min(250, c * shade))) for c in base_col)
            edge = tuple(int(max(6, c * 0.52)) for c in col)
            polys.append((sum(z_vals) / 4.0, pts_cam, col, edge))

    # Painter's sort back-to-front
    polys.sort(key=lambda item: -item[0])

    img = Image.new("RGB", (width, height), (18, 22, 30))
    draw = ImageDraw.Draw(img)
    # Subtle grid border
    draw.rectangle([0, 0, width - 1, height - 1], outline=(42, 52, 68), width=2)
    for _z, pts, col, edge in polys:
        draw.polygon(pts, fill=col, outline=edge)

    # Clean title badge top-left
    draw.rectangle([10, 10, 290, 38], fill=(12, 16, 22), outline=(56, 214, 255), width=1)
    draw.text((20, 18), title, fill=(230, 240, 250))
    return img


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default=str(REPO_ROOT / "src/main/resources/assets/control_your_star/models/block/orbital_console.json"))
    ap.add_argument("--out-dir", default=str(REPO_ROOT / "tools/preview"))
    ap.add_argument("--sheet", default="gate_a_6view.png")
    args = ap.parse_args()

    model = json.loads(Path(args.model).read_text(encoding="utf-8"))
    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    # Model center is approx (8, 10, 9), operator sits at (8, 28, -23.7) looking toward +Z!
    views = [
        ("1_iso_front_left",  (38.0, 29.0, -24.0), (8.0, 10.5, 9.5),  44.0, "1. ISO FRONT-LEFT (OPERATOR)"),
        ("2_iso_front_right", (-22.0, 29.0, -24.0),(8.0, 10.5, 9.5),  44.0, "2. ISO FRONT-RIGHT (OPERATOR)"),
        ("3_iso_rear",        (34.0, 26.0, 40.0),  (8.0, 10.0, 11.5), 44.0, "3. ISO REAR (MAINFRAME/SPINE)"),
        ("4_side_profile",    (68.0, 12.0, 8.0),   (8.0, 10.0, 8.0),  42.0, "4. SIDE PROFILE (MASS/HEIGHT)"),
        ("5_top_plan",        (8.0, 62.0, 4.0),    (8.0, 12.0, 8.2),  46.0, "5. TOP-DOWN PLAN (3-WING ARC)"),
        ("6_desk_closeup",    (8.0, 26.5, -13.5),  (8.0, 13.8, 7.8),  48.0, "6. OPERATOR POV: TABLE CLOSE-UP"),
    ]

    w, h = 640, 420
    rendered = []
    for fname, cam, tgt, fov, title in views:
        im = render_view(model, cam, tgt, fov, w, h, title)
        im.save(out_dir / f"{fname}.png")
        rendered.append(im)

    # Assemble 3x2 contact sheet with legend footer
    sheet = Image.new("RGB", (w * 3, h * 2 + 44), (12, 16, 22))
    for i, im in enumerate(rendered):
        col = i % 3
        row = i // 3
        sheet.paste(im, (col * w, row * h))
    d = ImageDraw.Draw(sheet)
    x_cur = 18
    y_leg = h * 2 + 14
    for gname, rgb in GROUP_COLORS.items():
        d.rectangle([x_cur, y_leg, x_cur + 14, y_leg + 14], fill=rgb, outline=(200, 210, 225))
        d.text((x_cur + 20, y_leg + 1), gname, fill=(210, 220, 232))
        x_cur += 116
    sheet_path = out_dir / args.sheet
    sheet.save(sheet_path)
    print(f"Saved 6-view preview sheet to {sheet_path}")


if __name__ == "__main__":
    main()

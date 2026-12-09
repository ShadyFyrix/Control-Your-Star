"""Automated validator for Orbital Command Console block models.

Checks:
  1. Bounds: every element coordinate (including rotated vertices) within Minecraft [-16, 32]
     (note: Minecraft checks unrotated from/to in [-16, 32], we validate unrotated from/to).
  2. Minimum thickness: no element thinner than 0.25 px on any axis (invisible slivers).
  3. UV bounds: every face UV within [0, 16].
  4. Texel density / aspect stretch: flags faces whose UV aspect ratio diverges > 2.0x
     from physical face aspect ratio (ignoring 90-degree rotations).
  5. Coplanar z-fighting: transforms all face quads into model space and runs exact
     Sutherland-Hodgman 2D clipping for any same-normal face pairs within < 0.045 px.
  6. Texture references: verifies every texture key resolves to an existing PNG and
     every orbital_console_*.png is referenced by base model, _armed, _linked, or Java.
"""
from __future__ import annotations

import argparse
import glob
import json
import math
import os
import re
import sys
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = REPO_ROOT / "src/main/resources/assets/control_your_star"
MODELS_DIR = ASSETS_DIR / "models/block"
TEX_DIR = ASSETS_DIR / "textures/block"
JAVA_RENDER_DIR = REPO_ROOT / "src/main/java/com/lvs/controlyourstar/client/render"


def rotate_pt(pt: tuple[float, float, float], rot: dict[str, Any] | None) -> tuple[float, float, float]:
    if not rot or abs(rot.get("angle", 0.0)) < 1e-6:
        return pt
    ox, oy, oz = rot["origin"]
    axis = rot["axis"]
    rad = math.radians(rot["angle"])
    c, s = math.cos(rad), math.sin(rad)
    x, y, z = pt[0] - ox, pt[1] - oy, pt[2] - oz
    if axis == "y":
        nx = x * c + z * s
        ny = y
        nz = -x * s + z * c
    elif axis == "x":
        nx = x
        ny = y * c - z * s
        nz = y * s + z * c
    elif axis == "z":
        nx = x * c - y * s
        ny = x * s + y * c
        nz = z
    else:
        nx, ny, nz = x, y, z
    if rot.get("rescale"):
        scale = 1.0 / max(abs(c), abs(s))
        if axis == "y":
            nx *= scale; nz *= scale
        elif axis == "x":
            ny *= scale; nz *= scale
        elif axis == "z":
            nx *= scale; ny *= scale
    return (nx + ox, ny + oy, nz + oz)


def vec_sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def vec_dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def vec_cross(a, b):
    return (
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )


def vec_norm(a):
    l = math.sqrt(vec_dot(a, a))
    return (a[0] / l, a[1] / l, a[2] / l) if l > 1e-12 else (0.0, 0.0, 0.0)


def box_face_quads(el: dict[str, Any]):
    x0, y0, z0 = el["from"]
    x1, y1, z1 = el["to"]
    rot = el.get("rotation")
    raw = {
        "up":    [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)],
        "down":  [(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)],
        "north": [(x1, y1, z0), (x1, y0, z0), (x0, y0, z0), (x0, y1, z0)],
        "south": [(x0, y1, z1), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1)],
        "west":  [(x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)],
        "east":  [(x1, y1, z1), (x1, y0, z1), (x1, y0, z0), (x1, y1, z0)],
    }
    out = []
    for fname in el.get("faces", {}):
        if fname not in raw:
            continue
        quad = [rotate_pt(p, rot) for p in raw[fname]]
        e1 = vec_sub(quad[1], quad[0])
        e2 = vec_sub(quad[2], quad[0])
        n = vec_norm(vec_cross(e1, e2))
        if n == (0.0, 0.0, 0.0):
            continue
        d = vec_dot(n, quad[0])
        out.append((fname, quad, n, d))
    return out


def plane_basis(n):
    ref = (0.0, 1.0, 0.0) if abs(n[1]) < 0.9 else (1.0, 0.0, 0.0)
    u = vec_norm(vec_cross(ref, n))
    v = vec_cross(n, u)
    return u, v


def clip_polygon_2d(subject, clip):
    def inside(p, a, b):
        return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) >= -1e-9

    def intersect(p1, p2, a, b):
        dc = (a[0] - b[0], a[1] - b[1])
        dp = (p1[0] - p2[0], p1[1] - p2[1])
        denom = dc[0] * dp[1] - dc[1] * dp[0]
        if abs(denom) < 1e-12:
            return p1
        n1 = a[0] * b[1] - a[1] * b[0]
        n2 = p1[0] * p2[1] - p1[1] * p2[0]
        return ((n1 * dp[0] - n2 * dc[0]) / denom, (n1 * dp[1] - n2 * dc[1]) / denom)

    # Ensure clip polygon is CCW
    area = 0.0
    for i in range(len(clip)):
        x1, y1 = clip[i]
        x2, y2 = clip[(i + 1) % len(clip)]
        area += x1 * y2 - x2 * y1
    if area < 0:
        clip = list(reversed(clip))

    output = list(subject)
    for i in range(len(clip)):
        a = clip[i]
        b = clip[(i + 1) % len(clip)]
        inp = output
        output = []
        if not inp:
            break
        s = inp[-1]
        for e in inp:
            if inside(e, a, b):
                if not inside(s, a, b):
                    output.append(intersect(s, e, a, b))
                output.append(e)
            elif inside(s, a, b):
                output.append(intersect(s, e, a, b))
            s = e
    return output


def poly_area_2d(poly):
    if len(poly) < 3:
        return 0.0
    s = 0.0
    for i in range(len(poly)):
        x1, y1 = poly[i]
        x2, y2 = poly[(i + 1) % len(poly)]
        s += x1 * y2 - x2 * y1
    return abs(s) * 0.5


def collect_java_textures() -> set[str]:
    used = set()
    for p in JAVA_RENDER_DIR.glob("*.java"):
        text = p.read_text(encoding="utf-8", errors="ignore")
        for m in re.findall(r"textures/block/([a-z0-9_]+)\.png", text):
            used.add(m)
    return used


def validate(model_path: Path, max_elements: int = 420, min_thickness: float = 0.25,
             zfight_eps: float = 0.045, max_stretch: float = 2.0, check_orphans: bool = True) -> dict[str, Any]:
    data = json.loads(model_path.read_text(encoding="utf-8"))
    els = data.get("elements", [])
    tex_map = data.get("textures", {})

    bounds_errors = []
    thin_errors = []
    uv_errors = []
    stretch_errors = []
    missing_tex_errors = []
    all_faces = []

    # Check texture keys exist on disk
    used_keys = set()
    for idx, el in enumerate(els):
        name = el.get("name", f"element_{idx}")
        f, t = el["from"], el["to"]
        dx, dy, dz = t[0] - f[0], t[1] - f[1], t[2] - f[2]
        if any(c < -16.0 - 1e-4 or c > 32.0 + 1e-4 for c in f + t):
            bounds_errors.append((name, f, t))
        if dx <= 0 or dy <= 0 or dz <= 0:
            thin_errors.append((name, (round(dx, 3), round(dy, 3), round(dz, 3))))
        elif min(dx, dy, dz) < min_thickness - 1e-5:
            thin_errors.append((name, (round(dx, 3), round(dy, 3), round(dz, 3))))

        face_dims = {
            "up": (dx, dz), "down": (dx, dz),
            "north": (dx, dy), "south": (dx, dy),
            "east": (dz, dy), "west": (dz, dy),
        }
        for fn, fobj in el.get("faces", {}).items():
            tkey = fobj.get("texture", "")
            if tkey.startswith("#"):
                k = tkey[1:]
                used_keys.add(k)
                if k not in tex_map:
                    missing_tex_errors.append((name, fn, tkey, "key_undefined"))
            uv = fobj.get("uv")
            if uv:
                if any(c < -1e-4 or c > 16.0 + 1e-4 for c in uv):
                    uv_errors.append((name, fn, uv))
                du, dv = abs(uv[2] - uv[0]), abs(uv[3] - uv[1])
                fw, fh = face_dims.get(fn, (0, 0))
                if fw > 0.05 and fh > 0.05 and du > 0.05 and dv > 0.05:
                    rx = (du / fw) / (dv / fh)
                    rx_rot = (du / fh) / (dv / fw)
                    ratio = min(max(rx, 1.0 / rx), max(rx_rot, 1.0 / rx_rot))
                    if ratio > max_stretch + 1e-4:
                        stretch_errors.append((name, fn, tkey, round(fw, 2), round(fh, 2), [round(v, 2) for v in uv], round(ratio, 2)))

        for fn, quad, n, d in box_face_quads(el):
            xs = [p[0] for p in quad]
            ys = [p[1] for p in quad]
            zs = [p[2] for p in quad]
            aabb = (min(xs), min(ys), min(zs), max(xs), max(ys), max(zs))
            all_faces.append((idx, name, fn, quad, n, d, aabb))

    # Z-fighting check: coplanar or near-coplanar same-normal overlapping quads
    zfight_errors = []
    nf = len(all_faces)
    for i in range(nf):
        idx1, name1, fn1, q1, n1, d1, b1 = all_faces[i]
        for j in range(i + 1, nf):
            idx2, name2, fn2, q2, n2, d2, b2 = all_faces[j]
            if idx1 == idx2:
                continue
            # Fast AABB rejection
            if (b1[3] + zfight_eps < b2[0] or b2[3] + zfight_eps < b1[0] or
                b1[4] + zfight_eps < b2[1] or b2[4] + zfight_eps < b1[1] or
                b1[5] + zfight_eps < b2[2] or b2[5] + zfight_eps < b1[2]):
                continue
            if vec_dot(n1, n2) < 0.9998:
                continue
            dist = abs(d1 - d2)
            if dist >= zfight_eps:
                continue
            u_ax, v_ax = plane_basis(n1)
            p1 = [(vec_dot(p, u_ax), vec_dot(p, v_ax)) for p in q1]
            p2 = [(vec_dot(p, u_ax), vec_dot(p, v_ax)) for p in q2]
            inter = clip_polygon_2d(p1, p2)
            area = poly_area_2d(inter)
            if area > 0.02:
                zfight_errors.append((name1, fn1, name2, fn2, round(dist, 4), round(area, 3)))

    # Resolve PNG existence across base, armed, linked
    all_referenced_pngs = set(collect_java_textures())
    for mfile in [model_path, MODELS_DIR / "orbital_console_armed.json", MODELS_DIR / "orbital_console_linked.json"]:
        if not mfile.exists():
            continue
        md = json.loads(mfile.read_text(encoding="utf-8"))
        for k, v in md.get("textures", {}).items():
            if not isinstance(v, str):
                continue
            if ":" in v:
                ns, rel = v.split(":", 1)
                if ns == "control_your_star" and rel.startswith("block/"):
                    stem = rel.split("/", 1)[1]
                    all_referenced_pngs.add(stem)
                    if not (TEX_DIR / f"{stem}.png").exists():
                        missing_tex_errors.append((mfile.name, k, v, "png_missing"))

    disk_pngs = {p.stem for p in TEX_DIR.glob("orbital_console_*.png")}
    orphan_pngs = sorted(disk_pngs - all_referenced_pngs) if check_orphans else []

    # Compute per-assembly solidity (filled volume / tight sub-assembly AABB) & emissive face count
    group_boxes: dict[str, list[tuple[float, float, float, float, float, float, float]]] = {}
    emissive_faces = 0
    for el in els:
        name = el.get("name", "")
        grp = name.split("/", 1)[0] if "/" in name else "root"
        f, t = el["from"], el["to"]
        vol = max(0.0, t[0] - f[0]) * max(0.0, t[1] - f[1]) * max(0.0, t[2] - f[2])
        pts = [
            rotate_pt((fx, fy, fz), el.get("rotation"))
            for fx in (f[0], t[0]) for fy in (f[1], t[1]) for fz in (f[2], t[2])
        ]
        xs, ys, zs = [p[0] for p in pts], [p[1] for p in pts], [p[2] for p in pts]
        group_boxes.setdefault(grp, []).append((min(xs), min(ys), min(zs), max(xs), max(ys), max(zs), vol))
        el_em = el.get("forge_data", {}).get("block_light", 0) >= 12
        for fobj in el.get("faces", {}).values():
            if el_em or fobj.get("forge_data", {}).get("block_light", 0) >= 12:
                emissive_faces += 1

    # Structural solidity across core chassis assemblies (evaluated in each wing's native frame
    # so 45-deg wings aren't artificially penalized 2x by axis-aligned AABB corner air)
    core_vol, core_env = 0.0, 0.0
    for grp in ("desk_center", "desk_left", "desk_right", "reactor", "rear"):
        grp_els = [e for e in els if (e.get("name", "").split("/", 1)[0] if "/" in e.get("name", "") else "root") == grp]
        if not grp_els:
            continue
        # If all elements in group share the same Y-rotation origin/angle, use unrotated local frame
        rots = {
            (tuple(e["rotation"]["origin"]), e["rotation"]["axis"], e["rotation"]["angle"])
            for e in grp_els if "rotation" in e
        }
        use_local = (len(rots) == 1) and all("rotation" in e for e in grp_els)
        if use_local:
            gx0 = min(e["from"][0] for e in grp_els); gy0 = min(e["from"][1] for e in grp_els); gz0 = min(e["from"][2] for e in grp_els)
            gx1 = max(e["to"][0] for e in grp_els);   gy1 = max(e["to"][1] for e in grp_els);   gz1 = max(e["to"][2] for e in grp_els)
            vol_sum = sum(max(0.0, e["to"][0]-e["from"][0]) * max(0.0, e["to"][1]-e["from"][1]) * max(0.0, e["to"][2]-e["from"][2]) for e in grp_els)
        else:
            items = group_boxes.get(grp, [])
            gx0 = min(b[0] for b in items); gy0 = min(b[1] for b in items); gz0 = min(b[2] for b in items)
            gx1 = max(b[3] for b in items); gy1 = max(b[4] for b in items); gz1 = max(b[5] for b in items)
            vol_sum = sum(b[6] for b in items)
        core_vol += vol_sum
        core_env += max(1e-3, (gx1 - gx0) * (gy1 - gy0) * (gz1 - gz0))
    solidity_ratio = round(core_vol / max(1e-3, core_env), 3)

    return {
        "model": str(model_path.resolve().relative_to(REPO_ROOT)),
        "element_count": len(els),
        "element_limit_exceeded": len(els) > max_elements,
        "texture_keys": len(tex_map),
        "emissive_faces": emissive_faces,
        "core_solidity": solidity_ratio,
        "bounds_errors": bounds_errors,
        "thin_errors": thin_errors,
        "uv_errors": uv_errors,
        "stretch_errors": stretch_errors,
        "zfight_errors": zfight_errors,
        "missing_tex_errors": missing_tex_errors,
        "orphan_pngs": orphan_pngs,
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default=str(MODELS_DIR / "orbital_console.json"))
    ap.add_argument("--max-elements", type=int, default=420)
    ap.add_argument("--no-orphan-check", action="store_true")
    ap.add_argument("--json-out", default="")
    args = ap.parse_args()

    res = validate(Path(args.model), max_elements=args.max_elements, check_orphans=not args.no_orphan_check)
    if args.json_out:
        Path(args.json_out).write_text(json.dumps(res, indent=2), encoding="utf-8")

    print(f"Model: {res['model']}")
    print(f"  Elements      : {res['element_count']} (limit <= {args.max_elements})")
    print(f"  Texture keys  : {res['texture_keys']}")
    print(f"  Emissive faces: {res['emissive_faces']} (ForgeFaceData block_light=15)")
    print(f"  Core solidity : {res['core_solidity']:.3f} (target >= 0.42)")
    print(f"  Bounds errors : {len(res['bounds_errors'])}")
    print(f"  Thin (<0.25px): {len(res['thin_errors'])}")
    print(f"  UV OOB        : {len(res['uv_errors'])}")
    print(f"  Stretched >2x : {len(res['stretch_errors'])}")
    print(f"  Z-fighting    : {len(res['zfight_errors'])}")
    print(f"  Missing tex   : {len(res['missing_tex_errors'])}")
    print(f"  Orphan PNGs   : {len(res['orphan_pngs'])}")

    if res["zfight_errors"]:
        print("  Sample Z-fighting (first 10):")
        for z in res["zfight_errors"][:10]:
            print(f"    {z[0]}.{z[1]} <-> {z[2]}.{z[3]} (dist={z[4]}px, area={z[5]}px2)")
    if res["thin_errors"]:
        print("  Sample Thin (first 8):", res["thin_errors"][:8])
    if res["stretch_errors"]:
        print("  Sample Stretched (first 8):", res["stretch_errors"][:8])
    if res["missing_tex_errors"]:
        print("  Missing textures:", res["missing_tex_errors"][:10])
    if res["orphan_pngs"]:
        print("  Orphan PNGs:", res["orphan_pngs"][:10])

    total_errors = (
        (1 if res["element_limit_exceeded"] else 0)
        + len(res["bounds_errors"])
        + len(res["thin_errors"])
        + len(res["uv_errors"])
        + len(res["stretch_errors"])
        + len(res["zfight_errors"])
        + len(res["missing_tex_errors"])
        + len(res["orphan_pngs"])
    )
    print(f"TOTAL VALIDATION ISSUES: {total_errors}")
    sys.exit(0 if total_errors == 0 else 1)


if __name__ == "__main__":
    main()

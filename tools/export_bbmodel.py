#!/usr/bin/env python3
"""
Deterministic Minecraft Java Block JSON -> Blockbench (.bbmodel) exporter.
Converts orbital_console.json (307 elements, 75 textures, dual-emissive) into a clean,
group-organized Blockbench 4.10 source file at models_source/super_orbital_console.bbmodel.
"""
from __future__ import annotations

import base64
import io
import json
import sys
import uuid
from collections import OrderedDict
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
MODEL_JSON = ROOT / "src" / "main" / "resources" / "assets" / "control_your_star" / "models" / "block" / "orbital_console.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "control_your_star" / "textures" / "block"
OUT_BB = ROOT / "models_source" / "super_orbital_console.bbmodel"

NS = uuid.UUID("7f3b5c1a-4b92-4e8d-9d2a-0b6c8e4a1f23")


def det_uuid(key: str) -> str:
    return str(uuid.uuid5(NS, key))


def load_texture_entry(idx: int, key: str, ref: str, max_embed_px: int = 256) -> dict:
    # ref e.g. "control_your_star:block/orbital_console_top"
    name = ref.split("/")[-1]
    png_path = TEX_DIR / f"{name}.png"
    w, h = 256, 256
    uv_w, uv_h = 256, 256
    src_b64 = ""
    if png_path.exists():
        with Image.open(png_path) as im:
            w, h = im.size
            # Animated vertical strips use square frame size for uv_height
            uv_w = w
            uv_h = w if (h > w and h % w == 0) else h
            # Downscale oversized 1024px copies inside .bbmodel embed to keep repo lightweight
            # while Blockbench's relative_path points directly to the full-res disk texture
            embed_im = im.crop((0, 0, uv_w, uv_h)) if (h > w and h % w == 0) else im
            if max(embed_im.size) > max_embed_px:
                embed_im = embed_im.resize(
                    (max_embed_px, max(1, int(embed_im.height * max_embed_px / embed_im.width))),
                    Image.Resampling.LANCZOS,
                )
            buf = io.BytesIO()
            embed_im.save(buf, format="PNG", optimize=True)
            src_b64 = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")

    rel_path = f"../src/main/resources/assets/control_your_star/textures/block/{name}.png"
    return {
        "path": rel_path,
        "name": f"{name}.png",
        "folder": "block",
        "namespace": "control_your_star",
        "id": str(idx),
        "width": uv_w,
        "height": uv_h,
        "uv_width": uv_w,
        "uv_height": uv_h,
        "particle": key == "particle",
        "visible": True,
        "mode": "bitmap",
        "saved": True,
        "uuid": det_uuid(f"tex:{key}:{name}"),
        "relative_path": rel_path,
        "source": src_b64,
    }


def export_bbmodel() -> None:
    model = json.loads(MODEL_JSON.read_text(encoding="utf-8"))
    textures_map: dict[str, str] = model.get("textures", {})

    key_to_idx: dict[str, int] = {}
    bb_textures: list[dict] = []
    for key, ref in textures_map.items():
        if key == "particle":
            continue
        idx = len(bb_textures)
        key_to_idx[key] = idx
        bb_textures.append(load_texture_entry(idx, key, ref))

    bb_elements: list[dict] = []
    groups: OrderedDict[str, list[str]] = OrderedDict()

    for i, el in enumerate(model.get("elements", [])):
        raw_name = el.get("name", f"cube_{i}")
        if "/" in raw_name:
            grp_name, leaf_name = raw_name.split("/", 1)
        else:
            grp_name, leaf_name = "misc", raw_name

        uid = det_uuid(f"el:{i}:{raw_name}")
        rot = el.get("rotation")
        origin = rot.get("origin", [8, 8, 8]) if rot else [8, 8, 8]
        bb_rot = [0.0, 0.0, 0.0]
        if rot:
            axis = rot.get("axis", "y")
            angle = float(rot.get("angle", 0.0))
            if axis == "x":
                bb_rot[0] = angle
            elif axis == "y":
                bb_rot[1] = angle
            elif axis == "z":
                bb_rot[2] = angle

        bb_faces: dict[str, dict] = {}
        for d, fdata in el.get("faces", {}).items():
            tref = fdata.get("texture", "")
            tkey = tref[1:] if tref.startswith("#") else tref
            tidx = key_to_idx.get(tkey, 0)
            face_obj = {
                "uv": fdata.get("uv", [0.0, 0.0, 16.0, 16.0]),
                "texture": tidx,
            }
            if "rotation" in fdata:
                face_obj["rotation"] = fdata["rotation"]
            bb_faces[d] = face_obj

        bb_el = {
            "name": leaf_name,
            "box_uv": False,
            "rescale": bool(rot.get("rescale", False)) if rot else False,
            "locked": False,
            "from": el["from"],
            "to": el["to"],
            "autouv": 0,
            "color": 0,
            "uuid": uid,
            "origin": origin,
            "faces": bb_faces,
        }
        if any(abs(a) > 1e-6 for a in bb_rot):
            bb_el["rotation"] = bb_rot
        if el.get("shade") is False:
            bb_el["shade"] = False
        if "light_emission" in el:
            bb_el["light_emission"] = el["light_emission"]

        bb_elements.append(bb_el)
        groups.setdefault(grp_name, []).append(uid)

    outliner = []
    for gname, children in groups.items():
        outliner.append({
            "name": gname,
            "origin": [8, 8, 8],
            "color": 0,
            "uuid": det_uuid(f"grp:{gname}"),
            "export": True,
            "mirror_uv": False,
            "isOpen": False,
            "locked": False,
            "visibility": True,
            "autouv": 0,
            "children": children,
        })

    bb = {
        "meta": {
            "format_version": "4.10",
            "model_format": "java_block",
            "box_uv": False,
        },
        "name": "super_orbital_console",
        "model_identifier": "orbital_console",
        "visible_box": [3, 2, 2],
        "variable_placeholders": "",
        "variable_placeholder_buttons": [],
        "resolution": {"width": 16, "height": 16},
        "elements": bb_elements,
        "outliner": outliner,
        "textures": bb_textures,
    }

    OUT_BB.parent.mkdir(parents=True, exist_ok=True)
    OUT_BB.write_text(json.dumps(bb, indent=2), encoding="utf-8")
    size_mb = OUT_BB.stat().st_size / (1024 * 1024)
    print(f"Exported {OUT_BB.relative_to(ROOT)}: {len(bb_elements)} elements, {len(outliner)} groups, {len(bb_textures)} textures ({size_mb:.2f} MB)")


if __name__ == "__main__":
    export_bbmodel()

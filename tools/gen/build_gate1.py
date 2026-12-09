"""Generates the 6 Gate-1 hero benchmark swatches + Day/Close-Up/Night+Mip2 showcase sheet."""
from __future__ import annotations

import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

REPO_ROOT = Path(__file__).resolve().parent.parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from tools.gen import matlib_v2 as V2


def main():
    out_dir = REPO_ROOT / "tools/preview/gate1_swatches"
    out_dir.mkdir(parents=True, exist_ok=True)

    items = [
        ("top",           V2.swatch_top_deck(1024, "idle", 101)),
        ("hull_left",     V2.swatch_hull_zone(1024, "cyan", "SEC-A", 106)),
        ("desk_matte",    V2.swatch_desk_matte(1024, 108)),
        ("bulkhead",      V2.swatch_bulkhead(1024, 112)),
        ("brushed_metal", V2.swatch_brushed_metal(512, 110)),
        ("launch_cap",    V2.swatch_launch_cap(256, 421)),
    ]

    for name, (alb, em) in items:
        Image.fromarray(alb, "RGBA").save(out_dir / f"orbital_console_{name}.png")
        Image.fromarray(em, "RGBA").save(out_dir / f"glow_{name}.png")

    col_w, row_h, hdr = 320, 320, 28
    sheet = Image.new("RGB", (col_w * 6, (row_h + hdr) * 3), (12, 16, 22))
    d = ImageDraw.Draw(sheet)

    for i, (name, (alb, em)) in enumerate(items):
        x = i * col_w
        im_alb = Image.fromarray(alb, "RGBA").convert("RGB")
        im_em = Image.fromarray(em, "RGBA")
        s = im_alb.size[0]

        r0 = im_alb.resize((col_w, row_h), Image.Resampling.LANCZOS)
        sheet.paste(r0, (x, hdr))
        d.rectangle([x, 0, x + col_w - 1, hdr - 1], fill=(18, 24, 34), outline=(56, 214, 255))
        d.text((x + 8, 7), f"{name} ({s}px) - DAY FULL", fill=(235, 244, 252))

        crop_sz = min(s, 320)
        c0 = (s - crop_sz) // 2
        r1 = im_alb.crop((c0, c0, c0 + crop_sz, c0 + crop_sz)).resize((col_w, row_h), Image.Resampling.NEAREST)
        y1 = row_h + hdr
        sheet.paste(r1, (x, y1 + hdr))
        d.rectangle([x, y1, x + col_w - 1, y1 + hdr - 1], fill=(18, 24, 34), outline=(120, 140, 168))
        d.text((x + 8, y1 + 7), f"{name} - 1:1 DETAIL CLOSE-UP", fill=(210, 224, 240))

        night_arr = np.asarray(r0, dtype=np.float32) * 0.22
        em_r = im_em.resize((col_w, row_h), Image.Resampling.LANCZOS)
        em_np = np.asarray(em_r, dtype=np.float32)
        em_rgb = em_np[:, :, :3] * (em_np[:, :, 3:4] / 255.0)
        em_im = Image.fromarray(np.clip(em_rgb, 0, 255).astype(np.uint8), "RGB")
        b1 = np.asarray(em_im.filter(ImageFilter.GaussianBlur(radius=4)), dtype=np.float32)
        b2 = np.asarray(em_im.filter(ImageFilter.GaussianBlur(radius=12)), dtype=np.float32)
        night_final = np.clip(night_arr + em_rgb * 0.95 + b1 * 0.75 + b2 * 0.45, 0, 255).astype(np.uint8)
        r2 = Image.fromarray(night_final, "RGB")

        mip2 = im_alb.resize((max(16, s // 4), max(16, s // 4)), Image.Resampling.BILINEAR).resize((88, 88), Image.Resampling.NEAREST)
        r2.paste(mip2, (col_w - 94, row_h - 94))
        dr2 = ImageDraw.Draw(r2)
        dr2.rectangle([col_w - 95, row_h - 95, col_w - 5, row_h - 5], outline=(255, 176, 46), width=2)
        dr2.text((col_w - 90, row_h - 92), "MIP2", fill=(255, 220, 140))

        y2 = (row_h + hdr) * 2
        sheet.paste(r2, (x, y2 + hdr))
        d.rectangle([x, y2, x + col_w - 1, y2 + hdr - 1], fill=(14, 18, 28), outline=(255, 176, 46))
        d.text((x + 8, y2 + 7), f"{name} - NIGHT + MIP2", fill=(255, 210, 130))

    sheet.save(REPO_ROOT / "tools/preview/gate1_material_showcase.png")
    print("Saved tools/preview/gate1_material_showcase.png")


if __name__ == "__main__":
    main()

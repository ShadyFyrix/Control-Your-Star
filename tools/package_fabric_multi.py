"""Packages all 4 Fabric release JARs (1.20.1, 1.21.1, 1.21.11, 26.3) into a single
lossless multi-version Fabric JAR (`control_your_star-<version>-fabric.jar`) using
Fabric Loader's native nested JAR (`META-INF/jars/`) mechanism.

Byte-identical `assets/` files (textures, models, lang, etc.) are deduplicated ONCE into
the outer container JAR (`control_your_star_multi`), while all per-version classes, mixins,
refmaps, `data/`, `pack.mcmeta`, and any version-specific assets remain inside each
nested sub-JAR (~0.7 MB each). Total size stays ~19-20 MB instead of ~71 MB.
"""
import hashlib
import io
import json
import pathlib
import sys
import zipfile

REPO = pathlib.Path(__file__).resolve().parent.parent
RELEASE_DIR = REPO / "build" / "release"

FABRIC_SUBJARS = [
    ("1.20.1", "control_your_star-fabric-1.1.0+mc1.20.1.jar"),
    ("1.21.1", "control_your_star-fabric-1.1.0+mc1.21.1.jar"),
    ("1.21.11", "control_your_star-fabric-1.1.0+mc1.21.11.jar"),
    ("26.3", "control_your_star-fabric-1.1.0+mc26.3.jar"),
]


def build_fabric_multi(version: str = "1.1.0") -> pathlib.Path:
    jar_paths = []
    for mc, fname in FABRIC_SUBJARS:
        p = RELEASE_DIR / fname
        if not p.exists():
            raise FileNotFoundError(f"Missing Fabric release JAR: {p}")
        jar_paths.append((mc, p))

    # 1. Identify asset files byte-identical across ALL 4 Fabric JARs
    asset_hashes: dict[str, list[str]] = {}
    asset_bytes: dict[str, bytes] = {}
    for _, p in jar_paths:
        with zipfile.ZipFile(p, "r") as zf:
            for info in zf.infolist():
                if info.is_dir():
                    continue
                name = info.filename
                if name.startswith("assets/") or name == "icon.png":
                    raw = zf.read(name)
                    h = hashlib.sha256(raw).hexdigest()
                    asset_hashes.setdefault(name, []).append(h)
                    asset_bytes.setdefault(name, raw)

    shared_assets: set[str] = set()
    for name, hashes in asset_hashes.items():
        if len(hashes) == len(jar_paths) and len(set(hashes)) == 1:
            shared_assets.add(name)

    shared_bytes_total = sum(len(asset_bytes[n]) for n in shared_assets)
    print(f"Shared byte-identical assets across all 4 versions: {len(shared_assets)} files ({shared_bytes_total / 1048576:.2f} MB)")

    # 2. Build stripped per-version sub-JARs in memory
    sub_entries: list[tuple[str, bytes]] = []
    for mc, p in jar_paths:
        buf = io.BytesIO()
        kept_count = 0
        with zipfile.ZipFile(p, "r") as src, zipfile.ZipFile(buf, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as dst:
            for info in src.infolist():
                if info.is_dir():
                    continue
                name = info.filename
                # Keep icon.png in sub-jar too (tiny) so ModMenu shows icon cleanly; strip only shared heavy assets/
                if name in shared_assets and name != "icon.png":
                    continue
                dst.writestr(info, src.read(name))
                kept_count += 1
        sub_bytes = buf.getvalue()
        nested_path = f"META-INF/jars/{p.name}"
        sub_entries.append((nested_path, sub_bytes))
        print(f"  Sub-JAR [{mc}]: {nested_path} -> {len(sub_bytes) / 1024:.1f} KB ({kept_count} entries)")

    # 3. Assemble outer Fabric multi-version JAR
    outer_fmod = {
        "schemaVersion": 1,
        "id": "control_your_star_multi",
        "version": version,
        "name": "Control Your Star",
        "description": "Remote orbital command desk for The Shooting Star. Place the 3D Orbital Command Console in your base, dock a Stellar Remote, target anywhere on the live map or SAT CAM, tune strike settings, and fire from your desk.",
        "authors": ["LVS"],
        "contact": {
            "sources": "https://github.com/ShadyFyrix/Control-Your-Star",
            "issues": "https://github.com/ShadyFyrix/Control-Your-Star/issues",
        },
        "license": "MIT",
        "icon": "icon.png",
        "environment": "*",
        "jars": [{"file": nested_path} for nested_path, _ in sub_entries],
        "depends": {
            "fabricloader": ">=0.16.10",
            "minecraft": ["~1.20.1", "1.21.1", "~1.21.11", "~26.3"],
            "java": ">=17",
            "fabric-api": "*",
            "rimulib": ">=1.3.4",
            "shooting_star_demo": ">=1.6.1-",
            "control_your_star": "*",
        },
    }

    out_path = RELEASE_DIR / f"control_your_star-{version}-fabric.jar"
    with zipfile.ZipFile(out_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as out_zf:
        out_zf.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n")
        out_zf.writestr("fabric.mod.json", json.dumps(outer_fmod, indent=2) + "\n")
        for name in sorted(shared_assets):
            out_zf.writestr(name, asset_bytes[name])
        for nested_path, sub_bytes in sub_entries:
            # Store nested JARs uncompressed (ZIP_STORED) for instant Fabric Loader extraction
            zi = zipfile.ZipInfo(nested_path)
            zi.compress_type = zipfile.ZIP_STORED
            out_zf.writestr(zi, sub_bytes)

    print(f"\nBUILT MULTI-VERSION FABRIC JAR: {out_path} ({out_path.stat().st_size / 1048576:.2f} MB)")
    return out_path


if __name__ == "__main__":
    ver = sys.argv[1] if len(sys.argv) > 1 else "1.1.0"
    build_fabric_multi(ver)

"""Verifies exact millimeter alignment between orbital_console.json and every
Java-rendered interactive button, dock, vault, pod, and emitter in ConsoleHubLayout.java
& HubRenderHelper.java.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
MODEL_PATH = REPO_ROOT / "src/main/resources/assets/control_your_star/models/block/orbital_console.json"


def z2_java_px(lx0, lx1, ly0, ly1, lift0, lift1):
    # Zone B center: u=0, v=+0.08 -> z_center = 9.28, x = 8 - 16*lx, z = 9.28 + 16*ly
    return (
        round(8.0 - 16.0 * lx1, 3),
        round(8.0 - 16.0 * lx0, 3),
        round(9.28 + 16.0 * ly0, 3),
        round(9.28 + 16.0 * ly1, 3),
        round(14.72 + 16.0 * lift0, 3),
        round(14.72 + 16.0 * lift1, 3),
    )


def wing_local_from_el(el, ox, oz):
    x0, y0, z0 = el["from"]
    x1, y1, z1 = el["to"]
    return (
        round((ox - x1) / 16.0, 4),
        round((ox - x0) / 16.0, 4),
        round((z0 - oz) / 16.0, 4),
        round((z1 - oz) / 16.0, 4),
        round(y0, 3),
        round(y1, 3),
    )


def main():
    m = json.loads(MODEL_PATH.read_text(encoding="utf-8"))
    by_name = {e["name"]: e for e in m["elements"]}
    issues = []

    print("=== 1. ZONE B (CENTER DESK) BUTTONS vs STATIC BEDS ===")
    # Note: actual rendered hardware footprint inside each ConsoleHubLayout zone:
    z2_checks = [
        ("SAFETY LEVER", z2_java_px(-0.34 - 0.052, -0.34 + 0.052, -0.035 - 0.082, -0.035 + 0.082, 0.020, 0.042), "desk_center/safety_bed"),
        ("HERO LAUNCH",  z2_java_px(-0.096, 0.096, -0.035 - 0.074, -0.035 + 0.074, 0.022, 0.088), "desk_center/launch_bed"),
        ("JOG WHEEL",    z2_java_px(0.34 - 0.092, 0.34 + 0.092, -0.035 - 0.086, -0.035 + 0.086, 0.022, 0.070), "desk_center/jog_bed"),
        ("WIDE ABORT",   z2_java_px(-0.42 + 0.008, 0.42 - 0.008, -0.34 + 0.008, -0.21 - 0.008, 0.020, 0.048), "desk_center/abort_bed"),
        ("REAR BREAK",   z2_java_px(-0.47 + 0.020, -0.18 - 0.020, 0.14 + 0.016, 0.33 - 0.016, 0.027, 0.075), "desk_center/rear_switch_bed"),
        ("REAR ERASE",   z2_java_px(-0.14 + 0.020, 0.14 - 0.020, 0.14 + 0.016, 0.33 - 0.016, 0.027, 0.063), "desk_center/rear_switch_bed"),
        ("REAR CINEMA",  z2_java_px(0.18 + 0.020, 0.47 - 0.020, 0.14 + 0.016, 0.33 - 0.016, 0.027, 0.060), "desk_center/rear_switch_bed"),
    ]
    for label, jb, mname in z2_checks:
        e = by_name[mname]
        mx0, my0, mz0 = e["from"]
        mx1, my1, mz1 = e["to"]
        x_ok = mx0 <= jb[0] + 0.01 and mx1 >= jb[1] - 0.01
        z_ok = mz0 <= jb[2] + 0.01 and mz1 >= jb[3] - 0.01
        y_gap = round(jb[4] - my1, 3)
        ok = x_ok and z_ok and y_gap >= 0.02
        if not ok:
            issues.append(f"ZoneB {label}: fitX={x_ok} fitZ={z_ok} yGap={y_gap}")
        print(f"  {label:13s}: Java x=[{jb[0]:5.2f}..{jb[1]:5.2f}] z=[{jb[2]:5.2f}..{jb[3]:5.2f}] y0={jb[4]:5.2f} | Bed x=[{mx0:5.2f}..{mx1:5.2f}] z=[{mz0:5.2f}..{mz1:5.2f}] topY={my1:5.2f} | gap={y_gap:+.2f}px {'OK' if ok else 'MISMATCH!'}")

    # Check ribs vs Zone B hover rims & Launch glass cover (x in [5.38..10.62], z in [6.88..10.72])
    print("  Ribs clearance:")
    for rname in ("desk_center/rib_l", "desk_center/rib_r", "desk_center/rib_front"):
        e = by_name[rname]
        print(f"    {rname:22s}: x=[{e['from'][0]:5.2f}..{e['to'][0]:5.2f}] z=[{e['from'][2]:5.2f}..{e['to'][2]:5.2f}] y=[{e['from'][1]:5.2f}..{e['to'][1]:5.2f}]")

    print("\n=== 2. ZONE A (LEFT DESK +45 deg) LOCAL METERS ===")
    z1_checks = [
        # (label, model_name, java_lx0, java_lx1, java_ly0, java_ly1, java_y0_px)
        ("PLASMA CORE",  "desk_left/plasma_emitter_ring", -0.262, -0.178, -0.191, -0.079, 15.392),
        ("COMMS VU",     "desk_left/comms_unit",          -0.398, -0.366, -0.260, -0.058, 15.344),
        ("COMMS BEACON", "desk_left/comms_antenna",       -0.394, -0.370, -0.002,  0.026, 16.768),
        ("DOCK FLOOR",   "desk_left/dock_well_floor",     -0.028,  0.358, -0.292,  0.022, 14.800),
        ("OPTICS ROW",   "desk_left/optics_bed",          -0.370,  0.370,  0.116,  0.294, 15.152),
    ]
    for label, mname, jx0, jx1, jy0, jy1, jy_px in z1_checks:
        lx0, lx1, ly0, ly1, my0, my1 = wing_local_from_el(by_name[mname], 24.80, 1.92)
        fit_xy = (lx0 <= jx0 + 0.005 and lx1 >= jx1 - 0.005 and ly0 <= jy0 + 0.005 and ly1 >= jy1 - 0.005)
        y_gap = round(jy_px - my1, 3)
        ok = fit_xy and y_gap >= 0.02
        if not ok:
            issues.append(f"ZoneA {label}: fitXY={fit_xy} yGap={y_gap}")
        print(f"  {label:13s}: Java [{jx0:+.3f}..{jx1:+.3f}, {jy0:+.3f}..{jy1:+.3f}] y0={jy_px:5.2f} | Model [{lx0:+.3f}..{lx1:+.3f}, {ly0:+.3f}..{ly1:+.3f}] topY={my1:5.2f} | gap={y_gap:+.2f}px {'OK' if ok else 'MISMATCH!'}")

    print("\n=== 3. ZONE C (RIGHT DESK -45 deg) LOCAL METERS ===")
    z3_checks = [
        ("KEYPAD KEYS",  "desk_right/keypad_bed",      -0.344, -0.064, -0.244,  0.168, 15.280),
        ("GRAV VAULT",   "desk_right/grav_well_floor",  0.054,  0.356, -0.276,  0.216, 14.976),
        ("ALARM LEDS",   "desk_right/alarm_visor",     -0.320,  0.325,  0.270,  0.312, 15.968),
    ]
    for label, mname, jx0, jx1, jy0, jy1, jy_px in z3_checks:
        lx0, lx1, ly0, ly1, my0, my1 = wing_local_from_el(by_name[mname], -8.80, 1.92)
        fit_xy = (lx0 <= jx0 + 0.005 and lx1 >= jx1 - 0.005 and ly0 <= jy0 + 0.005 and ly1 >= jy1 - 0.005)
        y_gap = round(jy_px - my1, 3)
        ok = fit_xy and y_gap >= 0.02
        if not ok:
            issues.append(f"ZoneC {label}: fitXY={fit_xy} yGap={y_gap}")
        print(f"  {label:13s}: Java [{jx0:+.3f}..{jx1:+.3f}, {jy0:+.3f}..{jy1:+.3f}] y0={jy_px:5.2f} | Model [{lx0:+.3f}..{lx1:+.3f}, {ly0:+.3f}..{ly1:+.3f}] topY={my1:5.2f} | gap={y_gap:+.2f}px {'OK' if ok else 'MISMATCH!'}")

    print("\n=== 4. INSTRUMENT PODS, SUB-SCREEN, PROJECTOR LENSES & REAR SCREEN ===")
    exact_checks = [
        ("LEFT AUX POD",    "elbow/left_gauge_pod",         (18.24, 15.56, 10.40), "top_center"),
        ("RIGHT COMPASS",   "elbow/right_gauge_pod",        (-2.24, 15.56, 10.40), "top_center"),
        ("Z2 SUB-SCREEN",   "desk_center/sub_screen_housing",(8.00, 14.84, 14.32), "north_z"),
        ("LEFT TOWER LENS", "tower/left_lens_cap",          (20.16, 20.80, 15.04), "top_center"),
        ("RIGHT TOWER LENS","tower/right_lens_cap",         (-4.16, 20.80, 15.04), "top_center"),
        ("LEFT WING EMIT",  "wing_emit/left_lens",          (26.88, 18.00, 12.48), "top_center"),
        ("RIGHT WING EMIT", "wing_emit/right_lens",        (-10.88, 18.00, 12.48), "top_center"),
        ("REAR TELEMETRY",  "rear/telemetry_frame",          (8.00,  8.60, 18.84), "south_z"),
    ]
    for label, mname, (ex, ey, ez), mode in exact_checks:
        e = by_name[mname]
        f, t = e["from"], e["to"]
        cx, cz, ty = (f[0] + t[0]) * 0.5, (f[2] + t[2]) * 0.5, t[1]
        if mode == "top_center":
            dx, dy, dz = abs(cx - ex), abs(ty - ey), abs(cz - ez)
            ok = dx < 0.02 and dy < 0.02 and dz < 0.02
            detail = f"delta=({dx:.3f}, {dy:.3f}, {dz:.3f})px"
        elif mode == "north_z":
            dz = abs(f[2] - ez)
            ok = dz < 0.02 and f[2] > 14.256
            detail = f"northZ={f[2]:.3f} (Java EQ z=14.256, gap={f[2]-14.256:+.3f}px)"
        else:
            dz = abs(t[2] - ez)
            ok = dz < 0.02 and t[2] < 18.944
            detail = f"southZ={t[2]:.3f} (Java bars z=18.944, gap={18.944-t[2]:+.3f}px)"
        if not ok:
            issues.append(f"Anchor {label}: {detail}")
        print(f"  {label:16s}: {detail} {'OK' if ok else 'MISMATCH!'}")

    print(f"\nTOTAL ALIGNMENT MISMATCHES: {len(issues)}")
    for iss in issues:
        print("  !", iss)
    sys.exit(0 if not issues else 1)


if __name__ == "__main__":
    main()

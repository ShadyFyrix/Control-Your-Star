package com.lvs.controlyourstar.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Pure 3D geometry, raycasting, and WhiteSpace (SaoUi) palette constants for the
 * 2-tier Orbital Command Console:
 * - Lower Physical Control Deck (Stellar Remote cradle + Armored Arm/Launch/Abort hardware)
 * - Upper Curved 3-Wing 3D Hub (Left Skill Cards + Center Giant Map/3D Screen + Right Tuning/Waypoints)
 */
public final class ConsoleHubLayout {
    public static final String TSS_NAMESPACE = "shooting_star_demo";

    public static final int SAO_GOLD = 0xFFF4B63F;
    public static final int SAO_READY = 0xFF1E8E4E;
    public static final int SAO_CLASH = 0xFFD93838;
    public static final int SAO_CYAN = 0xFF0EA5E9;

    // Seated camera parameters (heroic massive C-Supercomputer cockpit framing: monumental screens + huge deep C-desk inside 16:9)
    public static final double HUB_CENTER_Y = 1.75;
    public static final double SEATED_EYE_U = 0.0;
    public static final double SEATED_EYE_V = -1.98;
    public static final double SEATED_EYE_Y = 1.75;
    public static final float SEATED_PITCH_DEG = 10.5f;
    public static final double SEATED_FOV_DEG = 66.0;

    // Massive C-Shaped 3-Zone Armored Physical Desk planes (Zone A Left +45 deg, Zone B Center 0 deg, Zone C Right -45 deg)
    public static final double DECK_Y = 0.92;
    /** Vertical lift to the physical top cap height of 3D desk buttons/rockers so cursor raycasts have zero grazing parallax miss. */
    public static final double DESK_RAYCAST_LIFT = 0.042;
    public static final double DESK_WING_YAW_DEG = 45.0;

    public static final double DESK_LEFT_CENTER_U = -1.05;
    public static final double DESK_LEFT_CENTER_V = -0.38;
    public static final double DESK_WING_HALF_W = 0.415;
    public static final double DESK_WING_HALF_H = 0.355;

    public static final double DESK_CENTER_CENTER_U = 0.0;
    public static final double DESK_CENTER_CENTER_V = 0.08;
    public static final double DESK_CENTER_HALF_W = 0.50;
    public static final double DESK_CENTER_HALF_H = 0.38;

    public static final double DESK_RIGHT_CENTER_U = 1.05;
    public static final double DESK_RIGHT_CENTER_V = -0.38;

    // -------------------------------------------------------------------------
    // Zone A (DESK_LEFT, local lx in [-0.415..+0.415], ly in [-0.355..+0.355]):
    //   Comms Panel, Power Core, Stellar Remote Dock, Optics Switchbank (MODE / SAT CAM / FILMS)
    // -------------------------------------------------------------------------
    public static final double Z1_FRONT_Y0 = -0.31;
    public static final double Z1_FRONT_Y1 = 0.04;
    public static final double Z1_PLASMA_X0 = -0.35;
    public static final double Z1_PLASMA_X1 = -0.09;
    public static final double Z1_DOCK_X0 = -0.05;
    public static final double Z1_DOCK_X1 = 0.38;

    public static final double Z1_REAR_Y0 = 0.10;
    public static final double Z1_REAR_Y1 = 0.31;
    public static final double Z1_MODE_X0 = -0.39;
    public static final double Z1_MODE_X1 = -0.15;
    public static final double Z1_SATCAM_X0 = -0.12;
    public static final double Z1_SATCAM_X1 = 0.12;
    public static final double Z1_FILMS_X0 = 0.15;
    public static final double Z1_FILMS_X1 = 0.39;

    // -------------------------------------------------------------------------
    // Zone B (DESK_CENTER, local lx in [-0.50..+0.50], ly in [-0.38..+0.38]):
    //   System & Fire Control (Safety Lever, Hero Launch, Main Jog/Shuttle Wheel, Wide Abort, BREAK/ERASE/CINEMA)
    // -------------------------------------------------------------------------
    public static final double Z2_REAR_Y0 = 0.14;
    public static final double Z2_REAR_Y1 = 0.33;
    public static final double Z2_BREAK_X0 = -0.47;
    public static final double Z2_BREAK_X1 = -0.18;
    public static final double Z2_ERASE_X0 = -0.14;
    public static final double Z2_ERASE_X1 = 0.14;
    public static final double Z2_CINEMA_X0 = 0.18;
    public static final double Z2_CINEMA_X1 = 0.47;

    public static final double Z2_MID_Y0 = -0.16;
    public static final double Z2_MID_Y1 = 0.09;
    public static final double Z2_SAFE_X0 = -0.46;
    public static final double Z2_SAFE_X1 = -0.22;
    public static final double Z2_LAUNCH_X0 = -0.18;
    public static final double Z2_LAUNCH_X1 = 0.18;
    public static final double Z2_JOG_X0 = 0.22;
    public static final double Z2_JOG_X1 = 0.46;

    public static final double Z2_ABORT_Y0 = -0.34;
    public static final double Z2_ABORT_Y1 = -0.21;
    public static final double Z2_ABORT_X0 = -0.42;
    public static final double Z2_ABORT_X1 = 0.42;

    // -------------------------------------------------------------------------
    // Zone C (DESK_RIGHT, local lx in [-0.415..+0.415], ly in [-0.355..+0.355]):
    //   Monitoring Alarm Visor, Precision Coordinate Keypad & Omega Gravitia Vault
    // -------------------------------------------------------------------------
    public static final double Z3_MAIN_Y0 = -0.30;
    public static final double Z3_MAIN_Y1 = 0.24;
    public static final double Z3_KEYPAD_X0 = -0.38;
    public static final double Z3_KEYPAD_X1 = -0.02;
    public static final double Z3_GRAV_X0 = 0.03;
    public static final double Z3_GRAV_X1 = 0.38;

    // Derived world-space block (u, v) centers for particle bursts, arm kinematics, remote dock & cutscenes
    public static final double PLASMA_U = wingLocalToU(DESK_LEFT_CENTER_U, DESK_WING_YAW_DEG, (Z1_PLASMA_X0 + Z1_PLASMA_X1) * 0.5, (Z1_FRONT_Y0 + Z1_FRONT_Y1) * 0.5);
    public static final double PLASMA_V = wingLocalToV(DESK_LEFT_CENTER_V, DESK_WING_YAW_DEG, (Z1_PLASMA_X0 + Z1_PLASMA_X1) * 0.5, (Z1_FRONT_Y0 + Z1_FRONT_Y1) * 0.5);
    public static final double DOCK_U = wingLocalToU(DESK_LEFT_CENTER_U, DESK_WING_YAW_DEG, (Z1_DOCK_X0 + Z1_DOCK_X1) * 0.5, (Z1_FRONT_Y0 + Z1_FRONT_Y1) * 0.5);
    public static final double DOCK_V = wingLocalToV(DESK_LEFT_CENTER_V, DESK_WING_YAW_DEG, (Z1_DOCK_X0 + Z1_DOCK_X1) * 0.5, (Z1_FRONT_Y0 + Z1_FRONT_Y1) * 0.5);

    public static final double SAFE_U = DESK_CENTER_CENTER_U + (Z2_SAFE_X0 + Z2_SAFE_X1) * 0.5;
    public static final double SAFE_V = DESK_CENTER_CENTER_V + (Z2_MID_Y0 + Z2_MID_Y1) * 0.5;
    public static final double LAUNCH_U = DESK_CENTER_CENTER_U + (Z2_LAUNCH_X0 + Z2_LAUNCH_X1) * 0.5;
    public static final double LAUNCH_V = DESK_CENTER_CENTER_V + (Z2_MID_Y0 + Z2_MID_Y1) * 0.5;
    public static final double JOG_U = DESK_CENTER_CENTER_U + (Z2_JOG_X0 + Z2_JOG_X1) * 0.5;
    public static final double JOG_V = DESK_CENTER_CENTER_V + (Z2_MID_Y0 + Z2_MID_Y1) * 0.5;
    public static final double ABORT_U = DESK_CENTER_CENTER_U + (Z2_ABORT_X0 + Z2_ABORT_X1) * 0.5;
    public static final double ABORT_V = DESK_CENTER_CENTER_V + (Z2_ABORT_Y0 + Z2_ABORT_Y1) * 0.5;

    public static final double KEYPAD_U = wingLocalToU(DESK_RIGHT_CENTER_U, -DESK_WING_YAW_DEG, (Z3_KEYPAD_X0 + Z3_KEYPAD_X1) * 0.5, (Z3_MAIN_Y0 + Z3_MAIN_Y1) * 0.5);
    public static final double KEYPAD_V = wingLocalToV(DESK_RIGHT_CENTER_V, -DESK_WING_YAW_DEG, (Z3_KEYPAD_X0 + Z3_KEYPAD_X1) * 0.5, (Z3_MAIN_Y0 + Z3_MAIN_Y1) * 0.5);
    public static final double GRAV_U = wingLocalToU(DESK_RIGHT_CENTER_U, -DESK_WING_YAW_DEG, (Z3_GRAV_X0 + Z3_GRAV_X1) * 0.5, (Z3_MAIN_Y0 + Z3_MAIN_Y1) * 0.5);
    public static final double GRAV_V = wingLocalToV(DESK_RIGHT_CENTER_V, -DESK_WING_YAW_DEG, (Z3_GRAV_X0 + Z3_GRAV_X1) * 0.5, (Z3_MAIN_Y0 + Z3_MAIN_Y1) * 0.5);

    // Monumental Center Giant Screen local sub-regions (1.68m x 1.24m)
    public static final double CENTER_HALF_W = 0.84;
    public static final double CENTER_HALF_H = 0.62;
    public static final double VIEWPORT_PX_MIN = -0.81;
    public static final double VIEWPORT_PX_MAX = 0.81;
    public static final double VIEWPORT_PY_MIN = -0.59;
    public static final double VIEWPORT_PY_MAX = 0.46;
    public static final double TOP_BAR_PY_MIN = 0.48;
    public static final double TOP_BAR_PY_MAX = 0.59;

    // Monumental Curved Wing C-Arc dimensions (0.86m x 1.22m)
    public static final double WING_HALF_W = 0.43;
    public static final double WING_HALF_H = 0.61;
    public static final double WING_YAW_DEG = 28.0;
    public static final double HUB_TILT_DEG = 6.0;

    private ConsoleHubLayout() {
    }

    public enum PanelId {
        CENTER_HUB,
        LEFT_WING,
        RIGHT_WING,
        DESK_LEFT,
        DESK_CENTER,
        DESK_RIGHT
    }

    public record ConsoleBasis(
            BlockPos pos,
            Direction side,
            Vec3 origin,
            Vec3 sideVec,
            Vec3 forwardVec,
            Vec3 rightVec
    ) {
        public Vec3 worldPoint(double u, double v, double y) {
            return new Vec3(
                    origin.x + rightVec.x * u + forwardVec.x * v,
                    origin.y + y,
                    origin.z + rightVec.z * u + forwardVec.z * v
            );
        }
    }

    public record PanelPlane(
            PanelId id,
            Vec3 center,
            Vec3 rightAxis,
            Vec3 upAxis,
            Vec3 normal,
            double halfWidth,
            double halfHeight
    ) {
        public Vec3 panelPoint(double px, double py, double liftAlongNormal) {
            return new Vec3(
                    center.x + rightAxis.x * px + upAxis.x * py + normal.x * liftAlongNormal,
                    center.y + rightAxis.y * px + upAxis.y * py + normal.y * liftAlongNormal,
                    center.z + rightAxis.z * px + upAxis.z * py + normal.z * liftAlongNormal
            );
        }
    }

    public record PanelHit(
            PanelId panelId,
            double px,
            double py,
            double distance,
            Vec3 worldHit
    ) {
    }

    public static ConsoleBasis computeBasis(BlockPos pos, Direction side) {
        Direction safeSide = (side != null && side.getAxis().isHorizontal()) ? side : Direction.NORTH;
        Vec3 origin = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        Vec3 sideVec = new Vec3(safeSide.getStepX(), 0.0, safeSide.getStepZ());
        Vec3 forwardVec = sideVec.scale(-1.0);
        Vec3 rightVec = forwardVec.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        return new ConsoleBasis(pos, safeSide, origin, sideVec, forwardVec, rightVec);
    }

    public static PanelPlane[] buildPanels(ConsoleBasis basis) {
        return new PanelPlane[]{
                centerPanel(basis),
                leftWingPanel(basis),
                rightWingPanel(basis),
                deskLeftPanel(basis),
                deskCenterPanel(basis),
                deskRightPanel(basis)
        };
    }

    public static PanelPlane centerPanel(ConsoleBasis basis) {
        return wingPanel(basis, PanelId.CENTER_HUB, 0.0, 0.36, HUB_CENTER_Y, 0.0, CENTER_HALF_W, CENTER_HALF_H);
    }

    public static PanelPlane leftWingPanel(ConsoleBasis basis) {
        return wingPanel(basis, PanelId.LEFT_WING, -1.23, 0.11, HUB_CENTER_Y - 0.02, Math.toRadians(WING_YAW_DEG));
    }

    public static PanelPlane rightWingPanel(ConsoleBasis basis) {
        return wingPanel(basis, PanelId.RIGHT_WING, 1.23, 0.11, HUB_CENTER_Y - 0.02, Math.toRadians(-WING_YAW_DEG));
    }

    public static Vec3 seatedEye(ConsoleBasis basis) {
        return basis.worldPoint(SEATED_EYE_U, SEATED_EYE_V, SEATED_EYE_Y);
    }

    public static Vec3 seatedLookTarget(ConsoleBasis basis) {
        double targetY = SEATED_EYE_Y - (0.36 - SEATED_EYE_V) * Math.tan(Math.toRadians(SEATED_PITCH_DEG));
        return basis.worldPoint(0.0, 0.36, targetY);
    }

    public static PanelPlane deskLeftPanel(ConsoleBasis basis) {
        return horizontalDeskWing(basis, PanelId.DESK_LEFT, DESK_LEFT_CENTER_U, DESK_LEFT_CENTER_V, DESK_WING_YAW_DEG, DESK_WING_HALF_W, DESK_WING_HALF_H);
    }

    public static PanelPlane deskCenterPanel(ConsoleBasis basis) {
        return horizontalDeskWing(basis, PanelId.DESK_CENTER, DESK_CENTER_CENTER_U, DESK_CENTER_CENTER_V, 0.0, DESK_CENTER_HALF_W, DESK_CENTER_HALF_H);
    }

    public static PanelPlane deskRightPanel(ConsoleBasis basis) {
        return horizontalDeskWing(basis, PanelId.DESK_RIGHT, DESK_RIGHT_CENTER_U, DESK_RIGHT_CENTER_V, -DESK_WING_YAW_DEG, DESK_WING_HALF_W, DESK_WING_HALF_H);
    }

    private static PanelPlane horizontalDeskWing(ConsoleBasis basis, PanelId id, double u, double v, double yawDeg, double halfW, double halfH) {
        Vec3 center = basis.worldPoint(u, v, DECK_Y);
        double yawRad = Math.toRadians(yawDeg);
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);
        Vec3 rWing = basis.rightVec.scale(cosY).add(basis.forwardVec.scale(sinY)).normalize();
        Vec3 fWing = basis.forwardVec.scale(cosY).subtract(basis.rightVec.scale(sinY)).normalize();
        return new PanelPlane(id, center, rWing, fWing, new Vec3(0.0, 1.0, 0.0), halfW, halfH);
    }

    public static double wingLocalToU(double centerU, double yawDeg, double lx, double ly) {
        double r = Math.toRadians(yawDeg);
        return centerU + lx * Math.cos(r) - ly * Math.sin(r);
    }

    public static double wingLocalToV(double centerV, double yawDeg, double lx, double ly) {
        double r = Math.toRadians(yawDeg);
        return centerV + lx * Math.sin(r) + ly * Math.cos(r);
    }

    /**
     * Returns world-space block (u, v) center for rear rocker module idx:
     * 0=MODE (Zone A), 1=BREAK (Zone B), 2=ERASE (Zone B),
     * 3=FILMS (Zone A), 4=CINEMA (Zone B), 5=SAT CAM (Zone A).
     */
    public static double[] rearSwitchWorldUV(int idx) {
        double z1y = (Z1_REAR_Y0 + Z1_REAR_Y1) * 0.5;
        double z2y = (Z2_REAR_Y0 + Z2_REAR_Y1) * 0.5;
        return switch (idx) {
            case 0 -> new double[]{
                    wingLocalToU(DESK_LEFT_CENTER_U, DESK_WING_YAW_DEG, (Z1_MODE_X0 + Z1_MODE_X1) * 0.5, z1y),
                    wingLocalToV(DESK_LEFT_CENTER_V, DESK_WING_YAW_DEG, (Z1_MODE_X0 + Z1_MODE_X1) * 0.5, z1y)
            };
            case 5 -> new double[]{
                    wingLocalToU(DESK_LEFT_CENTER_U, DESK_WING_YAW_DEG, (Z1_SATCAM_X0 + Z1_SATCAM_X1) * 0.5, z1y),
                    wingLocalToV(DESK_LEFT_CENTER_V, DESK_WING_YAW_DEG, (Z1_SATCAM_X0 + Z1_SATCAM_X1) * 0.5, z1y)
            };
            case 3 -> new double[]{
                    wingLocalToU(DESK_LEFT_CENTER_U, DESK_WING_YAW_DEG, (Z1_FILMS_X0 + Z1_FILMS_X1) * 0.5, z1y),
                    wingLocalToV(DESK_LEFT_CENTER_V, DESK_WING_YAW_DEG, (Z1_FILMS_X0 + Z1_FILMS_X1) * 0.5, z1y)
            };
            case 1 -> new double[]{DESK_CENTER_CENTER_U + (Z2_BREAK_X0 + Z2_BREAK_X1) * 0.5, DESK_CENTER_CENTER_V + z2y};
            case 2 -> new double[]{DESK_CENTER_CENTER_U + (Z2_ERASE_X0 + Z2_ERASE_X1) * 0.5, DESK_CENTER_CENTER_V + z2y};
            default -> new double[]{DESK_CENTER_CENTER_U + (Z2_CINEMA_X0 + Z2_CINEMA_X1) * 0.5, DESK_CENTER_CENTER_V + z2y};
        };
    }

    private static PanelPlane wingPanel(ConsoleBasis basis, PanelId id, double u, double v, double y, double yawRad) {
        return wingPanel(basis, id, u, v, y, yawRad, WING_HALF_W, WING_HALF_H);
    }

    private static PanelPlane wingPanel(
            ConsoleBasis basis,
            PanelId id,
            double u,
            double v,
            double y,
            double yawRad,
            double halfW,
            double halfH
    ) {
        Vec3 center = basis.worldPoint(u, v, y);
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);
        Vec3 rWing = basis.rightVec.scale(cosY).add(basis.forwardVec.scale(sinY)).normalize();
        Vec3 fWing = basis.forwardVec.scale(cosY).subtract(basis.rightVec.scale(sinY)).normalize();

        double tiltRad = Math.toRadians(HUB_TILT_DEG);
        double cosT = Math.cos(tiltRad);
        double sinT = Math.sin(tiltRad);
        Vec3 upAxis = new Vec3(0.0, cosT, 0.0).add(fWing.scale(sinT)).normalize();
        Vec3 normal = rWing.cross(upAxis).normalize();
        return new PanelPlane(id, center, rWing, upAxis, normal, halfW, halfH);
    }

    /**
     * Raycasts a world-space cursor ray against all 4 interactive console panels and returns the closest hit.
     */
    public static PanelHit raycast(Vec3 rayOrigin, Vec3 rayDir, ConsoleBasis basis) {
        if (rayOrigin == null || rayDir == null || basis == null) {
            return null;
        }
        Vec3 dir = rayDir.lengthSqr() > 1.0e-12 ? rayDir.normalize() : null;
        if (dir == null) {
            return null;
        }

        PanelHit closest = null;
        for (PanelPlane plane : buildPanels(basis)) {
            double denom = dir.dot(plane.normal);
            if (denom >= -1.0e-5) {
                continue;
            }
            boolean isDesk = plane.id == PanelId.DESK_LEFT
                    || plane.id == PanelId.DESK_CENTER
                    || plane.id == PanelId.DESK_RIGHT;
            Vec3 planeCenter = isDesk
                    ? plane.center.add(plane.normal.scale(DESK_RAYCAST_LIFT))
                    : plane.center;
            double t = planeCenter.subtract(rayOrigin).dot(plane.normal) / denom;
            if (t <= 0.05 || t >= 6.0) {
                continue;
            }
            Vec3 hit = rayOrigin.add(dir.scale(t));
            Vec3 rel = hit.subtract(planeCenter);
            double px = rel.dot(plane.rightAxis);
            double py = rel.dot(plane.upAxis);
            double edgePad = isDesk ? 0.032 : 1.0e-4;
            if (Math.abs(px) <= plane.halfWidth + edgePad && Math.abs(py) <= plane.halfHeight + edgePad) {
                if (closest == null || t < closest.distance) {
                    closest = new PanelHit(
                            plane.id,
                            Mth.clamp(px, -plane.halfWidth, plane.halfWidth),
                            Mth.clamp(py, -plane.halfHeight, plane.halfHeight),
                            t,
                            hit
                    );
                }
            }
        }
        return closest;
    }

    public static ResourceLocation skillArtTexture(String skillId) {
        String safe = (skillId == null || skillId.isBlank()) ? "the_shooting_star" : skillId;
        return ResourceLocation.fromNamespaceAndPath(TSS_NAMESPACE, "textures/gui/sprites/skill/stellar_remote/" + safe + ".png");
    }
}

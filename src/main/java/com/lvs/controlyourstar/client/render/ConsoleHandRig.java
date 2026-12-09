package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Standalone, zero-dependency first-person dual-hand interaction rig for the Orbital Command Console.
 * Anchors both shoulders cleanly off-screen beneath the live camera's bottom-left and bottom-right
 * viewport corners (so arm roots never float inside the frame), tracks the player's 3D cursor smoothly
 * across the entire curved desk and holographic controls with critically-damped springs, plays crisp
 * tactile click gestures (tap, lever flip, dial twist, launch slam, dock handling, plasma charge),
 * and solves natural 2-bone elbow IK for both left and right arms.
 */
public final class ConsoleHandRig {

    public enum GestureKind {
        NONE(0L),
        TAP(200L),
        FLIP_LEVER(280L),
        DIAL_TURN(360L),
        SLAM_LAUNCH(390L),
        DOCK_HANDLE(450L),
        PLASMA_CHARGE(380L);

        public final long durationMs;

        GestureKind(long durationMs) {
            this.durationMs = durationMs;
        }
    }

    public record HandPose(
            Vec3 rightShoulder,
            Vec3 rightElbow,
            Vec3 rightHand,
            Vec3 leftShoulder,
            Vec3 leftElbow,
            Vec3 leftHand,
            float visibility
    ) {
    }

    private enum Phase {
        IDLE,
        ENTER,
        ACTIVE,
        EXIT
    }

    private static final double ENTER_MS = 520.0;
    private static final double EXIT_MS = 420.0;
    private static final double UPPER_ARM_LEN = 0.42;
    private static final double FOREARM_LEN = 0.43;
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);

    // Rest poses on sculpted left/right front desk bolsters in console local (u, v, y)
    private static final Vec3 RIGHT_REST = new Vec3(0.44, -0.45, ConsoleHubLayout.DECK_Y + 0.056);
    private static final Vec3 LEFT_REST = new Vec3(-0.44, -0.45, ConsoleHubLayout.DECK_Y + 0.056);
    private static final Vec3 RIGHT_HIDDEN = new Vec3(0.56, -0.92, ConsoleHubLayout.DECK_Y - 0.16);
    private static final Vec3 LEFT_HIDDEN = new Vec3(-0.56, -0.92, ConsoleHubLayout.DECK_Y - 0.16);
    private static final Vec3 RIGHT_SCREEN_TUCK = new Vec3(0.52, -0.64, ConsoleHubLayout.DECK_Y - 0.05);
    private static final Vec3 LEFT_SCREEN_TUCK = new Vec3(-0.52, -0.64, ConsoleHubLayout.DECK_Y - 0.05);

    private static final class Spring3 {
        double x, y, z;
        double vx, vy, vz;

        void snap(Vec3 p) {
            this.x = p.x;
            this.y = p.y;
            this.z = p.z;
            this.vx = this.vy = this.vz = 0.0;
        }

        /** Analytical critically-damped spring integration (unconditionally stable at any dt). */
        void step(Vec3 target, double omega, double dt) {
            double e = Math.exp(-omega * dt);
            double dx = x - target.x;
            double dy = y - target.y;
            double dz = z - target.z;
            double tx = (vx + omega * dx) * dt;
            double ty = (vy + omega * dy) * dt;
            double tz = (vz + omega * dz) * dt;
            vx = (vx - omega * tx) * e;
            vy = (vy - omega * ty) * e;
            vz = (vz - omega * tz) * e;
            x = target.x + (dx + tx) * e;
            y = target.y + (dy + ty) * e;
            z = target.z + (dz + tz) * e;
        }

        Vec3 vec() {
            return new Vec3(x, y, z);
        }
    }

    private static final Spring3 rightSpring = new Spring3();
    private static final Spring3 leftSpring = new Spring3();

    private static volatile BlockPos activePos = null;
    private static volatile Phase phase = Phase.IDLE;
    private static long phaseStartMs = 0L;
    private static long lastStepNs = 0L;

    // Live hover & POV context fed by OrbitalConsoleScreen
    private static boolean hoverValid = false;
    private static double hoverU = 0.0;
    private static double hoverV = 0.0;
    private static double hoverY = ConsoleHubLayout.DECK_Y + 0.05;
    private static boolean hoverIsPhysical = false;
    private static boolean hoverUseLeft = false;
    private static float screenZoomWeight = 0.0f;

    // Active tactile gestures (independent per hand)
    private static GestureKind rightGesture = GestureKind.NONE;
    private static long rightGestureStartMs = 0L;
    private static Vec3 rightGestureTarget = RIGHT_REST;

    private static GestureKind leftGesture = GestureKind.NONE;
    private static long leftGestureStartMs = 0L;
    private static Vec3 leftGestureTarget = LEFT_REST;

    // Smoothed camera reach lean feedback (u, v)
    private static double reachLeanU = 0.0;
    private static double reachLeanV = 0.0;

    private ConsoleHandRig() {
    }

    public static void beginEnter(BlockPos pos) {
        if (pos == null) {
            return;
        }
        activePos = pos.immutable();
        phase = Phase.ENTER;
        phaseStartMs = System.currentTimeMillis();
        lastStepNs = System.nanoTime();
        hoverValid = false;
        screenZoomWeight = 0.0f;
        rightGesture = GestureKind.NONE;
        leftGesture = GestureKind.NONE;
        rightSpring.snap(RIGHT_HIDDEN);
        leftSpring.snap(LEFT_HIDDEN);
        reachLeanU = 0.0;
        reachLeanV = 0.0;
    }

    public static void beginExit(BlockPos pos) {
        if (pos == null || activePos == null || !activePos.equals(pos)) {
            return;
        }
        phase = Phase.EXIT;
        phaseStartMs = System.currentTimeMillis();
        hoverValid = false;
        rightGesture = GestureKind.NONE;
        leftGesture = GestureKind.NONE;
    }

    public static void cancel() {
        phase = Phase.IDLE;
        activePos = null;
        hoverValid = false;
        rightGesture = GestureKind.NONE;
        leftGesture = GestureKind.NONE;
        reachLeanU = 0.0;
        reachLeanV = 0.0;
    }

    public static boolean isActiveFor(BlockPos pos) {
        if (pos == null || activePos == null || phase == Phase.IDLE) {
            return false;
        }
        if (!activePos.equals(pos)) {
            return false;
        }
        if (phase == Phase.EXIT && (System.currentTimeMillis() - phaseStartMs) > (long) (EXIT_MS + 60.0)) {
            cancel();
            return false;
        }
        return true;
    }

    public static void observeContext(
            BlockPos pos,
            boolean hasHover,
            double u,
            double v,
            double y,
            boolean isPhysical,
            boolean useLeftHand,
            float screenWeight,
            float parallaxX
    ) {
        if (pos == null) {
            return;
        }
        if (activePos == null || !activePos.equals(pos) || phase == Phase.IDLE) {
            beginEnter(pos);
        }
        hoverValid = hasHover;
        hoverU = u;
        hoverV = v;
        hoverY = y;
        hoverIsPhysical = isPhysical;
        hoverUseLeft = useLeftHand;
        screenZoomWeight = Mth.clamp(screenWeight, 0.0f, 1.0f);
    }

    public static void triggerGesture(
            BlockPos pos,
            GestureKind kind,
            double u,
            double v,
            double y,
            boolean useLeftHand
    ) {
        if (pos == null || kind == null || kind == GestureKind.NONE) {
            return;
        }
        if (activePos == null || !activePos.equals(pos)) {
            return;
        }
        Vec3 pt = new Vec3(u, v, y);
        long now = System.currentTimeMillis();
        if (useLeftHand) {
            leftGesture = kind;
            leftGestureStartMs = now;
            leftGestureTarget = pt;
        } else {
            rightGesture = kind;
            rightGestureStartMs = now;
            rightGestureTarget = pt;
        }
    }

    public static double getCameraReachLeanU() {
        return reachLeanU;
    }

    public static double getCameraReachLeanV() {
        return reachLeanV;
    }

    private static double smoother(double x) {
        double t = Mth.clamp(x, 0.0, 1.0);
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    /**
     * Advances spring physics in real time and returns world-space (relative to {@code refOrigin})
     * articulated dual-arm joint coordinates anchored cleanly beneath the live camera viewport.
     */
    public static HandPose stepAndComputePose(
            BlockPos pos,
            ConsoleBasis basis,
            Vec3 refOrigin,
            Vec3 camEye,
            Vec3 camLook,
            float camFovDeg,
            float camAspect
    ) {
        if (!isActiveFor(pos) || basis == null) {
            return null;
        }
        long nowMs = System.currentTimeMillis();
        long nowNs = System.nanoTime();
        double dt = lastStepNs == 0L ? 0.016 : Mth.clamp((nowNs - lastStepNs) / 1.0e9, 0.001, 0.05);
        lastStepNs = nowNs;
        double timeSec = nowMs * 0.001;

        float vis = 1.0f;
        Vec3 rGoal;
        Vec3 lGoal;
        double rOmega = 16.0;
        double lOmega = 16.0;

        if (phase == Phase.ENTER) {
            double raw = (nowMs - phaseStartMs) / ENTER_MS;
            if (raw >= 1.0) {
                phase = Phase.ACTIVE;
            }
            double er = smoother(Mth.clamp(raw / 0.92, 0.0, 1.0));
            double el = smoother(Mth.clamp((raw - 0.08) / 0.92, 0.0, 1.0));
            double arcR = Math.sin(er * Math.PI) * 0.085;
            double arcL = Math.sin(el * Math.PI) * 0.075;
            rGoal = RIGHT_HIDDEN.lerp(RIGHT_REST, er).add(0.0, 0.0, arcR);
            lGoal = LEFT_HIDDEN.lerp(LEFT_REST, el).add(0.0, 0.0, arcL);
            rOmega = 18.5;
            lOmega = 18.5;
            vis = (float) smoother(Mth.clamp(raw * 2.2, 0.0, 1.0));
        } else if (phase == Phase.EXIT) {
            double raw = (nowMs - phaseStartMs) / EXIT_MS;
            if (raw >= 1.0) {
                cancel();
                return null;
            }
            double e = smoother(raw);
            double arc = Math.sin(e * Math.PI) * 0.035;
            rGoal = RIGHT_REST.lerp(RIGHT_HIDDEN, e).add(0.0, 0.0, arc);
            lGoal = LEFT_REST.lerp(LEFT_HIDDEN, e).add(0.0, 0.0, arc);
            rOmega = 19.0;
            lOmega = 19.0;
            vis = (float) (1.0 - smoother(Mth.clamp((raw - 0.45) / 0.55, 0.0, 1.0)));
        } else {
            double breathR = Math.sin(timeSec * 1.95) * 0.0042;
            double breathL = Math.sin(timeSec * 1.95 + 0.7) * 0.0042;

            Vec3 rBaseRest = RIGHT_REST.lerp(RIGHT_SCREEN_TUCK, screenZoomWeight).add(0.0, 0.0, breathR);
            Vec3 lBaseRest = LEFT_REST.lerp(LEFT_SCREEN_TUCK, screenZoomWeight).add(0.0, 0.0, breathL);

            rGoal = rBaseRest;
            lGoal = lBaseRest;

            if (hoverValid && screenZoomWeight < 0.78f) {
                double hoverBlend = 1.0 - screenZoomWeight;
                if (hoverIsPhysical) {
                    // Hover poised directly above the physical hardware switch/dial/vault/desk surface
                    Vec3 poised = new Vec3(hoverU, hoverV, hoverY + 0.058 + breathR * 0.6);
                    if (hoverUseLeft) {
                        lGoal = lBaseRest.lerp(poised, hoverBlend);
                        rGoal = rBaseRest.add(-0.025, 0.028, 0.0);
                    } else {
                        rGoal = rBaseRest.lerp(poised, hoverBlend);
                        lGoal = lBaseRest.add(0.025, 0.028, 0.0);
                    }
                } else {
                    // Interacting with 3D holographic panels: graceful low pointer hand that never blocks text
                    double clampU = Mth.clamp(hoverU * 0.72, -0.88, 0.88);
                    double lowV = -0.34;
                    double lowY = ConsoleHubLayout.DECK_Y + 0.095 + breathR;
                    Vec3 readyPt = new Vec3(clampU, lowV, lowY);
                    if (hoverUseLeft) {
                        lGoal = lBaseRest.lerp(readyPt, 0.78 * hoverBlend);
                    } else {
                        rGoal = rBaseRest.lerp(readyPt, 0.78 * hoverBlend);
                    }
                }
            }

            // Active tactile click/press/flip/dial/slam gestures take top priority
            Vec3 rGest = evalGesture(rightGesture, rightGestureStartMs, rightGestureTarget, nowMs, false);
            if (rGest != null) {
                rGoal = rGest;
                rOmega = 26.0;
            } else {
                rightGesture = GestureKind.NONE;
            }

            Vec3 lGest = evalGesture(leftGesture, leftGestureStartMs, leftGestureTarget, nowMs, true);
            if (lGest != null) {
                lGoal = lGest;
                lOmega = 26.0;
            } else {
                leftGesture = GestureKind.NONE;
            }

            // Gracefully fade hands out when zoomed all the way into POV: SCREEN
            vis = 1.0f - screenZoomWeight * 0.90f;
        }

        rightSpring.step(rGoal, rOmega, dt);
        leftSpring.step(lGoal, lOmega, dt);

        Vec3 rLocal = rightSpring.vec();
        Vec3 lLocal = leftSpring.vec();

        // Update gentle natural camera reach lean toward active reaching hand
        double targetLeanU = 0.0;
        double targetLeanV = 0.0;
        if (phase == Phase.ACTIVE && screenZoomWeight < 0.5f) {
            double rReach = Math.max(0.0, rLocal.y - (-0.42));
            double lReach = Math.max(0.0, lLocal.y - (-0.42));
            if (rReach > lReach && rReach > 0.02) {
                targetLeanU = Mth.clamp((rLocal.x - 0.15) * 0.030, -0.026, 0.026);
                targetLeanV = Mth.clamp(rReach * 0.032, 0.0, 0.024);
            } else if (lReach > 0.02) {
                targetLeanU = Mth.clamp((lLocal.x + 0.15) * 0.030, -0.026, 0.026);
                targetLeanV = Mth.clamp(lReach * 0.032, 0.0, 0.024);
            }
        }
        double leanAlpha = 1.0 - Math.exp(-dt * 4.2);
        reachLeanU += (targetLeanU - reachLeanU) * leanAlpha;
        reachLeanV += (targetLeanV - reachLeanV) * leanAlpha;

        // World coordinates of hands
        Vec3 rHandWorld = basis.worldPoint(rLocal.x, rLocal.y, rLocal.z);
        Vec3 lHandWorld = basis.worldPoint(lLocal.x, lLocal.y, lLocal.z);

        // Live camera orthonormal frame so shoulders stay strictly off-screen below bottom-left/bottom-right corners
        Vec3 eye = camEye != null ? camEye : ConsoleHubLayout.seatedEye(basis);
        Vec3 look = camLook != null ? camLook : ConsoleHubLayout.seatedLookTarget(basis);
        Vec3 camFwd = look.subtract(eye);
        if (camFwd.lengthSqr() < 1.0e-6) {
            camFwd = basis.forwardVec();
        } else {
            camFwd = camFwd.normalize();
        }
        Vec3 camRight = camFwd.cross(WORLD_UP);
        if (camRight.lengthSqr() < 1.0e-6) {
            camRight = basis.rightVec();
        } else {
            camRight = camRight.normalize();
        }
        Vec3 camUp = camRight.cross(camFwd).normalize();

        double fovRad = Math.toRadians(Mth.clamp(camFovDeg > 10.0f ? camFovDeg : 56.0f, 32.0f, 100.0f));
        double aspect = Mth.clamp(camAspect > 0.5f ? camAspect : 1.777f, 1.0f, 2.6f);
        double tanHalfV = Math.tan(fovRad * 0.5);
        double tanHalfH = tanHalfV * aspect;

        Vec3 rShoulderWorld = computeViewportShoulder(eye, camFwd, camRight, camUp, tanHalfH, tanHalfV, rHandWorld, true);
        Vec3 lShoulderWorld = computeViewportShoulder(eye, camFwd, camRight, camUp, tanHalfH, tanHalfV, lHandWorld, false);

        Vec3 rShoulder = rShoulderWorld.subtract(refOrigin);
        Vec3 lShoulder = lShoulderWorld.subtract(refOrigin);
        Vec3 rHand = rHandWorld.subtract(refOrigin);
        Vec3 lHand = lHandWorld.subtract(refOrigin);

        Vec3 rElbow = solveElbow(rShoulder, rHand, true, camRight, camUp);
        Vec3 lElbow = solveElbow(lShoulder, lHand, false, camRight, camUp);

        return new HandPose(rShoulder, rElbow, rHand, lShoulder, lElbow, lHand, vis);
    }

    /**
     * Computes a natural off-screen shoulder anchor beneath the camera's bottom-left or bottom-right
     * frustum corner at natural arm reach behind {@code handWorld}, guaranteeing the shoulder root
     * never floats visibly in front of the lens while keeping forearm & upper-arm proportions crisp.
     */
    static Vec3 computeViewportShoulder(
            Vec3 eye,
            Vec3 camFwd,
            Vec3 camRight,
            Vec3 camUp,
            double tanHalfH,
            double tanHalfV,
            Vec3 handWorld,
            boolean isRight
    ) {
        double sideSign = isRight ? 1.0 : -1.0;
        Vec3 rel = handWorld.subtract(eye);
        double handDepth = Math.max(0.72, rel.dot(camFwd));
        double handNdcX = rel.dot(camRight) / Math.max(0.15, handDepth * tanHalfH);

        // Anchor strictly below bottom viewport edge (ndcY = -1.15) tracking the hand horizontally so
        // shoulder-to-hand distance stays near crisp square-pixel Minecraft arm reach (~0.52..0.86m).
        double ndcX = Mth.clamp(sideSign * 0.32 + handNdcX * 0.68, isRight ? 0.14 : -1.18, isRight ? 1.18 : -0.14);
        double ndcY = -1.15;
        double shDepth = Math.max(0.32, handDepth - 0.28);

        Vec3 ray = camFwd
                .add(camRight.scale(ndcX * tanHalfH))
                .add(camUp.scale(ndcY * tanHalfV));
        return eye.add(ray.scale(shDepth));
    }

    private static Vec3 evalGesture(GestureKind kind, long startMs, Vec3 target, long nowMs, boolean isLeft) {
        if (kind == null || kind == GestureKind.NONE || kind.durationMs <= 0L) {
            return null;
        }
        double t = (nowMs - startMs) / (double) kind.durationMs;
        if (t < 0.0 || t >= 1.0) {
            return null;
        }
        return switch (kind) {
            case TAP -> {
                double dip = t < 0.40
                        ? smoother(t / 0.40)
                        : (t < 0.60 ? 1.0 : 1.0 - smoother((t - 0.60) / 0.40));
                double lift = Mth.lerp(dip, 0.058, 0.004);
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            case FLIP_LEVER -> {
                double arc = Math.sin(t * Math.PI);
                double sweep = (t - 0.5) * 0.088;
                double lift = 0.016 + (1.0 - arc) * 0.044;
                yield new Vec3(target.x, target.y + sweep, target.z + lift);
            }
            case DIAL_TURN -> {
                double ang = smoother(t) * Math.PI * 0.90;
                double rad = 0.034;
                double lift = t < 0.20 ? Mth.lerp(t / 0.20, 0.068, 0.016)
                        : (t > 0.80 ? Mth.lerp((t - 0.80) / 0.20, 0.016, 0.068) : 0.016);
                yield new Vec3(target.x + Math.cos(ang) * rad, target.y + Math.sin(ang) * rad, target.z + lift);
            }
            case SLAM_LAUNCH -> {
                double lift;
                if (t < 0.25) {
                    double k = smoother(t / 0.25);
                    lift = Mth.lerp(k, 0.058, 0.155);
                } else if (t < 0.46) {
                    double k = (t - 0.25) / 0.21;
                    lift = Mth.lerp(k * k, 0.155, 0.002);
                } else if (t < 0.72) {
                    lift = 0.002;
                } else {
                    double k = smoother((t - 0.72) / 0.28);
                    lift = Mth.lerp(k, 0.002, 0.068);
                }
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            case DOCK_HANDLE -> {
                double arc = Math.sin(t * Math.PI);
                double lift = 0.024 + Math.sin(t * Math.PI * 2.0) * 0.024 + (1.0 - arc) * 0.052;
                double slipU = (isLeft ? -0.022 : 0.022) * (1.0 - arc);
                yield new Vec3(target.x + slipU, target.y - 0.032 * (1.0 - arc), target.z + lift);
            }
            case PLASMA_CHARGE -> {
                double dip = Math.sin(t * Math.PI);
                double lift = 0.090 - dip * 0.048;
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            default -> null;
        };
    }

    /**
     * Analytical 2-bone inverse kinematics solving for a natural outward-and-downward bent elbow.
     */
    static Vec3 solveElbow(Vec3 shoulder, Vec3 hand, boolean isRight, Vec3 camRight, Vec3 camUp) {
        Vec3 diff = hand.subtract(shoulder);
        double dist = diff.length();
        if (dist < 1.0e-4) {
            return shoulder.add(0.0, -0.15, 0.0);
        }
        Vec3 dir = diff.scale(1.0 / dist);

        double l1 = UPPER_ARM_LEN;
        double l2 = FOREARM_LEN;
        double maxReach = l1 + l2;
        if (dist > maxReach * 0.95) {
            double scale = dist / (maxReach * 0.95);
            l1 *= scale;
            l2 *= scale;
        }
        double clampedDist = Mth.clamp(dist, Math.abs(l1 - l2) + 0.02, l1 + l2 - 0.01);

        double along = (l1 * l1 + clampedDist * clampedDist - l2 * l2) / (2.0 * clampedDist);
        double bend = Math.sqrt(Math.max(0.0, l1 * l1 - along * along));

        // Pole vector: outward away from torso and slightly downward so elbow stays relaxed & ergonomic
        Vec3 pole = camRight.scale(isRight ? 0.72 : -0.72).add(camUp.scale(-0.68));
        Vec3 perp = pole.subtract(dir.scale(pole.dot(dir)));
        if (perp.lengthSqr() < 1.0e-5) {
            perp = camRight.scale(isRight ? 1.0 : -1.0);
        } else {
            perp = perp.normalize();
        }
        return shoulder.add(dir.scale(along)).add(perp.scale(bend));
    }
}

package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Standalone, zero-dependency first-person dual-hand interaction rig for the Orbital Command Console.
 * Orients sleek, uniform-scale vanilla Minecraft player arms smoothly downward from the operator's
 * real camera-space shoulders onto the exact 3D desk controls and cursor position, with critically-damped
 * springs, enter/exit glide synchronization, and tactile click gestures (tap, lever flip, dial turn,
 * launch slam, dock handling, plasma charge).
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

    /** Uniform Minecraft ModelPart scale for crisp, slender first-person arms (~13.5cm wide, 40.5cm forearm). */
    public static final float ARM_SCALE = 0.54f;
    /** Exact world length of a 12-pixel vanilla arm at ARM_SCALE (12/16 * 0.54 = 0.405m). */
    public static final double ARM_LENGTH = (12.0 / 16.0) * ARM_SCALE;

    private static final double ENTER_MS = 520.0;
    private static final double EXIT_MS = 420.0;
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);

    // Rest poses tucked politely at front-left / front-right bolsters so no switches are obstructed
    private static final Vec3 RIGHT_REST = new Vec3(0.58, -0.52, ConsoleHubLayout.DECK_Y + 0.055);
    private static final Vec3 LEFT_REST = new Vec3(-0.58, -0.52, ConsoleHubLayout.DECK_Y + 0.055);
    private static final Vec3 RIGHT_HIDDEN = new Vec3(0.72, -1.02, ConsoleHubLayout.DECK_Y - 0.14);
    private static final Vec3 LEFT_HIDDEN = new Vec3(-0.72, -1.02, ConsoleHubLayout.DECK_Y - 0.14);
    private static final Vec3 RIGHT_SCREEN_TUCK = new Vec3(0.66, -0.74, ConsoleHubLayout.DECK_Y - 0.06);
    private static final Vec3 LEFT_SCREEN_TUCK = new Vec3(-0.66, -0.74, ConsoleHubLayout.DECK_Y - 0.06);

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
    private static volatile boolean enterWalkUpMode = false;
    private static volatile float syncedEnterRaw = -1.0f;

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

    // Exit-phase starting positions in console-local (u, v, y) captured when exiting the table
    private static Vec3 exitStartRightLocal = RIGHT_REST;
    private static Vec3 exitStartLeftLocal = LEFT_REST;

    // Smoothed camera reach lean feedback (u, v)
    private static double reachLeanU = 0.0;
    private static double reachLeanV = 0.0;

    private ConsoleHandRig() {
    }

    public static void beginEnter(BlockPos pos) {
        beginEnter(pos, false);
    }

    public static void beginEnter(BlockPos pos, boolean walkUpApproach) {
        if (pos == null) {
            return;
        }
        activePos = pos.immutable();
        phase = Phase.ENTER;
        phaseStartMs = System.currentTimeMillis();
        lastStepNs = System.nanoTime();
        enterWalkUpMode = walkUpApproach;
        syncedEnterRaw = 0.0f;
        hoverValid = false;
        screenZoomWeight = 0.0f;
        rightGesture = GestureKind.NONE;
        leftGesture = GestureKind.NONE;
        rightSpring.snap(RIGHT_HIDDEN);
        leftSpring.snap(LEFT_HIDDEN);
        reachLeanU = 0.0;
        reachLeanV = 0.0;
    }

    public static void syncEnterProgress(BlockPos pos, float introRaw, boolean walkUpApproach) {
        if (pos == null || activePos == null || !activePos.equals(pos)) {
            return;
        }
        enterWalkUpMode = walkUpApproach;
        syncedEnterRaw = Mth.clamp(introRaw, 0.0f, 1.0f);
    }

    /**
     * Maps normalized camera approach progress {@code introRaw} [0..1] to hand-raise progress [0..1].
     * During a distant walk-up approach, hands stay hidden off-screen until the player arrives at
     * the console mat ({@code introRaw >= 0.62}), preventing stretched mid-air arms from far away.
     */
    public static float computeEnterHandProgress(float introRaw, boolean walkUpApproach) {
        float clamped = Mth.clamp(introRaw, 0.0f, 1.0f);
        if (!walkUpApproach) {
            return clamped;
        }
        if (clamped < 0.62f) {
            return 0.0f;
        }
        return Mth.clamp((clamped - 0.62f) / 0.38f, 0.0f, 1.0f);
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
        exitStartRightLocal = rightSpring.vec();
        exitStartLeftLocal = leftSpring.vec();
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
     * sleek first-person arm poses oriented cleanly down from the player's real camera shoulders.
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
        double rOmega = 16.5;
        double lOmega = 16.5;

        if (phase == Phase.ENTER) {
            double rawCam = syncedEnterRaw >= 0.0f
                    ? syncedEnterRaw
                    : ((nowMs - phaseStartMs) / ENTER_MS);
            float handProg = computeEnterHandProgress((float) rawCam, enterWalkUpMode);
            if (rawCam >= 1.0) {
                phase = Phase.ACTIVE;
                syncedEnterRaw = -1.0f;
            }
            if (handProg <= 0.001f) {
                // Player is still walking up to the console mat: keep hands completely off-screen
                rightSpring.snap(RIGHT_HIDDEN);
                leftSpring.snap(LEFT_HIDDEN);
                return null;
            }
            double er = smoother(Mth.clamp(handProg / 0.92, 0.0, 1.0));
            double el = smoother(Mth.clamp((handProg - 0.08) / 0.92, 0.0, 1.0));
            double arcR = Math.sin(er * Math.PI) * 0.085;
            double arcL = Math.sin(el * Math.PI) * 0.075;
            rGoal = RIGHT_HIDDEN.lerp(RIGHT_REST, er).add(0.0, 0.0, arcR);
            lGoal = LEFT_HIDDEN.lerp(LEFT_REST, el).add(0.0, 0.0, arcL);
            rOmega = 18.5;
            lOmega = 18.5;
            vis = (float) smoother(Mth.clamp(handProg * 2.1, 0.0, 1.0));
        } else if (phase == Phase.EXIT) {
            double raw = (nowMs - phaseStartMs) / EXIT_MS;
            if (raw >= 1.0) {
                cancel();
                return null;
            }
            // During exit glide, hands retract visibly off the desk in camera space (handled below)
            rGoal = exitStartRightLocal;
            lGoal = exitStartLeftLocal;
            rOmega = 18.0;
            lOmega = 18.0;
            vis = (float) (1.0 - smoother(Mth.clamp((raw - 0.65) / 0.35, 0.0, 1.0)));
        } else {
            double breathR = Math.sin(timeSec * 1.95) * 0.0038;
            double breathL = Math.sin(timeSec * 1.95 + 0.7) * 0.0038;

            Vec3 rBaseRest = RIGHT_REST.lerp(RIGHT_SCREEN_TUCK, screenZoomWeight).add(0.0, 0.0, breathR);
            Vec3 lBaseRest = LEFT_REST.lerp(LEFT_SCREEN_TUCK, screenZoomWeight).add(0.0, 0.0, breathL);

            rGoal = rBaseRest;
            lGoal = lBaseRest;

            if (hoverValid && screenZoomWeight < 0.78f) {
                double hoverBlend = 1.0 - screenZoomWeight;
                if (hoverIsPhysical) {
                    // Hover poised cleanly just above the physical hardware switch/dial/vault/desk
                    Vec3 poised = new Vec3(hoverU, hoverV, hoverY + 0.048 + breathR * 0.6);
                    if (hoverUseLeft) {
                        lGoal = lBaseRest.lerp(poised, hoverBlend);
                    } else {
                        rGoal = rBaseRest.lerp(poised, hoverBlend);
                    }
                } else {
                    // Interacting with 3D holographic panels: low ready hand posture that never blocks HUD text
                    double clampU = Mth.clamp(hoverU * 0.72, -0.88, 0.88);
                    double lowV = -0.36;
                    double lowY = ConsoleHubLayout.DECK_Y + 0.085 + breathR;
                    Vec3 readyPt = new Vec3(clampU, lowV, lowY);
                    if (hoverUseLeft) {
                        lGoal = lBaseRest.lerp(readyPt, 0.75 * hoverBlend);
                    } else {
                        rGoal = rBaseRest.lerp(readyPt, 0.75 * hoverBlend);
                    }
                }
            }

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

            vis = 1.0f - screenZoomWeight * 0.90f;
        }

        rightSpring.step(rGoal, rOmega, dt);
        leftSpring.step(lGoal, lOmega, dt);

        Vec3 rLocal = rightSpring.vec();
        Vec3 lLocal = leftSpring.vec();

        // Subtle natural camera reach lean toward active reaching hand
        double targetLeanU = 0.0;
        double targetLeanV = 0.0;
        if (phase == Phase.ACTIVE && screenZoomWeight < 0.5f) {
            double rReach = Math.max(0.0, rLocal.y - (-0.46));
            double lReach = Math.max(0.0, lLocal.y - (-0.46));
            if (rReach > lReach && rReach > 0.02) {
                targetLeanU = Mth.clamp((rLocal.x - 0.15) * 0.026, -0.024, 0.024);
                targetLeanV = Mth.clamp(rReach * 0.028, 0.0, 0.022);
            } else if (lReach > 0.02) {
                targetLeanU = Mth.clamp((lLocal.x + 0.15) * 0.026, -0.024, 0.024);
                targetLeanV = Mth.clamp(lReach * 0.028, 0.0, 0.022);
            }
        }
        double leanAlpha = 1.0 - Math.exp(-dt * 4.2);
        reachLeanU += (targetLeanU - reachLeanU) * leanAlpha;
        reachLeanV += (targetLeanV - reachLeanV) * leanAlpha;

        Vec3 rHandWorld = basis.worldPoint(rLocal.x, rLocal.y, rLocal.z);
        Vec3 lHandWorld = basis.worldPoint(lLocal.x, lLocal.y, lLocal.z);

        // Anchor sleeve cleanly to the player's REAL off-screen camera shoulder (bottom-left / bottom-right frustum corners)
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
        Vec3 camUp = camRight.cross(camFwd);
        if (camUp.lengthSqr() < 1.0e-6) {
            camUp = WORLD_UP;
        } else {
            camUp = camUp.normalize();
        }

        if (phase == Phase.EXIT) {
            double raw = Mth.clamp((nowMs - phaseStartMs) / EXIT_MS, 0.0, 1.0);
            double e = smoother(raw);
            Vec3 rStartW = basis.worldPoint(exitStartRightLocal.x, exitStartRightLocal.y, exitStartRightLocal.z);
            Vec3 lStartW = basis.worldPoint(exitStartLeftLocal.x, exitStartLeftLocal.y, exitStartLeftLocal.z);
            Vec3 rMidW = eye.add(camRight.scale(0.30)).add(camUp.scale(-0.32)).add(camFwd.scale(0.62));
            Vec3 lMidW = eye.add(camRight.scale(-0.30)).add(camUp.scale(-0.32)).add(camFwd.scale(0.62));
            Vec3 rEndW = eye.add(camRight.scale(0.36)).add(camUp.scale(-0.68)).add(camFwd.scale(0.28));
            Vec3 lEndW = eye.add(camRight.scale(-0.36)).add(camUp.scale(-0.68)).add(camFwd.scale(0.28));
            double oneMinus = 1.0 - e;
            rHandWorld = rStartW.scale(oneMinus * oneMinus)
                    .add(rMidW.scale(2.0 * oneMinus * e))
                    .add(rEndW.scale(e * e));
            lHandWorld = lStartW.scale(oneMinus * oneMinus)
                    .add(lMidW.scale(2.0 * oneMinus * e))
                    .add(lEndW.scale(e * e));
        }

        Vec3 rShoulderWorld = computeCameraShoulder(eye, camFwd, camRight, camUp, true);
        Vec3 lShoulderWorld = computeCameraShoulder(eye, camFwd, camRight, camUp, false);
        Vec3 rForearmStartWorld = computeForearmStart(rShoulderWorld, rHandWorld, camFwd);
        Vec3 lForearmStartWorld = computeForearmStart(lShoulderWorld, lHandWorld, camFwd);

        Vec3 rShoulder = rShoulderWorld.subtract(refOrigin);
        Vec3 lShoulder = lShoulderWorld.subtract(refOrigin);
        Vec3 rElbow = rForearmStartWorld.subtract(refOrigin);
        Vec3 lElbow = lForearmStartWorld.subtract(refOrigin);
        Vec3 rHand = rHandWorld.subtract(refOrigin);
        Vec3 lHand = lHandWorld.subtract(refOrigin);

        return new HandPose(rShoulder, rElbow, rHand, lShoulder, lElbow, lHand, vis);
    }

    /**
     * Computes the operator's off-screen camera-space shoulder anchored just outside the bottom-left / bottom-right
     * frustum corners so the upper arm sleeve always enters seamlessly from off-screen without floating stumps
     * or upward elbow tents.
     */
    static Vec3 computeCameraShoulder(
            Vec3 eye,
            Vec3 camFwd,
            Vec3 camRight,
            Vec3 camUp,
            boolean isRight
    ) {
        double sideSign = isRight ? 1.0 : -1.0;
        return eye
                .add(camRight.scale(sideSign * 0.34))
                .add(camUp.scale(-0.38))
                .add(camFwd.scale(-0.10));
    }

    /**
     * Computes the crisp 1:1 forearm origin {@link #ARM_LENGTH} meters behind {@code handWorld} along the exact
     * monotonic straight line toward {@code shoulderWorld}.
     */
    static Vec3 computeForearmStart(
            Vec3 shoulderWorld,
            Vec3 handWorld,
            Vec3 camFwd
    ) {
        Vec3 toShoulder = shoulderWorld.subtract(handWorld);
        double dist = toShoulder.length();
        if (dist < 1.0e-4) {
            return handWorld.add(camFwd.scale(-ARM_LENGTH)).add(0.0, 0.08, 0.0);
        }
        double len = Math.min(ARM_LENGTH, dist);
        return handWorld.add(toShoulder.scale(len / dist));
    }

    /** Backward-compatible helper used by unit tests to verify downward shoulder-to-hand orientation. */
    static Vec3 computeArmOrigin(
            Vec3 eye,
            Vec3 horizFwd,
            Vec3 camRight,
            Vec3 handWorld,
            boolean isRight
    ) {
        Vec3 shoulder = computeCameraShoulder(eye, horizFwd, camRight, WORLD_UP, isRight);
        return computeForearmStart(shoulder, handWorld, horizFwd);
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
                double lift = Mth.lerp(dip, 0.048, 0.002);
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            case FLIP_LEVER -> {
                double arc = Math.sin(t * Math.PI);
                double sweep = (t - 0.5) * 0.088;
                double lift = 0.012 + (1.0 - arc) * 0.038;
                yield new Vec3(target.x, target.y + sweep, target.z + lift);
            }
            case DIAL_TURN -> {
                double ang = smoother(t) * Math.PI * 0.90;
                double rad = 0.032;
                double lift = t < 0.20 ? Mth.lerp(t / 0.20, 0.056, 0.012)
                        : (t > 0.80 ? Mth.lerp((t - 0.80) / 0.20, 0.012, 0.056) : 0.012);
                yield new Vec3(target.x + Math.cos(ang) * rad, target.y + Math.sin(ang) * rad, target.z + lift);
            }
            case SLAM_LAUNCH -> {
                double lift;
                if (t < 0.25) {
                    double k = smoother(t / 0.25);
                    lift = Mth.lerp(k, 0.048, 0.145);
                } else if (t < 0.46) {
                    double k = (t - 0.25) / 0.21;
                    lift = Mth.lerp(k * k, 0.145, 0.002);
                } else if (t < 0.72) {
                    lift = 0.002;
                } else {
                    double k = smoother((t - 0.72) / 0.28);
                    lift = Mth.lerp(k, 0.002, 0.058);
                }
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            case DOCK_HANDLE -> {
                double arc = Math.sin(t * Math.PI);
                double lift = 0.020 + Math.sin(t * Math.PI * 2.0) * 0.022 + (1.0 - arc) * 0.046;
                double slipU = (isLeft ? -0.020 : 0.020) * (1.0 - arc);
                yield new Vec3(target.x + slipU, target.y - 0.028 * (1.0 - arc), target.z + lift);
            }
            case PLASMA_CHARGE -> {
                double dip = Math.sin(t * Math.PI);
                double lift = 0.082 - dip * 0.044;
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            default -> null;
        };
    }
}

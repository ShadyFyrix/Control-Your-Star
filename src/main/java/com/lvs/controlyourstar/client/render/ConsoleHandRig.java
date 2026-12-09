package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Standalone, zero-dependency first-person dual-hand interaction rig for the Orbital Command Console.
 * Provides critically-damped 3D spring motion, smooth arrive/depart arm transitions synced with the
 * console enter/exit camera glides, cursor-following hover readiness, crisp tactile control gestures
 * (tap, flip lever, jog dial turn, launch/abort slam, dock handling, plasma charge), and analytical
 * 2-bone elbow IK for both left and right arms.
 */
public final class ConsoleHandRig {

    public enum GestureKind {
        NONE(0L),
        TAP(210L),
        FLIP_LEVER(290L),
        DIAL_TURN(380L),
        SLAM_LAUNCH(400L),
        DOCK_HANDLE(460L),
        PLASMA_CHARGE(390L);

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
    private static final double UPPER_ARM_LEN = 0.34;
    private static final double FOREARM_LEN = 0.36;

    // Rest poses on sculpted left/right wrist bolsters in console local (u, v, y)
    private static final Vec3 RIGHT_REST = new Vec3(0.41, -0.49, ConsoleHubLayout.DECK_Y + 0.048);
    private static final Vec3 LEFT_REST = new Vec3(-0.41, -0.49, ConsoleHubLayout.DECK_Y + 0.048);
    private static final Vec3 RIGHT_HIDDEN = new Vec3(0.46, -0.96, ConsoleHubLayout.DECK_Y - 0.17);
    private static final Vec3 LEFT_HIDDEN = new Vec3(-0.46, -0.96, ConsoleHubLayout.DECK_Y - 0.17);
    private static final Vec3 RIGHT_SCREEN_TUCK = new Vec3(0.48, -0.68, ConsoleHubLayout.DECK_Y - 0.06);
    private static final Vec3 LEFT_SCREEN_TUCK = new Vec3(-0.48, -0.68, ConsoleHubLayout.DECK_Y - 0.06);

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
    private static float camParallaxX = 0.0f;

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
        camParallaxX = Mth.clamp(parallaxX, -1.0f, 1.0f);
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
     * articulated dual-arm joint coordinates ready for rendering.
     */
    public static HandPose stepAndComputePose(BlockPos pos, ConsoleBasis basis, Vec3 refOrigin) {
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
        double rOmega = 14.5;
        double lOmega = 14.5;

        if (phase == Phase.ENTER) {
            double raw = (nowMs - phaseStartMs) / ENTER_MS;
            if (raw >= 1.0) {
                phase = Phase.ACTIVE;
            }
            double er = smoother(Mth.clamp(raw / 0.92, 0.0, 1.0));
            double el = smoother(Mth.clamp((raw - 0.08) / 0.92, 0.0, 1.0));
            double arcR = Math.sin(er * Math.PI) * 0.095;
            double arcL = Math.sin(el * Math.PI) * 0.085;
            rGoal = RIGHT_HIDDEN.lerp(RIGHT_REST, er).add(0.0, 0.0, arcR);
            lGoal = LEFT_HIDDEN.lerp(LEFT_REST, el).add(0.0, 0.0, arcL);
            rOmega = 18.0;
            lOmega = 18.0;
            vis = (float) smoother(Mth.clamp(raw * 2.2, 0.0, 1.0));
        } else if (phase == Phase.EXIT) {
            double raw = (nowMs - phaseStartMs) / EXIT_MS;
            if (raw >= 1.0) {
                cancel();
                return null;
            }
            double e = smoother(raw);
            double arc = Math.sin(e * Math.PI) * 0.04;
            rGoal = RIGHT_REST.lerp(RIGHT_HIDDEN, e).add(0.0, 0.0, arc);
            lGoal = LEFT_REST.lerp(LEFT_HIDDEN, e).add(0.0, 0.0, arc);
            rOmega = 18.5;
            lOmega = 18.5;
            vis = (float) (1.0 - smoother(Mth.clamp((raw - 0.45) / 0.55, 0.0, 1.0)));
        } else {
            // ACTIVE: subtle living breathing on both hands + natural hover tracking + tactile gestures
            double breathR = Math.sin(timeSec * 1.95) * 0.0042;
            double breathL = Math.sin(timeSec * 1.95 + 0.7) * 0.0042;

            Vec3 rBaseRest = RIGHT_REST.lerp(RIGHT_SCREEN_TUCK, screenZoomWeight).add(0.0, 0.0, breathR);
            Vec3 lBaseRest = LEFT_REST.lerp(LEFT_SCREEN_TUCK, screenZoomWeight).add(0.0, 0.0, breathL);

            rGoal = rBaseRest;
            lGoal = lBaseRest;

            if (hoverValid && screenZoomWeight < 0.75f) {
                double hoverBlend = 1.0 - screenZoomWeight;
                if (hoverIsPhysical) {
                    // Hover poised just above the physical hardware switch/dial/vault
                    Vec3 poised = new Vec3(hoverU, hoverV, hoverY + 0.068 + breathR * 0.6);
                    if (hoverUseLeft) {
                        lGoal = lBaseRest.lerp(poised, hoverBlend);
                        // Right hand shifts subtly forward for ergonomic balance
                        rGoal = rBaseRest.add(-0.025, 0.03, 0.0);
                    } else {
                        rGoal = rBaseRest.lerp(poised, hoverBlend);
                        lGoal = lBaseRest.add(0.025, 0.03, 0.0);
                    }
                } else {
                    // Interacting with 3D holographic panels: subtle low ready hand posture that NEVER blocks HUD text
                    double clampU = Mth.clamp(hoverU * 0.42, -0.58, 0.58);
                    double lowV = -0.34;
                    double lowY = ConsoleHubLayout.DECK_Y + 0.088 + breathR;
                    Vec3 readyPt = new Vec3(clampU, lowV, lowY);
                    if (hoverUseLeft) {
                        lGoal = lBaseRest.lerp(readyPt, 0.65 * hoverBlend);
                    } else {
                        rGoal = rBaseRest.lerp(readyPt, 0.65 * hoverBlend);
                    }
                }
            }

            // Apply active tactile click/press/flip/dial/slam gestures (highest priority!)
            Vec3 rGest = evalGesture(rightGesture, rightGestureStartMs, rightGestureTarget, nowMs, false);
            if (rGest != null) {
                rGoal = rGest;
                rOmega = 24.0;
            } else {
                rightGesture = GestureKind.NONE;
            }

            Vec3 lGest = evalGesture(leftGesture, leftGestureStartMs, leftGestureTarget, nowMs, true);
            if (lGest != null) {
                lGoal = lGest;
                lOmega = 24.0;
            } else {
                leftGesture = GestureKind.NONE;
            }

            // Hide gracefully when zoomed all the way into POV: SCREEN
            vis = 1.0f - screenZoomWeight * 0.88f;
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
                targetLeanU = Mth.clamp((rLocal.x - 0.15) * 0.032, -0.028, 0.028);
                targetLeanV = Mth.clamp(rReach * 0.035, 0.0, 0.026);
            } else if (lReach > 0.02) {
                targetLeanU = Mth.clamp((lLocal.x + 0.15) * 0.032, -0.028, 0.028);
                targetLeanV = Mth.clamp(lReach * 0.035, 0.0, 0.026);
            }
        }
        double leanAlpha = 1.0 - Math.exp(-dt * 4.2);
        reachLeanU += (targetLeanU - reachLeanU) * leanAlpha;
        reachLeanV += (targetLeanV - reachLeanV) * leanAlpha;

        // Convert local (u, v, y) hand positions and operator shoulders into world coordinates relative to refOrigin
        // Shoulders subtly shift with camera parallax so arms stay seamlessly attached to the operator's torso
        double shShiftU = camParallaxX * 0.16;
        Vec3 rShoulder = basis.worldPoint(0.32 + shShiftU, -1.04, ConsoleHubLayout.DECK_Y + 0.34).subtract(refOrigin);
        Vec3 lShoulder = basis.worldPoint(-0.32 + shShiftU, -1.04, ConsoleHubLayout.DECK_Y + 0.34).subtract(refOrigin);
        Vec3 rHand = basis.worldPoint(rLocal.x, rLocal.y, rLocal.z).subtract(refOrigin);
        Vec3 lHand = basis.worldPoint(lLocal.x, lLocal.y, lLocal.z).subtract(refOrigin);

        Vec3 rElbow = solveElbow(rShoulder, rHand, true, basis);
        Vec3 lElbow = solveElbow(lShoulder, lHand, false, basis);

        return new HandPose(rShoulder, rElbow, rHand, lShoulder, lElbow, lHand, vis);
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
                // Brisk tap: quick drop -> brief contact -> crisp rebound
                double dip = t < 0.42
                        ? smoother(t / 0.42)
                        : (t < 0.62 ? 1.0 : 1.0 - smoother((t - 0.62) / 0.38));
                double lift = Mth.lerp(dip, 0.068, 0.008);
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            case FLIP_LEVER -> {
                // Crisp arcing throw forward/back over the safety toggle
                double arc = Math.sin(t * Math.PI);
                double sweep = (t - 0.5) * 0.085;
                double lift = 0.022 + (1.0 - arc) * 0.045;
                yield new Vec3(target.x, target.y + sweep, target.z + lift);
            }
            case DIAL_TURN -> {
                // Tactile gripping twist around the knurled Main Jog Wheel
                double ang = smoother(t) * Math.PI * 0.85;
                double rad = 0.032;
                double lift = t < 0.20 ? Mth.lerp(t / 0.20, 0.075, 0.022)
                        : (t > 0.82 ? Mth.lerp((t - 0.82) / 0.18, 0.022, 0.075) : 0.022);
                yield new Vec3(target.x + Math.cos(ang) * rad, target.y + Math.sin(ang) * rad, target.z + lift);
            }
            case SLAM_LAUNCH -> {
                // Dramatic Hero Launch / Gravitia / Abort slam: wind-up -> power press -> hold -> recoil
                double lift;
                if (t < 0.26) {
                    double k = smoother(t / 0.26);
                    lift = Mth.lerp(k, 0.068, 0.155);
                } else if (t < 0.48) {
                    double k = (t - 0.26) / 0.22;
                    lift = Mth.lerp(k * k, 0.155, 0.004);
                } else if (t < 0.74) {
                    lift = 0.004;
                } else {
                    double k = smoother((t - 0.74) / 0.26);
                    lift = Mth.lerp(k, 0.004, 0.078);
                }
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            case DOCK_HANDLE -> {
                // Smooth left-hand sweeping reach into the motorized Remote Dock cradle
                double arc = Math.sin(t * Math.PI);
                double lift = 0.032 + Math.sin(t * Math.PI * 2.0) * 0.022 + (1.0 - arc) * 0.055;
                double slipU = (isLeft ? -0.02 : 0.02) * (1.0 - arc);
                yield new Vec3(target.x + slipU, target.y - 0.03 * (1.0 - arc), target.z + lift);
            }
            case PLASMA_CHARGE -> {
                // Open-palm hover & pulse press over the Quantum Plasma Core
                double dip = Math.sin(t * Math.PI);
                double lift = 0.095 - dip * 0.048;
                yield new Vec3(target.x, target.y, target.z + lift);
            }
            default -> null;
        };
    }

    /**
     * Analytical 2-bone inverse kinematics solving for a natural outward-and-downward bent elbow.
     */
    private static Vec3 solveElbow(Vec3 shoulder, Vec3 hand, boolean isRight, ConsoleBasis basis) {
        Vec3 diff = hand.subtract(shoulder);
        double dist = diff.length();
        if (dist < 1.0e-4) {
            return shoulder.add(0.0, -0.15, 0.0);
        }
        Vec3 dir = diff.scale(1.0 / dist);

        // Adapt segment lengths gracefully if target is farther than natural reach (never snaps straight!)
        double l1 = UPPER_ARM_LEN;
        double l2 = FOREARM_LEN;
        double maxReach = l1 + l2;
        if (dist > maxReach * 0.96) {
            double scale = dist / (maxReach * 0.96);
            l1 *= scale;
            l2 *= scale;
        }
        double clampedDist = Mth.clamp(dist, Math.abs(l1 - l2) + 0.02, l1 + l2 - 0.01);

        // Law of cosines: distance along shoulder->hand axis and perpendicular bend height
        double along = (l1 * l1 + clampedDist * clampedDist - l2 * l2) / (2.0 * clampedDist);
        double bend = Math.sqrt(Math.max(0.0, l1 * l1 - along * along));

        // Pole vector: outward away from torso and downward toward desk
        Vec3 pole = basis.rightVec().scale(isRight ? 0.62 : -0.62).add(0.0, -0.78, 0.0);
        // Project pole perpendicular to dir
        Vec3 perp = pole.subtract(dir.scale(pole.dot(dir)));
        if (perp.lengthSqr() < 1.0e-5) {
            perp = basis.rightVec().scale(isRight ? 1.0 : -1.0);
        } else {
            perp = perp.normalize();
        }
        return shoulder.add(dir.scale(along)).add(perp.scale(bend));
    }
}

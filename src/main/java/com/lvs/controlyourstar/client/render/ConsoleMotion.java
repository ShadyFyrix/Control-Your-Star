package com.lvs.controlyourstar.client.render;

import net.minecraft.util.Mth;

/**
 * Pure deterministic easing, spring dynamics, smooth noise, and sequential chasing-light
 * utilities for Orbital Command Console v2 hardware animations.
 */
public final class ConsoleMotion {
    private ConsoleMotion() {
    }

    /**
     * Mechanical overshoot-and-settle curve (great for docking gates, vault doors, and actuators).
     */
    public static double easeOutBack(double t) {
        double x = Mth.clamp(t, 0.0, 1.0);
        double c1 = 1.70158;
        double c3 = c1 + 1.0;
        double xm1 = x - 1.0;
        return 1.0 + c3 * xm1 * xm1 * xm1 + c1 * xm1 * xm1;
    }

    public static double easeOutCubic(double t) {
        double x = Mth.clamp(t, 0.0, 1.0);
        double inv = 1.0 - x;
        return 1.0 - inv * inv * inv;
    }

    public static double easeInOutCubic(double t) {
        double x = Mth.clamp(t, 0.0, 1.0);
        return x < 0.5 ? 4.0 * x * x * x : 1.0 - Math.pow(-2.0 * x + 2.0, 3.0) * 0.5;
    }

    /**
     * Damped harmonic spring response in [0..~1.15] converging cleanly to 1.0.
     */
    public static double spring(double t, double damp, double freq) {
        if (t <= 0.0) {
            return 0.0;
        }
        double env = Math.exp(-Math.max(0.1, damp) * t);
        return 1.0 - env * Math.cos(freq * t);
    }

    /**
     * Smooth organic low-frequency idle oscillation in [-1..+1].
     */
    public static double smoothNoise(double x) {
        return 0.60 * Math.sin(x * 1.13) + 0.28 * Math.sin(x * 2.47 + 1.1) + 0.12 * Math.cos(x * 4.31 + 2.3);
    }

    /**
     * Sequential traveling chasing-light intensity in [0..1] for element {@code idx} of {@code n}.
     */
    public static double chase(double t, int idx, int n, double width) {
        if (n <= 0) {
            return 0.0;
        }
        double pos = (idx + 0.5) / (double) n;
        double head = t - Math.floor(t);
        double d = Math.abs(head - pos);
        d = Math.min(d, 1.0 - d);
        double w = Math.max(0.02, width);
        double u = Math.max(0.0, 1.0 - d / w);
        return u * u * (3.0 - 2.0 * u);
    }

    /**
     * Double-peak tactical alert heartbeat pulse in [0..1] for ARMED state.
     */
    public static double heartbeat(double timeSec) {
        double phase = (timeSec * 1.15) % 1.0;
        double p1 = Math.exp(-Math.pow((phase - 0.14) / 0.055, 2.0));
        double p2 = 0.72 * Math.exp(-Math.pow((phase - 0.30) / 0.065, 2.0));
        return Mth.clamp(p1 + p2, 0.0, 1.0);
    }

    /**
     * Computes vanilla-aligned directional face shading multiplier from a world normal.
     * Matches Minecraft's block shading law: up 1.00 / N-S 0.82 / E-W 0.66 / down 0.45.
     */
    public static float mcFaceShade(double nx, double ny, double nz) {
        double lenSq = nx * nx + ny * ny + nz * nz;
        if (lenSq < 1.0e-8) {
            return 1.0f;
        }
        double inv = 1.0 / Math.sqrt(lenSq);
        double ux = nx * inv;
        double uy = ny * inv;
        double uz = nz * inv;
        double yWeight = uy * uy;
        double zWeight = uz * uz;
        double xWeight = ux * ux;
        double yMul = uy >= 0.0 ? 1.00 : 0.45;
        return (float) Mth.clamp(yMul * yWeight + 0.82 * zWeight + 0.66 * xWeight, 0.45, 1.0);
    }

    /**
     * Multiplies the RGB channels of an ARGB color by {@code shade}, preserving alpha.
     */
    public static int shadeArgb(int argb, float shade) {
        int a = (argb >>> 24) & 0xFF;
        int r = Mth.clamp((int) (((argb >>> 16) & 0xFF) * shade), 0, 255);
        int g = Mth.clamp((int) (((argb >>> 8) & 0xFF) * shade), 0, 255);
        int b = Mth.clamp((int) ((argb & 0xFF) * shade), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}

package com.lvs.controlyourstar.client.gui;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Pure math helpers for unprojecting 2D mouse coordinates into 3D world-space cursor rays
 * and intersecting those rays cleanly with 3D holographic console planes.
 */
public final class ConsoleRayMath {
    private ConsoleRayMath() {
    }

    public static Vec3[] screenToWorldRay(
            double mouseX,
            double mouseY,
            int guiW,
            int guiH,
            Vec3 camPos,
            Matrix4f invViewProj
    ) {
        if (guiW <= 0 || guiH <= 0 || camPos == null || invViewProj == null) {
            return null;
        }
        float ndcX = (float) ((mouseX / (double) guiW) * 2.0 - 1.0);
        float ndcY = (float) (1.0 - (mouseY / (double) guiH) * 2.0);

        Vector4f nearPt = new Vector4f(ndcX, ndcY, -1.0f, 1.0f).mul(invViewProj);
        Vector4f farPt = new Vector4f(ndcX, ndcY, 1.0f, 1.0f).mul(invViewProj);
        if (Math.abs(nearPt.w) < 1.0e-5f || Math.abs(farPt.w) < 1.0e-5f) {
            return null;
        }
        nearPt.div(nearPt.w);
        farPt.div(farPt.w);

        Vec3 delta = new Vec3(farPt.x - nearPt.x, farPt.y - nearPt.y, farPt.z - nearPt.z);
        if (delta.lengthSqr() < 1.0e-12) {
            return null;
        }
        return new Vec3[]{camPos, delta.normalize()};
    }

    public static Vec3 intersectPlane(Vec3 rayOrigin, Vec3 rayDir, Vec3 planeCenter, Vec3 planeNormal) {
        if (rayOrigin == null || rayDir == null || planeCenter == null || planeNormal == null) {
            return null;
        }
        double denom = rayDir.dot(planeNormal);
        if (Math.abs(denom) < 1.0e-6) {
            return null;
        }
        double t = planeCenter.subtract(rayOrigin).dot(planeNormal) / denom;
        if (t <= 0.0 || t > 64.0) {
            return null;
        }
        return rayOrigin.add(rayDir.scale(t));
    }

    public static float easeOutCubic(float t) {
        float c = Math.max(0.0f, Math.min(1.0f, t));
        float inv = 1.0f - c;
        return 1.0f - inv * inv * inv;
    }
}

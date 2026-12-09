package com.lvs.controlyourstar.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleHandRigTest {

    @Test
    void viewportShouldersStayOffScreenBelowBottomBorderForAllControls() {
        ConsoleHubLayout.ConsoleBasis basis = ConsoleHubLayout.computeBasis(BlockPos.ZERO, Direction.NORTH);
        Vec3 camEye = ConsoleHubLayout.seatedEye(basis).add(basis.forwardVec().scale(0.30)).add(0.0, 0.28, 0.0);
        Vec3 camLook = ConsoleHubLayout.seatedLookTarget(basis).add(0.0, 0.03, 0.0);
        Vec3 camFwd = camLook.subtract(camEye).normalize();
        Vec3 camRight = camFwd.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 camUp = camRight.cross(camFwd).normalize();

        double tanHalfV = Math.tan(Math.toRadians(56.0 * 0.5));
        double tanHalfH = tanHalfV * (16.0 / 9.0);

        double[][] targets = {
                {ConsoleHubLayout.DOCK_U, ConsoleHubLayout.DOCK_V, 0.0},
                {ConsoleHubLayout.PLASMA_U, ConsoleHubLayout.PLASMA_V, 0.0},
                {ConsoleHubLayout.SAFE_U, ConsoleHubLayout.SAFE_V, 1.0},
                {ConsoleHubLayout.LAUNCH_U, ConsoleHubLayout.LAUNCH_V, 1.0},
                {ConsoleHubLayout.JOG_U, ConsoleHubLayout.JOG_V, 1.0},
                {ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, 1.0},
                {ConsoleHubLayout.KEYPAD_U, ConsoleHubLayout.KEYPAD_V, 1.0}
        };

        for (double[] t : targets) {
            boolean isRight = t[2] > 0.5;
            Vec3 handW = basis.worldPoint(t[0], t[1], ConsoleHubLayout.DECK_Y + 0.08);
            Vec3 shW = ConsoleHandRig.computeViewportShoulder(camEye, camFwd, camRight, camUp, tanHalfH, tanHalfV, handW, isRight);

            Vec3 rel = shW.subtract(camEye);
            double depth = rel.dot(camFwd);
            double ndcY = rel.dot(camUp) / (depth * tanHalfV);
            assertTrue(depth > 0.30, "Shoulder must sit ahead of near clip plane");
            assertTrue(ndcY < -1.10, "Shoulder root must remain strictly off-screen below bottom border, got ndcY=" + ndcY);

            double dist = handW.distanceTo(shW);
            assertTrue(dist >= 0.30 && dist <= 0.95, "Shoulder-to-hand distance should be ergonomic, got " + dist);

            Vec3 elbow = ConsoleHandRig.solveElbow(shW, handW, isRight, camRight, camUp);
            assertTrue(Double.isFinite(elbow.x) && Double.isFinite(elbow.y) && Double.isFinite(elbow.z));
            assertTrue(elbow.distanceTo(shW) > 0.20 && elbow.distanceTo(handW) > 0.20);
        }
    }

    @Test
    void modelPartArmBasisIsStrictlyRightHandedAndMapsTopFaceUpward() {
        Vec3 dir = new Vec3(0.0, 0.0, -1.0); // reaching forward (north)
        Vec3 upRef = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = dir.cross(upRef).normalize();
        Vec3 armTop = right.cross(dir).normalize();

        Vec3 colX = right.scale(-1.0);
        Vec3 colY = dir;
        Vec3 colZ = armTop.scale(-1.0);
        Matrix3f rotMat = new Matrix3f(
                (float) colX.x, (float) colX.y, (float) colX.z,
                (float) colY.x, (float) colY.y, (float) colY.z,
                (float) colZ.x, (float) colZ.y, (float) colZ.z
        );
        assertEquals(1.0f, rotMat.determinant(), 1.0e-4f, "Rotation matrix must be strictly right-handed (det=+1)");

        Quaternionf q = new Quaternionf().setFromNormalized(rotMat);
        Vector3f mappedBone = q.transform(new Vector3f(0f, 1f, 0f));
        Vector3f mappedTop = q.transform(new Vector3f(0f, 0f, -1f));
        Vector3f mappedOuterRight = q.transform(new Vector3f(-1f, 0f, 0f));

        assertEquals(dir.x, mappedBone.x, 1.0e-4);
        assertEquals(dir.y, mappedBone.y, 1.0e-4);
        assertEquals(dir.z, mappedBone.z, 1.0e-4);

        assertEquals(0.0, mappedTop.x, 1.0e-4);
        assertEquals(1.0, mappedTop.y, 1.0e-4);
        assertEquals(0.0, mappedTop.z, 1.0e-4);

        assertEquals(1.0, mappedOuterRight.x, 1.0e-4);
        assertEquals(0.0, mappedOuterRight.y, 1.0e-4);
        assertEquals(0.0, mappedOuterRight.z, 1.0e-4);
    }
}

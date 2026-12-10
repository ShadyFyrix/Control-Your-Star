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
    void armsAlwaysDescendFromAboveDeskWithExactUniformProportions() {
        ConsoleHubLayout.ConsoleBasis basis = ConsoleHubLayout.computeBasis(BlockPos.ZERO, Direction.NORTH);
        Vec3 camEye = ConsoleHubLayout.seatedEye(basis).add(basis.forwardVec().scale(0.30)).add(0.0, 0.28, 0.0);
        Vec3 camLook = ConsoleHubLayout.seatedLookTarget(basis).add(0.0, 0.03, 0.0);
        Vec3 camFwd = camLook.subtract(camEye).normalize();
        Vec3 camRight = camFwd.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 horizFwd = new Vec3(camFwd.x, 0.0, camFwd.z).normalize();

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
            Vec3 handW = basis.worldPoint(t[0], t[1], ConsoleHubLayout.DECK_Y + 0.06);
            Vec3 rootW = ConsoleHandRig.computeArmOrigin(camEye, horizFwd, camRight, handW, isRight);

            assertTrue(rootW.y > handW.y + 0.08,
                    "Arm root must stay cleanly above the desk surface (never poke up through floor), rootY=" + rootW.y + ", handY=" + handW.y);
            assertEquals(ConsoleHandRig.ARM_LENGTH, handW.distanceTo(rootW), 1.0e-4,
                    "Arm length must remain exact 1:1 uniform scale with zero stretch");
        }
    }

    @Test
    void modelPartArmBasisIsStrictlyRightHandedAndMapsTopFaceUpward() {
        Vec3 dir = new Vec3(0.0, 0.0, -1.0);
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

    @Test
    void continuousCameraShoulderStaysBelowEyeAndMonotonicTowardHand() {
        ConsoleHubLayout.ConsoleBasis basis = ConsoleHubLayout.computeBasis(BlockPos.ZERO, Direction.NORTH);
        Vec3 camEye = ConsoleHubLayout.seatedEye(basis).add(basis.forwardVec().scale(0.10)).add(0.0, 0.25, 0.0);
        Vec3 camLook = ConsoleHubLayout.seatedLookTarget(basis).add(0.0, 0.03, 0.0);
        Vec3 camFwd = camLook.subtract(camEye).normalize();
        Vec3 camRight = camFwd.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 camUp = camRight.cross(camFwd).normalize();

        Vec3 rShoulder = ConsoleHandRig.computeCameraShoulder(camEye, camFwd, camRight, camUp, true);
        Vec3 hand = basis.worldPoint(ConsoleHubLayout.LAUNCH_U, ConsoleHubLayout.LAUNCH_V, ConsoleHubLayout.DECK_Y + 0.06);
        Vec3 forearmStart = ConsoleHandRig.computeForearmStart(rShoulder, hand, camFwd);

        assertTrue(rShoulder.y < camEye.y - 0.25, "Shoulder must sit below camera eye");
        assertTrue(rShoulder.y > forearmStart.y && forearmStart.y > hand.y,
                "Arm segments must descend monotonically from shoulder -> forearmStart -> hand with zero upward tent");
        assertEquals(ConsoleHandRig.ARM_LENGTH, hand.distanceTo(forearmStart), 1.0e-4,
                "Forearm segment must preserve exact 1:1 uniform scale");

        ConsoleHandRig.beginEnter(BlockPos.ZERO);
        ConsoleHandRig.beginExit(BlockPos.ZERO);
        ConsoleHandRig.HandPose exitPose = ConsoleHandRig.stepAndComputePose(
                BlockPos.ZERO, basis, Vec3.ZERO, camEye, camLook, 59.0f, 16.0f / 9.0f);
        assertTrue(exitPose != null && exitPose.visibility() > 0.5f,
                "Hands must remain visible as they retract at start of EXIT glide");
        ConsoleHandRig.cancel();
    }

    @Test
    void walkUpApproachKeepsHandsHiddenUntilArrivalThenRaisesSmoothly() {
        ConsoleHubLayout.ConsoleBasis basis = ConsoleHubLayout.computeBasis(BlockPos.ZERO, Direction.NORTH);
        Vec3 farEye = basis.worldPoint(0.0, -4.5, 1.62);
        Vec3 camLook = ConsoleHubLayout.seatedLookTarget(basis);

        assertEquals(0.0f, ConsoleHandRig.computeEnterHandProgress(0.0f, true), 1.0e-4f);
        assertEquals(0.0f, ConsoleHandRig.computeEnterHandProgress(0.55f, true), 1.0e-4f);
        assertTrue(ConsoleHandRig.computeEnterHandProgress(0.80f, true) > 0.4f);
        assertEquals(1.0f, ConsoleHandRig.computeEnterHandProgress(1.0f, true), 1.0e-4f);
        assertEquals(0.5f, ConsoleHandRig.computeEnterHandProgress(0.5f, false), 1.0e-4f);

        ConsoleHandRig.beginEnter(BlockPos.ZERO, true);
        ConsoleHandRig.syncEnterProgress(BlockPos.ZERO, 0.35f, true);
        ConsoleHandRig.HandPose walkPose = ConsoleHandRig.stepAndComputePose(
                BlockPos.ZERO, basis, Vec3.ZERO, farEye, camLook, 66.0f, 16.0f / 9.0f);
        assertEquals(null, walkPose, "Hands must stay hidden while walking up from far away (no stretched arms)");

        ConsoleHandRig.syncEnterProgress(BlockPos.ZERO, 0.90f, true);
        ConsoleHandRig.HandPose arrivedPose = ConsoleHandRig.stepAndComputePose(
                BlockPos.ZERO, basis, Vec3.ZERO, ConsoleHubLayout.seatedEye(basis), camLook, 59.0f, 16.0f / 9.0f);
        assertTrue(arrivedPose != null && arrivedPose.visibility() > 0.6f,
                "Hands must raise smoothly onto the desk once walk-up arrives");
        ConsoleHandRig.cancel();
    }
}

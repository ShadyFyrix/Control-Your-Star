package com.lvs.controlyourstar;

import com.lvs.controlyourstar.client.render.ConsoleHubLayout;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelHit;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelId;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelPlane;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleHubLayoutTest {
    @Test
    void basisAndWingDimensionsMatchLargeCurvedHub() {
        BlockPos pos = new BlockPos(10, 70, -24);
        for (Direction dir : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            ConsoleBasis basis = ConsoleHubLayout.computeBasis(pos, dir);
            assertEquals(1.0, basis.sideVec().length(), 1e-6);
            assertEquals(1.0, basis.forwardVec().length(), 1e-6);
            assertEquals(1.0, basis.rightVec().length(), 1e-6);
            assertEquals(0.0, basis.forwardVec().dot(basis.rightVec()), 1e-6);

            PanelPlane left = ConsoleHubLayout.leftWingPanel(basis);
            PanelPlane right = ConsoleHubLayout.rightWingPanel(basis);
            PanelPlane center = ConsoleHubLayout.centerPanel(basis);

            Vec3 leftOuter = left.panelPoint(-left.halfWidth(), 0.0, 0.0);
            Vec3 rightOuter = right.panelPoint(right.halfWidth(), 0.0, 0.0);
            double spanMeters = leftOuter.distanceTo(rightOuter);
            assertTrue(spanMeters >= 2.50 && spanMeters <= 3.45,
                    "Expected wide C-arc monitor span for " + dir + ", got " + spanMeters);

            double topY = center.panelPoint(0.0, center.halfHeight(), 0.0).y - pos.getY();
            double botY = center.panelPoint(0.0, -center.halfHeight(), 0.0).y - pos.getY();
            assertTrue(topY - botY >= 1.05, "Center monumental widescreen vertical span should be >= 1.05m, got " + (topY - botY));

            double leftBotY = left.panelPoint(0.0, -left.halfHeight(), 0.0).y - pos.getY();
            double rightBotY = right.panelPoint(0.0, -right.halfHeight(), 0.0).y - pos.getY();
            assertTrue(botY >= 1.05, "Center hologram bottom must clear deck for " + dir + ": " + botY);
            assertTrue(leftBotY >= 1.05, "Left wing hologram bottom must clear deck for " + dir + ": " + leftBotY);
            assertTrue(rightBotY >= 1.05, "Right wing hologram bottom must clear deck for " + dir + ": " + rightBotY);
        }
    }

    @Test
    void seatedRaycastHitsAllThreeHubPanelsAndPhysicalDeckCleanly() {
        BlockPos pos = new BlockPos(0, 64, 0);
        ConsoleBasis basis = ConsoleHubLayout.computeBasis(pos, Direction.SOUTH);
        Vec3 eye = ConsoleHubLayout.seatedEye(basis);

        PanelPlane center = ConsoleHubLayout.centerPanel(basis);
        PanelPlane left = ConsoleHubLayout.leftWingPanel(basis);
        PanelPlane right = ConsoleHubLayout.rightWingPanel(basis);

        // Center viewport + [MAP | 3D CAM] toggle pill
        double topBarMidY = (ConsoleHubLayout.TOP_BAR_PY_MIN + ConsoleHubLayout.TOP_BAR_PY_MAX) * 0.5;
        Vec3 viewModePill = center.panelPoint(0.295, topBarMidY, 0.0);
        PanelHit pillHit = ConsoleHubLayout.raycast(eye, viewModePill.subtract(eye), basis);
        assertNotNull(pillHit);
        assertEquals(PanelId.CENTER_HUB, pillHit.panelId());
        assertEquals(0.295, pillHit.px(), 0.01);
        assertEquals(topBarMidY, pillHit.py(), 0.01);

        // All 6 Left Wing skill cards
        for (int i = 0; i < 6; i++) {
            double py = 0.40 - (i + 0.5) * (0.80 / 6.0);
            Vec3 target = left.panelPoint(0.0, py, 0.0);
            PanelHit hit = ConsoleHubLayout.raycast(eye, target.subtract(eye), basis);
            assertNotNull(hit, "Skill slot " + i + " missed");
            assertEquals(PanelId.LEFT_WING, hit.panelId());
            assertEquals(py, hit.py(), 0.015);
        }

        // Right Wing slider & waypoint strip
        Vec3 sliderPt = right.panelPoint(0.05, 0.14, 0.0);
        PanelHit sliderHit = ConsoleHubLayout.raycast(eye, sliderPt.subtract(eye), basis);
        assertNotNull(sliderHit);
        assertEquals(PanelId.RIGHT_WING, sliderHit.panelId());
        assertEquals(0.05, sliderHit.px(), 0.015);

        // C-Desk Zone A (+45 deg Left Wing): Plasma, Dock, MODE, SAT CAM, FILMS
        PanelPlane dLeft = ConsoleHubLayout.deskLeftPanel(basis);
        PanelPlane dCenter = ConsoleHubLayout.deskCenterPanel(basis);
        PanelPlane dRight = ConsoleHubLayout.deskRightPanel(basis);

        double[][] zoneAHits = {
                {(ConsoleHubLayout.Z1_PLASMA_X0 + ConsoleHubLayout.Z1_PLASMA_X1) * 0.5, (ConsoleHubLayout.Z1_FRONT_Y0 + ConsoleHubLayout.Z1_FRONT_Y1) * 0.5},
                {(ConsoleHubLayout.Z1_DOCK_X0 + ConsoleHubLayout.Z1_DOCK_X1) * 0.5, (ConsoleHubLayout.Z1_FRONT_Y0 + ConsoleHubLayout.Z1_FRONT_Y1) * 0.5},
                {(ConsoleHubLayout.Z1_MODE_X0 + ConsoleHubLayout.Z1_MODE_X1) * 0.5, (ConsoleHubLayout.Z1_REAR_Y0 + ConsoleHubLayout.Z1_REAR_Y1) * 0.5},
                {(ConsoleHubLayout.Z1_SATCAM_X0 + ConsoleHubLayout.Z1_SATCAM_X1) * 0.5, (ConsoleHubLayout.Z1_REAR_Y0 + ConsoleHubLayout.Z1_REAR_Y1) * 0.5},
                {(ConsoleHubLayout.Z1_FILMS_X0 + ConsoleHubLayout.Z1_FILMS_X1) * 0.5, (ConsoleHubLayout.Z1_REAR_Y0 + ConsoleHubLayout.Z1_REAR_Y1) * 0.5}
        };
        for (double[] pt : zoneAHits) {
            Vec3 wp = dLeft.panelPoint(pt[0], pt[1], ConsoleHubLayout.DESK_RAYCAST_LIFT);
            PanelHit h = ConsoleHubLayout.raycast(eye, wp.subtract(eye), basis);
            assertNotNull(h, "Zone A missed raycast");
            assertEquals(PanelId.DESK_LEFT, h.panelId());
            assertEquals(pt[0], h.px(), 0.015);
            assertEquals(pt[1], h.py(), 0.015);
        }

        // C-Desk Zone B (Center): Safety, Launch, Jog Wheel, Abort, BREAK, ERASE, CINEMA
        double[][] zoneBHits = {
                {(ConsoleHubLayout.Z2_SAFE_X0 + ConsoleHubLayout.Z2_SAFE_X1) * 0.5, (ConsoleHubLayout.Z2_MID_Y0 + ConsoleHubLayout.Z2_MID_Y1) * 0.5},
                {(ConsoleHubLayout.Z2_LAUNCH_X0 + ConsoleHubLayout.Z2_LAUNCH_X1) * 0.5, (ConsoleHubLayout.Z2_MID_Y0 + ConsoleHubLayout.Z2_MID_Y1) * 0.5},
                {(ConsoleHubLayout.Z2_JOG_X0 + ConsoleHubLayout.Z2_JOG_X1) * 0.5, (ConsoleHubLayout.Z2_MID_Y0 + ConsoleHubLayout.Z2_MID_Y1) * 0.5},
                {(ConsoleHubLayout.Z2_ABORT_X0 + ConsoleHubLayout.Z2_ABORT_X1) * 0.5, (ConsoleHubLayout.Z2_ABORT_Y0 + ConsoleHubLayout.Z2_ABORT_Y1) * 0.5},
                {(ConsoleHubLayout.Z2_BREAK_X0 + ConsoleHubLayout.Z2_BREAK_X1) * 0.5, (ConsoleHubLayout.Z2_REAR_Y0 + ConsoleHubLayout.Z2_REAR_Y1) * 0.5},
                {(ConsoleHubLayout.Z2_ERASE_X0 + ConsoleHubLayout.Z2_ERASE_X1) * 0.5, (ConsoleHubLayout.Z2_REAR_Y0 + ConsoleHubLayout.Z2_REAR_Y1) * 0.5},
                {(ConsoleHubLayout.Z2_CINEMA_X0 + ConsoleHubLayout.Z2_CINEMA_X1) * 0.5, (ConsoleHubLayout.Z2_REAR_Y0 + ConsoleHubLayout.Z2_REAR_Y1) * 0.5}
        };
        for (double[] pt : zoneBHits) {
            Vec3 wp = dCenter.panelPoint(pt[0], pt[1], ConsoleHubLayout.DESK_RAYCAST_LIFT);
            PanelHit h = ConsoleHubLayout.raycast(eye, wp.subtract(eye), basis);
            assertNotNull(h, "Zone B missed raycast");
            assertEquals(PanelId.DESK_CENTER, h.panelId());
            assertEquals(pt[0], h.px(), 0.015);
            assertEquals(pt[1], h.py(), 0.015);
        }

        // C-Desk Zone C (-45 deg Right Wing): Keypad, Gravitia Vault
        double[][] zoneCHits = {
                {(ConsoleHubLayout.Z3_KEYPAD_X0 + ConsoleHubLayout.Z3_KEYPAD_X1) * 0.5, (ConsoleHubLayout.Z3_MAIN_Y0 + ConsoleHubLayout.Z3_MAIN_Y1) * 0.5},
                {(ConsoleHubLayout.Z3_GRAV_X0 + ConsoleHubLayout.Z3_GRAV_X1) * 0.5, (ConsoleHubLayout.Z3_MAIN_Y0 + ConsoleHubLayout.Z3_MAIN_Y1) * 0.5}
        };
        for (double[] pt : zoneCHits) {
            Vec3 wp = dRight.panelPoint(pt[0], pt[1], ConsoleHubLayout.DESK_RAYCAST_LIFT);
            PanelHit h = ConsoleHubLayout.raycast(eye, wp.subtract(eye), basis);
            assertNotNull(h, "Zone C missed raycast");
            assertEquals(PanelId.DESK_RIGHT, h.panelId());
            assertEquals(pt[0], h.px(), 0.015);
            assertEquals(pt[1], h.py(), 0.015);
        }

        // Non-overlap invariants inside each angled C-desk wing
        assertTrue(ConsoleHubLayout.Z1_PLASMA_X1 < ConsoleHubLayout.Z1_DOCK_X0);
        assertTrue(ConsoleHubLayout.Z1_FRONT_Y1 < ConsoleHubLayout.Z1_REAR_Y0);
        assertTrue(ConsoleHubLayout.Z1_MODE_X1 < ConsoleHubLayout.Z1_SATCAM_X0);
        assertTrue(ConsoleHubLayout.Z1_SATCAM_X1 < ConsoleHubLayout.Z1_FILMS_X0);

        assertTrue(ConsoleHubLayout.Z2_SAFE_X1 < ConsoleHubLayout.Z2_LAUNCH_X0);
        assertTrue(ConsoleHubLayout.Z2_LAUNCH_X1 < ConsoleHubLayout.Z2_JOG_X0);
        assertTrue(ConsoleHubLayout.Z2_ABORT_Y1 < ConsoleHubLayout.Z2_MID_Y0);
        assertTrue(ConsoleHubLayout.Z2_MID_Y1 < ConsoleHubLayout.Z2_REAR_Y0);
        assertTrue(ConsoleHubLayout.Z2_BREAK_X1 < ConsoleHubLayout.Z2_ERASE_X0);
        assertTrue(ConsoleHubLayout.Z2_ERASE_X1 < ConsoleHubLayout.Z2_CINEMA_X0);

        assertTrue(ConsoleHubLayout.Z3_KEYPAD_X1 < ConsoleHubLayout.Z3_GRAV_X0);
    }

    @Test
    void seatedCamera16x9FrustumContainsWingsCenterAndLaunchDeck() {
        BlockPos pos = new BlockPos(0, 64, 0);
        ConsoleBasis basis = ConsoleHubLayout.computeBasis(pos, Direction.NORTH);
        Vec3 eye = ConsoleHubLayout.seatedEye(basis);
        Vec3 lookAt = ConsoleHubLayout.seatedLookTarget(basis);

        Matrix4f proj = new Matrix4f().perspective(
                (float) Math.toRadians(ConsoleHubLayout.SEATED_FOV_DEG),
                16.0f / 9.0f,
                0.05f,
                64.0f
        );
        Matrix4f view = new Matrix4f().lookAt(
                (float) eye.x, (float) eye.y, (float) eye.z,
                (float) lookAt.x, (float) lookAt.y, (float) lookAt.z,
                0.0f, 1.0f, 0.0f
        );
        Matrix4f vp = new Matrix4f(proj).mul(view);

        PanelPlane left = ConsoleHubLayout.leftWingPanel(basis);
        PanelPlane right = ConsoleHubLayout.rightWingPanel(basis);
        PanelPlane center = ConsoleHubLayout.centerPanel(basis);
        PanelPlane dLeft = ConsoleHubLayout.deskLeftPanel(basis);
        PanelPlane dRight = ConsoleHubLayout.deskRightPanel(basis);

        Vec3[] pointsToFit = new Vec3[]{
                left.panelPoint(-left.halfWidth(), left.halfHeight(), 0.0),
                left.panelPoint(-left.halfWidth(), -left.halfHeight(), 0.0),
                right.panelPoint(right.halfWidth(), right.halfHeight(), 0.0),
                right.panelPoint(right.halfWidth(), -right.halfHeight(), 0.0),
                center.panelPoint(0.0, center.halfHeight(), 0.0),
                center.panelPoint(0.0, -center.halfHeight(), 0.0),
                dLeft.panelPoint(-dLeft.halfWidth(), -dLeft.halfHeight(), 0.0),
                dRight.panelPoint(dRight.halfWidth(), -dRight.halfHeight(), 0.0),
                basis.worldPoint(ConsoleHubLayout.LAUNCH_U, ConsoleHubLayout.LAUNCH_V, ConsoleHubLayout.DECK_Y),
                basis.worldPoint(ConsoleHubLayout.ABORT_U, ConsoleHubLayout.ABORT_V, ConsoleHubLayout.DECK_Y),
                basis.worldPoint(ConsoleHubLayout.JOG_U, ConsoleHubLayout.JOG_V, ConsoleHubLayout.DECK_Y),
                basis.worldPoint(ConsoleHubLayout.DOCK_U, ConsoleHubLayout.DOCK_V, ConsoleHubLayout.DECK_Y),
                basis.worldPoint(ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, ConsoleHubLayout.DECK_Y)
        };

        for (Vec3 p : pointsToFit) {
            Vector4f clip = new Vector4f((float) p.x, (float) p.y, (float) p.z, 1.0f).mul(vp);
            assertTrue(clip.w > 0.1f, "Point behind camera: " + p);
            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            assertTrue(Math.abs(ndcX) <= 0.85f && ndcY >= -0.85f && ndcY <= 0.82f,
                    "Point outside 16:9 comfort frustum: " + p + " ndc=(" + ndcX + ", " + ndcY + ")");
        }
    }
}

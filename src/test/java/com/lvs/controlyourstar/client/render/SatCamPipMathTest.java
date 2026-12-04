package com.lvs.controlyourstar.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SatCamPipMathTest {
    @Test
    void stabilizeSurfaceYHoldsSmallTerrainJitter() {
        assertEquals(68, SatCamPipRenderer.stabilizeSurfaceY(68, 72, false));
        assertEquals(68, SatCamPipRenderer.stabilizeSurfaceY(68, 60, false));
        assertEquals(68, SatCamPipRenderer.stabilizeSurfaceY(68, 76, false));
    }

    @Test
    void stabilizeSurfaceYFollowsLargeElevationOrImmediateSnap() {
        assertEquals(85, SatCamPipRenderer.stabilizeSurfaceY(68, 85, false));
        assertEquals(52, SatCamPipRenderer.stabilizeSurfaceY(68, 52, false));
        assertEquals(70, SatCamPipRenderer.stabilizeSurfaceY(68, 70, true));
    }

    @Test
    void computeSafeCamYMaintainsClearanceAndZoomMonotonicity() {
        double yLowZoom = SatCamPipRenderer.computeSafeCamY(70, 0.75f, -64, 320);
        double yMidZoom = SatCamPipRenderer.computeSafeCamY(70, 1.25f, -64, 320);
        double yHighZoom = SatCamPipRenderer.computeSafeCamY(70, 2.50f, -64, 320);

        assertTrue(yLowZoom > yMidZoom, "Lower zoom should sit higher than mid zoom");
        assertTrue(yMidZoom > yHighZoom, "Mid zoom should sit higher than high zoom");
        assertTrue(yHighZoom >= 70.0 + SatCamPipRenderer.MIN_CLEARANCE_ABOVE_SURFACE);
        assertTrue(yLowZoom <= SatCamPipRenderer.MAX_SAFE_CAM_Y);
    }
}

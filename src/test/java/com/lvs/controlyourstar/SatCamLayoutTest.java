package com.lvs.controlyourstar;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.gui.SatelliteCameraScreen;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SatCamLayoutTest {
    @Test
    void bottomBarClustersNeverOverlapAcrossGuiWidths() {
        int[] widths = {380, 427, 480, 640, 854, 960};
        for (int w : widths) {
            SatelliteCameraScreen.BarLayout layout = SatelliteCameraScreen.computeBarLayout(w);
            assertTrue(
                    layout.leftClusterRight() + 8 <= layout.rightClusterLeft(),
                    "Clusters overlapped at width=" + w + ": leftEnd=" + layout.leftClusterRight() + ", rightStart=" + layout.rightClusterLeft()
            );
            assertTrue(layout.exitX() + layout.exitW() <= w - 8, "Exit clipped at width=" + w);
        }
    }

    @Test
    void topBarSummaryAndTogglesNeverOverlapAcrossGuiWidths() {
        int[] widths = {380, 427, 480, 640, 854, 960};
        for (int w : widths) {
            SatelliteCameraScreen.TopBarLayout tb = SatelliteCameraScreen.computeTopBarLayout(w);
            assertTrue(10 + tb.maxSummaryW() < tb.viewX(), "Summary overlaps VIEW toggle at width=" + w);
            assertTrue(tb.viewX() + tb.viewW() < tb.nvX(), "VIEW overlaps NV toggle at width=" + w);
            assertTrue(tb.nvX() + tb.nvW() < tb.hudX(), "NV overlaps HUD toggle at width=" + w);
            assertTrue(tb.hudX() + tb.hudW() <= w - 10, "HUD toggle clipped at width=" + w);
        }
    }

    @Test
    void stackedEntityTagsResolveWithoutVerticalOverlap() {
        List<int[]> placed = new ArrayList<>();
        int minY = 40;
        int maxY = 260;
        int tagH = 14;
        int y1 = SatelliteCameraScreen.resolveNonOverlappingTagY(120, 200, 80, tagH, minY, maxY, placed);
        int y2 = SatelliteCameraScreen.resolveNonOverlappingTagY(120, 204, 80, tagH, minY, maxY, placed);
        int y3 = SatelliteCameraScreen.resolveNonOverlappingTagY(120, 198, 80, tagH, minY, maxY, placed);

        int[] ys = {y1, y2, y3};
        for (int i = 0; i < ys.length; i++) {
            assertTrue(ys[i] >= minY && ys[i] + tagH <= maxY, "Tag out of viewport bounds: " + ys[i]);
            for (int j = i + 1; j < ys.length; j++) {
                assertTrue(Math.abs(ys[i] - ys[j]) >= tagH, "Tags overlap vertically: " + ys[i] + " vs " + ys[j]);
            }
        }
    }

    @Test
    void satCamPanSpeedScalesWithZoomTurboAndPrecision() {
        double normal = ClientSatelliteCamera.computePanSpeed(64.0, 1.0f, false, false);
        double turbo = ClientSatelliteCamera.computePanSpeed(64.0, 1.0f, true, false);
        double precision = ClientSatelliteCamera.computePanSpeed(64.0, 1.0f, false, true);
        double zoomedIn = ClientSatelliteCamera.computePanSpeed(64.0, 2.5f, false, false);

        assertTrue(turbo > normal * 2.5, "Shift turbo should significantly speed up pan");
        assertTrue(precision < normal * 0.45, "Ctrl precision should slow down pan");
        assertTrue(zoomedIn < normal, "Zooming in should tighten pan speed");

        assertTrue(ClientSatelliteCamera.shouldSmoothGlide(45.0));
        assertFalse(ClientSatelliteCamera.shouldSmoothGlide(0.05));
        assertFalse(ClientSatelliteCamera.shouldSmoothGlide(350.0));
    }
}

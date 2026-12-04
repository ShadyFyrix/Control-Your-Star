package com.lvs.controlyourstar;

import com.lvs.controlyourstar.client.render.ConsoleHubLayout;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelPlane;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.CenterHitKind;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHit;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHitKind;
import com.lvs.controlyourstar.map.ServerLive3DScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WhiteSpaceLayoutTest {
    @Test
    void leftWingSixCardsFitCleanlyWithoutOverlap() {
        for (int i = 0; i < 6; i++) {
            double yCenter = WhiteSpaceLayout.LEFT_CARD_Y0 + i * WhiteSpaceLayout.LEFT_CARD_PITCH + WhiteSpaceLayout.LEFT_CARD_H * 0.5;
            assertEquals(i, WhiteSpaceLayout.hitLeftWing(140.0, yCenter, 6));
            if (i < 5) {
                double yEnd = WhiteSpaceLayout.LEFT_CARD_Y0 + i * WhiteSpaceLayout.LEFT_CARD_PITCH + WhiteSpaceLayout.LEFT_CARD_H;
                double nextStart = WhiteSpaceLayout.LEFT_CARD_Y0 + (i + 1) * WhiteSpaceLayout.LEFT_CARD_PITCH;
                assertTrue(yEnd < nextStart, "Skill cards " + i + " and " + (i + 1) + " overlap");
            }
        }
        assertTrue(WhiteSpaceLayout.LEFT_CARD_Y0 + 5 * WhiteSpaceLayout.LEFT_CARD_PITCH + WhiteSpaceLayout.LEFT_CARD_H <= WhiteSpaceLayout.LEFT_H - 10);

        // Scrollable >6 skills Arsenal mapping
        for (int i = 0; i < 6; i++) {
            double yCenter = WhiteSpaceLayout.LEFT_CARD_Y0 + i * WhiteSpaceLayout.LEFT_CARD_PITCH + WhiteSpaceLayout.LEFT_CARD_H * 0.5;
            assertEquals(2 + i, WhiteSpaceLayout.hitLeftWing(140.0, yCenter, 9, 2));
        }
        assertEquals(-1, WhiteSpaceLayout.hitLeftWing(140.0, WhiteSpaceLayout.LEFT_CARD_Y0 + 4 * WhiteSpaceLayout.LEFT_CARD_PITCH + 20.0, 9, 5));
    }

    @Test
    void centerHubTopBarPillsNeverOverlapAndViewportMapsZeroToOne() {
        assertTrue(WhiteSpaceLayout.COORD_CAPSULE_X + WhiteSpaceLayout.COORD_CAPSULE_W + 6 <= WhiteSpaceLayout.MODE_PILL_X);
        assertTrue(WhiteSpaceLayout.MODE_PILL_X + WhiteSpaceLayout.MODE_PILL_W + 6 <= WhiteSpaceLayout.ZOOM_OUT_X);
        assertTrue(WhiteSpaceLayout.ZOOM_IN_X + WhiteSpaceLayout.ZOOM_BTN_W + 8 <= WhiteSpaceLayout.SAT_PILL_X);
        assertTrue(WhiteSpaceLayout.SAT_PILL_X + WhiteSpaceLayout.SAT_PILL_W <= WhiteSpaceLayout.CENTER_W - 10);

        double barMidY = WhiteSpaceLayout.TOP_BAR_Y + WhiteSpaceLayout.TOP_BAR_H * 0.5;
        assertEquals(CenterHitKind.COORD_X, WhiteSpaceLayout.hitCenterHub(50, barMidY));
        assertEquals(CenterHitKind.COORD_Y, WhiteSpaceLayout.hitCenterHub(134, barMidY));
        assertEquals(CenterHitKind.COORD_Z, WhiteSpaceLayout.hitCenterHub(213, barMidY));
        assertEquals(CenterHitKind.RECON_CENTER, WhiteSpaceLayout.hitCenterHub(296, barMidY));
        assertEquals(CenterHitKind.LIVE_3D_REFRESH, WhiteSpaceLayout.hitCenterHub(WhiteSpaceLayout.MODE_PILL_X + 24, barMidY));
        assertEquals(CenterHitKind.ZOOM_OUT, WhiteSpaceLayout.hitCenterHub(WhiteSpaceLayout.ZOOM_OUT_X + 10, barMidY));
        assertEquals(CenterHitKind.ZOOM_IN, WhiteSpaceLayout.hitCenterHub(WhiteSpaceLayout.ZOOM_IN_X + 10, barMidY));
        assertEquals(CenterHitKind.SAT_CAM, WhiteSpaceLayout.hitCenterHub(WhiteSpaceLayout.SAT_PILL_X + 40, barMidY));

        assertEquals(CenterHitKind.VIEWPORT, WhiteSpaceLayout.hitCenterHub(340, 260));
        assertEquals(0.0, WhiteSpaceLayout.viewportNormU(WhiteSpaceLayout.VIEWPORT_X), 1e-6);
        assertEquals(0.5, WhiteSpaceLayout.viewportNormU(WhiteSpaceLayout.VIEWPORT_X + WhiteSpaceLayout.VIEWPORT_W * 0.5), 1e-6);
        assertEquals(0.0, WhiteSpaceLayout.viewportNormV(WhiteSpaceLayout.VIEWPORT_Y), 1e-6);
        assertEquals(0.5, WhiteSpaceLayout.viewportNormV(WhiteSpaceLayout.VIEWPORT_Y + WhiteSpaceLayout.VIEWPORT_H * 0.5), 1e-6);
    }

    @Test
    void rightWingSlidersAndQuickTargetDirectoryHitCleanly() {
        boolean[] delMask = {false, true, true, true};
        assertEquals(RightHitKind.RESET_TUNING,
                WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.RESET_BTN_X + 20, WhiteSpaceLayout.RESET_BTN_Y + 9, 4, delMask).kind());
        assertEquals(RightHitKind.RANGE_MINUS,
                WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.RANGE_MINUS_X + 10, WhiteSpaceLayout.RANGE_STEP_Y + 8, 4, delMask).kind());
        assertEquals(RightHitKind.RANGE_PLUS,
                WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.RANGE_PLUS_X + 10, WhiteSpaceLayout.RANGE_STEP_Y + 8, 4, delMask).kind());
        assertEquals(RightHitKind.RANGE_VALUE_INPUT,
                WhiteSpaceLayout.hitRightWing(180, WhiteSpaceLayout.RANGE_STEP_Y + 8, 4, delMask).kind());
        assertEquals(RightHitKind.SLIDER_POWER,
                WhiteSpaceLayout.hitRightWing(160, WhiteSpaceLayout.RIGHT_SLIDER_Y0 + 24, 4, delMask).kind());
        assertEquals(RightHitKind.SLIDER_DAMAGE,
                WhiteSpaceLayout.hitRightWing(160, WhiteSpaceLayout.RIGHT_SLIDER_Y0 + WhiteSpaceLayout.RIGHT_SLIDER_PITCH + 16, 4, delMask).kind());
        assertEquals(RightHitKind.SLIDER_SPEED,
                WhiteSpaceLayout.hitRightWing(160, WhiteSpaceLayout.RIGHT_SLIDER_Y0 + 2 * WhiteSpaceLayout.RIGHT_SLIDER_PITCH + 16, 4, delMask).kind());
        assertEquals(RightHitKind.TOGGLE_BREAK_BLOCKS,
                WhiteSpaceLayout.hitRightWing(80, WhiteSpaceLayout.toggleRow1Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.TOGGLE_ERASE_ALL,
                WhiteSpaceLayout.hitRightWing(230, WhiteSpaceLayout.toggleRow1Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.TOGGLE_FILMS_ALL,
                WhiteSpaceLayout.hitRightWing(80, WhiteSpaceLayout.toggleRow2Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.TOGGLE_CUTSCENE,
                WhiteSpaceLayout.hitRightWing(230, WhiteSpaceLayout.toggleRow2Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.TOGGLE_PHOTOSENSITIVE,
                WhiteSpaceLayout.hitRightWing(80, WhiteSpaceLayout.toggleRow3Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.TOGGLE_LOCK_ACTIVE,
                WhiteSpaceLayout.hitRightWing(230, WhiteSpaceLayout.toggleRow3Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.TOGGLE_COOLDOWN,
                WhiteSpaceLayout.hitRightWing(80, WhiteSpaceLayout.toggleRow4Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.TOGGLE_CD_SCOPE,
                WhiteSpaceLayout.hitRightWing(230, WhiteSpaceLayout.toggleRow4Y(false) + 12, 4, null).kind());
        assertEquals(RightHitKind.SAVE_WP,
                WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.SAVE_WP_X + 35, WhiteSpaceLayout.saveWpY(false, false) + 12, 4, null).kind());

        RightHit row0 = WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.TARGET_DELETE_X + 10, WhiteSpaceLayout.TARGET_ROW_Y0 + 18, 4, delMask);
        assertEquals(RightHitKind.TARGET_SELECT, row0.kind());
        assertEquals(0, row0.index());

        RightHit row1Del = WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.TARGET_DELETE_X + 10, WhiteSpaceLayout.TARGET_ROW_Y0 + WhiteSpaceLayout.TARGET_ROW_PITCH + 18, 4, delMask);
        assertEquals(RightHitKind.TARGET_DELETE, row1Del.kind());
        assertEquals(1, row1Del.index());

        RightHit row1Sel = WhiteSpaceLayout.hitRightWing(120, WhiteSpaceLayout.TARGET_ROW_Y0 + WhiteSpaceLayout.TARGET_ROW_PITCH + 18, 4, delMask);
        assertEquals(RightHitKind.TARGET_SELECT, row1Sel.kind());
        assertEquals(1, row1Sel.index());
    }

    @Test
    void rightWingDynamicWidthAndColorSwatchesFitWithoutOverlap() {
        boolean[] delMask = {false, true, true, true};
        assertEquals(RightHitKind.SLIDER_WIDTH,
                WhiteSpaceLayout.hitRightWing(160, WhiteSpaceLayout.RIGHT_SLIDER_Y0 + 3 * WhiteSpaceLayout.RIGHT_SLIDER_PITCH + 16, 4, delMask, true, true, 7).kind());
        assertEquals(RightHitKind.TOGGLE_BREAK_BLOCKS,
                WhiteSpaceLayout.hitRightWing(80, WhiteSpaceLayout.toggleRow1Y(true) + 12, 4, delMask, true, true, 7).kind());
        assertEquals(RightHitKind.TOGGLE_CUTSCENE,
                WhiteSpaceLayout.hitRightWing(230, WhiteSpaceLayout.toggleRow2Y(true) + 12, 4, delMask, true, true, 7).kind());
        assertEquals(RightHitKind.TOGGLE_PHOTOSENSITIVE,
                WhiteSpaceLayout.hitRightWing(80, WhiteSpaceLayout.toggleRow3Y(true) + 12, 4, delMask, true, true, 7).kind());
        assertEquals(RightHitKind.TOGGLE_LOCK_ACTIVE,
                WhiteSpaceLayout.hitRightWing(230, WhiteSpaceLayout.toggleRow3Y(true) + 12, 4, delMask, true, true, 7).kind());
        assertEquals(RightHitKind.TOGGLE_COOLDOWN,
                WhiteSpaceLayout.hitRightWing(80, WhiteSpaceLayout.toggleRow4Y(true) + 12, 4, delMask, true, true, 7).kind());
        assertEquals(RightHitKind.TOGGLE_CD_SCOPE,
                WhiteSpaceLayout.hitRightWing(230, WhiteSpaceLayout.toggleRow4Y(true) + 12, 4, delMask, true, true, 7).kind());

        int cy = WhiteSpaceLayout.colorRowY(true);
        for (int i = 0; i < 7; i++) {
            double sx = WhiteSpaceLayout.COLOR_SWATCH_X0 + i * (WhiteSpaceLayout.COLOR_SWATCH_SIZE + WhiteSpaceLayout.COLOR_SWATCH_GAP) + 10.0;
            RightHit hit = WhiteSpaceLayout.hitRightWing(sx, cy + 11.0, 4, delMask, true, true, 7);
            assertEquals(RightHitKind.COLOR_SWATCH, hit.kind());
            assertEquals(i, hit.index());
        }
        assertEquals(RightHitKind.COLOR_HEX_INPUT,
                WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.COLOR_HEX_X + 20.0, cy + 11.0, 4, delMask, true, true, 7).kind());
        assertEquals(RightHitKind.SAVE_WP,
                WhiteSpaceLayout.hitRightWing(WhiteSpaceLayout.SAVE_WP_X + 35.0, WhiteSpaceLayout.saveWpY(true, true) + 11.0, 4, delMask, true, true, 7).kind());

        int worstBottom = WhiteSpaceLayout.targetRowY0(true, true)
                + (WhiteSpaceLayout.TARGET_VISIBLE_ROWS - 1) * WhiteSpaceLayout.TARGET_ROW_PITCH
                + WhiteSpaceLayout.TARGET_ROW_H;
        assertTrue(worstBottom <= WhiteSpaceLayout.RIGHT_H - 12, "Right Wing overflowed: bottom=" + worstBottom);
    }

    @Test
    void panelToLogicalRoundTripAnd48x48VoxelPacking() {
        PanelPlane center = ConsoleHubLayout.centerPanel(ConsoleHubLayout.computeBasis(BlockPos.ZERO, Direction.NORTH));
        double lx = WhiteSpaceLayout.panelToLogicalX(center, 0.0, WhiteSpaceLayout.CENTER_W);
        double ly = WhiteSpaceLayout.panelToLogicalY(center, 0.0, WhiteSpaceLayout.CENTER_H);
        assertEquals(WhiteSpaceLayout.CENTER_W * 0.5, lx, 1e-6);
        assertEquals(WhiteSpaceLayout.CENTER_H * 0.5, ly, 1e-6);
        assertEquals(0.0, WhiteSpaceLayout.logicalToPanelX(center, lx, WhiteSpaceLayout.CENTER_W), 1e-6);
        assertEquals(0.0, WhiteSpaceLayout.logicalToPanelY(center, ly, WhiteSpaceLayout.CENTER_H), 1e-6);

        int packed = ServerLive3DScanner.packVoxel(47, 27, 46, 12345);
        assertEquals(47, ServerLive3DScanner.unpackX(packed));
        assertEquals(27, ServerLive3DScanner.unpackY(packed));
        assertEquals(46, ServerLive3DScanner.unpackZ(packed));
        assertEquals(12345, ServerLive3DScanner.unpackPaletteIndex(packed));
    }
}

package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelPlane;
import net.minecraft.util.Mth;

/**
 * Pure logical-pixel layout & hit-testing specification for the 3 curved WhiteSpace Hub panels:
 * - Left Wing   (280 x 460 logical px -> rendered at 560 x 920 Retina FBO)
 * - Center Hub  (680 x 500 logical px -> rendered at 1360 x 1000 Retina FBO)
 * - Right Wing  (280 x 460 logical px -> rendered at 560 x 920 Retina FBO)
 */
public final class WhiteSpaceLayout {
    public static final int FBO_SCALE = 3;

    public static final int LEFT_W = 316;
    public static final int LEFT_H = 448;
    public static final int CENTER_W = 680;
    public static final int CENTER_H = 500;
    public static final int RIGHT_W = 316;
    public static final int RIGHT_H = 476;

    // Left Wing: 6 full-width Arsenal cards with enlarged 64x32 art + title + tier/cooldown (zero wasted bottom margin!)
    public static final int LEFT_CARD_X = 8;
    public static final int LEFT_CARD_W = 300;
    public static final int LEFT_CARD_H = 65;
    public static final int LEFT_CARD_Y0 = 38;
    public static final int LEFT_CARD_PITCH = 67;

    // Center Hub: Enlarged top telemetry + zoom strip & crisp 660x434 live viewport
    public static final int TOP_BAR_Y = 8;
    public static final int TOP_BAR_H = 42;

    public static final int COORD_CAPSULE_X = 10;
    public static final int COORD_CAPSULE_W = 314;
    public static final int COORD_X_END = 98;
    public static final int COORD_Y_END = 192;
    public static final int COORD_Z_END = 272;
    public static final int COORD_RECON_END = 324;

    public static final int MODE_PILL_X = 332;
    public static final int MODE_PILL_W = 104;

    public static final int ZOOM_OUT_X = 444;
    public static final int ZOOM_BTN_W = 30;
    public static final int ZOOM_READOUT_X = 478;
    public static final int ZOOM_READOUT_W = 48;
    public static final int ZOOM_IN_X = 530;

    public static final int SAT_PILL_X = 568;
    public static final int SAT_PILL_W = 102;

    public static final int VIEWPORT_X = 10;
    public static final int VIEWPORT_Y = 56;
    public static final int VIEWPORT_W = 660;
    public static final int VIEWPORT_H = 434;

    // Right Wing: Header [RESET] + 3-4 Sliders + 4 Toggle Rows + Color Swatches + 4 Target Rows + Telemetry Footer
    public static final int RESET_BTN_X = 146;
    public static final int RESET_BTN_Y = 11;
    public static final int RESET_BTN_W = 56;
    public static final int RESET_BTN_H = 20;

    public static final int RIGHT_SLIDER_X = 10;
    public static final int RIGHT_SLIDER_W = 296;
    public static final int RIGHT_SLIDER_H = 31;
    public static final int RIGHT_SLIDER_Y0 = 38;
    public static final int RIGHT_SLIDER_PITCH = 31;
    public static final int RIGHT_TRACK_X0 = 12;
    public static final int RIGHT_TRACK_X1 = 304;

    public static final int RANGE_STEP_Y = 38;
    public static final int RANGE_STEP_H = 16;
    public static final int RANGE_MINUS_X = 10;
    public static final int RANGE_PLUS_X = 286;
    public static final int RANGE_STEP_W = 20;
    public static final int RANGE_VALUE_X0 = 108;
    public static final int RANGE_VALUE_X1 = 282;

    public static final int TOGGLE_ROW_H = 22;
    public static final int TOGGLE_BREAK_X = 10;
    public static final int TOGGLE_BREAK_W = 145;
    public static final int TOGGLE_ERASE_X = 161;
    public static final int TOGGLE_ERASE_W = 145;
    public static final int TOGGLE_FILMS_X = 10;
    public static final int TOGGLE_FILMS_W = 145;
    public static final int TOGGLE_CUTSCENE_X = 161;
    public static final int TOGGLE_CUTSCENE_W = 145;
    public static final int TOGGLE_PHOTO_X = 10;
    public static final int TOGGLE_PHOTO_W = 145;
    public static final int TOGGLE_LOCK_ACTIVE_X = 161;
    public static final int TOGGLE_LOCK_ACTIVE_W = 145;
    public static final int TOGGLE_COOLDOWN_X = 10;
    public static final int TOGGLE_COOLDOWN_W = 145;
    public static final int TOGGLE_CD_SCOPE_X = 161;
    public static final int TOGGLE_CD_SCOPE_W = 145;

    public static final int COLOR_ROW_H = 20;
    public static final int COLOR_SWATCH_X0 = 10;
    public static final int COLOR_SWATCH_SIZE = 24;
    public static final int COLOR_SWATCH_GAP = 4;
    public static final int COLOR_MAX_SWATCHES = 7;
    public static final int COLOR_HEX_X = 212;
    public static final int COLOR_HEX_W = 94;

    public static final int TOGGLE_ROW_Y = toggleRow1Y(false);
    public static final int RIGHT_RULE_Y = rightRuleY(false, false);
    public static final int SAVE_WP_X = 204;
    public static final int SAVE_WP_Y = saveWpY(false, false);
    public static final int SAVE_WP_W = 102;
    public static final int SAVE_WP_H = 21;

    public static final int TARGET_ROW_X = 10;
    public static final int TARGET_ROW_W = 296;
    public static final int TARGET_ROW_H = 34;
    public static final int TARGET_ROW_Y0 = targetRowY0(false, false);
    public static final int TARGET_ROW_PITCH = 36;
    public static final int TARGET_VISIBLE_ROWS = 4;
    public static final int TARGET_DELETE_X = 276;

    private WhiteSpaceLayout() {
    }

    public static int toggleRow1Y(boolean hasWidth) {
        return hasWidth ? 164 : 134;
    }

    public static int toggleRow2Y(boolean hasWidth) {
        return toggleRow1Y(hasWidth) + 24;
    }

    public static int toggleRow3Y(boolean hasWidth) {
        return toggleRow2Y(hasWidth) + 24;
    }

    public static int toggleRow4Y(boolean hasWidth) {
        return toggleRow3Y(hasWidth) + 24;
    }

    public static int colorRowY(boolean hasWidth) {
        return toggleRow4Y(hasWidth) + 25;
    }

    public static int rightRuleY(boolean hasWidth, boolean colorPicker) {
        return colorPicker ? colorRowY(hasWidth) + 23 : toggleRow4Y(hasWidth) + 25;
    }

    public static int saveWpY(boolean hasWidth, boolean colorPicker) {
        return rightRuleY(hasWidth, colorPicker) + 4;
    }

    public static int targetRowY0(boolean hasWidth, boolean colorPicker) {
        return saveWpY(hasWidth, colorPicker) + 24;
    }

    public enum CenterHitKind {
        NONE,
        COORD_X,
        COORD_Y,
        COORD_Z,
        RECON_CENTER,
        LIVE_3D_REFRESH,
        ZOOM_OUT,
        ZOOM_IN,
        SAT_CAM,
        VIEWPORT
    }

    public enum RightHitKind {
        NONE,
        RESET_TUNING,
        RANGE_MINUS,
        RANGE_PLUS,
        RANGE_VALUE_INPUT,
        SLIDER_POWER,
        SLIDER_DAMAGE,
        SLIDER_SPEED,
        SLIDER_WIDTH,
        TOGGLE_BREAK_BLOCKS,
        TOGGLE_ERASE_ALL,
        TOGGLE_FILMS_ALL,
        TOGGLE_CUTSCENE,
        TOGGLE_PHOTOSENSITIVE,
        TOGGLE_LOCK_ACTIVE,
        TOGGLE_COOLDOWN,
        TOGGLE_CD_SCOPE,
        COLOR_SWATCH,
        COLOR_HEX_INPUT,
        SAVE_WP,
        TARGET_SELECT,
        TARGET_DELETE
    }

    public record RightHit(RightHitKind kind, int index) {
    }

    public static double panelToLogicalX(PanelPlane plane, double px, int logicalW) {
        return Mth.clamp(((px + plane.halfWidth()) / (2.0 * plane.halfWidth())) * logicalW, 0.0, logicalW);
    }

    public static double panelToLogicalY(PanelPlane plane, double py, int logicalH) {
        return Mth.clamp(((plane.halfHeight() - py) / (2.0 * plane.halfHeight())) * logicalH, 0.0, logicalH);
    }

    public static double logicalToPanelX(PanelPlane plane, double lx, int logicalW) {
        return (lx / logicalW) * (2.0 * plane.halfWidth()) - plane.halfWidth();
    }

    public static double logicalToPanelY(PanelPlane plane, double ly, int logicalH) {
        return plane.halfHeight() - (ly / logicalH) * (2.0 * plane.halfHeight());
    }

    public static int hitLeftWing(double lx, double ly, int skillCount) {
        return hitLeftWing(lx, ly, skillCount, 0);
    }

    public static int hitLeftWing(double lx, double ly, int skillCount, int scrollOffset) {
        if (lx < LEFT_CARD_X || lx > LEFT_CARD_X + LEFT_CARD_W) {
            return -1;
        }
        int safeOff = Math.max(0, scrollOffset);
        int max = Math.min(6, Math.max(0, skillCount - safeOff));
        for (int i = 0; i < max; i++) {
            double y0 = LEFT_CARD_Y0 + i * LEFT_CARD_PITCH;
            if (ly >= y0 && ly <= y0 + LEFT_CARD_H) {
                return safeOff + i;
            }
        }
        return -1;
    }

    public static CenterHitKind hitCenterHub(double lx, double ly) {
        if (ly >= TOP_BAR_Y && ly <= TOP_BAR_Y + TOP_BAR_H) {
            if (lx >= COORD_CAPSULE_X && lx <= COORD_CAPSULE_X + COORD_CAPSULE_W) {
                if (lx <= COORD_X_END) return CenterHitKind.COORD_X;
                if (lx <= COORD_Y_END) return CenterHitKind.COORD_Y;
                if (lx <= COORD_Z_END) return CenterHitKind.COORD_Z;
                return CenterHitKind.RECON_CENTER;
            }
            if (lx >= MODE_PILL_X && lx <= MODE_PILL_X + MODE_PILL_W) {
                return CenterHitKind.LIVE_3D_REFRESH;
            }
            if (lx >= ZOOM_OUT_X && lx <= ZOOM_OUT_X + ZOOM_BTN_W) {
                return CenterHitKind.ZOOM_OUT;
            }
            if (lx >= ZOOM_IN_X && lx <= ZOOM_IN_X + ZOOM_BTN_W) {
                return CenterHitKind.ZOOM_IN;
            }
            if (lx >= SAT_PILL_X && lx <= SAT_PILL_X + SAT_PILL_W) {
                return CenterHitKind.SAT_CAM;
            }
        }
        if (lx >= VIEWPORT_X && lx <= VIEWPORT_X + VIEWPORT_W
                && ly >= VIEWPORT_Y && ly <= VIEWPORT_Y + VIEWPORT_H) {
            return CenterHitKind.VIEWPORT;
        }
        return CenterHitKind.NONE;
    }

    public static RightHit hitRightWing(double lx, double ly, int visibleRows, boolean[] rowDeletable) {
        return hitRightWing(lx, ly, visibleRows, rowDeletable, false, false, COLOR_MAX_SWATCHES);
    }

    public static RightHit hitRightWing(
            double lx,
            double ly,
            int visibleRows,
            boolean[] rowDeletable,
            boolean hasWidth,
            boolean colorPicker,
            int swatchCount
    ) {
        if (lx >= RESET_BTN_X && lx <= RESET_BTN_X + RESET_BTN_W
                && ly >= RESET_BTN_Y && ly <= RESET_BTN_Y + RESET_BTN_H) {
            return new RightHit(RightHitKind.RESET_TUNING, -1);
        }
        if (ly >= RANGE_STEP_Y && ly <= RANGE_STEP_Y + RANGE_STEP_H) {
            if (lx >= RANGE_MINUS_X && lx <= RANGE_MINUS_X + RANGE_STEP_W) {
                return new RightHit(RightHitKind.RANGE_MINUS, -1);
            }
            if (lx >= RANGE_PLUS_X && lx <= RANGE_PLUS_X + RANGE_STEP_W) {
                return new RightHit(RightHitKind.RANGE_PLUS, -1);
            }
            if (lx >= RANGE_VALUE_X0 && lx <= RANGE_VALUE_X1) {
                return new RightHit(RightHitKind.RANGE_VALUE_INPUT, -1);
            }
        }
        int sliderCount = hasWidth ? 4 : 3;
        if (lx >= RIGHT_SLIDER_X && lx <= RIGHT_SLIDER_X + RIGHT_SLIDER_W) {
            for (int i = 0; i < sliderCount; i++) {
                double y0 = RIGHT_SLIDER_Y0 + i * RIGHT_SLIDER_PITCH;
                if (ly >= y0 && ly <= y0 + RIGHT_SLIDER_H) {
                    RightHitKind k = switch (i) {
                        case 0 -> RightHitKind.SLIDER_POWER;
                        case 1 -> RightHitKind.SLIDER_DAMAGE;
                        case 2 -> RightHitKind.SLIDER_SPEED;
                        default -> RightHitKind.SLIDER_WIDTH;
                    };
                    return new RightHit(k, i);
                }
            }
        }
        int row1Y = toggleRow1Y(hasWidth);
        if (ly >= row1Y && ly <= row1Y + TOGGLE_ROW_H) {
            if (lx >= TOGGLE_BREAK_X && lx <= TOGGLE_BREAK_X + TOGGLE_BREAK_W) {
                return new RightHit(RightHitKind.TOGGLE_BREAK_BLOCKS, -1);
            }
            if (lx >= TOGGLE_ERASE_X && lx <= TOGGLE_ERASE_X + TOGGLE_ERASE_W) {
                return new RightHit(RightHitKind.TOGGLE_ERASE_ALL, -1);
            }
        }
        int row2Y = toggleRow2Y(hasWidth);
        if (ly >= row2Y && ly <= row2Y + TOGGLE_ROW_H) {
            if (lx >= TOGGLE_FILMS_X && lx <= TOGGLE_FILMS_X + TOGGLE_FILMS_W) {
                return new RightHit(RightHitKind.TOGGLE_FILMS_ALL, -1);
            }
            if (lx >= TOGGLE_CUTSCENE_X && lx <= TOGGLE_CUTSCENE_X + TOGGLE_CUTSCENE_W) {
                return new RightHit(RightHitKind.TOGGLE_CUTSCENE, -1);
            }
        }
        int row3Y = toggleRow3Y(hasWidth);
        if (ly >= row3Y && ly <= row3Y + TOGGLE_ROW_H) {
            if (lx >= TOGGLE_PHOTO_X && lx <= TOGGLE_PHOTO_X + TOGGLE_PHOTO_W) {
                return new RightHit(RightHitKind.TOGGLE_PHOTOSENSITIVE, -1);
            }
            if (lx >= TOGGLE_LOCK_ACTIVE_X && lx <= TOGGLE_LOCK_ACTIVE_X + TOGGLE_LOCK_ACTIVE_W) {
                return new RightHit(RightHitKind.TOGGLE_LOCK_ACTIVE, -1);
            }
        }
        int row4Y = toggleRow4Y(hasWidth);
        if (ly >= row4Y && ly <= row4Y + TOGGLE_ROW_H) {
            if (lx >= TOGGLE_COOLDOWN_X && lx <= TOGGLE_COOLDOWN_X + TOGGLE_COOLDOWN_W) {
                return new RightHit(RightHitKind.TOGGLE_COOLDOWN, -1);
            }
            if (lx >= TOGGLE_CD_SCOPE_X && lx <= TOGGLE_CD_SCOPE_X + TOGGLE_CD_SCOPE_W) {
                return new RightHit(RightHitKind.TOGGLE_CD_SCOPE, -1);
            }
        }
        if (colorPicker) {
            int cy = colorRowY(hasWidth);
            if (ly >= cy && ly <= cy + COLOR_ROW_H) {
                int swCount = Math.min(COLOR_MAX_SWATCHES, Math.max(0, swatchCount));
                for (int i = 0; i < swCount; i++) {
                    int sx0 = COLOR_SWATCH_X0 + i * (COLOR_SWATCH_SIZE + COLOR_SWATCH_GAP);
                    if (lx >= sx0 && lx <= sx0 + COLOR_SWATCH_SIZE) {
                        return new RightHit(RightHitKind.COLOR_SWATCH, i);
                    }
                }
                if (lx >= COLOR_HEX_X && lx <= COLOR_HEX_X + COLOR_HEX_W) {
                    return new RightHit(RightHitKind.COLOR_HEX_INPUT, -1);
                }
            }
        }
        int saveY = saveWpY(hasWidth, colorPicker);
        if (lx >= SAVE_WP_X && lx <= SAVE_WP_X + SAVE_WP_W
                && ly >= saveY && ly <= saveY + SAVE_WP_H) {
            return new RightHit(RightHitKind.SAVE_WP, -1);
        }
        if (lx >= TARGET_ROW_X && lx <= TARGET_ROW_X + TARGET_ROW_W) {
            int maxRows = Math.min(TARGET_VISIBLE_ROWS, Math.max(0, visibleRows));
            int ty0 = targetRowY0(hasWidth, colorPicker);
            for (int r = 0; r < maxRows; r++) {
                double y0 = ty0 + r * TARGET_ROW_PITCH;
                if (ly >= y0 && ly <= y0 + TARGET_ROW_H) {
                    boolean canDel = rowDeletable != null && r < rowDeletable.length && rowDeletable[r];
                    if (canDel && lx >= TARGET_DELETE_X) {
                        return new RightHit(RightHitKind.TARGET_DELETE, r);
                    }
                    return new RightHit(RightHitKind.TARGET_SELECT, r);
                }
            }
        }
        return new RightHit(RightHitKind.NONE, -1);
    }

    public static double viewportNormU(double lx) {
        return Mth.clamp((lx - VIEWPORT_X) / VIEWPORT_W, 0.0, 0.9999);
    }

    public static double viewportNormV(double ly) {
        return Mth.clamp((ly - VIEWPORT_Y) / VIEWPORT_H, 0.0, 0.9999);
    }

    public static float sliderNormFromLogicalX(double lx) {
        return (float) Mth.clamp((lx - RIGHT_TRACK_X0) / (RIGHT_TRACK_X1 - RIGHT_TRACK_X0), 0.0, 1.0);
    }
}

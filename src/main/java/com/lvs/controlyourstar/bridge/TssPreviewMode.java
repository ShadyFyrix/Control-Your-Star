package com.lvs.controlyourstar.bridge;

import java.util.Locale;

/**
 * Pure classification of The Shooting Star orbital strike modes for SAT CAM & tactical radar previews.
 * Matches each mode's real impact geometry instead of a generic decorative ring.
 */
public enum TssPreviewMode {
    RAILGUN(0, false),
    MERIDIAN(1, false),
    GUNGNIR(2, false),
    SEVEN_STARS(3, true),
    TESSERACT(4, true),
    GRAVITIA(5, false);

    /**
     * Normalized 7-node Big Dipper constellation offsets within [-0.5, +0.5].
     * Edges connect the bowl (0-1-2-3-0) and handle (3-4-5-6).
     */
    public static final float[][] BIG_DIPPER_NODES = {
            {-0.42f, -0.22f}, // 0: Dubhe
            {-0.40f,  0.08f}, // 1: Merak
            {-0.12f,  0.14f}, // 2: Phecda
            {-0.08f, -0.10f}, // 3: Megrez
            { 0.14f, -0.14f}, // 4: Alioth
            { 0.30f, -0.04f}, // 5: Mizar
            { 0.46f,  0.12f}  // 6: Alkaid
    };

    private final int shaderId;
    private final boolean spanIsDiameter;

    TssPreviewMode(int shaderId, boolean spanIsDiameter) {
        this.shaderId = shaderId;
        this.spanIsDiameter = spanIsDiameter;
    }

    public int shaderId() {
        return shaderId;
    }

    public boolean spanIsDiameter() {
        return spanIsDiameter;
    }

    public static TssPreviewMode fromSkillId(String skillId) {
        if (skillId == null || skillId.isBlank()) {
            return RAILGUN;
        }
        return switch (skillId.toLowerCase(Locale.ROOT)) {
            case "meridian" -> MERIDIAN;
            case "gungnir" -> GUNGNIR;
            case "seven_stars" -> SEVEN_STARS;
            case "tesseract" -> TESSERACT;
            case "gravitia" -> GRAVITIA;
            default -> RAILGUN;
        };
    }
}

package com.lvs.controlyourstar.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Shared zoom limits and safe surface-clearance math for {@link com.lvs.controlyourstar.client.camera.ClientSatelliteCamera}
 * and console 3D viewport zoom persistence.
 */
public final class SatCamPipRenderer {
    public static final float MIN_ZOOM = 0.65f;
    public static final float MAX_ZOOM = 2.80f;
    public static final double MIN_CLEARANCE_ABOVE_SURFACE = 26.0;
    public static final double MAX_SAFE_CAM_Y = 178.0;

    private static float targetZoom = 1.0f;

    private SatCamPipRenderer() {
    }

    public static float clampZoom(float value) {
        return Mth.clamp(value, MIN_ZOOM, MAX_ZOOM);
    }

    public static int stabilizeSurfaceY(int currentBaseY, int sampledSurfaceY, boolean snapImmediate) {
        if (snapImmediate || Math.abs(sampledSurfaceY - currentBaseY) > 8) {
            return sampledSurfaceY;
        }
        return currentBaseY;
    }

    public static double computeSafeCamY(int safeSurfaceY, float zoomValue, int minBuildHeight, int maxBuildHeight) {
        double desiredOffset = 62.0 / Math.pow(Math.max(MIN_ZOOM, zoomValue), 0.58);
        double minAlt = Math.max(minBuildHeight + MIN_CLEARANCE_ABOVE_SURFACE, safeSurfaceY + MIN_CLEARANCE_ABOVE_SURFACE);
        double normalCeiling = Math.min(safeSurfaceY + 94.0, MAX_SAFE_CAM_Y);
        double maxAlt = Math.max(minAlt, Math.min(maxBuildHeight + 48.0, normalCeiling));
        return Mth.clamp(safeSurfaceY + desiredOffset, minAlt, maxAlt);
    }

    /**
     * Always resolves the maximum sky-exposed terrain surface in a 3x3 neighborhood around (wx, wz)
     * regardless of {@code autoY} or low cave {@code fallbackY}, guaranteeing the orbital camera
     * never clips underground into caves or hillsides.
     */
    public static int resolveSafeCameraSurfaceY(double wx, double wz, int fallbackY) {
        Minecraft mc = Minecraft.getInstance();
        int bx = Mth.floor(wx);
        int bz = Mth.floor(wz);
        int maxSurface = Math.max(fallbackY, 64);
        if (mc != null && mc.level != null) {
            int minBuild = mc.level.getMinBuildHeight();
            boolean sampled = false;
            int highest = minBuild;
            for (int dx = -8; dx <= 8; dx += 8) {
                for (int dz = -8; dz <= 8; dz += 8) {
                    int sx = bx + dx;
                    int sz = bz + dz;
                    if (mc.level.hasChunk(SectionPos.blockToSectionCoord(sx), SectionPos.blockToSectionCoord(sz))) {
                        int h = mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, sx, sz);
                        if (h > minBuild) {
                            highest = Math.max(highest, h);
                            sampled = true;
                        }
                    }
                }
            }
            if (sampled) {
                maxSurface = Math.max(highest, minBuild + 4);
            }
        }
        return maxSurface;
    }

    public static float getTargetZoom() {
        return targetZoom;
    }

    public static void setZoom(float value) {
        targetZoom = clampZoom(value);
    }

    public static void adjustZoom(float delta) {
        setZoom(targetZoom + delta);
    }
}

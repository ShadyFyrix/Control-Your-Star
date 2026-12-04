package com.lvs.controlyourstar.map;

public final class MapMath {
    public static final int TILE_SIZE = 64;

    private MapMath() {
    }

    public static int clampScale(int scale) {
        if (scale <= 1) return 1;
        if (scale <= 2) return 2;
        if (scale <= 4) return 4;
        return 8;
    }

    public static int nextZoomIn(int scale) {
        return switch (clampScale(scale)) {
            case 8 -> 4;
            case 4 -> 2;
            default -> 1;
        };
    }

    public static int nextZoomOut(int scale) {
        return switch (clampScale(scale)) {
            case 1 -> 2;
            case 2 -> 4;
            default -> 8;
        };
    }

    public static int pixelToWorldX(int centerX, int scale, int px) {
        return centerX + (px - TILE_SIZE / 2) * scale;
    }

    public static int pixelToWorldZ(int centerZ, int scale, int pz) {
        return centerZ + (pz - TILE_SIZE / 2) * scale;
    }

    public static double normToWorldX(int centerX, int scale, double uNorm) {
        return centerX + (uNorm - 0.5) * TILE_SIZE * scale;
    }

    public static double normToWorldZ(int centerZ, int scale, double vNorm) {
        return centerZ + (vNorm - 0.5) * TILE_SIZE * scale;
    }

    public static double worldToNormX(int centerX, int scale, double wx) {
        return ((wx - centerX) / (double) (TILE_SIZE * scale)) + 0.5;
    }

    public static double worldToNormZ(int centerZ, int scale, double wz) {
        return ((wz - centerZ) / (double) (TILE_SIZE * scale)) + 0.5;
    }
}

package com.lvs.controlyourstar.map;

/**
 * Pure geometry helpers for projecting Rimulib Wards onto tactical 2D radar tiles.
 */
public final class WardRadarMath {
    private WardRadarMath() {
    }

    /**
     * Checks whether a horizontal circular ward intersects an axis-aligned radar tile bounding box.
     */
    public static boolean intersectsBounds(
            double cx,
            double cz,
            double radius,
            int minWx,
            int maxWx,
            int minWz,
            int maxWz
    ) {
        if (radius < 0.0) {
            return false;
        }
        double minX = Math.min(minWx, maxWx);
        double maxX = Math.max(minWx, maxWx);
        double minZ = Math.min(minWz, maxWz);
        double maxZ = Math.max(minWz, maxWz);

        double closestX = Math.max(minX, Math.min(maxX, cx));
        double closestZ = Math.max(minZ, Math.min(maxZ, cz));
        double dx = cx - closestX;
        double dz = cz - closestZ;
        return dx * dx + dz * dz <= radius * radius;
    }

    /**
     * Checks whether a target coordinate lies horizontally inside a circular ward footprint.
     */
    public static boolean containsHorizontal(double cx, double cz, double radius, double tx, double tz) {
        if (radius < 0.0) {
            return false;
        }
        double dx = tx - cx;
        double dz = tz - cz;
        return dx * dx + dz * dz <= radius * radius;
    }
}

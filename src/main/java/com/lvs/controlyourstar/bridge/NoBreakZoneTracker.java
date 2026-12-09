package com.lvs.controlyourstar.bridge;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

/**
 * Tracks temporary server-side terrain preservation zones created when an operator launches
 * an orbital strike with {@code Break Blocks = OFF}. Entities inside the zone still take full
 * orbital damage / erasure while Rimulib terrain carving is cleanly suppressed.
 */
public final class NoBreakZoneTracker {
    public record Zone(String dimension, double cx, double cz, double radius, long expiresGameTime) {
    }

    private static final List<Zone> ZONES = new ArrayList<>();

    private NoBreakZoneTracker() {
    }

    public static void registerZone(ServerLevel level, double cx, double cz, double radius, int durationTicks) {
        if (level == null) {
            return;
        }
        String dim = level.dimension().identifier().toString();
        long expires = level.getGameTime() + Math.max(40L, durationTicks);
        registerZone(dim, cx, cz, radius, expires);
    }

    public static void registerZone(String dimension, double cx, double cz, double radius, long expiresGameTime) {
        if (dimension == null || dimension.isEmpty()) {
            return;
        }
        double safeRadius = Math.max(8.0, radius);
        synchronized (ZONES) {
            ZONES.add(new Zone(dimension, cx, cz, safeRadius, expiresGameTime));
        }
    }

    public static boolean isChunkProtected(ServerLevel level, ChunkPos cp) {
        if (level == null || cp == null) {
            return false;
        }
        return isPointProtected(
                level.dimension().identifier().toString(),
                level.getGameTime(),
                cp.getMiddleBlockX() + 0.5,
                cp.getMiddleBlockZ() + 0.5,
                16.0
        );
    }

    public static boolean isPosProtected(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        return isPointProtected(
                level.dimension().identifier().toString(),
                level.getGameTime(),
                pos.getX() + 0.5,
                pos.getZ() + 0.5,
                2.0
        );
    }

    public static boolean isAnyChunkProtected(ServerLevel level, List<ChunkPos> chunks) {
        if (level == null || chunks == null || chunks.isEmpty()) {
            return false;
        }
        String dim = level.dimension().identifier().toString();
        long now = level.getGameTime();
        int n = chunks.size();
        int step = Math.max(1, n / 16);
        int minBx = Integer.MAX_VALUE;
        int maxBx = Integer.MIN_VALUE;
        int minBz = Integer.MAX_VALUE;
        int maxBz = Integer.MIN_VALUE;

        for (int i = 0; i < n; i++) {
            ChunkPos cp = chunks.get(i);
            if (cp == null) continue;
            int bx0 = cp.getMinBlockX();
            int bx1 = cp.getMaxBlockX();
            int bz0 = cp.getMinBlockZ();
            int bz1 = cp.getMaxBlockZ();
            if (bx0 < minBx) minBx = bx0;
            if (bx1 > maxBx) maxBx = bx1;
            if (bz0 < minBz) minBz = bz0;
            if (bz1 > maxBz) maxBz = bz1;
            if ((i % step == 0 || i == n - 1)
                    && isPointProtected(dim, now, cp.getMiddleBlockX() + 0.5, cp.getMiddleBlockZ() + 0.5, 16.0)) {
                return true;
            }
        }
        if (minBx <= maxBx && minBz <= maxBz) {
            return isBoxProtected(dim, now, minBx, maxBx, minBz, maxBz, 32.0);
        }
        return false;
    }

    public static boolean isAnyPosProtected(ServerLevel level, Collection<BlockPos> positions) {
        if (level == null || positions == null || positions.isEmpty()) {
            return false;
        }
        String dim = level.dimension().identifier().toString();
        long now = level.getGameTime();
        int n = positions.size();
        int step = Math.max(1, n / 16);
        int idx = 0;
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : positions) {
            if (pos != null) {
                if (pos.getX() < minX) minX = pos.getX();
                if (pos.getX() > maxX) maxX = pos.getX();
                if (pos.getZ() < minZ) minZ = pos.getZ();
                if (pos.getZ() > maxZ) maxZ = pos.getZ();
                if ((idx == 0 || idx == n - 1 || idx % step == 0)
                        && isPointProtected(dim, now, pos.getX() + 0.5, pos.getZ() + 0.5, 2.0)) {
                    return true;
                }
            }
            idx++;
        }
        if (minX <= maxX && minZ <= maxZ) {
            return isBoxProtected(dim, now, minX, maxX, minZ, maxZ, 16.0);
        }
        return false;
    }

    public static boolean isBoxProtected(
            String dimension,
            long nowGameTime,
            double minX,
            double maxX,
            double minZ,
            double maxZ,
            double margin
    ) {
        if (dimension == null || dimension.isEmpty()) {
            return false;
        }
        synchronized (ZONES) {
            if (ZONES.isEmpty()) {
                return false;
            }
            Iterator<Zone> it = ZONES.iterator();
            while (it.hasNext()) {
                Zone zEntry = it.next();
                if (nowGameTime > zEntry.expiresGameTime()) {
                    it.remove();
                    continue;
                }
                if (zEntry.dimension().equals(dimension)) {
                    double clampedX = Math.max(minX, Math.min(maxX, zEntry.cx()));
                    double clampedZ = Math.max(minZ, Math.min(maxZ, zEntry.cz()));
                    double dx = zEntry.cx() - clampedX;
                    double dz = zEntry.cz() - clampedZ;
                    double r = zEntry.radius() + Math.max(0.0, margin);
                    if (dx * dx + dz * dz <= r * r) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    public static boolean isPointProtected(String dimension, long nowGameTime, double x, double z, double margin) {
        if (dimension == null || dimension.isEmpty()) {
            return false;
        }
        synchronized (ZONES) {
            if (ZONES.isEmpty()) {
                return false;
            }
            Iterator<Zone> it = ZONES.iterator();
            while (it.hasNext()) {
                Zone zEntry = it.next();
                if (nowGameTime > zEntry.expiresGameTime()) {
                    it.remove();
                    continue;
                }
                if (zEntry.dimension().equals(dimension)) {
                    double dx = x - zEntry.cx();
                    double dz = z - zEntry.cz();
                    double r = zEntry.radius() + Math.max(0.0, margin);
                    if (dx * dx + dz * dz <= r * r) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    public static void clearAll() {
        synchronized (ZONES) {
            ZONES.clear();
        }
    }
}

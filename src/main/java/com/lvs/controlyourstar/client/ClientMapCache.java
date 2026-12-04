package com.lvs.controlyourstar.client;

import com.lvs.controlyourstar.map.MapMath;
import com.lvs.controlyourstar.map.WardRadarMath;
import com.lvs.controlyourstar.network.S2CMapTilePacket;

import java.util.Collections;
import java.util.List;

/**
 * Client-side 64x64 tactical map elevation, color, and radar blip cache from server fallback tiles.
 */
public final class ClientMapCache {
    private int centerX;
    private int centerZ;
    private int scale = 2;
    private int size = MapMath.TILE_SIZE;
    private int[] argbPixels = new int[MapMath.TILE_SIZE * MapMath.TILE_SIZE];
    private short[] heights = new short[MapMath.TILE_SIZE * MapMath.TILE_SIZE];
    private List<S2CMapTilePacket.PlayerBlip> playerBlips = Collections.emptyList();
    private List<S2CMapTilePacket.WardBlip> wardBlips = Collections.emptyList();
    private boolean hasData = false;
    private int updateVersion = 0;

    public void updateFromPacket(S2CMapTilePacket pkt) {
        this.centerX = pkt.centerX();
        this.centerZ = pkt.centerZ();
        this.scale = pkt.scale();
        this.size = pkt.size();
        this.argbPixels = pkt.argbPixels();
        this.heights = pkt.heights();
        this.playerBlips = pkt.playerBlips();
        this.wardBlips = pkt.wardBlips() != null ? pkt.wardBlips() : Collections.emptyList();
        this.hasData = true;
        this.updateVersion++;
    }

    public List<S2CMapTilePacket.PlayerBlip> getPlayerBlips() {
        return playerBlips;
    }

    public List<S2CMapTilePacket.WardBlip> getWardBlips() {
        return wardBlips;
    }

    public boolean isTargetInWard(int wx, int wz) {
        for (S2CMapTilePacket.WardBlip wb : wardBlips) {
            if (WardRadarMath.containsHorizontal(wb.x() + 0.5, wb.z() + 0.5, wb.radius(), wx + 0.5, wz + 0.5)) {
                return true;
            }
        }
        return false;
    }

    public int getUpdateVersion() {
        return updateVersion;
    }

    public int sampleWorldArgb(int wx, int wz) {
        if (!hasData || argbPixels == null || size <= 0 || scale <= 0) {
            return 0;
        }
        int halfSpan = (size * scale) / 2;
        int px = Math.floorDiv(wx - (centerX - halfSpan), scale);
        int pz = Math.floorDiv(wz - (centerZ - halfSpan), scale);
        if (px < 0 || px >= size || pz < 0 || pz >= size) {
            return 0;
        }
        int idx = pz * size + px;
        return idx < argbPixels.length ? argbPixels[idx] : 0;
    }

    public int sampleWorldHeight(int wx, int wz, int fallbackY) {
        if (!hasData || heights == null || size <= 0 || scale <= 0) {
            return fallbackY;
        }
        int halfSpan = (size * scale) / 2;
        int px = Math.floorDiv(wx - (centerX - halfSpan), scale);
        int pz = Math.floorDiv(wz - (centerZ - halfSpan), scale);
        if (px < 0 || px >= size || pz < 0 || pz >= size) {
            return fallbackY;
        }
        int idx = pz * size + px;
        return idx < heights.length ? heights[idx] : fallbackY;
    }
}

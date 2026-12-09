package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.client.ClientConsoleState;
import com.lvs.controlyourstar.client.ClientMapCache;
import com.lvs.controlyourstar.network.S2CLive3DPacket;
import com.lvs.controlyourstar.network.S2CMapTilePacket;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 60 FPS client-side 2D/Heightmap Tactical Map Cache for the 3D Orbital Console.
 * Scans already-loaded client chunks incrementally (max 4 chunks/frame into a 512-chunk LRU cache),
 * applies topographic height shading & water depth tinting, seamlessly composites far-sector
 * {@link ClientMapCache} tiles where unloaded, and uploads a crisp 328x218 {@link DynamicTexture}
 * only when dirty.
 */
public final class LiveTacticalMapRenderer {
    public static final ResourceLocation TEXTURE_ID = ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "live_tactical_map");

    public static final int MAP_W = 328;
    public static final int MAP_H = 218;
    public static final float MIN_ZOOM = 0.15f;
    public static final float MAX_ZOOM = 4.0f;
    public static final float DEFAULT_ZOOM = 0.50f;
    public static final double BASE_BLOCKS_PER_PIXEL = 0.65;

    private static final int MAX_CACHED_CHUNKS = 512;
    private static final int MAX_CHUNKS_SCANNED_PER_FRAME = 4;
    private static final int IDLE_CHUNKS_SCANNED_PER_FRAME = 2;
    private static final long CHUNK_STALE_TICKS = 60L;
    private static final long IDLE_CHUNK_STALE_TICKS = 200L;

    private static final BlockPos.MutableBlockPos SCRATCH_CURSOR = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos SCRATCH_PROBE = new BlockPos.MutableBlockPos();
    private static final int[] SCRATCH_PREV_HEIGHTS = new int[16];

    private static final class CachedChunk {
        final int[] argb = new int[256];
        final short[] heights = new short[256];
        long updatedTick;
    }

    private static final Long2ObjectLinkedOpenHashMap<CachedChunk> CHUNK_CACHE =
            new Long2ObjectLinkedOpenHashMap<>(MAX_CACHED_CHUNKS + 16);

    private static DynamicTexture texture;
    private static boolean textureRegistered = false;
    private static boolean ready = false;
    private static boolean dirty = true;

    private static Level lastLevelRef;
    private static BlockPos activeConsolePos;
    private static double viewCenterX = 0.0;
    private static double viewCenterZ = 0.0;
    private static float zoom = DEFAULT_ZOOM;
    private static long requestedUntilMs = 0L;
    private static int lastMapCacheVersion = -1;
    private static int cachedCoveragePct = 0;
    private static boolean needsServerFallback = false;

    private LiveTacticalMapRenderer() {
    }

    public static float clampZoom(float z) {
        if (Float.isNaN(z) || Float.isInfinite(z)) {
            return DEFAULT_ZOOM;
        }
        return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, z));
    }

    public static double blocksPerPixel(float z) {
        return BASE_BLOCKS_PER_PIXEL / clampZoom(z);
    }

    public static double worldSpanX(float z) {
        return MAP_W * blocksPerPixel(z);
    }

    public static double worldSpanZ(float z) {
        return MAP_H * blocksPerPixel(z);
    }

    public static double[] worldToNorm(double wx, double wz, double centerX, double centerZ, float z) {
        double bpp = blocksPerPixel(z);
        return new double[]{
                0.5 + (wx - centerX) / (MAP_W * bpp),
                0.5 + (wz - centerZ) / (MAP_H * bpp)
        };
    }

    public static double[] normToWorld(double uNorm, double vNorm, double centerX, double centerZ, float z) {
        double bpp = blocksPerPixel(z);
        return new double[]{
                centerX + (uNorm - 0.5) * (MAP_W * bpp),
                centerZ + (vNorm - 0.5) * (MAP_H * bpp)
        };
    }

    public static void requestUpdate(BlockPos consolePos, double centerX, double centerZ) {
        activeConsolePos = consolePos != null ? consolePos.immutable() : null;
        requestedUntilMs = System.currentTimeMillis() + 500L;
        if (Math.hypot(centerX - viewCenterX, centerZ - viewCenterZ) > 0.15) {
            viewCenterX = centerX;
            viewCenterZ = centerZ;
            dirty = true;
        }
    }

    public static void adjustZoomFactor(float multiplier) {
        float next = clampZoom(zoom * multiplier);
        if (Math.abs(next - zoom) > 1.0e-4f) {
            zoom = next;
            dirty = true;
        }
    }

    public static float getZoom() {
        return zoom;
    }

    public static double worldSpanX() {
        return worldSpanX(zoom);
    }

    public static double worldSpanZ() {
        return worldSpanZ(zoom);
    }

    public static void markDirty() {
        dirty = true;
    }

    public static boolean isReady() {
        return ready && textureRegistered;
    }

    public static int getCachedCoveragePercent() {
        return cachedCoveragePct;
    }

    public static boolean needsServerFallback() {
        return needsServerFallback;
    }

    public static double[] projectWorldToViewport(double wx, double wz) {
        return worldToNorm(wx, wz, viewCenterX, viewCenterZ, zoom);
    }

    public static int resolveSurfaceY(int wx, int fallbackY, int wz) {
        CachedChunk chunk = CHUNK_CACHE.get(ChunkPos.asLong(wx >> 4, wz >> 4));
        if (chunk != null) {
            return chunk.heights[((wz & 15) << 4) | (wx & 15)];
        }
        return ClientConsoleState.mapCache().sampleWorldHeight(wx, wz, fallbackY);
    }

    /**
     * Picks the world block under normalized viewport coordinates {@code (uNorm, vNorm)}.
     * Returns {@code [wx, wy, wz, isCachedFlag]}.
     */
    public static int[] pickWorldBlock(double uNorm, double vNorm, int fallbackY) {
        double[] xz = normToWorld(uNorm, vNorm, viewCenterX, viewCenterZ, zoom);
        int wx = Mth.floor(xz[0]);
        int wz = Mth.floor(xz[1]);
        CachedChunk chunk = CHUNK_CACHE.get(ChunkPos.asLong(wx >> 4, wz >> 4));
        if (chunk != null) {
            int wy = chunk.heights[((wz & 15) << 4) | (wx & 15)];
            return new int[]{wx, wy, wz, 1};
        }
        ClientMapCache serverCache = ClientConsoleState.mapCache();
        if (serverCache.sampleWorldArgb(wx, wz) != 0) {
            int wy = serverCache.sampleWorldHeight(wx, wz, fallbackY);
            return new int[]{wx, wy, wz, 1};
        }
        return new int[]{wx, fallbackY, wz, 0};
    }

    public static List<S2CLive3DPacket.EntityEntry> collectVisibleEntities(int maxCount) {
        Minecraft mc = Minecraft.getInstance();
        List<S2CLive3DPacket.EntityEntry> out = new ArrayList<>();
        Set<String> seenNames = new HashSet<>();
        if (mc != null && mc.level != null) {
            double bpp = blocksPerPixel(zoom);
            double invSpanX = 1.0 / (MAP_W * bpp);
            double invSpanZ = 1.0 / (MAP_H * bpp);
            List<Entity> candidates = new ArrayList<>();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                    continue;
                }
                double u = 0.5 + (e.getX() - viewCenterX) * invSpanX;
                double v = 0.5 + (e.getZ() - viewCenterZ) * invSpanZ;
                if (u < -0.02 || u > 1.02 || v < -0.02 || v > 1.02) {
                    continue;
                }
                candidates.add(e);
            }
            candidates.sort(Comparator.comparingInt((Entity e) -> entityPriority(e))
                    .thenComparingDouble(e -> {
                        double dx = e.getX() - viewCenterX;
                        double dz = e.getZ() - viewCenterZ;
                        return dx * dx + dz * dz;
                    }));

            for (Entity e : candidates) {
                if (out.size() >= maxCount) {
                    break;
                }
                boolean isPlayer = e instanceof Player;
                boolean isHostile = e instanceof Enemy;
                double speedSq = e.getDeltaMovement().horizontalDistanceSqr()
                        + ((e.getX() - e.xOld) * (e.getX() - e.xOld) + (e.getZ() - e.zOld) * (e.getZ() - e.zOld));
                boolean moving = speedSq > 0.0004;
                String name = e.getDisplayName().getString();
                if (isPlayer) {
                    seenNames.add(name.toLowerCase(Locale.ROOT));
                }
                out.add(new S2CLive3DPacket.EntityEntry(
                        e.getId(),
                        (float) e.getX(),
                        (float) e.getY(),
                        (float) e.getZ(),
                        e.getYRot(),
                        isHostile,
                        moving,
                        isPlayer,
                        name
                ));
            }
        }

        if (out.size() < maxCount) {
            for (S2CMapTilePacket.PlayerBlip blip : ClientConsoleState.mapCache().getPlayerBlips()) {
                if (out.size() >= maxCount) {
                    break;
                }
                if (!seenNames.add(blip.name().toLowerCase(Locale.ROOT))) {
                    continue;
                }
                double[] uv = projectWorldToViewport(blip.x() + 0.5, blip.z() + 0.5);
                if (uv[0] < -0.02 || uv[0] > 1.02 || uv[1] < -0.02 || uv[1] > 1.02) {
                    continue;
                }
                out.add(new S2CLive3DPacket.EntityEntry(
                        -1,
                        blip.x() + 0.5f,
                        (float) blip.y(),
                        blip.z() + 0.5f,
                        0.0f,
                        false,
                        false,
                        true,
                        blip.name()
                ));
            }
        }
        return out;
    }

    private static int entityPriority(Entity e) {
        if (e instanceof Player) return 0;
        if (e instanceof Enemy) return 1;
        return 2;
    }

    public static void onRenderTickStart(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.noRender) {
            ready = false;
            return;
        }
        if (mc.level != lastLevelRef) {
            lastLevelRef = mc.level;
            CHUNK_CACHE.clear();
            dirty = true;
            ready = false;
        }
        if (activeConsolePos == null || System.currentTimeMillis() > requestedUntilMs) {
            return;
        }

        int cacheVer = ClientConsoleState.mapCache().getUpdateVersion();
        if (cacheVer != lastMapCacheVersion) {
            lastMapCacheVersion = cacheVer;
            dirty = true;
        }

        scanVisibleLoadedChunks(mc.level);

        if (dirty || texture == null || !textureRegistered) {
            rasterize(mc);
        }
    }

    private static void scanVisibleLoadedChunks(Level level) {
        double halfSpanX = worldSpanX(zoom) * 0.5;
        double halfSpanZ = worldSpanZ(zoom) * 0.5;
        int minCx = Mth.floor((viewCenterX - halfSpanX) / 16.0);
        int maxCx = Mth.floor((viewCenterX + halfSpanX) / 16.0);
        int minCz = Mth.floor((viewCenterZ - halfSpanZ) / 16.0);
        int maxCz = Mth.floor((viewCenterZ + halfSpanZ) / 16.0);

        int centerCx = Mth.floor(viewCenterX / 16.0);
        int centerCz = Mth.floor(viewCenterZ / 16.0);
        minCx = Math.max(minCx, centerCx - 16);
        maxCx = Math.min(maxCx, centerCx + 16);
        minCz = Math.max(minCz, centerCz - 16);
        maxCz = Math.min(maxCz, centerCz + 16);

        long gameTime = level.getGameTime();
        boolean screenOpen = com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen.isScreenOpen();
        int remaining = screenOpen ? MAX_CHUNKS_SCANNED_PER_FRAME : IDLE_CHUNKS_SCANNED_PER_FRAME;
        long staleTicks = screenOpen ? CHUNK_STALE_TICKS : IDLE_CHUNK_STALE_TICKS;
        BlockPos.MutableBlockPos cursor = SCRATCH_CURSOR;
        BlockPos.MutableBlockPos probe = SCRATCH_PROBE;
        int[] prevRowHeights = SCRATCH_PREV_HEIGHTS;

        // Scan spirals or rings from center outwards so the center screen fills instantaneously
        int maxRadius = Math.max(Math.max(centerCx - minCx, maxCx - centerCx), Math.max(centerCz - minCz, maxCz - centerCz));
        for (int rad = 0; rad <= maxRadius && remaining > 0; rad++) {
            for (int dz = -rad; dz <= rad && remaining > 0; dz++) {
                for (int dx = -rad; dx <= rad && remaining > 0; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != rad) {
                        continue;
                    }
                    int cx = centerCx + dx;
                    int cz = centerCz + dz;
                    if (cx < minCx || cx > maxCx || cz < minCz || cz > maxCz) {
                        continue;
                    }
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) {
                        continue;
                    }
                    long key = ChunkPos.asLong(cx, cz);
                    CachedChunk existing = CHUNK_CACHE.getAndMoveToFirst(key);
                    if (existing != null && (gameTime - existing.updatedTick) <= staleTicks) {
                        continue;
                    }
                    CachedChunk entry = existing != null ? existing : new CachedChunk();
                    scanChunkInto(level, chunk, entry, gameTime, cursor, probe, prevRowHeights);
                    CHUNK_CACHE.putAndMoveToFirst(key, entry);
                    while (CHUNK_CACHE.size() > MAX_CACHED_CHUNKS) {
                        CHUNK_CACHE.removeLast();
                    }
                    dirty = true;
                    remaining--;
                }
            }
        }
    }

    private static void scanChunkInto(
            Level level,
            LevelChunk chunk,
            CachedChunk out,
            long gameTime,
            BlockPos.MutableBlockPos pos,
            BlockPos.MutableBlockPos probe,
            int[] prevRowHeights
    ) {
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        boolean hasCeiling = level.dimensionType().hasCeiling();

        for (int lx = 0; lx < 16; lx++) {
            int surfY = Mth.clamp(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, 0), minY, maxY);
            prevRowHeights[lx] = surfY;
        }

        for (int lz = 0; lz < 16; lz++) {
            int wz = baseZ + lz;
            for (int lx = 0; lx < 16; lx++) {
                int wx = baseX + lx;
                int y;
                if (hasCeiling) {
                    int ceilingY = Math.min(122, maxY);
                    boolean sawAir = false;
                    y = 64;
                    for (int cy = ceilingY; cy >= minY; cy--) {
                        pos.set(wx, cy, wz);
                        if (chunk.getBlockState(pos).isAir()) {
                            sawAir = true;
                        } else if (sawAir) {
                            y = cy;
                            break;
                        }
                    }
                } else {
                    y = Mth.clamp(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz), minY, maxY);
                }

                pos.set(wx, y, wz);
                BlockState state = chunk.getBlockState(pos);
                int steps = 0;
                while (y > minY && steps < 16 && (state.isAir() || state.getMapColor(level, pos) == MapColor.NONE)) {
                    y--;
                    steps++;
                    pos.set(wx, y, wz);
                    state = chunk.getBlockState(pos);
                }

                int argb;
                if (state.isAir()) {
                    argb = 0xFF0A0D14;
                } else {
                    MapColor mc = state.getMapColor(level, pos);
                    if (mc == MapColor.NONE) {
                        mc = MapColor.STONE;
                    }

                    MapColor.Brightness brightness;
                    if (state.is(Blocks.WATER) || state.getFluidState().is(FluidTags.WATER)) {
                        int depth = 0;
                        probe.set(wx, y - 1, wz);
                        while (depth < 12 && probe.getY() > minY) {
                            BlockState below = chunk.getBlockState(probe);
                            if (!below.getFluidState().isEmpty()) {
                                depth++;
                                probe.move(0, -1, 0);
                            } else {
                                break;
                            }
                        }
                        if (depth <= 2) brightness = MapColor.Brightness.HIGH;
                        else if (depth <= 6) brightness = MapColor.Brightness.NORMAL;
                        else brightness = MapColor.Brightness.LOW;
                    } else {
                        int diff = y - prevRowHeights[lx];
                        if (diff > 0) brightness = MapColor.Brightness.HIGH;
                        else if (diff < 0) brightness = MapColor.Brightness.LOW;
                        else brightness = MapColor.Brightness.NORMAL;
                    }

                    // MC's MapColor.calculateRGBColor returns little-endian ABGR; convert to ARGB 0xFFRRGGBB
                    int mcAbgr = mc.calculateRGBColor(brightness);
                    int r = mcAbgr & 0xFF;
                    int g = (mcAbgr >> 8) & 0xFF;
                    int b = (mcAbgr >> 16) & 0xFF;
                    argb = 0xFF000000 | (r << 16) | (g << 8) | b;
                }

                prevRowHeights[lx] = y;
                int idx = (lz << 4) | lx;
                out.heights[idx] = (short) Mth.clamp(y, Short.MIN_VALUE, Short.MAX_VALUE);
                out.argb[idx] = argb;
            }
        }
        out.updatedTick = gameTime;
    }

    private static void rasterize(Minecraft mc) {
        if (texture == null) {
            texture = new DynamicTexture(MAP_W, MAP_H, false);
        }
        if (!textureRegistered) {
            textureRegistered = true;
            mc.getTextureManager().register(TEXTURE_ID, texture);
        }

        NativeImage img = texture.getPixels();
        if (img == null) {
            return;
        }

        double bpp = blocksPerPixel(zoom);
        double worldLeft = viewCenterX - (MAP_W * bpp) * 0.5;
        double worldTop = viewCenterZ - (MAP_H * bpp) * 0.5;
        ClientMapCache serverCache = ClientConsoleState.mapCache();

        int gridStepPx = Math.max(1, (int) Math.ceil(bpp));
        int cachedHits = 0;
        boolean boxFilter = bpp >= 1.5;

        for (int py = 0; py < MAP_H; py++) {
            double wfZ = worldTop + (py + 0.5) * bpp;
            int wz = Mth.floor(wfZ);
            boolean zMinor = Math.floorMod(wz, 32) < gridStepPx;
            boolean zMajor = Math.floorMod(wz, 128) < gridStepPx;

            for (int px = 0; px < MAP_W; px++) {
                double wfX = worldLeft + (px + 0.5) * bpp;
                int wx = Mth.floor(wfX);
                int cx = wx >> 4;
                int cz = wz >> 4;

                int argb;
                CachedChunk primaryChunk = CHUNK_CACHE.get(ChunkPos.asLong(cx, cz));
                if (primaryChunk != null) {
                    if (boxFilter) {
                        double off = bpp * 0.25;
                        int c0 = samplePointArgb(wfX - off, wfZ - off, serverCache);
                        int c1 = samplePointArgb(wfX + off, wfZ - off, serverCache);
                        int c2 = samplePointArgb(wfX - off, wfZ + off, serverCache);
                        int c3 = samplePointArgb(wfX + off, wfZ + off, serverCache);
                        argb = average4Argb(c0, c1, c2, c3);
                    } else {
                        argb = primaryChunk.argb[((wz & 15) << 4) | (wx & 15)];
                    }
                    cachedHits++;
                } else {
                    int serverArgb = serverCache.sampleWorldArgb(wx, wz);
                    if (serverArgb != 0) {
                        // Blend ~15% toward cool #0A1E30 so far server sector reads distinctly from crisp local cache
                        int r = ((serverArgb >> 16) & 0xFF) * 85 / 100 + 10 * 15 / 100;
                        int g = ((serverArgb >> 8) & 0xFF) * 85 / 100 + 30 * 15 / 100;
                        int b = (serverArgb & 0xFF) * 85 / 100 + 48 * 15 / 100;
                        argb = 0xFF000000 | (r << 16) | (g << 8) | b;
                    } else {
                        boolean xMinor = Math.floorMod(wx, 32) < gridStepPx;
                        boolean xMajor = Math.floorMod(wx, 128) < gridStepPx;
                        if (xMajor || zMajor) {
                            argb = 0xFF143554;
                        } else if (xMinor || zMinor) {
                            argb = 0xFF0C2036;
                        } else {
                            argb = 0xFF06111D;
                        }
                    }
                }

                // NativeImage.setPixelRGBA takes ABGR on little-endian
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                img.setPixelRGBA(px, py, (a << 24) | (b << 16) | (g << 8) | r);
            }
        }

        texture.upload();
        cachedCoveragePct = (cachedHits * 100) / (MAP_W * MAP_H);
        needsServerFallback = cachedCoveragePct < 75;
        dirty = false;
        ready = true;
    }

    private static int samplePointArgb(double wfX, double wfZ, ClientMapCache serverCache) {
        int wx = Mth.floor(wfX);
        int wz = Mth.floor(wfZ);
        CachedChunk c = CHUNK_CACHE.get(ChunkPos.asLong(wx >> 4, wz >> 4));
        if (c != null) {
            return c.argb[((wz & 15) << 4) | (wx & 15)];
        }
        int srv = serverCache.sampleWorldArgb(wx, wz);
        return srv != 0 ? srv : 0xFF081524;
    }

    private static int average4Argb(int a, int b, int c, int d) {
        int r = (((a >> 16) & 0xFF) + ((b >> 16) & 0xFF) + ((c >> 16) & 0xFF) + ((d >> 16) & 0xFF)) >> 2;
        int g = (((a >> 8) & 0xFF) + ((b >> 8) & 0xFF) + ((c >> 8) & 0xFF) + ((d >> 8) & 0xFF)) >> 2;
        int bl = ((a & 0xFF) + (b & 0xFF) + (c & 0xFF) + (d & 0xFF)) >> 2;
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static void resetForWorldUnload() {
        CHUNK_CACHE.clear();
        lastLevelRef = null;
        activeConsolePos = null;
        ready = false;
        dirty = true;
    }
}

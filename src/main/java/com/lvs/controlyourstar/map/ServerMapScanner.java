package com.lvs.controlyourstar.map;

import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.config.ModConfig;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CMapTilePacket;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Scans a 64x64 tactical radar map around any world coordinate.
 * Loaded chunks are sampled block-by-block in real time; unloaded chunks show
 * world-seed terrain immediately and can be progressively loaded via short-lived
 * auto-expiring tickets (Live Recon).
 */
public final class ServerMapScanner {
    private static final TicketType<ChunkPos> RECON_TICKET =
            TicketType.create("cys_recon", Comparator.comparingLong(ChunkPos::toLong), 120);

    private static final Map<UUID, ReconJob> ACTIVE_JOBS = new HashMap<>();
    private static final Map<UUID, Long> LAST_TILE_TICK = new ConcurrentHashMap<>();

    public static boolean tryAcquireRateLimit(ServerPlayer player, ServerLevel level) {
        if (player == null || level == null) {
            return false;
        }
        long now = level.getGameTime();
        Long prev = LAST_TILE_TICK.get(player.getUUID());
        if (prev != null && now - prev >= 0 && now - prev < 20L) {
            return false;
        }
        LAST_TILE_TICK.put(player.getUUID(), now);
        return true;
    }

    private static final class ReconJob {
        final UUID playerId;
        final ResourceKey<Level> dimension;
        final int centerX;
        final int centerZ;
        final int scale;
        final Deque<ChunkPos> pendingChunks;
        int ticksSinceSync = 0;

        ReconJob(UUID playerId, ResourceKey<Level> dimension, int centerX, int centerZ, int scale, Deque<ChunkPos> pendingChunks) {
            this.playerId = playerId;
            this.dimension = dimension;
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.scale = scale;
            this.pendingChunks = pendingChunks;
        }
    }

    private ServerMapScanner() {
    }

    public static void handleTileRequest(ServerPlayer player, int centerX, int centerZ, int requestedScale, boolean liveRecon) {
        int scale = MapMath.clampScale(requestedScale);
        ServerLevel level = player.serverLevel();

        boolean reconPending = false;
        if (liveRecon && ModConfig.ENABLE_LIVE_RECON_CHUNK_LOADING.get()) {
            Deque<ChunkPos> queue = collectUnloadedReconChunks(level, centerX, centerZ, ModConfig.LIVE_RECON_CHUNK_RADIUS.get());
            if (!queue.isEmpty()) {
                reconPending = true;
                synchronized (ACTIVE_JOBS) {
                    ACTIVE_JOBS.put(player.getUUID(), new ReconJob(
                            player.getUUID(),
                            level.dimension(),
                            centerX,
                            centerZ,
                            scale,
                            queue
                    ));
                }
            }
        }

        S2CMapTilePacket packet = buildTilePacket(player, level, centerX, centerZ, scale, reconPending);
        ModNetwork.sendToPlayer(player, packet);
    }

    public static void tick(MinecraftServer server) {
        List<ReconJob> jobsToRun;
        synchronized (ACTIVE_JOBS) {
            if (ACTIVE_JOBS.isEmpty()) {
                return;
            }
            jobsToRun = new ArrayList<>(ACTIVE_JOBS.values());
        }

        int budget = ModConfig.LIVE_RECON_CHUNKS_PER_TICK.get();
        int totalLoadedThisTick = 0;

        for (ReconJob job : jobsToRun) {
            ServerPlayer player = server.getPlayerList().getPlayer(job.playerId);
            if (player == null || !player.serverLevel().dimension().equals(job.dimension)) {
                synchronized (ACTIVE_JOBS) {
                    ACTIVE_JOBS.remove(job.playerId);
                }
                continue;
            }

            ServerLevel level = player.serverLevel();
            ServerChunkCache cache = level.getChunkSource();
            int loadedForJob = 0;

            while (!job.pendingChunks.isEmpty() && totalLoadedThisTick < budget) {
                ChunkPos cp = job.pendingChunks.pollFirst();
                if (cp == null) break;
                if (cache.getChunkNow(cp.x, cp.z) == null) {
                    // Schedule non-blocking background chunk load instead of stalling Server thread
                    cache.addRegionTicket(RECON_TICKET, cp, 1, cp);
                    totalLoadedThisTick++;
                    loadedForJob++;
                }
            }

            job.ticksSinceSync++;
            boolean finished = job.pendingChunks.isEmpty();
            if (finished || (loadedForJob > 0 && job.ticksSinceSync >= 4)) {
                job.ticksSinceSync = 0;
                S2CMapTilePacket packet = buildTilePacket(player, level, job.centerX, job.centerZ, job.scale, !finished);
                ModNetwork.sendToPlayer(player, packet);
            }

            if (finished) {
                synchronized (ACTIVE_JOBS) {
                    ReconJob current = ACTIVE_JOBS.get(job.playerId);
                    if (current == job) {
                        ACTIVE_JOBS.remove(job.playerId);
                    }
                }
            }

            if (totalLoadedThisTick >= budget) {
                break;
            }
        }
    }

    private static Deque<ChunkPos> collectUnloadedReconChunks(ServerLevel level, int centerX, int centerZ, int radius) {
        int centerCx = SectionPos.blockToSectionCoord(centerX);
        int centerCz = SectionPos.blockToSectionCoord(centerZ);
        ServerChunkCache cache = level.getChunkSource();

        List<ChunkPos> candidates = new ArrayList<>();
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int cx = centerCx + dx;
                int cz = centerCz + dz;
                int wx = SectionPos.sectionToBlockCoord(cx, 8);
                int wz = SectionPos.sectionToBlockCoord(cz, 8);
                if (!level.getWorldBorder().isWithinBounds(wx, wz)) {
                    continue;
                }
                if (cache.getChunkNow(cx, cz) == null) {
                    candidates.add(new ChunkPos(cx, cz));
                }
            }
        }
        candidates.sort(Comparator.comparingInt(c -> {
            int dx = c.x - centerCx;
            int dz = c.z - centerCz;
            return dx * dx + dz * dz;
        }));
        return new ArrayDeque<>(candidates);
    }

    private static S2CMapTilePacket buildTilePacket(
            ServerPlayer requester,
            ServerLevel level,
            int centerX,
            int centerZ,
            int scale,
            boolean reconPending
    ) {
        int size = MapMath.TILE_SIZE;
        int[] pixels = new int[size * size];
        short[] heights = new short[size * size];
        byte[] realFlags = new byte[size * size];

        ServerChunkCache cache = level.getChunkSource();
        var generator = cache.getGenerator();
        RandomState randomState = cache.randomState();
        int seaLevel = level.getSeaLevel();
        boolean isNether = level.dimensionType().hasCeiling();

        Long2ObjectOpenHashMap<LevelChunk> chunkLookup = new Long2ObjectOpenHashMap<>(64);
        int coarseStep = 4;
        int coarseDim = (size + coarseStep - 1) / coarseStep;
        int[][] coarseHeights = new int[coarseDim][coarseDim];
        int[][] coarseColors = new int[coarseDim][coarseDim];
        boolean[][] coarseComputed = new boolean[coarseDim][coarseDim];
        int[] coarseNorthPreHeights = new int[coarseDim];
        boolean[] coarseNorthPreComputed = new boolean[coarseDim];

        int[] prevRowHeights = new int[size];
        // Pre-sample row pz = -1 for north shading (reusing coarse north height when unloaded)
        for (int px = 0; px < size; px++) {
            int wx = MapMath.pixelToWorldX(centerX, scale, px);
            int wz = MapMath.pixelToWorldZ(centerZ, scale, -1);
            LevelChunk chunk = cachedChunkAtBlock(cache, chunkLookup, wx, wz);
            if (chunk != null) {
                prevRowHeights[px] = findSurfaceY(level, chunk, wx, wz, isNether);
            } else {
                int gx = px >> 2;
                if (!coarseNorthPreComputed[gx]) {
                    int gwx = MapMath.pixelToWorldX(centerX, scale, (gx << 2) + 2);
                    int gwz = MapMath.pixelToWorldZ(centerZ, scale, -2);
                    coarseNorthPreHeights[gx] = generator.getBaseHeight(gwx, gwz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                    coarseNorthPreComputed[gx] = true;
                }
                prevRowHeights[px] = coarseNorthPreHeights[gx];
            }
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int pz = 0; pz < size; pz++) {
            int wz = MapMath.pixelToWorldZ(centerZ, scale, pz);
            int gz = pz >> 2;
            for (int px = 0; px < size; px++) {
                int idx = pz * size + px;
                int wx = MapMath.pixelToWorldX(centerX, scale, px);
                LevelChunk chunk = cachedChunkAtBlock(cache, chunkLookup, wx, wz);

                int surfaceY;
                int argb;
                if (chunk != null) {
                    surfaceY = findSurfaceY(level, chunk, wx, wz, isNether);
                    int northY = prevRowHeights[px];
                    argb = sampleLoadedBlockColor(level, chunk, wx, surfaceY, wz, northY, pos);
                    realFlags[idx] = 1;
                } else {
                    int gx = px >> 2;
                    if (!coarseComputed[gx][gz]) {
                        int gwx = MapMath.pixelToWorldX(centerX, scale, (gx << 2) + 2);
                        int gwz = MapMath.pixelToWorldZ(centerZ, scale, (gz << 2) + 2);
                        int gh = generator.getBaseHeight(gwx, gwz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                        int gNorthY;
                        if (gz > 0) {
                            if (!coarseComputed[gx][gz - 1]) {
                                int pwx = MapMath.pixelToWorldX(centerX, scale, (gx << 2) + 2);
                                int pwz = MapMath.pixelToWorldZ(centerZ, scale, ((gz - 1) << 2) + 2);
                                coarseHeights[gx][gz - 1] = generator.getBaseHeight(pwx, pwz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                                coarseColors[gx][gz - 1] = sampleGeneratedBiomeColor(
                                        level, generator.getBiomeSource(), randomState,
                                        pwx, coarseHeights[gx][gz - 1], pwz, prevRowHeights[Math.min(size - 1, (gx << 2) + 2)], seaLevel);
                                coarseComputed[gx][gz - 1] = true;
                            }
                            gNorthY = coarseHeights[gx][gz - 1];
                        } else {
                            if (!coarseNorthPreComputed[gx]) {
                                int pwx = MapMath.pixelToWorldX(centerX, scale, (gx << 2) + 2);
                                int pwz = MapMath.pixelToWorldZ(centerZ, scale, -2);
                                coarseNorthPreHeights[gx] = generator.getBaseHeight(pwx, pwz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                                coarseNorthPreComputed[gx] = true;
                            }
                            gNorthY = coarseNorthPreHeights[gx];
                        }
                        coarseHeights[gx][gz] = gh;
                        coarseColors[gx][gz] = sampleGeneratedBiomeColor(
                                level, generator.getBiomeSource(), randomState, gwx, gh, gwz, gNorthY, seaLevel);
                        coarseComputed[gx][gz] = true;
                    }
                    surfaceY = coarseHeights[gx][gz];
                    argb = coarseColors[gx][gz];
                    realFlags[idx] = 0;
                }

                prevRowHeights[px] = surfaceY;
                heights[idx] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, surfaceY));
                pixels[idx] = argb;
            }
        }

        List<S2CMapTilePacket.PlayerBlip> blips = new ArrayList<>();
        if (ModConfig.SHOW_PLAYERS_ON_RADAR.get()) {
            for (ServerPlayer other : level.players()) {
                if (other.isSpectator() && other != requester) continue;
                blips.add(new S2CMapTilePacket.PlayerBlip(
                        other.getGameProfile().getName(),
                        other.getBlockX(),
                        other.getBlockY(),
                        other.getBlockZ(),
                        other == requester
                ));
            }
        }

        List<S2CMapTilePacket.EntityBlip> entityBlips = new ArrayList<>();
        int minWx = MapMath.pixelToWorldX(centerX, scale, 0);
        int maxWx = MapMath.pixelToWorldX(centerX, scale, size - 1) + scale;
        int minWz = MapMath.pixelToWorldZ(centerZ, scale, 0);
        int maxWz = MapMath.pixelToWorldZ(centerZ, scale, size - 1) + scale;
        AABB radarBounds = new AABB(minWx, level.getMinBuildHeight(), minWz, maxWx, level.getMaxBuildHeight(), maxWz);
        List<LivingEntity> living = level.getEntitiesOfClass(
                LivingEntity.class,
                radarBounds,
                e -> e.isAlive() && !(e instanceof Player)
        );
        int limit = Math.min(64, living.size());
        for (int i = 0; i < limit; i++) {
            LivingEntity e = living.get(i);
            Vec3 vel = e.getDeltaMovement();
            double horizSq = vel.x * vel.x + vel.z * vel.z;
            double dxStep = e.getX() - e.xOld;
            double dzStep = e.getZ() - e.zOld;
            double stepSq = dxStep * dxStep + dzStep * dzStep;
            boolean moving = horizSq > 0.0004 || stepSq > 0.0004;
            entityBlips.add(new S2CMapTilePacket.EntityBlip(
                    e.getId(),
                    e.getBlockX(),
                    e.getBlockY(),
                    e.getBlockZ(),
                    moving,
                    e instanceof Enemy
            ));
        }

        List<S2CMapTilePacket.WardBlip> wardBlips = TssBridge.collectRadarWards(level, minWx, maxWx, minWz, maxWz);

        return new S2CMapTilePacket(centerX, centerZ, scale, size, pixels, heights, realFlags, blips, entityBlips, wardBlips, reconPending);
    }

    private static int findSurfaceY(ServerLevel level, LevelChunk chunk, int wx, int wz, boolean isNether) {
        if (isNether) {
            int max = Math.min(122, level.getMaxBuildHeight() - 1);
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            boolean sawAir = false;
            for (int y = max; y >= level.getMinBuildHeight(); y--) {
                cursor.set(wx, y, wz);
                BlockState s = chunk.getBlockState(cursor);
                if (s.isAir()) {
                    sawAir = true;
                } else if (sawAir) {
                    return y;
                }
            }
            return 64;
        }
        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, wx & 15, wz & 15);
        return Math.max(level.getMinBuildHeight(), top);
    }

    private static int sampleLoadedBlockColor(
            ServerLevel level,
            LevelChunk chunk,
            int wx,
            int surfaceY,
            int wz,
            int northY,
            BlockPos.MutableBlockPos pos
    ) {
        int y = Math.max(level.getMinBuildHeight(), Math.min(level.getMaxBuildHeight() - 1, surfaceY));
        pos.set(wx, y, wz);
        BlockState state = chunk.getBlockState(pos);
        while (y > level.getMinBuildHeight() && (state.isAir() || state.getMapColor(level, pos) == MapColor.NONE)) {
            y--;
            pos.set(wx, y, wz);
            state = chunk.getBlockState(pos);
        }

        if (state.isAir()) {
            return 0xFF0A0D14;
        }

        MapColor mc = state.getMapColor(level, pos);
        if (mc == MapColor.NONE) {
            mc = MapColor.STONE;
        }

        MapColor.Brightness brightness;
        if (state.is(Blocks.WATER) || state.getFluidState().isSource()) {
            int depth = 0;
            BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos(wx, y - 1, wz);
            while (depth < 12 && probe.getY() > level.getMinBuildHeight()) {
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
            int diff = y - northY;
            if (diff > 0) brightness = MapColor.Brightness.HIGH;
            else if (diff < 0) brightness = MapColor.Brightness.LOW;
            else brightness = MapColor.Brightness.NORMAL;
        }

        int abgr = mc.calculateRGBColor(brightness);
        // Convert MC's ABGR int (MapColor.calculateRGBColor returns ABGR on little-endian) to standard ARGB
        int r = abgr & 0xFF;
        int g = (abgr >> 8) & 0xFF;
        int b = (abgr >> 16) & 0xFF;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int sampleGeneratedBiomeColor(
            ServerLevel level,
            net.minecraft.world.level.biome.BiomeSource biomeSource,
            RandomState randomState,
            int wx,
            int surfaceY,
            int wz,
            int northY,
            int seaLevel
    ) {
        if (surfaceY < seaLevel && !level.dimensionType().hasCeiling()) {
            int depth = seaLevel - surfaceY;
            int r = Math.max(12, 34 - depth);
            int g = Math.max(28, 78 - depth * 2);
            int b = Math.max(85, 168 - depth * 2);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }

        Holder<Biome> biome = biomeSource.getNoiseBiome(
                QuartPos.fromBlock(wx),
                QuartPos.fromBlock(surfaceY),
                QuartPos.fromBlock(wz),
                randomState.sampler()
        );

        int baseRgb = 0x5B8C45; // Temperate grass default
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER)) {
            baseRgb = 0x2F5DAA;
        } else if (biome.is(BiomeTags.IS_BEACH)) {
            baseRgb = 0xD6C68E;
        } else if (biome.is(BiomeTags.IS_BADLANDS)) {
            baseRgb = 0xB8643B;
        } else if (biome.is(BiomeTags.IS_JUNGLE)) {
            baseRgb = 0x3D7A2A;
        } else if (biome.is(BiomeTags.IS_TAIGA)) {
            baseRgb = 0x45694E;
        } else if (biome.is(BiomeTags.IS_FOREST)) {
            baseRgb = 0x477938;
        } else if (biome.is(BiomeTags.IS_MOUNTAIN)) {
            baseRgb = surfaceY > 125 ? 0xD9E1E8 : 0x70777F;
        } else if (biome.is(BiomeTags.IS_SAVANNA)) {
            baseRgb = 0x8F8A47;
        } else if (biome.is(BiomeTags.IS_NETHER)) {
            baseRgb = 0x6A2626;
        } else if (biome.is(BiomeTags.IS_END)) {
            baseRgb = 0xB9B58C;
        } else {
            float temp = biome.value().getBaseTemperature();
            if (temp >= 1.5f) {
                baseRgb = 0xD9C482; // Desert
            } else if (temp <= 0.15f || surfaceY > 135) {
                baseRgb = 0xCFE0EB; // Snowy
            }
        }

        // Contour shading by slope + subtle satellite radar tint
        int diff = surfaceY - northY;
        float shade = diff > 0 ? 1.08f : (diff < 0 ? 0.86f : 0.96f);
        int r = Math.min(255, Math.max(0, Math.round(((baseRgb >> 16) & 0xFF) * shade * 0.88f)));
        int g = Math.min(255, Math.max(0, Math.round(((baseRgb >> 8) & 0xFF) * shade * 0.92f)));
        int b = Math.min(255, Math.max(0, Math.round((baseRgb & 0xFF) * shade * 0.96f)));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static LevelChunk cachedChunkAtBlock(
            ServerChunkCache cache,
            Long2ObjectOpenHashMap<LevelChunk> lookup,
            int wx,
            int wz
    ) {
        long key = ChunkPos.asLong(SectionPos.blockToSectionCoord(wx), SectionPos.blockToSectionCoord(wz));
        if (lookup.containsKey(key)) {
            return lookup.get(key);
        }
        LevelChunk chunk = cache.getChunkNow(SectionPos.blockToSectionCoord(wx), SectionPos.blockToSectionCoord(wz));
        lookup.put(key, chunk);
        return chunk;
    }

    public static void clearPlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        LAST_TILE_TICK.remove(playerId);
        synchronized (ACTIVE_JOBS) {
            ACTIVE_JOBS.remove(playerId);
        }
    }
}

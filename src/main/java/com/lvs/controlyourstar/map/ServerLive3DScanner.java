package com.lvs.controlyourstar.map;

import com.lvs.controlyourstar.network.S2CLive3DPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Streams a 32x28x32 surface-culled 3D block & entity patch around a remote target coordinate
 * to render live 3D terrain directly on the console's center 3D screen without moving ChunkMap.
 */
public final class ServerLive3DScanner {
    public static final int PATCH_SIZE = 48;
    public static final int PATCH_HALF = PATCH_SIZE / 2;
    public static final int HEIGHT_SPAN = 28;
    public static final int MAX_VOXELS = 8192;
    public static final int MAX_ENTITIES = 32;

    private static final TicketType<ChunkPos> LIVE3D_TICKET =
            TicketType.create("cys_live3d", Comparator.comparingLong(ChunkPos::toLong), 30);

    private static final Map<UUID, Long> LAST_SCAN_TICK = new ConcurrentHashMap<>();

    private ServerLive3DScanner() {
    }

    public static boolean tryAcquireRateLimit(ServerPlayer player, ServerLevel level) {
        long now = level.getGameTime();
        Long prev = LAST_SCAN_TICK.get(player.getUUID());
        if (prev != null && now - prev >= 0 && now - prev < 8L) {
            return false;
        }
        LAST_SCAN_TICK.put(player.getUUID(), now);
        return true;
    }

    public static void clearPlayer(UUID playerId) {
        if (playerId != null) {
            LAST_SCAN_TICK.remove(playerId);
        }
    }

    public static S2CLive3DPacket scan(ServerLevel level, BlockPos consolePos, int centerX, int centerZ) {
        ServerChunkCache chunkCache = level.getChunkSource();
        ChunkPos centerChunkPos = new ChunkPos(
                SectionPos.blockToSectionCoord(centerX),
                SectionPos.blockToSectionCoord(centerZ)
        );
        chunkCache.addRegionTicket(LIVE3D_TICKET, centerChunkPos, 2, centerChunkPos);

        int originX = centerX - PATCH_HALF;
        int originZ = centerZ - PATCH_HALF;
        int minChunkX = SectionPos.blockToSectionCoord(originX);
        int maxChunkX = SectionPos.blockToSectionCoord(originX + PATCH_SIZE - 1);
        int minChunkZ = SectionPos.blockToSectionCoord(originZ);
        int maxChunkZ = SectionPos.blockToSectionCoord(originZ + PATCH_SIZE - 1);

        int chunkCols = maxChunkX - minChunkX + 1;
        int chunkRows = maxChunkZ - minChunkZ + 1;
        ChunkAccess[][] chunks = new ChunkAccess[chunkCols][chunkRows];
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                chunks[cx - minChunkX][cz - minChunkZ] = chunkCache.getChunkNow(cx, cz);
            }
        }

        ChunkAccess centerChunk = chunks[centerChunkPos.x - minChunkX][centerChunkPos.z - minChunkZ];
        int centerSurface = centerChunk != null
                ? centerChunk.getHeight(Heightmap.Types.WORLD_SURFACE, centerX & 15, centerZ & 15)
                : 64;
        boolean isNether = level.dimensionType().hasCeiling();
        int baseY = isNether ? Mth.clamp(centerSurface, level.getMinBuildHeight() + 12, 112) : centerSurface;
        int minY = Mth.clamp(baseY - 10, level.getMinBuildHeight(), Math.max(level.getMinBuildHeight(), level.getMaxBuildHeight() - HEIGHT_SPAN));

        BlockState[][][] grid = new BlockState[PATCH_SIZE][HEIGHT_SPAN][PATCH_SIZE];
        boolean[][][] solidMask = new boolean[PATCH_SIZE][HEIGHT_SPAN][PATCH_SIZE];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int dx = 0; dx < PATCH_SIZE; dx++) {
            int wx = originX + dx;
            int ci = SectionPos.blockToSectionCoord(wx) - minChunkX;
            for (int dz = 0; dz < PATCH_SIZE; dz++) {
                int wz = originZ + dz;
                int cj = SectionPos.blockToSectionCoord(wz) - minChunkZ;
                ChunkAccess chunk = chunks[ci][cj];
                for (int dy = 0; dy < HEIGHT_SPAN; dy++) {
                    int wy = minY + dy;
                    if (chunk == null) {
                        continue;
                    }
                    cursor.set(wx, wy, wz);
                    BlockState st = chunk.getBlockState(cursor);
                    if (!st.isAir()) {
                        grid[dx][dy][dz] = st;
                        solidMask[dx][dy][dz] = st.isSolidRender(level, cursor);
                    }
                }
            }
        }

        Map<Integer, Integer> stateToPaletteIdx = new HashMap<>();
        List<Integer> palette = new ArrayList<>();
        int[] voxelTemp = new int[MAX_VOXELS];
        int voxelCount = 0;

        // Top-down iteration ensures canopies, roofs, and top terrain surfaces are never clipped
        outer:
        for (int dy = HEIGHT_SPAN - 1; dy >= 0; dy--) {
            for (int dz = 0; dz < PATCH_SIZE; dz++) {
                for (int dx = 0; dx < PATCH_SIZE; dx++) {
                    BlockState st = grid[dx][dy][dz];
                    if (st == null) {
                        continue;
                    }
                    if (solidMask[dx][dy][dz] && isFullyOccludedInPatch(solidMask, dx, dy, dz)) {
                        continue;
                    }
                    int blockStateId = Block.getId(st);
                    Integer pIdx = stateToPaletteIdx.get(blockStateId);
                    if (pIdx == null) {
                        if (palette.size() >= 16383) {
                            continue;
                        }
                        pIdx = palette.size();
                        palette.add(blockStateId);
                        stateToPaletteIdx.put(blockStateId, pIdx);
                    }
                    voxelTemp[voxelCount++] = packVoxel(dx, dy, dz, pIdx);
                    if (voxelCount >= MAX_VOXELS) {
                        break outer;
                    }
                }
            }
        }

        int[] paletteArr = new int[palette.size()];
        for (int i = 0; i < palette.size(); i++) {
            paletteArr[i] = palette.get(i);
        }
        int[] packedVoxels = new int[voxelCount];
        System.arraycopy(voxelTemp, 0, packedVoxels, 0, voxelCount);

        AABB bounds = new AABB(
                originX, minY - 2.0, originZ,
                originX + PATCH_SIZE, minY + HEIGHT_SPAN + 8.0, originZ + PATCH_SIZE
        );
        List<LivingEntity> living = level.getEntitiesOfClass(LivingEntity.class, bounds, EntitySelector -> EntitySelector.isAlive());
        List<S2CLive3DPacket.EntityEntry> entities = new ArrayList<>();
        int entityLimit = Math.min(MAX_ENTITIES, living.size());
        for (int i = 0; i < entityLimit; i++) {
            LivingEntity e = living.get(i);
            if (e.isSpectator()) {
                continue;
            }
            Vec3 vel = e.getDeltaMovement();
            double horizSq = vel.x * vel.x + vel.z * vel.z;
            double stepX = e.getX() - e.xOld;
            double stepZ = e.getZ() - e.zOld;
            boolean moving = horizSq > 0.0004 || (stepX * stepX + stepZ * stepZ) > 0.0004;
            boolean isPlayer = e instanceof Player;
            boolean hostile = e instanceof Enemy;
            String shortName = e.getName().getString();
            if (shortName.length() > 14) {
                shortName = shortName.substring(0, 14);
            }
            entities.add(new S2CLive3DPacket.EntityEntry(
                    e.getId(),
                    (float) e.getX(),
                    (float) e.getY(),
                    (float) e.getZ(),
                    e.getYRot(),
                    hostile,
                    moving,
                    isPlayer,
                    shortName
            ));
        }

        return new S2CLive3DPacket(
                consolePos.immutable(),
                centerX,
                minY,
                baseY,
                centerZ,
                paletteArr,
                packedVoxels,
                entities
        );
    }

    private static boolean isFullyOccludedInPatch(boolean[][][] solid, int dx, int dy, int dz) {
        if (dx <= 0 || dx >= PATCH_SIZE - 1 || dz <= 0 || dz >= PATCH_SIZE - 1 || dy >= HEIGHT_SPAN - 1) {
            return false;
        }
        return solid[dx][dy + 1][dz]
                && solid[dx - 1][dy][dz]
                && solid[dx + 1][dy][dz]
                && solid[dx][dy][dz - 1]
                && solid[dx][dy][dz + 1];
    }

    public static int packVoxel(int dx, int dy, int dz, int paletteIdx) {
        return (dx & 63) | ((dz & 63) << 6) | ((dy & 31) << 12) | ((paletteIdx & 0x3FFF) << 17);
    }

    public static int unpackX(int packed) {
        return packed & 63;
    }

    public static int unpackZ(int packed) {
        return (packed >>> 6) & 63;
    }

    public static int unpackY(int packed) {
        return (packed >>> 12) & 31;
    }

    public static int unpackPaletteIndex(int packed) {
        return (packed >>> 17) & 0x3FFF;
    }
}

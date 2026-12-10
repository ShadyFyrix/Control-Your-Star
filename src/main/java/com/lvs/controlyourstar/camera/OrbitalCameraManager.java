package com.lvs.controlyourstar.camera;

import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CSatelliteCameraPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages active server-side top-down Orbital Satellite Camera sessions.
 * <p>
 * While a player has a session active, ChunkMap, TrackedEntity, and The Shooting Star
 * broadcast distance checks are redirected to the satellite's orbital focal coordinates,
 * streaming real chunks, blocks, moving entities, and strike beams straight to the client.
 */
public final class OrbitalCameraManager {
    private static final TicketType<ChunkPos> ANCHOR_TICKET =
            TicketType.create("cys_sat_anchor", Comparator.comparingLong(ChunkPos::toLong));
    private static final TicketType<ChunkPos> VIEW_TICKET =
            TicketType.create("cys_sat_view", Comparator.comparingLong(ChunkPos::toLong), 40);

    private static final Map<UUID, SatelliteSession> SESSIONS = new ConcurrentHashMap<>();

    public static final class SatelliteSession {
        public final UUID playerId;
        public final BlockPos consolePos;
        public final ResourceKey<Level> dimension;
        public final ChunkPos consoleChunk;
        public final ChunkPos playerBodyChunk;

        public volatile double camX;
        public volatile double camY;
        public volatile double camZ;
        public volatile int lockedEntityId = -1;
        public volatile float zoom = 1.0f;
        public ChunkPos lastViewChunk;
        public int tickCounter = 0;

        SatelliteSession(
                UUID playerId,
                BlockPos consolePos,
                ResourceKey<Level> dimension,
                ChunkPos consoleChunk,
                ChunkPos playerBodyChunk,
                double camX,
                double camY,
                double camZ
        ) {
            this.playerId = playerId;
            this.consolePos = consolePos;
            this.dimension = dimension;
            this.consoleChunk = consoleChunk;
            this.playerBodyChunk = playerBodyChunk;
            this.camX = camX;
            this.camY = camY;
            this.camZ = camZ;
            this.lastViewChunk = new ChunkPos(SectionPos.blockToSectionCoord(Mth.floor(camX)),
                    SectionPos.blockToSectionCoord(Mth.floor(camZ)));
        }
    }

    private OrbitalCameraManager() {
    }

    public static boolean enter(ServerPlayer player, BlockPos consolePos, int targetX, int targetY, int targetZ, boolean autoY) {
        if (player == null || consolePos == null) {
            return false;
        }
        if (player.distanceToSqr(consolePos.getX() + 0.5, consolePos.getY() + 0.5, consolePos.getZ() + 0.5) > 64.0) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        if (!(level.getBlockEntity(consolePos) instanceof OrbitalConsoleBlockEntity)) {
            return false;
        }

        // Clean any prior session first
        if (SESSIONS.containsKey(player.getUUID())) {
            exit(player, false);
        }

        double rawX = targetX + 0.5;
        double rawZ = targetZ + 0.5;
        int surfaceY = resolveBestSurfaceY(level, targetX, targetY, targetZ, autoY);
        double rawY = computeRecommendedAltitude(surfaceY, level.getMinBuildHeight(), level.getMaxBuildHeight());

        double[] clamped = clampToLevel(level, rawX, rawY, rawZ);

        ChunkPos consoleChunk = new ChunkPos(consolePos);
        ChunkPos bodyChunk = new ChunkPos(player.blockPosition());
        ServerChunkCache cache = level.getChunkSource();
        cache.addRegionTicket(ANCHOR_TICKET, consoleChunk, 2, consoleChunk);
        if (!bodyChunk.equals(consoleChunk)) {
            cache.addRegionTicket(ANCHOR_TICKET, bodyChunk, 2, bodyChunk);
        }

        ChunkPos viewChunk = new ChunkPos(
                SectionPos.blockToSectionCoord(Mth.floor(clamped[0])),
                SectionPos.blockToSectionCoord(Mth.floor(clamped[2]))
        );
        cache.addRegionTicket(VIEW_TICKET, viewChunk, 3, viewChunk);

        SatelliteSession session = new SatelliteSession(
                player.getUUID(),
                consolePos.immutable(),
                level.dimension(),
                consoleChunk,
                bodyChunk,
                clamped[0],
                clamped[1],
                clamped[2]
        );
        SESSIONS.put(player.getUUID(), session);

        // Immediately trigger server chunk/entity tracking at the satellite viewpoint
        cache.chunkMap.move(player);
        ModNetwork.sendToPlayer(player, new S2CSatelliteCameraPacket(
                true, consolePos, clamped[0], clamped[1], clamped[2], -1, 1.0f));
        return true;
    }

    public static void updateView(ServerPlayer player, double reqX, double reqY, double reqZ, int lockedEntityId, float zoom) {
        if (player == null) {
            return;
        }
        SatelliteSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(session.dimension)) {
            exit(player, true);
            return;
        }

        double nextX = reqX;
        double nextY = reqY;
        double nextZ = reqZ;
        int validLockId = -1;

        if (lockedEntityId >= 0) {
            Entity target = level.getEntity(lockedEntityId);
            if (target != null && target.isAlive() && !target.isRemoved()) {
                validLockId = lockedEntityId;
                nextX = target.getX();
                nextZ = target.getZ();
                nextY = Math.max(nextY, target.getY() + 14.0);
            }
        }

        double[] clamped = clampToLevel(level, nextX, nextY, nextZ);
        session.camX = clamped[0];
        session.camY = clamped[1];
        session.camZ = clamped[2];
        session.lockedEntityId = validLockId;
        session.zoom = Mth.clamp(zoom, 0.35f, 3.5f);

        ChunkPos newViewChunk = new ChunkPos(
                SectionPos.blockToSectionCoord(Mth.floor(session.camX)),
                SectionPos.blockToSectionCoord(Mth.floor(session.camZ))
        );
        if (!newViewChunk.equals(session.lastViewChunk)) {
            session.lastViewChunk = newViewChunk;
            level.getChunkSource().addRegionTicket(VIEW_TICKET, newViewChunk, 3, newViewChunk);
            level.getChunkSource().chunkMap.move(player);
        }
    }

    public static void exit(ServerPlayer player, boolean notifyClient) {
        if (player == null) {
            return;
        }
        SatelliteSession removed = SESSIONS.remove(player.getUUID());
        if (removed == null) {
            if (notifyClient) {
                ModNetwork.sendToPlayer(player, S2CSatelliteCameraPacket.inactive());
            }
            return;
        }

        MinecraftServer server = player.getServer();
        ServerLevel level = server != null ? server.getLevel(removed.dimension) : player.serverLevel();
        if (level != null) {
            ServerChunkCache cache = level.getChunkSource();
            cache.removeRegionTicket(ANCHOR_TICKET, removed.consoleChunk, 2, removed.consoleChunk);
            if (!removed.playerBodyChunk.equals(removed.consoleChunk)) {
                cache.removeRegionTicket(ANCHOR_TICKET, removed.playerBodyChunk, 2, removed.playerBodyChunk);
            }
            if (player.serverLevel().dimension().equals(removed.dimension)) {
                // Immediately restore chunks and tracked entities around player's physical body
                cache.chunkMap.move(player);
            }
        }

        if (notifyClient) {
            ModNetwork.sendToPlayer(player, S2CSatelliteCameraPacket.inactive());
        }
    }

    public static void clearPlayer(UUID playerId) {
        SESSIONS.remove(playerId);
    }

    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        List<SatelliteSession> snapshot = new ArrayList<>(SESSIONS.values());
        for (SatelliteSession session : snapshot) {
            ServerPlayer player = server.getPlayerList().getPlayer(session.playerId);
            if (player == null || !player.isAlive()) {
                SESSIONS.remove(session.playerId);
                continue;
            }
            ServerLevel level = player.serverLevel();
            if (!level.dimension().equals(session.dimension)) {
                exit(player, true);
                continue;
            }
            if (player.distanceToSqr(session.consolePos.getX() + 0.5, session.consolePos.getY() + 0.5, session.consolePos.getZ() + 0.5) > 64.0) {
                exit(player, true);
                continue;
            }
            if (!(level.getBlockEntity(session.consolePos) instanceof OrbitalConsoleBlockEntity)) {
                exit(player, true);
                continue;
            }

            session.tickCounter++;
            boolean entityTrackingUpdated = false;

            if (session.lockedEntityId >= 0) {
                Entity target = level.getEntity(session.lockedEntityId);
                if (target != null && target.isAlive() && !target.isRemoved()) {
                    double minCamY = target.getY() + 14.0;
                    double desiredY = Math.max(session.camY, minCamY);
                    double[] clamped = clampToLevel(level, target.getX(), desiredY, target.getZ());
                    session.camX = clamped[0];
                    session.camY = clamped[1];
                    session.camZ = clamped[2];
                    entityTrackingUpdated = true;
                } else {
                    session.lockedEntityId = -1;
                    entityTrackingUpdated = true;
                }
            }

            // Refresh chunk & entity tracking around camera every 10 ticks, or 2 ticks when tracking a moving entity
            if ((entityTrackingUpdated && session.tickCounter % 2 == 0) || session.tickCounter % 10 == 0) {
                ChunkPos viewChunk = new ChunkPos(
                        SectionPos.blockToSectionCoord(Mth.floor(session.camX)),
                        SectionPos.blockToSectionCoord(Mth.floor(session.camZ))
                );
                session.lastViewChunk = viewChunk;
                level.getChunkSource().addRegionTicket(VIEW_TICKET, viewChunk, 3, viewChunk);
                level.getChunkSource().chunkMap.move(player);
            }

            if (entityTrackingUpdated && session.tickCounter % 3 == 0) {
                ModNetwork.sendToPlayer(player, new S2CSatelliteCameraPacket(
                        true,
                        session.consolePos,
                        session.camX,
                        session.camY,
                        session.camZ,
                        session.lockedEntityId,
                        session.zoom
                ));
            }
        }
    }

    // ---- Mixin Hooks (must remain fast and allocation-free when no session is active) ----

    public static boolean isActive(UUID playerId) {
        return playerId != null && SESSIONS.containsKey(playerId);
    }

    public static SectionPos getViewSectionPos(EntityAccess entity) {
        if (entity instanceof ServerPlayer sp) {
            SatelliteSession session = SESSIONS.get(sp.getUUID());
            if (session != null && sp.serverLevel().dimension().equals(session.dimension)) {
                // Pin section Y to 4 (Y=64) so vertical zoom/altitude changes never make
                // ChunkMap#move drop and re-queue PlayerTicketTracker chunk loading tickets.
                return SectionPos.of(
                        SectionPos.blockToSectionCoord(Mth.floor(session.camX)),
                        4,
                        SectionPos.blockToSectionCoord(Mth.floor(session.camZ))
                );
            }
            if (LaunchCutsceneManager.isStreamingTarget(sp)) {
                return LaunchCutsceneManager.getViewSectionPos(sp);
            }
        }
        return SectionPos.of(entity);
    }

    public static int getViewBlockX(ServerPlayer player) {
        SatelliteSession session = SESSIONS.get(player.getUUID());
        if (session != null && player.serverLevel().dimension().equals(session.dimension)) {
            return Mth.floor(session.camX);
        }
        if (LaunchCutsceneManager.isStreamingTarget(player)) {
            return LaunchCutsceneManager.getViewBlockX(player);
        }
        return player.getBlockX();
    }

    public static int getViewBlockZ(ServerPlayer player) {
        SatelliteSession session = SESSIONS.get(player.getUUID());
        if (session != null && player.serverLevel().dimension().equals(session.dimension)) {
            return Mth.floor(session.camZ);
        }
        if (LaunchCutsceneManager.isStreamingTarget(player)) {
            return LaunchCutsceneManager.getViewBlockZ(player);
        }
        return player.getBlockZ();
    }

    public static Vec3 getViewPosition(ServerPlayer player) {
        SatelliteSession session = SESSIONS.get(player.getUUID());
        if (session != null && player.serverLevel().dimension().equals(session.dimension)) {
            return new Vec3(session.camX, session.camY, session.camZ);
        }
        if (LaunchCutsceneManager.isStreamingTarget(player)) {
            return LaunchCutsceneManager.getViewPosition(player);
        }
        return player.position();
    }

    public static double distanceToSqrForBroadcast(ServerPlayer player, Vec3 target) {
        SatelliteSession session = SESSIONS.get(player.getUUID());
        if (session != null && player.serverLevel().dimension().equals(session.dimension)) {
            double dx = session.camX - target.x;
            double dy = session.camY - target.y;
            double dz = session.camZ - target.z;
            return dx * dx + dy * dy + dz * dz;
        }
        if (LaunchCutsceneManager.hasActiveLaunch(player)) {
            return 0.0;
        }
        return player.distanceToSqr(target);
    }

    // ---- Pure Helpers ----

    private static int resolveBestSurfaceY(ServerLevel level, int x, int fallbackY, int z, boolean autoY) {
        if (!autoY) {
            return fallbackY;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (chunk != null) {
            return chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        }
        return fallbackY;
    }

    private static double[] clampToLevel(ServerLevel level, double x, double y, double z) {
        WorldBorder border = level.getWorldBorder();
        return clampCameraPos(
                x, y, z,
                level.getMinBuildHeight(), level.getMaxBuildHeight(),
                border.getMinX() + 4.0, border.getMaxX() - 4.0,
                border.getMinZ() + 4.0, border.getMaxZ() - 4.0
        );
    }

    public static double computeRecommendedAltitude(int surfaceY, int minBuildY, int maxBuildY) {
        double minY = minBuildY + 24.0;
        double maxY = maxBuildY + 140.0;
        double targetAlt = surfaceY + 72.0;
        return Math.max(minY, Math.min(maxY, targetAlt));
    }

    public static double[] clampCameraPos(
            double x,
            double y,
            double z,
            int minBuildY,
            int maxBuildY,
            double minX,
            double maxX,
            double minZ,
            double maxZ
    ) {
        double cx = Math.max(minX, Math.min(maxX, x));
        double cz = Math.max(minZ, Math.min(maxZ, z));
        double minY = minBuildY + 16.0;
        double maxY = maxBuildY + 180.0;
        double cy = Math.max(minY, Math.min(maxY, y));
        return new double[]{cx, cy, cz};
    }
}

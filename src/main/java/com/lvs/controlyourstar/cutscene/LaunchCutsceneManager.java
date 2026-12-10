package com.lvs.controlyourstar.cutscene;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import com.lvs.controlyourstar.map.ServerMapScanner;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CConsoleFeedbackPacket;
import com.lvs.controlyourstar.network.S2CConsoleSyncPacket;
import com.lvs.controlyourstar.network.S2CLaunchCutscenePacket;
import com.lvs.controlyourstar.network.S2CWardAlertPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates the 3-phase orbital strike launch sequence:
 * 1. PRESS: First-person hand slam / close-up button press (22 ticks) + target chunk preload
 * 2. STRIKE_LIVE: Authentic TSS / Rimulib orbital strike cutscene + live target chunk streaming
 * 3. AFTERMATH: Target POV -> Console Monitor pullback transition & return to seated console POV
 */
public final class LaunchCutsceneManager {
    public static final int PRESS_DURATION_TICKS = 26;
    public static final int CLIENT_PRESS_TIMEOUT_TICKS = PRESS_DURATION_TICKS + 100;
    public static final int AFTERMATH_MAX_TICKS = 80;
    public static final int SESSION_MAX_TOTAL_TICKS = 600;
    public static final int GRAVITIA_SESSION_MAX_TOTAL_TICKS = 2400;

    public static boolean isPlayerCloseupPose(Vec3 camPos, Vec3 playerFeet) {
        if (camPos == null || playerFeet == null) {
            return false;
        }
        return camPos.distanceToSqr(playerFeet) < 16.0 * 16.0 && (camPos.y - playerFeet.y) < 12.0;
    }

    /**
     * Returns true when evaluating a shot at u=0.25 vs u=0.75 yields the exact same position and orientation,
     * indicating an external-clock / FilmApi.time()-driven addon cutscene whose timeline must not be trimmed.
     */
    public static boolean isExternalClockDrivenShot(
            Vec3 pos0, float yaw0, float pitch0,
            Vec3 pos1, float yaw1, float pitch1
    ) {
        if (pos0 == null || pos1 == null) {
            return false;
        }
        return pos0.distanceToSqr(pos1) < 1.0e-6
                && Math.abs(yaw0 - yaw1) < 1.0e-4f
                && Math.abs(pitch0 - pitch1) < 1.0e-4f;
    }

    public static boolean shouldSuppressExternalCutscene(
            boolean isOurCutscene,
            boolean cutscenesEnabled,
            boolean consoleScreenOpen,
            boolean inSuppressionWindow
    ) {
        return !isOurCutscene && !cutscenesEnabled && (consoleScreenOpen || inSuppressionWindow);
    }

    private static final ResourceLocation SOUND_TSS_PRESS =
            ResourceLocation.fromNamespaceAndPath(TssBridge.TSS_NAMESPACE, "star_press");

    private static final TicketType<ChunkPos> LAUNCH_ANCHOR_TICKET =
            TicketType.create("cys_launch_anchor", Comparator.comparingLong(ChunkPos::toLong));
    private static final TicketType<ChunkPos> LAUNCH_PRELOAD_TICKET =
            TicketType.create("cys_launch_preload", Comparator.comparingLong(ChunkPos::toLong), 120);

    private static final Map<UUID, LaunchSession> SESSIONS = new ConcurrentHashMap<>();

    public enum Phase {
        PRESS,
        STRIKE_LIVE,
        AFTERMATH
    }

    public static final class LaunchSession {
        public final UUID playerId;
        public final BlockPos consolePos;
        public final ResourceKey<Level> dimension;
        public final ChunkPos consoleChunk;
        public final ChunkPos playerBodyChunk;
        public final ChunkPos targetChunk;

        public final int skillIndex;
        public final String skillTitle;
        public final int color;
        public final int targetX;
        public final int targetY;
        public final int targetZ;
        public final boolean autoSurfaceY;
        public final float power;
        public final float damage;
        public final float speed;
        public final float width;
        public final boolean filmsForAll;
        public final boolean confirmGravitia;
        public final boolean fromDesk;
        public final boolean breakBlocks;
        public final boolean eraseAll;
        public final boolean isGravitia;

        public volatile Phase phase = Phase.PRESS;
        public volatile int phaseTicks = 0;
        public volatile int totalTicks = 0;
        public volatile int estDurationTicks = 120;
        public volatile boolean streamingTarget = false;
        public volatile boolean aftermathNotified = false;
        public volatile double focusX;
        public volatile double focusY;
        public volatile double focusZ;

        LaunchSession(
                UUID playerId,
                BlockPos consolePos,
                ResourceKey<Level> dimension,
                ChunkPos consoleChunk,
                ChunkPos playerBodyChunk,
                ChunkPos targetChunk,
                int skillIndex,
                String skillTitle,
                int color,
                int targetX,
                int targetY,
                int targetZ,
                boolean autoSurfaceY,
                float power,
                float damage,
                float speed,
                float width,
                boolean filmsForAll,
                boolean confirmGravitia,
                boolean fromDesk,
                boolean breakBlocks,
                boolean eraseAll,
                boolean isGravitia
        ) {
            this.playerId = playerId;
            this.consolePos = consolePos;
            this.dimension = dimension;
            this.consoleChunk = consoleChunk;
            this.playerBodyChunk = playerBodyChunk;
            this.targetChunk = targetChunk;
            this.skillIndex = skillIndex;
            this.skillTitle = skillTitle;
            this.color = color;
            this.targetX = targetX;
            this.targetY = targetY;
            this.targetZ = targetZ;
            this.autoSurfaceY = autoSurfaceY;
            this.power = power;
            this.damage = damage;
            this.speed = speed;
            this.width = width;
            this.filmsForAll = filmsForAll;
            this.confirmGravitia = confirmGravitia;
            this.fromDesk = fromDesk;
            this.breakBlocks = breakBlocks;
            this.eraseAll = eraseAll;
            this.isGravitia = isGravitia;
            this.focusX = targetX + 0.5;
            this.focusY = targetY + 42.0;
            this.focusZ = targetZ + 0.5;
        }
    }

    private LaunchCutsceneManager() {
    }

    public static boolean clearStaleSessionOnInteract(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        LaunchSession session = SESSIONS.get(player.getUUID());
        if (session != null && (session.totalTicks > PRESS_DURATION_TICKS + 15 || session.phase == Phase.AFTERMATH)) {
            ControlYourStar.LOGGER.warn("Clearing stale launch session (phase={}, totalTicks={}) on console interact for {}",
                    session.phase, session.totalTicks, player.getGameProfile().getName());
            finish(player, true);
            return true;
        }
        return false;
    }

    public static boolean beginLaunchSequence(
            ServerPlayer player,
            OrbitalConsoleBlockEntity console,
            boolean confirmGravitia,
            boolean fromDesk,
            boolean playCutscene,
            boolean forceGravitia
    ) {
        if (player == null || console == null || player.hasDisconnected() || !player.isAlive()) {
            return false;
        }
        if (player.getServer() != null && !player.getServer().isRunning()) {
            return false;
        }
        LaunchSession existing = SESSIONS.get(player.getUUID());
        if (existing != null) {
            int staleThreshold = existing.isGravitia ? 2200 : 300;
            if (existing.totalTicks > staleThreshold) {
                ControlYourStar.LOGGER.warn("Replacing stale launch session ({} ticks) for {}",
                        existing.totalTicks, player.getGameProfile().getName());
                finish(player, false);
            } else {
                ControlYourStar.LOGGER.warn("Launch ignored: session already active (phase={}, ticks={}) for {}",
                        existing.phase, existing.totalTicks, player.getGameProfile().getName());
                ControlYourStar.RIMU_MOD.log().warn("Launch ignored: session already active for {}",
                        player.getGameProfile().getName());
                ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                        false, "message.control_your_star.already_active", existing.skillTitle, 0));
                return false;
            }
        }

        if (!console.canOperate(player)) {
            ControlYourStar.LOGGER.info("Launch rejected for {} at {}: missing Stellar Remote",
                    player.getGameProfile().getName(), console.getBlockPos());
            ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                    false, "message.control_your_star.missing_remote", "", 0));
            return false;
        }
        if (!console.isArmed()) {
            ControlYourStar.LOGGER.info("Launch rejected for {} at {}: safety interlock SAFE",
                    player.getGameProfile().getName(), console.getBlockPos());
            ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                    false, "message.control_your_star.not_armed", "", 0));
            return false;
        }

        int launchSkillIndex = console.getSelectedSkillIndex();
        if (forceGravitia) {
            int gravIdx = TssBridge.findGravitiaSkillIndex();
            if (gravIdx < 0) {
                ControlYourStar.LOGGER.warn("Launch rejected for {}: Gravitia skill not found",
                        player.getGameProfile().getName());
                ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                        false, "message.control_your_star.invalid_skill", "", 0));
                return false;
            }
            launchSkillIndex = gravIdx;
        }

        TssBridge.FireResult precheck = TssBridge.validateBeforeLaunch(
                player,
                console.getBlockPos(),
                launchSkillIndex,
                console.getTargetX(),
                console.getTargetY(),
                console.getTargetZ(),
                confirmGravitia
        );
        if (!precheck.success()) {
            ControlYourStar.LOGGER.info("Launch precheck rejected for {} (skill={}) at ({}, {}, {}): {} [{}]",
                    player.getGameProfile().getName(), launchSkillIndex,
                    console.getTargetX(), console.getTargetY(), console.getTargetZ(),
                    precheck.messageKey(), precheck.arg());
            ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                    false, precheck.messageKey(), precheck.arg(), precheck.durationTicks()));
            return false;
        }

        if (OrbitalCameraManager.isActive(player.getUUID())) {
            OrbitalCameraManager.exit(player, true);
        }

        ServerLevel level = player.serverLevel();
        BlockPos cPos = console.getBlockPos().immutable();
        int tx = console.getTargetX();
        int tz = console.getTargetZ();
        int resolvedY = resolveSurfaceY(level, tx, console.getTargetY(), tz, console.isAutoSurfaceY());

        var skill = TssBridge.getSkill(launchSkillIndex);
        boolean isGravitia = forceGravitia || (skill != null && "gravitia".equalsIgnoreCase(skill.id()));
        int skillColor = forceGravitia
                ? (skill != null ? skill.color() : 0xA855F7)
                : (console.getColor() != 0 ? console.getColor() : (skill != null ? skill.color() : 0x38BDF8));
        String skillTitle = skill != null ? skill.title() : precheck.arg();
        boolean breakBlocks = console.isBreakBlocks();
        boolean eraseAll = console.isEraseAll();

        boolean wardHit = TssBridge.warnWardsBeforeStrike(
                level,
                launchSkillIndex,
                tx,
                resolvedY,
                tz,
                console.getPower(),
                skillColor,
                playCutscene ? PRESS_DURATION_TICKS : 4,
                Math.max(40, precheck.durationTicks())
        );
        if (wardHit || TssBridge.isShelteredByWard(level, tx + 0.5, resolvedY + 0.5, tz + 0.5)) {
            S2CWardAlertPacket.sendIfSupported(player, new S2CWardAlertPacket(cPos, tx, resolvedY, tz, 32.0f, true));
        }

        if (!playCutscene) {
            ControlYourStar.LOGGER.info("Executing instant orbital strike ({}) at ({}, {}, {}) for {}",
                    skillTitle, tx, resolvedY, tz, player.getGameProfile().getName());
            TssBridge.FireResult result = TssBridge.fireRemoteStrike(
                    player,
                    cPos,
                    launchSkillIndex,
                    tx,
                    resolvedY,
                    tz,
                    console.isAutoSurfaceY(),
                    console.getPower(),
                    console.getDamage(),
                    console.getSpeed(),
                    console.getWidth(),
                    console.isFilmsForAll(),
                    skillColor,
                    confirmGravitia,
                    breakBlocks,
                    eraseAll
            );
            ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                    result.success(), result.messageKey(), result.arg(), result.durationTicks()));
            if (result.success()) {
                console.addStrikeLog(result.arg(), tx, resolvedY, tz, player.getGameProfile().getName());
                ServerMapScanner.handleTileRequest(player, tx, tz, 1, true);
            }
            ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            return result.success();
        }

        ChunkPos consoleChunk = new ChunkPos(cPos);
        ChunkPos bodyChunk = new ChunkPos(player.blockPosition());
        ChunkPos targetChunk = new ChunkPos(SectionPos.blockToSectionCoord(tx), SectionPos.blockToSectionCoord(tz));

        ServerChunkCache cache = level.getChunkSource();
        cache.addRegionTicket(LAUNCH_ANCHOR_TICKET, consoleChunk, 2, consoleChunk);
        if (!bodyChunk.equals(consoleChunk)) {
            cache.addRegionTicket(LAUNCH_ANCHOR_TICKET, bodyChunk, 2, bodyChunk);
        }
        if (!isGravitia) {
            cache.addRegionTicket(LAUNCH_PRELOAD_TICKET, targetChunk, 2, targetChunk);
        }

        LaunchSession session = new LaunchSession(
                player.getUUID(),
                cPos,
                level.dimension(),
                consoleChunk,
                bodyChunk,
                targetChunk,
                launchSkillIndex,
                skillTitle,
                skillColor,
                tx,
                resolvedY,
                tz,
                console.isAutoSurfaceY(),
                console.getPower(),
                console.getDamage(),
                console.getSpeed(),
                console.getWidth(),
                console.isFilmsForAll(),
                confirmGravitia,
                fromDesk,
                breakBlocks,
                eraseAll,
                isGravitia
        );
        SESSIONS.put(player.getUUID(), session);

        ControlYourStar.LOGGER.info("Starting launch PRESS sequence ({}) at ({}, {}, {}) for {} (fromDesk={})",
                skillTitle, tx, resolvedY, tz, player.getGameProfile().getName(), fromDesk);
        ModNetwork.sendToPlayer(player, S2CLaunchCutscenePacket.press(
                cPos, tx, resolvedY, tz, skillTitle, skillColor, fromDesk));
        return true;
    }

    public static void updateFocus(ServerPlayer player, boolean streamTarget, double x, double y, double z) {
        if (player == null) {
            return;
        }
        LaunchSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(session.dimension)) {
            finish(player, true);
            return;
        }

        double[] clamped = OrbitalCameraManager.clampCameraPos(
                x, y, z,
                level.getMinBuildHeight(), level.getMaxBuildHeight(),
                level.getWorldBorder().getMinX() + 4.0, level.getWorldBorder().getMaxX() - 4.0,
                level.getWorldBorder().getMinZ() + 4.0, level.getWorldBorder().getMaxZ() - 4.0
        );
        session.streamingTarget = streamTarget;
        session.focusX = clamped[0];
        session.focusY = clamped[1];
        session.focusZ = clamped[2];
        level.getChunkSource().chunkMap.move(player);
    }

    public static void beginAftermathFromClient(ServerPlayer player) {
        if (player == null) {
            return;
        }
        LaunchSession session = SESSIONS.get(player.getUUID());
        if (session == null || session.phase != Phase.STRIKE_LIVE) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(session.dimension)) {
            finish(player, true);
            return;
        }
        session.phase = Phase.AFTERMATH;
        session.phaseTicks = 0;
        session.streamingTarget = false;
        session.focusX = session.consolePos.getX() + 0.5;
        session.focusY = session.consolePos.getY() + 1.0;
        session.focusZ = session.consolePos.getZ() + 0.5;
        level.getChunkSource().chunkMap.move(player);
        ServerMapScanner.handleTileRequest(player, session.targetX, session.targetZ, 1, true);
    }

    public static void finish(ServerPlayer player, boolean notifyClient) {
        if (player == null) {
            return;
        }
        LaunchSession removed = SESSIONS.remove(player.getUUID());
        if (removed == null) {
            if (notifyClient) {
                ModNetwork.sendToPlayer(player, S2CLaunchCutscenePacket.end());
            }
            return;
        }
        if (removed.phase == Phase.PRESS) {
            ControlYourStar.LOGGER.warn("Launch PRESS session aborted before firing (phaseTicks={}/{}, notifyClient={}) for {}",
                    removed.phaseTicks, PRESS_DURATION_TICKS, notifyClient, player.getGameProfile().getName());
        }

        MinecraftServer server = player.getServer();
        ServerLevel level = server != null ? server.getLevel(removed.dimension) : player.serverLevel();
        if (level != null) {
            ServerChunkCache cache = level.getChunkSource();
            cache.removeRegionTicket(LAUNCH_ANCHOR_TICKET, removed.consoleChunk, 2, removed.consoleChunk);
            if (!removed.playerBodyChunk.equals(removed.consoleChunk)) {
                cache.removeRegionTicket(LAUNCH_ANCHOR_TICKET, removed.playerBodyChunk, 2, removed.playerBodyChunk);
            }
            if (player.serverLevel().dimension().equals(removed.dimension)) {
                cache.chunkMap.move(player);
                ServerMapScanner.handleTileRequest(player, removed.targetX, removed.targetZ, 1, true);
            }
        }

        if (notifyClient) {
            ModNetwork.sendToPlayer(player, S2CLaunchCutscenePacket.end());
        }
    }

    public static int abortAll(MinecraftServer server) {
        if (SESSIONS.isEmpty()) {
            return 0;
        }
        List<LaunchSession> snapshot = new ArrayList<>(SESSIONS.values());
        for (LaunchSession session : snapshot) {
            ServerPlayer p = server != null ? server.getPlayerList().getPlayer(session.playerId) : null;
            if (p != null) {
                finish(p, true);
            } else {
                SESSIONS.remove(session.playerId);
                if (server != null) {
                    ServerLevel level = server.getLevel(session.dimension);
                    if (level != null) {
                        ServerChunkCache cache = level.getChunkSource();
                        cache.removeRegionTicket(LAUNCH_ANCHOR_TICKET, session.consoleChunk, 2, session.consoleChunk);
                        if (!session.playerBodyChunk.equals(session.consoleChunk)) {
                            cache.removeRegionTicket(LAUNCH_ANCHOR_TICKET, session.playerBodyChunk, 2, session.playerBodyChunk);
                        }
                    }
                }
            }
        }
        return snapshot.size();
    }

    public static void clearPlayer(UUID playerId) {
        SESSIONS.remove(playerId);
    }

    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        List<LaunchSession> snapshot = new ArrayList<>(SESSIONS.values());
        for (LaunchSession session : snapshot) {
            ServerPlayer player = server.getPlayerList().getPlayer(session.playerId);
            if (player == null || !player.isAlive()) {
                SESSIONS.remove(session.playerId);
                continue;
            }
            ServerLevel level = player.serverLevel();
            if (!level.dimension().equals(session.dimension)) {
                finish(player, true);
                continue;
            }
            if (!(level.getBlockEntity(session.consolePos) instanceof OrbitalConsoleBlockEntity console)) {
                finish(player, true);
                continue;
            }

            session.phaseTicks++;
            session.totalTicks++;
            if (session.totalTicks >= computeSessionWatchdogTicks(session.estDurationTicks, session.isGravitia)) {
                ControlYourStar.LOGGER.warn("Launch session watchdog expired after {} ticks (phase={}, gravitia={}) for {}; cleaning up",
                        session.totalTicks, session.phase, session.isGravitia, player.getGameProfile().getName());
                finish(player, true);
                continue;
            }

            switch (session.phase) {
                case PRESS -> {
                    if (session.phaseTicks >= PRESS_DURATION_TICKS) {
                        triggerActualStrike(player, level, console, session);
                    }
                }
                case STRIKE_LIVE -> {
                    if (!session.isGravitia && session.phaseTicks % 15 == 0) {
                        level.getChunkSource().addRegionTicket(LAUNCH_PRELOAD_TICKET, session.targetChunk, 2, session.targetChunk);
                    }
                    if (session.streamingTarget && session.phaseTicks % 10 == 0) {
                        level.getChunkSource().chunkMap.move(player);
                    }

                    boolean trackable = TssBridge.canTrackStrikeActive(session.skillIndex);
                    boolean active = trackable ? TssBridge.isStrikeActive(session.skillIndex, player.getUUID()) : true;
                    int minGrace = session.isGravitia ? 60 : 25;
                    int maxStrikeTicks = session.isGravitia
                            ? Math.max(2200, session.estDurationTicks + 40)
                            : Math.max(140, session.estDurationTicks + 60);
                    if (session.phaseTicks >= minGrace && !active && !session.aftermathNotified) {
                        // Server strike finished before client film ended: notify client to queue aftermath
                        // as soon as CutsceneDirector finishes, without prematurely counting AFTERMATH_MAX_TICKS.
                        session.aftermathNotified = true;
                        if (!session.isGravitia) {
                            ServerMapScanner.handleTileRequest(player, session.targetX, session.targetZ, 1, true);
                        }
                        ModNetwork.sendToPlayer(player, S2CLaunchCutscenePacket.aftermath(
                                session.consolePos, session.targetX, session.targetY, session.targetZ,
                                session.skillTitle, session.color, session.fromDesk));
                    }
                    if (session.phaseTicks >= maxStrikeTicks) {
                        session.phase = Phase.AFTERMATH;
                        session.phaseTicks = 0;
                        if (session.isGravitia) {
                            session.streamingTarget = false;
                            session.focusX = session.consolePos.getX() + 0.5;
                            session.focusY = session.consolePos.getY() + 1.0;
                            session.focusZ = session.consolePos.getZ() + 0.5;
                            level.getChunkSource().chunkMap.move(player);
                        } else {
                            session.streamingTarget = true;
                            session.focusX = session.targetX + 0.5;
                            session.focusY = session.targetY + 42.0;
                            session.focusZ = session.targetZ + 0.5;
                            level.getChunkSource().addRegionTicket(LAUNCH_PRELOAD_TICKET, session.targetChunk, 2, session.targetChunk);
                            level.getChunkSource().chunkMap.move(player);
                            ServerMapScanner.handleTileRequest(player, session.targetX, session.targetZ, 1, true);
                        }
                        if (!session.aftermathNotified) {
                            session.aftermathNotified = true;
                            ModNetwork.sendToPlayer(player, S2CLaunchCutscenePacket.aftermath(
                                    session.consolePos, session.targetX, session.targetY, session.targetZ,
                                    session.skillTitle, session.color, session.fromDesk));
                        }
                    }
                }
                case AFTERMATH -> {
                    if (session.streamingTarget && session.phaseTicks % 10 == 0) {
                        level.getChunkSource().chunkMap.move(player);
                    }
                    if (session.phaseTicks >= AFTERMATH_MAX_TICKS) {
                        finish(player, true);
                    }
                }
            }
        }
    }

    private static void triggerActualStrike(
            ServerPlayer player,
            ServerLevel level,
            OrbitalConsoleBlockEntity console,
            LaunchSession session
    ) {
        TssBridge.FireResult result = TssBridge.fireRemoteStrike(
                player,
                session.consolePos,
                session.skillIndex,
                session.targetX,
                session.targetY,
                session.targetZ,
                session.autoSurfaceY,
                session.power,
                session.damage,
                session.speed,
                session.width,
                session.filmsForAll,
                session.color,
                session.confirmGravitia,
                session.breakBlocks,
                session.eraseAll
        );

        ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                result.success(), result.messageKey(), result.arg(), result.durationTicks()));

        if (!result.success()) {
            ControlYourStar.LOGGER.warn("Launch PRESS strike failed for {} at ({}, {}, {}): {} [{}]",
                    player.getGameProfile().getName(), session.targetX, session.targetY, session.targetZ,
                    result.messageKey(), result.arg());
            ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            finish(player, true);
            return;
        }

        ControlYourStar.LOGGER.info("Launch strike live ({}) at ({}, {}, {}) for {}",
                result.arg(), session.targetX, session.targetY, session.targetZ, player.getGameProfile().getName());

        console.addStrikeLog(
                result.arg(),
                session.targetX,
                session.targetY,
                session.targetZ,
                player.getGameProfile().getName()
        );
        ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));

        session.estDurationTicks = Math.max(40, result.durationTicks());
        session.phase = Phase.STRIKE_LIVE;
        session.phaseTicks = 0;
        if (session.isGravitia) {
            session.streamingTarget = false;
            session.focusX = session.consolePos.getX() + 0.5;
            session.focusY = session.consolePos.getY() + 1.0;
            session.focusZ = session.consolePos.getZ() + 0.5;
        } else {
            session.streamingTarget = true;
            session.focusX = session.targetX + 0.5;
            session.focusY = session.targetY + 42.0;
            session.focusZ = session.targetZ + 0.5;
        }
        level.getChunkSource().chunkMap.move(player);

        ModNetwork.sendToPlayer(player, S2CLaunchCutscenePacket.strikeLive(
                session.consolePos,
                session.targetX,
                session.targetY,
                session.targetZ,
                session.skillTitle,
                session.color,
                session.estDurationTicks,
                session.fromDesk
        ));
    }

    // ---- Mixin Hooks ----

    public static boolean hasActiveLaunch(ServerPlayer player) {
        return player != null && SESSIONS.containsKey(player.getUUID());
    }

    public static boolean hasOtherActiveLaunch(ServerLevel level, UUID excludePlayerId) {
        if (level == null || SESSIONS.isEmpty()) {
            return false;
        }
        for (LaunchSession session : SESSIONS.values()) {
            if (level.dimension().equals(session.dimension)
                    && (excludePlayerId == null || !session.playerId.equals(excludePlayerId))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isStreamingTarget(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        LaunchSession s = SESSIONS.get(player.getUUID());
        return s != null && s.streamingTarget && player.serverLevel().dimension().equals(s.dimension);
    }

    public static SectionPos getViewSectionPos(EntityAccess entity) {
        if (entity instanceof ServerPlayer sp) {
            LaunchSession s = SESSIONS.get(sp.getUUID());
            if (s != null && s.streamingTarget && sp.serverLevel().dimension().equals(s.dimension)) {
                return SectionPos.of(
                        SectionPos.blockToSectionCoord(Mth.floor(s.focusX)),
                        SectionPos.blockToSectionCoord(Mth.floor(s.focusY)),
                        SectionPos.blockToSectionCoord(Mth.floor(s.focusZ))
                );
            }
        }
        return SectionPos.of(entity);
    }

    public static int getViewBlockX(ServerPlayer player) {
        LaunchSession s = SESSIONS.get(player.getUUID());
        if (s != null && s.streamingTarget && player.serverLevel().dimension().equals(s.dimension)) {
            return Mth.floor(s.focusX);
        }
        return player.getBlockX();
    }

    public static int getViewBlockZ(ServerPlayer player) {
        LaunchSession s = SESSIONS.get(player.getUUID());
        if (s != null && s.streamingTarget && player.serverLevel().dimension().equals(s.dimension)) {
            return Mth.floor(s.focusZ);
        }
        return player.getBlockZ();
    }

    public static Vec3 getViewPosition(ServerPlayer player) {
        LaunchSession s = SESSIONS.get(player.getUUID());
        if (s != null && s.streamingTarget && player.serverLevel().dimension().equals(s.dimension)) {
            return new Vec3(s.focusX, s.focusY, s.focusZ);
        }
        return player.position();
    }

    // ---- Pure Helpers (tested via JUnit 5) ----

    public static int computeSessionWatchdogTicks(boolean isGravitia) {
        return computeSessionWatchdogTicks(0, isGravitia);
    }

    public static int computeSessionWatchdogTicks(int estDurationTicks, boolean isGravitia) {
        return isGravitia ? GRAVITIA_SESSION_MAX_TOTAL_TICKS : Math.max(SESSION_MAX_TOTAL_TICKS, estDurationTicks + 180);
    }

    public static int computeStrikeLiveHardLimitTicks(int estimatedTicks, boolean isGravitia) {
        return isGravitia ? Math.max(2200, estimatedTicks + 80) : Math.max(180, estimatedTicks + 80);
    }

    public static boolean isClientPressTimedOut(int phaseTicks) {
        return phaseTicks > CLIENT_PRESS_TIMEOUT_TICKS;
    }

    public static boolean isClientStrikeLiveTimedOut(int phaseTicks, int estimatedTicks) {
        return isClientStrikeLiveTimedOut(phaseTicks, estimatedTicks, false);
    }

    public static boolean isClientStrikeLiveTimedOut(int phaseTicks, int estimatedTicks, boolean isGravitia) {
        return phaseTicks > computeStrikeLiveHardLimitTicks(estimatedTicks, isGravitia);
    }

    public static float computeButtonPressProgress(float tickInPress) {
        if (tickInPress <= 6.0f) {
            return 0.0f;
        }
        if (tickInPress >= 14.0f) {
            return 1.0f;
        }
        float t = (tickInPress - 6.0f) / 8.0f;
        return t * t * (3.0f - 2.0f * t);
    }

    public static float computeUplinkBeamIntensity(float tickInPress) {
        if (tickInPress < 12.0f || tickInPress > PRESS_DURATION_TICKS + 4.0f) {
            return 0.0f;
        }
        if (tickInPress < 18.0f) {
            float t = (tickInPress - 12.0f) / 6.0f;
            return t * t;
        }
        return 0.85f + 0.15f * Mth.sin((tickInPress - 18.0f) * 0.9f);
    }

    private static int resolveSurfaceY(ServerLevel level, int x, int fallbackY, int z, boolean autoY) {
        if (!autoY) {
            return fallbackY;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (chunk != null) {
            return chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        }
        return fallbackY;
    }
}

package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.ClientPacketHandler;
import com.lvs.controlyourstar.config.ModConfig;
import com.lvs.controlyourstar.data.SavedWaypoint;
import com.lvs.controlyourstar.data.StrikeLogEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

public record S2CConsoleSyncPacket(
        BlockPos pos,
        int targetX,
        int targetY,
        int targetZ,
        boolean autoSurfaceY,
        int selectedSkillIndex,
        float power,
        float damage,
        float speed,
        float width,
        int color,
        boolean filmsForAll,
        boolean armed,
        boolean breakBlocks,
        boolean eraseAll,
        boolean allowGravitia,
        boolean requireRemote,
        boolean strikeActiveLocked,
        List<SavedWaypoint> waypoints,
        List<StrikeLogEntry> logs,
        List<TssBridge.SkillMetadata> skills,
        int[] cooldowns,
        List<ActiveStrikeDto> activeStrikes
)  implements CustomPacketPayload {
    public static final Type<S2CConsoleSyncPacket> TYPE = ModNetwork.type("s2c_console_sync");
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CConsoleSyncPacket> STREAM_CODEC =
            ModNetwork.codec(S2CConsoleSyncPacket::encode, S2CConsoleSyncPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record ActiveStrikeDto(
            String skillTitle,
            int color,
            int targetX,
            int targetZ,
            float radiusBlocks,
            int remainingTicks,
            int totalTicks
    ) {
    }

    public static S2CConsoleSyncPacket create(OrbitalConsoleBlockEntity console, ServerPlayer player) {
        List<TssBridge.SkillMetadata> meta = TssBridge.getSkillMetadataList();
        int[] cds = TssBridge.getCooldowns(player, meta);
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        List<ActiveStrikeDto> active = new ArrayList<>();
        for (TssBridge.ActiveStrike s : TssBridge.getActiveStrikes(level)) {
            active.add(new ActiveStrikeDto(
                    s.skillTitle(),
                    s.color(),
                    s.targetX(),
                    s.targetZ(),
                    s.radiusBlocks(),
                    s.remainingTicks(now),
                    s.estimatedDurationTicks()
            ));
        }

        return new S2CConsoleSyncPacket(
                console.getBlockPos(),
                console.getTargetX(),
                console.getTargetY(),
                console.getTargetZ(),
                console.isAutoSurfaceY(),
                console.getSelectedSkillIndex(),
                console.getPower(),
                console.getDamage(),
                console.getSpeed(),
                console.getWidth(),
                console.getColor(),
                console.isFilmsForAll(),
                console.isArmed(),
                console.isBreakBlocks(),
                console.isEraseAll(),
                ModConfig.ALLOW_GRAVITIA_FROM_CONSOLE.get(),
                ModConfig.REQUIRE_REMOTE_IN_SLOT.get(),
                TssBridge.isLaunchBlockedByActiveStrike(player),
                new ArrayList<>(console.getWaypoints()),
                new ArrayList<>(console.getLogs()),
                meta,
                cds,
                active
        );
    }

    public static void encode(S2CConsoleSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeInt(msg.targetX);
        buf.writeInt(msg.targetY);
        buf.writeInt(msg.targetZ);
        buf.writeBoolean(msg.autoSurfaceY);
        buf.writeInt(msg.selectedSkillIndex);
        buf.writeFloat(msg.power);
        buf.writeFloat(msg.damage);
        buf.writeFloat(msg.speed);
        buf.writeFloat(msg.width);
        buf.writeInt(msg.color);
        buf.writeBoolean(msg.filmsForAll);
        buf.writeBoolean(msg.armed);
        buf.writeBoolean(msg.breakBlocks);
        buf.writeBoolean(msg.eraseAll);
        buf.writeBoolean(msg.allowGravitia);
        buf.writeBoolean(msg.requireRemote);
        buf.writeBoolean(msg.strikeActiveLocked);

        buf.writeVarInt(msg.waypoints.size());
        for (SavedWaypoint wp : msg.waypoints) {
            wp.write(buf);
        }

        buf.writeVarInt(msg.logs.size());
        for (StrikeLogEntry log : msg.logs) {
            log.write(buf);
        }

        buf.writeVarInt(msg.skills.size());
        for (TssBridge.SkillMetadata s : msg.skills) {
            buf.writeVarInt(s.index());
            buf.writeUtf(s.id(), 64);
            buf.writeUtf(s.tier(), 32);
            buf.writeUtf(s.title(), 96);
            buf.writeInt(s.color());
            buf.writeBoolean(s.colorPicker());
            buf.writeVarInt(s.cooldownTicks());
            buf.writeVarInt(s.durationTicks());
            buf.writeFloat(s.powerMin());
            buf.writeFloat(s.powerMax());
            buf.writeFloat(s.powerInitial());
            buf.writeBoolean(s.powerFactor());
            buf.writeFloat(s.powerBlocks());
            buf.writeBoolean(s.powerEndless());
            buf.writeUtf(s.powerKey(), 64);
            buf.writeFloat(s.warnAbove());
            buf.writeBoolean(s.hasWidth());
            buf.writeFloat(s.widthMin());
            buf.writeFloat(s.widthMax());
            buf.writeFloat(s.widthInitial());
            buf.writeBoolean(s.powerSliders());
            buf.writeBoolean(s.speedSlider());
            buf.writeFloat(s.speedMin());
            buf.writeFloat(s.speedMax());
            buf.writeFloat(s.speedInitial());
            buf.writeVarInt(s.damageSteps().length);
            for (float d : s.damageSteps()) {
                buf.writeFloat(d);
            }
            buf.writeBoolean(s.isGravitia());
            buf.writeUtf(s.selectWarning() != null ? s.selectWarning() : "", 160);
            buf.writeFloat(s.warnWidthAbove());
            buf.writeBoolean(s.erasureAllowed());
        }

        buf.writeVarInt(msg.cooldowns.length);
        for (int cd : msg.cooldowns) {
            buf.writeVarInt(cd);
        }

        buf.writeVarInt(msg.activeStrikes.size());
        for (ActiveStrikeDto a : msg.activeStrikes) {
            buf.writeUtf(a.skillTitle(), 96);
            buf.writeInt(a.color());
            buf.writeInt(a.targetX());
            buf.writeInt(a.targetZ());
            buf.writeFloat(a.radiusBlocks());
            buf.writeVarInt(a.remainingTicks());
            buf.writeVarInt(a.totalTicks());
        }
    }

    public static S2CConsoleSyncPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int tx = buf.readInt();
        int ty = buf.readInt();
        int tz = buf.readInt();
        boolean autoY = buf.readBoolean();
        int skillIdx = buf.readInt();
        float power = buf.readFloat();
        float damage = buf.readFloat();
        float speed = buf.readFloat();
        float width = buf.readFloat();
        int color = buf.readInt();
        boolean films = buf.readBoolean();
        boolean armed = buf.readBoolean();
        boolean breakBlocks = buf.readBoolean();
        boolean eraseAll = buf.readBoolean();
        boolean allowGrav = buf.readBoolean();
        boolean reqRemote = buf.readBoolean();
        boolean strikeActiveLocked = buf.readBoolean();

        int wpCount = buf.readVarInt();
        List<SavedWaypoint> waypoints = new ArrayList<>(wpCount);
        for (int i = 0; i < wpCount; i++) {
            waypoints.add(SavedWaypoint.read(buf));
        }

        int logCount = buf.readVarInt();
        List<StrikeLogEntry> logs = new ArrayList<>(logCount);
        for (int i = 0; i < logCount; i++) {
            logs.add(StrikeLogEntry.read(buf));
        }

        int skillCount = buf.readVarInt();
        List<TssBridge.SkillMetadata> skills = new ArrayList<>(skillCount);
        for (int i = 0; i < skillCount; i++) {
            int index = buf.readVarInt();
            String id = buf.readUtf(64);
            String tier = buf.readUtf(32);
            String title = buf.readUtf(96);
            int scolor = buf.readInt();
            boolean colorPicker = buf.readBoolean();
            int cd = buf.readVarInt();
            int dur = buf.readVarInt();
            float pMin = buf.readFloat();
            float pMax = buf.readFloat();
            float pInit = buf.readFloat();
            boolean pFactor = buf.readBoolean();
            float pBlocks = buf.readFloat();
            boolean pEndless = buf.readBoolean();
            String pKey = buf.readUtf(64);
            float warn = buf.readFloat();
            boolean hasW = buf.readBoolean();
            float wMin = buf.readFloat();
            float wMax = buf.readFloat();
            float wInit = buf.readFloat();
            boolean pSliders = buf.readBoolean();
            boolean sSlider = buf.readBoolean();
            float sMin = buf.readFloat();
            float sMax = buf.readFloat();
            float sInit = buf.readFloat();
            int dLen = buf.readVarInt();
            float[] dSteps = new float[dLen];
            for (int j = 0; j < dLen; j++) {
                dSteps[j] = buf.readFloat();
            }
            boolean isGrav = buf.readBoolean();
            String selectWarning = buf.readUtf(160);
            float warnWidthAbove = buf.readFloat();
            boolean erasureAllowed = buf.readBoolean();
            skills.add(new TssBridge.SkillMetadata(
                    index, id, tier, title, scolor, colorPicker, cd, dur,
                    pMin, pMax, pInit, pFactor, pBlocks, pEndless, pKey, warn,
                    hasW, wMin, wMax, wInit, pSliders, sSlider, sMin, sMax, sInit, dSteps, isGrav,
                    selectWarning, warnWidthAbove, erasureAllowed
            ));
        }

        int cdLen = buf.readVarInt();
        int[] cds = new int[cdLen];
        for (int i = 0; i < cdLen; i++) {
            cds[i] = buf.readVarInt();
        }

        int activeCount = buf.readVarInt();
        List<ActiveStrikeDto> active = new ArrayList<>(activeCount);
        for (int i = 0; i < activeCount; i++) {
            active.add(new ActiveStrikeDto(
                    buf.readUtf(96),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readVarInt()
            ));
        }

        return new S2CConsoleSyncPacket(
                pos, tx, ty, tz, autoY, skillIdx, power, damage, speed, width, color, films, armed,
                breakBlocks, eraseAll, allowGrav, reqRemote, strikeActiveLocked, waypoints, logs, skills, cds, active
        );
    }

    public static void handleClient(S2CConsoleSyncPacket msg) {
        ClientPacketHandler.handleSync(msg);
    }
}

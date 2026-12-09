package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;


public record C2SFireStrikePacket(
        BlockPos pos,
        boolean confirmGravitia,
        boolean fromDesk,
        boolean playCutscene,
        boolean forceGravitia
)  implements CustomPacketPayload {
    public static final Type<C2SFireStrikePacket> TYPE = ModNetwork.type("c2s_fire_strike");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SFireStrikePacket> STREAM_CODEC =
            ModNetwork.codec(C2SFireStrikePacket::encode, C2SFireStrikePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SFireStrikePacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeBoolean(msg.confirmGravitia);
        buf.writeBoolean(msg.fromDesk);
        buf.writeBoolean(msg.playCutscene);
        buf.writeBoolean(msg.forceGravitia);
    }

    public static C2SFireStrikePacket decode(FriendlyByteBuf buf) {
        return new C2SFireStrikePacket(
                buf.readBlockPos(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }

    public static void handleServer(C2SFireStrikePacket msg, ServerPlayer player) {
        try {
            if (player == null || player.hasDisconnected() || !player.isAlive()) {
                return;
            }
            if (player.level().getServer() != null && !player.level().getServer().isRunning()) {
                return;
            }
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
                ControlYourStar.LOGGER.warn("Dropped C2SFireStrikePacket for {}: player at ({}, {}, {}) too far from console {}",
                        player.getScoreboardName(), player.getX(), player.getY(), player.getZ(), msg.pos);
                return;
            }
            if (!(player.serverLevel().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console)) {
                ControlYourStar.LOGGER.warn("Dropped C2SFireStrikePacket for {}: no OrbitalConsoleBlockEntity at {}",
                        player.getScoreboardName(), msg.pos);
                return;
            }
            LaunchCutsceneManager.beginLaunchSequence(
                    player, console, msg.confirmGravitia, msg.fromDesk, msg.playCutscene, msg.forceGravitia);
        } catch (Throwable t) {
            ControlYourStar.LOGGER.error("Error handling C2SFireStrikePacket at {}", msg.pos, t);
        }
    }
}

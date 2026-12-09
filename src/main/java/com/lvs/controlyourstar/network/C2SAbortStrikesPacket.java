package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;


public record C2SAbortStrikesPacket(BlockPos pos)  implements CustomPacketPayload {
    public static final Type<C2SAbortStrikesPacket> TYPE = ModNetwork.type("c2s_abort_strikes");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SAbortStrikesPacket> STREAM_CODEC =
            ModNetwork.codec(C2SAbortStrikesPacket::encode, C2SAbortStrikesPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SAbortStrikesPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static C2SAbortStrikesPacket decode(FriendlyByteBuf buf) {
        return new C2SAbortStrikesPacket(buf.readBlockPos());
    }

    public static void handleServer(C2SAbortStrikesPacket msg, ServerPlayer player) {
            if (player == null) return;
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) return;

            int stopped = TssBridge.abortAllStrikes(player);
            if (stopped < 0) {
                ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                        false, "message.control_your_star.abort_denied", "", 0));
            } else {
                int cancelledSessions = LaunchCutsceneManager.abortAll(player.level().getServer());
                int totalHalted = stopped + cancelledSessions;
                ControlYourStar.LOGGER.info("Emergency Abort by {}: halted {} strike(s) and {} launch session(s)",
                        player.getScoreboardName(), stopped, cancelledSessions);
                ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                        true, "message.control_your_star.abort_done", Integer.toString(totalHalted), 0));
            }

            if (player.serverLevel().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
    }
}

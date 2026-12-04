package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SAbortStrikesPacket(BlockPos pos) {
    public static void encode(C2SAbortStrikesPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static C2SAbortStrikesPacket decode(FriendlyByteBuf buf) {
        return new C2SAbortStrikesPacket(buf.readBlockPos());
    }

    public static void handle(C2SAbortStrikesPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) return;

            int stopped = TssBridge.abortAllStrikes(player);
            if (stopped < 0) {
                ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                        false, "message.control_your_star.abort_denied", "", 0));
            } else {
                int cancelledSessions = LaunchCutsceneManager.abortAll(player.getServer());
                int totalHalted = stopped + cancelledSessions;
                ControlYourStar.LOGGER.info("Emergency Abort by {}: halted {} strike(s) and {} launch session(s)",
                        player.getGameProfile().getName(), stopped, cancelledSessions);
                ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                        true, "message.control_your_star.abort_done", Integer.toString(totalHalted), 0));
            }

            if (player.level().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
        });
        ctx.setPacketHandled(true);
    }
}

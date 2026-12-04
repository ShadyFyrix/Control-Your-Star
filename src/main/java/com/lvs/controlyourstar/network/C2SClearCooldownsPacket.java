package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SClearCooldownsPacket(BlockPos pos) {
    public static void encode(C2SClearCooldownsPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos != null ? msg.pos : BlockPos.ZERO);
    }

    public static C2SClearCooldownsPacket decode(FriendlyByteBuf buf) {
        return new C2SClearCooldownsPacket(buf.readBlockPos());
    }

    public static void handle(C2SClearCooldownsPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            if (msg.pos != null && !BlockPos.ZERO.equals(msg.pos)
                    && player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
                return;
            }
            boolean ok = TssBridge.clearCooldowns(player);
            ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                    ok,
                    ok ? "message.control_your_star.cooldowns_cleared" : "message.control_your_star.cooldowns_denied",
                    "",
                    0
            ));
            if (ok && msg.pos != null && player.level().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
        });
        ctx.setPacketHandled(true);
    }
}

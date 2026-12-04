package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SRequestConsoleSyncPacket(BlockPos pos) {
    public static void encode(C2SRequestConsoleSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static C2SRequestConsoleSyncPacket decode(FriendlyByteBuf buf) {
        return new C2SRequestConsoleSyncPacket(buf.readBlockPos());
    }

    public static void handle(C2SRequestConsoleSyncPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) return;
            if (player.level().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
        });
        ctx.setPacketHandled(true);
    }
}

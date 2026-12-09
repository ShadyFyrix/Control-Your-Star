package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;


public record C2SRequestConsoleSyncPacket(BlockPos pos)  implements CustomPacketPayload {
    public static final Type<C2SRequestConsoleSyncPacket> TYPE = ModNetwork.type("c2s_request_console_sync");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SRequestConsoleSyncPacket> STREAM_CODEC =
            ModNetwork.codec(C2SRequestConsoleSyncPacket::encode, C2SRequestConsoleSyncPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SRequestConsoleSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static C2SRequestConsoleSyncPacket decode(FriendlyByteBuf buf) {
        return new C2SRequestConsoleSyncPacket(buf.readBlockPos());
    }

    public static void handleServer(C2SRequestConsoleSyncPacket msg, ServerPlayer player) {
            if (player == null) return;
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) return;
            if (player.serverLevel().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
    }
}

package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.map.ServerMapScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;


public record C2SRequestMapTilePacket(BlockPos consolePos, int centerX, int centerZ, int scale, boolean liveRecon)  implements CustomPacketPayload {
    public static final Type<C2SRequestMapTilePacket> TYPE = ModNetwork.type("c2s_request_map_tile");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SRequestMapTilePacket> STREAM_CODEC =
            ModNetwork.codec(C2SRequestMapTilePacket::encode, C2SRequestMapTilePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SRequestMapTilePacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.consolePos);
        buf.writeInt(msg.centerX);
        buf.writeInt(msg.centerZ);
        buf.writeVarInt(msg.scale);
        buf.writeBoolean(msg.liveRecon);
    }

    public static C2SRequestMapTilePacket decode(FriendlyByteBuf buf) {
        return new C2SRequestMapTilePacket(
                buf.readBlockPos(),
                buf.readInt(),
                buf.readInt(),
                buf.readVarInt(),
                buf.readBoolean()
        );
    }

    public static void handleServer(C2SRequestMapTilePacket msg, ServerPlayer player) {
        try {
            if (player == null || player.hasDisconnected() || !player.isAlive()) {
                return;
            }
            if (player.serverLevel().getServer() != null && !player.serverLevel().getServer().isRunning()) {
                return;
            }
            if (player.distanceToSqr(msg.consolePos.getX() + 0.5, msg.consolePos.getY() + 0.5, msg.consolePos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
                return;
            }
            if (!ServerMapScanner.tryAcquireRateLimit(player, player.serverLevel())) {
                return;
            }
            ServerMapScanner.handleTileRequest(player, msg.centerX, msg.centerZ, msg.scale, msg.liveRecon);
        } catch (Throwable t) {
            ControlYourStar.LOGGER.error("Error handling C2SRequestMapTilePacket for {}", msg.consolePos, t);
        }
    }
}

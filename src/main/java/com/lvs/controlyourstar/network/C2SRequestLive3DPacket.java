package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.map.ServerLive3DScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;


public record C2SRequestLive3DPacket(BlockPos consolePos, int centerX, int centerZ)  implements CustomPacketPayload {
    public static final Type<C2SRequestLive3DPacket> TYPE = ModNetwork.type("c2s_request_live_3d");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SRequestLive3DPacket> STREAM_CODEC =
            ModNetwork.codec(C2SRequestLive3DPacket::encode, C2SRequestLive3DPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SRequestLive3DPacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.consolePos);
        buf.writeInt(pkt.centerX);
        buf.writeInt(pkt.centerZ);
    }

    public static C2SRequestLive3DPacket decode(FriendlyByteBuf buf) {
        return new C2SRequestLive3DPacket(buf.readBlockPos(), buf.readInt(), buf.readInt());
    }

    public static void handleServer(C2SRequestLive3DPacket pkt, ServerPlayer player) {
        try {
            if (player == null) {
                return;
            }
            if (player.distanceToSqr(pkt.consolePos.getX() + 0.5, pkt.consolePos.getY() + 0.5, pkt.consolePos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
                ControlYourStar.LOGGER.debug("Dropped C2SRequestLive3DPacket at {} due to distance for {}", pkt.consolePos, player.getScoreboardName());
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!(level.getBlockEntity(pkt.consolePos) instanceof OrbitalConsoleBlockEntity)) {
                ControlYourStar.LOGGER.debug("Dropped C2SRequestLive3DPacket at {} because no OrbitalConsoleBlockEntity exists", pkt.consolePos);
                return;
            }
            if (!ServerLive3DScanner.tryAcquireRateLimit(player, level)) {
                return;
            }
            S2CLive3DPacket snapshot = ServerLive3DScanner.scan(level, pkt.consolePos, pkt.centerX, pkt.centerZ);
            ModNetwork.sendToPlayer(player, snapshot);
        } catch (Throwable t) {
            ControlYourStar.LOGGER.error("Error handling C2SRequestLive3DPacket for {}", pkt.consolePos, t);
        }
    }
}

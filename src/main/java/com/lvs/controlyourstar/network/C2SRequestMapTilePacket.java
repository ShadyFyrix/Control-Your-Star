package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.map.ServerMapScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SRequestMapTilePacket(BlockPos consolePos, int centerX, int centerZ, int scale, boolean liveRecon) {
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

    public static void handle(C2SRequestMapTilePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            try {
                ServerPlayer player = ctx.getSender();
                if (player == null || player.hasDisconnected() || !player.isAlive()) {
                    return;
                }
                if (player.getServer() != null && !player.getServer().isRunning()) {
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
        });
        ctx.setPacketHandled(true);
    }
}

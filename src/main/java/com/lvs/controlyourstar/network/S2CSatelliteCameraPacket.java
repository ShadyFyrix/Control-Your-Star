package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record S2CSatelliteCameraPacket(
        boolean active,
        BlockPos consolePos,
        double camX,
        double camY,
        double camZ,
        int lockedEntityId,
        float zoom
) {
    public static S2CSatelliteCameraPacket inactive() {
        return new S2CSatelliteCameraPacket(false, BlockPos.ZERO, 0.0, 128.0, 0.0, -1, 1.0f);
    }

    public static void encode(S2CSatelliteCameraPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.active);
        buf.writeBlockPos(msg.consolePos);
        buf.writeDouble(msg.camX);
        buf.writeDouble(msg.camY);
        buf.writeDouble(msg.camZ);
        buf.writeVarInt(msg.lockedEntityId);
        buf.writeFloat(msg.zoom);
    }

    public static S2CSatelliteCameraPacket decode(FriendlyByteBuf buf) {
        return new S2CSatelliteCameraPacket(
                buf.readBoolean(),
                buf.readBlockPos(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readVarInt(),
                buf.readFloat()
        );
    }

    public static void handle(S2CSatelliteCameraPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleSatelliteCamera(msg)));
        ctx.setPacketHandled(true);
    }
}

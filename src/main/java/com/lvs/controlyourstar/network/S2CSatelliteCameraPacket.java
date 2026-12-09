package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;



public record S2CSatelliteCameraPacket(
        boolean active,
        BlockPos consolePos,
        double camX,
        double camY,
        double camZ,
        int lockedEntityId,
        float zoom
)  implements CustomPacketPayload {
    public static final Type<S2CSatelliteCameraPacket> TYPE = ModNetwork.type("s2c_satellite_camera");
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CSatelliteCameraPacket> STREAM_CODEC =
            ModNetwork.codec(S2CSatelliteCameraPacket::encode, S2CSatelliteCameraPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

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

    public static void handleClient(S2CSatelliteCameraPacket msg) {
        ClientPacketHandler.handleSatelliteCamera(msg);
    }
}

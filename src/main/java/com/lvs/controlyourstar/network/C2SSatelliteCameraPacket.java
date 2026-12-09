package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;


public record C2SSatelliteCameraPacket(
        Action action,
        BlockPos consolePos,
        double x,
        double y,
        double z,
        boolean autoY,
        int lockedEntityId,
        float zoom
)  implements CustomPacketPayload {
    public static final Type<C2SSatelliteCameraPacket> TYPE = ModNetwork.type("c2s_satellite_camera");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SSatelliteCameraPacket> STREAM_CODEC =
            ModNetwork.codec(C2SSatelliteCameraPacket::encode, C2SSatelliteCameraPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Action {
        ENTER,
        MOVE,
        EXIT
    }

    public static C2SSatelliteCameraPacket enter(BlockPos consolePos, int targetX, int targetY, int targetZ, boolean autoY) {
        return new C2SSatelliteCameraPacket(Action.ENTER, consolePos, targetX, targetY, targetZ, autoY, -1, 1.0f);
    }

    public static C2SSatelliteCameraPacket move(BlockPos consolePos, double camX, double camY, double camZ, int lockedEntityId, float zoom) {
        return new C2SSatelliteCameraPacket(Action.MOVE, consolePos, camX, camY, camZ, false, lockedEntityId, zoom);
    }

    public static C2SSatelliteCameraPacket exit(BlockPos consolePos) {
        return new C2SSatelliteCameraPacket(Action.EXIT, consolePos, 0, 0, 0, false, -1, 1.0f);
    }

    public static void encode(C2SSatelliteCameraPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeBlockPos(msg.consolePos);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeBoolean(msg.autoY);
        buf.writeVarInt(msg.lockedEntityId);
        buf.writeFloat(msg.zoom);
    }

    public static C2SSatelliteCameraPacket decode(FriendlyByteBuf buf) {
        return new C2SSatelliteCameraPacket(
                buf.readEnum(Action.class),
                buf.readBlockPos(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readFloat()
        );
    }

    public static void handleServer(C2SSatelliteCameraPacket msg, ServerPlayer player) {
            if (player == null) {
                return;
            }
            switch (msg.action) {
                case ENTER -> OrbitalCameraManager.enter(
                        player,
                        msg.consolePos,
                        (int) Math.floor(msg.x),
                        (int) Math.floor(msg.y),
                        (int) Math.floor(msg.z),
                        msg.autoY
                );
                case MOVE -> OrbitalCameraManager.updateView(
                        player,
                        msg.x,
                        msg.y,
                        msg.z,
                        msg.lockedEntityId,
                        msg.zoom
                );
                case EXIT -> OrbitalCameraManager.exit(player, true);
            }
    }
}

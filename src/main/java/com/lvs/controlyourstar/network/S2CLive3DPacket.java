package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.client.ClientPacketHandler;
import com.lvs.controlyourstar.map.ServerLive3DScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;


import java.util.ArrayList;
import java.util.List;

public record S2CLive3DPacket(
        BlockPos consolePos,
        int centerX,
        int minY,
        int baseY,
        int centerZ,
        int[] paletteStateIds,
        int[] packedVoxels,
        List<EntityEntry> entities
)  implements CustomPacketPayload {
    public static final Type<S2CLive3DPacket> TYPE = ModNetwork.type("s2c_live_3d");
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CLive3DPacket> STREAM_CODEC =
            ModNetwork.codec(S2CLive3DPacket::encode, S2CLive3DPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record EntityEntry(
            int entityId,
            float x,
            float y,
            float z,
            float yaw,
            boolean hostile,
            boolean moving,
            boolean player,
            String shortName
    ) {
    }

    public static void encode(S2CLive3DPacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.consolePos);
        buf.writeInt(pkt.centerX);
        buf.writeInt(pkt.minY);
        buf.writeInt(pkt.baseY);
        buf.writeInt(pkt.centerZ);

        buf.writeVarInt(pkt.paletteStateIds.length);
        for (int stateId : pkt.paletteStateIds) {
            buf.writeVarInt(stateId);
        }

        buf.writeVarInt(pkt.packedVoxels.length);
        for (int voxel : pkt.packedVoxels) {
            buf.writeInt(voxel);
        }

        buf.writeVarInt(pkt.entities.size());
        for (EntityEntry e : pkt.entities) {
            buf.writeVarInt(e.entityId);
            buf.writeFloat(e.x);
            buf.writeFloat(e.y);
            buf.writeFloat(e.z);
            buf.writeFloat(e.yaw);
            buf.writeBoolean(e.hostile);
            buf.writeBoolean(e.moving);
            buf.writeBoolean(e.player);
            buf.writeUtf(e.shortName, 16);
        }
    }

    public static S2CLive3DPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int centerX = buf.readInt();
        int minY = buf.readInt();
        int baseY = buf.readInt();
        int centerZ = buf.readInt();

        int paletteLen = Math.min(65535, Math.max(0, buf.readVarInt()));
        int[] palette = new int[paletteLen];
        for (int i = 0; i < paletteLen; i++) {
            palette[i] = buf.readVarInt();
        }

        int voxelLen = Math.min(ServerLive3DScanner.MAX_VOXELS, Math.max(0, buf.readVarInt()));
        int[] voxels = new int[voxelLen];
        for (int i = 0; i < voxelLen; i++) {
            voxels[i] = buf.readInt();
        }

        int entityLen = Math.min(ServerLive3DScanner.MAX_ENTITIES, Math.max(0, buf.readVarInt()));
        List<EntityEntry> entities = new ArrayList<>(entityLen);
        for (int i = 0; i < entityLen; i++) {
            entities.add(new EntityEntry(
                    buf.readVarInt(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readUtf(16)
            ));
        }

        return new S2CLive3DPacket(pos, centerX, minY, baseY, centerZ, palette, voxels, entities);
    }

    public static void handleClient(S2CLive3DPacket pkt) {
        try {
            ClientPacketHandler.handleLive3D(pkt);
        } catch (Throwable t) {
            ControlYourStar.LOGGER.error("Error handling S2CLive3DPacket for {}", pkt.consolePos, t);
        }
    }
}

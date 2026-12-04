package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record S2CMapTilePacket(
        int centerX,
        int centerZ,
        int scale,
        int size,
        int[] argbPixels,
        short[] heights,
        byte[] realFlags,
        List<PlayerBlip> playerBlips,
        List<EntityBlip> entityBlips,
        List<WardBlip> wardBlips,
        boolean reconPending
) {
    public record PlayerBlip(String name, int x, int y, int z, boolean self) {
    }

    public record EntityBlip(int entityId, int x, int y, int z, boolean moving, boolean hostile) {
    }

    public record WardBlip(int x, int y, int z, float radius, boolean holding) {
    }

    public static void encode(S2CMapTilePacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.centerX);
        buf.writeInt(msg.centerZ);
        buf.writeVarInt(msg.scale);
        buf.writeVarInt(msg.size);
        int len = msg.size * msg.size;
        for (int i = 0; i < len; i++) {
            buf.writeInt(msg.argbPixels[i]);
        }
        for (int i = 0; i < len; i++) {
            buf.writeShort(msg.heights[i]);
        }
        buf.writeByteArray(msg.realFlags);
        buf.writeVarInt(msg.playerBlips.size());
        for (PlayerBlip b : msg.playerBlips) {
            buf.writeUtf(b.name(), 32);
            buf.writeInt(b.x());
            buf.writeInt(b.y());
            buf.writeInt(b.z());
            buf.writeBoolean(b.self());
        }
        buf.writeVarInt(msg.entityBlips.size());
        for (EntityBlip eb : msg.entityBlips) {
            buf.writeVarInt(eb.entityId());
            buf.writeInt(eb.x());
            buf.writeInt(eb.y());
            buf.writeInt(eb.z());
            buf.writeBoolean(eb.moving());
            buf.writeBoolean(eb.hostile());
        }
        List<WardBlip> wards = msg.wardBlips != null ? msg.wardBlips : List.of();
        int wardCount = Math.min(16, wards.size());
        buf.writeVarInt(wardCount);
        for (int i = 0; i < wardCount; i++) {
            WardBlip wb = wards.get(i);
            buf.writeInt(wb.x());
            buf.writeInt(wb.y());
            buf.writeInt(wb.z());
            buf.writeFloat(wb.radius());
            buf.writeBoolean(wb.holding());
        }
        buf.writeBoolean(msg.reconPending);
    }

    public static S2CMapTilePacket decode(FriendlyByteBuf buf) {
        int centerX = buf.readInt();
        int centerZ = buf.readInt();
        int scale = buf.readVarInt();
        int size = buf.readVarInt();
        int len = size * size;
        int[] pixels = new int[len];
        for (int i = 0; i < len; i++) {
            pixels[i] = buf.readInt();
        }
        short[] heights = new short[len];
        for (int i = 0; i < len; i++) {
            heights[i] = buf.readShort();
        }
        byte[] realFlags = buf.readByteArray(len);
        int blipCount = buf.readVarInt();
        List<PlayerBlip> blips = new ArrayList<>(blipCount);
        for (int i = 0; i < blipCount; i++) {
            blips.add(new PlayerBlip(
                    buf.readUtf(32),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readBoolean()
            ));
        }
        int entityCount = buf.readVarInt();
        List<EntityBlip> entities = new ArrayList<>(entityCount);
        for (int i = 0; i < entityCount; i++) {
            entities.add(new EntityBlip(
                    buf.readVarInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readBoolean(),
                    buf.readBoolean()
            ));
        }
        int wardCount = Math.min(16, buf.readVarInt());
        List<WardBlip> wards = new ArrayList<>(wardCount);
        for (int i = 0; i < wardCount; i++) {
            wards.add(new WardBlip(
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readFloat(),
                    buf.readBoolean()
            ));
        }
        boolean reconPending = buf.readBoolean();
        return new S2CMapTilePacket(centerX, centerZ, scale, size, pixels, heights, realFlags, blips, entities, wards, reconPending);
    }

    public static void handle(S2CMapTilePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleMapTile(msg)));
        ctx.setPacketHandled(true);
    }
}

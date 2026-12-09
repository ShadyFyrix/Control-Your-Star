package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import cyou.rimuru.rimulib.api.NetApi;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * S2C Ward shield alert transmitted through Rimulib's official {@link NetApi} channel.
 * Strictly common/server safe — never imports client classes.
 */
public record S2CWardAlertPacket(
        BlockPos consolePos,
        int targetX,
        int targetY,
        int targetZ,
        float radius,
        boolean activeShield
) implements CustomPacketPayload {
    public static final Type<S2CWardAlertPacket> PACKET =
            new Type<>(Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "ward_alert"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CWardAlertPacket> STREAM_CODEC =
            StreamCodec.of((buf, msg) -> write(msg, buf), S2CWardAlertPacket::read);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return PACKET;
    }

    public static void write(S2CWardAlertPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.consolePos);
        buf.writeInt(msg.targetX);
        buf.writeInt(msg.targetY);
        buf.writeInt(msg.targetZ);
        buf.writeFloat(msg.radius);
        buf.writeBoolean(msg.activeShield);
    }

    public static S2CWardAlertPacket read(FriendlyByteBuf buf) {
        return new S2CWardAlertPacket(
                buf.readBlockPos(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readFloat(),
                buf.readBoolean()
        );
    }

    public static void registerServer() {
        NetApi.toClient(PACKET, STREAM_CODEC);
    }

    public static void sendIfSupported(ServerPlayer player, S2CWardAlertPacket payload) {
        if (player != null && NetApi.canSend(player, PACKET)) {
            NetApi.send(player, payload);
        }
    }
}

package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import cyou.rimuru.rimulib.mc1211.api.NetApi;
import cyou.rimuru.rimulib.mc1211.net.RimuPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * S2C Ward shield alert transmitted through Rimulib's official {@link NetApi} / {@link RimuPacket} channel.
 * Strictly common/server safe — never imports client classes.
 */
public record S2CWardAlertPacket(
        BlockPos consolePos,
        int targetX,
        int targetY,
        int targetZ,
        float radius,
        boolean activeShield
) {
    public static final RimuPacket<S2CWardAlertPacket> PACKET = NetApi.packet(
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "ward_alert"),
            S2CWardAlertPacket.class,
            S2CWardAlertPacket::write,
            S2CWardAlertPacket::read
    );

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
        NetApi.toClient(PACKET);
    }

    public static void sendIfSupported(ServerPlayer player, S2CWardAlertPacket payload) {
        if (player != null && NetApi.canSend(player, PACKET)) {
            NetApi.send(player, payload);
        }
    }
}

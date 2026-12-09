package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;



public record S2CConsoleFeedbackPacket(boolean success, String messageKey, String arg, int durationTicks)  implements CustomPacketPayload {
    public static final Type<S2CConsoleFeedbackPacket> TYPE = ModNetwork.type("s2c_console_feedback");
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CConsoleFeedbackPacket> STREAM_CODEC =
            ModNetwork.codec(S2CConsoleFeedbackPacket::encode, S2CConsoleFeedbackPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(S2CConsoleFeedbackPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.success);
        buf.writeUtf(msg.messageKey, 128);
        buf.writeUtf(msg.arg, 128);
        buf.writeVarInt(msg.durationTicks);
    }

    public static S2CConsoleFeedbackPacket decode(FriendlyByteBuf buf) {
        return new S2CConsoleFeedbackPacket(
                buf.readBoolean(),
                buf.readUtf(128),
                buf.readUtf(128),
                buf.readVarInt()
        );
    }

    public static void handleClient(S2CConsoleFeedbackPacket msg) {
        ClientPacketHandler.handleFeedback(msg);
    }
}

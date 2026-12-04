package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record S2CConsoleFeedbackPacket(boolean success, String messageKey, String arg, int durationTicks) {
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

    public static void handle(S2CConsoleFeedbackPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleFeedback(msg)));
        ctx.setPacketHandled(true);
    }
}

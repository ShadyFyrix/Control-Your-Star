package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SLaunchCutscenePacket(
        Action action,
        BlockPos consolePos,
        boolean streamTarget,
        double x,
        double y,
        double z
) {
    public enum Action {
        FOCUS,
        START_AFTERMATH,
        EXIT
    }

    public static C2SLaunchCutscenePacket focus(BlockPos consolePos, boolean streamTarget, double x, double y, double z) {
        return new C2SLaunchCutscenePacket(Action.FOCUS, consolePos, streamTarget, x, y, z);
    }

    public static C2SLaunchCutscenePacket startAftermath(BlockPos consolePos) {
        return new C2SLaunchCutscenePacket(Action.START_AFTERMATH, consolePos, false, 0, 64, 0);
    }

    public static C2SLaunchCutscenePacket exit(BlockPos consolePos) {
        return new C2SLaunchCutscenePacket(Action.EXIT, consolePos, false, 0, 64, 0);
    }

    public static void encode(C2SLaunchCutscenePacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeBlockPos(msg.consolePos);
        buf.writeBoolean(msg.streamTarget);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
    }

    public static C2SLaunchCutscenePacket decode(FriendlyByteBuf buf) {
        return new C2SLaunchCutscenePacket(
                buf.readEnum(Action.class),
                buf.readBlockPos(),
                buf.readBoolean(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble()
        );
    }

    public static void handle(C2SLaunchCutscenePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            switch (msg.action) {
                case FOCUS -> LaunchCutsceneManager.updateFocus(player, msg.streamTarget, msg.x, msg.y, msg.z);
                case START_AFTERMATH -> LaunchCutsceneManager.beginAftermathFromClient(player);
                case EXIT -> LaunchCutsceneManager.finish(player, true);
            }
        });
        ctx.setPacketHandled(true);
    }
}

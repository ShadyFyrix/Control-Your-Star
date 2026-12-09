package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;



public record S2CLaunchCutscenePacket(
        Phase phase,
        BlockPos consolePos,
        int targetX,
        int targetY,
        int targetZ,
        String skillTitle,
        int color,
        int estTicks,
        boolean fromDesk
)  implements CustomPacketPayload {
    public static final Type<S2CLaunchCutscenePacket> TYPE = ModNetwork.type("s2c_launch_cutscene");
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CLaunchCutscenePacket> STREAM_CODEC =
            ModNetwork.codec(S2CLaunchCutscenePacket::encode, S2CLaunchCutscenePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Phase {
        PRESS,
        STRIKE_LIVE,
        AFTERMATH,
        END
    }

    public static S2CLaunchCutscenePacket press(
            BlockPos consolePos, int targetX, int targetY, int targetZ, String skillTitle, int color, boolean fromDesk
    ) {
        return new S2CLaunchCutscenePacket(Phase.PRESS, consolePos, targetX, targetY, targetZ, skillTitle, color, 22, fromDesk);
    }

    public static S2CLaunchCutscenePacket strikeLive(
            BlockPos consolePos, int targetX, int targetY, int targetZ, String skillTitle, int color, int estTicks, boolean fromDesk
    ) {
        return new S2CLaunchCutscenePacket(Phase.STRIKE_LIVE, consolePos, targetX, targetY, targetZ, skillTitle, color, estTicks, fromDesk);
    }

    public static S2CLaunchCutscenePacket aftermath(
            BlockPos consolePos, int targetX, int targetY, int targetZ, String skillTitle, int color, boolean fromDesk
    ) {
        return new S2CLaunchCutscenePacket(Phase.AFTERMATH, consolePos, targetX, targetY, targetZ, skillTitle, color, 48, fromDesk);
    }

    public static S2CLaunchCutscenePacket end() {
        return new S2CLaunchCutscenePacket(Phase.END, BlockPos.ZERO, 0, 64, 0, "", 0x38BDF8, 0, false);
    }

    public static void encode(S2CLaunchCutscenePacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.phase);
        buf.writeBlockPos(msg.consolePos);
        buf.writeInt(msg.targetX);
        buf.writeInt(msg.targetY);
        buf.writeInt(msg.targetZ);
        buf.writeUtf(msg.skillTitle == null ? "" : msg.skillTitle, 96);
        buf.writeInt(msg.color);
        buf.writeVarInt(msg.estTicks);
        buf.writeBoolean(msg.fromDesk);
    }

    public static S2CLaunchCutscenePacket decode(FriendlyByteBuf buf) {
        return new S2CLaunchCutscenePacket(
                buf.readEnum(Phase.class),
                buf.readBlockPos(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readUtf(96),
                buf.readInt(),
                buf.readVarInt(),
                buf.readBoolean()
        );
    }

    public static void handleClient(S2CLaunchCutscenePacket msg) {
        ClientPacketHandler.handleLaunchCutscene(msg);
    }
}

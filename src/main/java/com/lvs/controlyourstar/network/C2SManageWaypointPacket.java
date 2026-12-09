package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.data.SavedWaypoint;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;


public record C2SManageWaypointPacket(BlockPos pos, Action action, SavedWaypoint waypoint)  implements CustomPacketPayload {
    public static final Type<C2SManageWaypointPacket> TYPE = ModNetwork.type("c2s_manage_waypoint");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SManageWaypointPacket> STREAM_CODEC =
            ModNetwork.codec(C2SManageWaypointPacket::encode, C2SManageWaypointPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum Action {
        ADD,
        REMOVE,
        SELECT
    }

    public static void encode(C2SManageWaypointPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeEnum(msg.action);
        msg.waypoint.write(buf);
    }

    public static C2SManageWaypointPacket decode(FriendlyByteBuf buf) {
        return new C2SManageWaypointPacket(
                buf.readBlockPos(),
                buf.readEnum(Action.class),
                SavedWaypoint.read(buf)
        );
    }

    public static void handleServer(C2SManageWaypointPacket msg, ServerPlayer player) {
            if (player == null) return;
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) return;
            if (player.serverLevel().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                switch (msg.action) {
                    case ADD -> console.addWaypoint(new SavedWaypoint(
                            msg.waypoint.name(),
                            msg.waypoint.x(),
                            msg.waypoint.y(),
                            msg.waypoint.z(),
                            msg.waypoint.autoY(),
                            player.serverLevel().dimension().location().toString()
                    ));
                    case REMOVE -> console.removeWaypoint(msg.waypoint.name());
                    case SELECT -> console.setTargetCoords(
                            msg.waypoint.x(),
                            msg.waypoint.y(),
                            msg.waypoint.z(),
                            msg.waypoint.autoY()
                    );
                }
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
    }
}

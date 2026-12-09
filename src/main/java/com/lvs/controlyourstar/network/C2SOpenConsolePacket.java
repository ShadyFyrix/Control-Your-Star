package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;


public record C2SOpenConsolePacket(BlockPos consolePos)  implements CustomPacketPayload {
    public static final Type<C2SOpenConsolePacket> TYPE = ModNetwork.type("c2s_open_console");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SOpenConsolePacket> STREAM_CODEC =
            ModNetwork.codec(C2SOpenConsolePacket::encode, C2SOpenConsolePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SOpenConsolePacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.consolePos);
    }

    public static C2SOpenConsolePacket decode(FriendlyByteBuf buf) {
        return new C2SOpenConsolePacket(buf.readBlockPos());
    }

    public static void handleServer(C2SOpenConsolePacket pkt, ServerPlayer player) {
            if (player == null || player.level() == null) {
                return;
            }
            if (!player.serverLevel().hasChunk(SectionPos.blockToSectionCoord(pkt.consolePos.getX()),
                    SectionPos.blockToSectionCoord(pkt.consolePos.getZ()))) {
                return;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(pkt.consolePos)) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
                return;
            }
            if (player.serverLevel().getBlockEntity(pkt.consolePos) instanceof OrbitalConsoleBlockEntity console) {
                player.openMenu(console, console.getBlockPos());
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
    }
}

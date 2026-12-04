package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkHooks;

import java.util.function.Supplier;

public record C2SOpenConsolePacket(BlockPos consolePos) {
    public static void encode(C2SOpenConsolePacket pkt, FriendlyByteBuf buf) {
        buf.writeBlockPos(pkt.consolePos);
    }

    public static C2SOpenConsolePacket decode(FriendlyByteBuf buf) {
        return new C2SOpenConsolePacket(buf.readBlockPos());
    }

    public static void handle(C2SOpenConsolePacket pkt, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.level() == null) {
                return;
            }
            if (!player.level().hasChunk(SectionPos.blockToSectionCoord(pkt.consolePos.getX()),
                    SectionPos.blockToSectionCoord(pkt.consolePos.getZ()))) {
                return;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(pkt.consolePos)) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
                return;
            }
            if (player.level().getBlockEntity(pkt.consolePos) instanceof OrbitalConsoleBlockEntity console) {
                NetworkHooks.openScreen(player, console, console.getBlockPos());
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
        });
        ctx.get().setPacketHandled(true);
    }
}

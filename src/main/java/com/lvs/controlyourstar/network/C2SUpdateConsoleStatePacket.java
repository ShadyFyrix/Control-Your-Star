package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record C2SUpdateConsoleStatePacket(
        BlockPos pos,
        int targetX,
        int targetY,
        int targetZ,
        boolean autoSurfaceY,
        int selectedSkillIndex,
        float power,
        float damage,
        float speed,
        float width,
        int color,
        boolean filmsForAll,
        boolean armed,
        boolean breakBlocks,
        boolean eraseAll
) {
    public static void encode(C2SUpdateConsoleStatePacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeInt(msg.targetX);
        buf.writeInt(msg.targetY);
        buf.writeInt(msg.targetZ);
        buf.writeBoolean(msg.autoSurfaceY);
        buf.writeInt(msg.selectedSkillIndex);
        buf.writeFloat(msg.power);
        buf.writeFloat(msg.damage);
        buf.writeFloat(msg.speed);
        buf.writeFloat(msg.width);
        buf.writeInt(msg.color);
        buf.writeBoolean(msg.filmsForAll);
        buf.writeBoolean(msg.armed);
        buf.writeBoolean(msg.breakBlocks);
        buf.writeBoolean(msg.eraseAll);
    }

    public static C2SUpdateConsoleStatePacket decode(FriendlyByteBuf buf) {
        return new C2SUpdateConsoleStatePacket(
                buf.readBlockPos(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readBoolean(),
                buf.readInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }

    public static void handle(C2SUpdateConsoleStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) return;
            if (player.level().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                console.updateState(
                        msg.targetX,
                        msg.targetY,
                        msg.targetZ,
                        msg.autoSurfaceY,
                        msg.selectedSkillIndex,
                        msg.power,
                        msg.damage,
                        msg.speed,
                        msg.width,
                        msg.color,
                        msg.filmsForAll,
                        msg.armed,
                        msg.breakBlocks,
                        msg.eraseAll
                );
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
        });
        ctx.setPacketHandled(true);
    }
}

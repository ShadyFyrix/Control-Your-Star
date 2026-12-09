package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.server.level.ServerPlayer;


public record C2SClearCooldownsPacket(BlockPos pos)  implements CustomPacketPayload {
    public static final Type<C2SClearCooldownsPacket> TYPE = ModNetwork.type("c2s_clear_cooldowns");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SClearCooldownsPacket> STREAM_CODEC =
            ModNetwork.codec(C2SClearCooldownsPacket::encode, C2SClearCooldownsPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SClearCooldownsPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos != null ? msg.pos : BlockPos.ZERO);
    }

    public static C2SClearCooldownsPacket decode(FriendlyByteBuf buf) {
        return new C2SClearCooldownsPacket(buf.readBlockPos());
    }

    public static void handleServer(C2SClearCooldownsPacket msg, ServerPlayer player) {
            if (player == null) {
                return;
            }
            if (msg.pos != null && !BlockPos.ZERO.equals(msg.pos)
                    && player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
                return;
            }
            boolean ok = TssBridge.clearCooldowns(player);
            ModNetwork.sendToPlayer(player, new S2CConsoleFeedbackPacket(
                    ok,
                    ok ? "message.control_your_star.cooldowns_cleared" : "message.control_your_star.cooldowns_denied",
                    "",
                    0
            ));
            if (ok && msg.pos != null && player.serverLevel().getBlockEntity(msg.pos) instanceof OrbitalConsoleBlockEntity console) {
                ModNetwork.sendToPlayer(player, S2CConsoleSyncPacket.create(console, player));
            }
    }
}

package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.config.ModConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.permissions.Permissions;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;


public record C2SUpdateLaunchPolicyPacket(
        int cooldownSeconds,
        boolean perSkillScope,
        boolean blockWhileStrikeActive,
        boolean applyInCreative,
        boolean clearCooldowns
)  implements CustomPacketPayload {
    public static final Type<C2SUpdateLaunchPolicyPacket> TYPE = ModNetwork.type("c2s_update_launch_policy");
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SUpdateLaunchPolicyPacket> STREAM_CODEC =
            ModNetwork.codec(C2SUpdateLaunchPolicyPacket::encode, C2SUpdateLaunchPolicyPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void encode(C2SUpdateLaunchPolicyPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.cooldownSeconds);
        buf.writeBoolean(msg.perSkillScope);
        buf.writeBoolean(msg.blockWhileStrikeActive);
        buf.writeBoolean(msg.applyInCreative);
        buf.writeBoolean(msg.clearCooldowns);
    }

    public static C2SUpdateLaunchPolicyPacket decode(FriendlyByteBuf buf) {
        return new C2SUpdateLaunchPolicyPacket(
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }

    public static void handleServer(C2SUpdateLaunchPolicyPacket msg, ServerPlayer player) {
            if (player == null) {
                return;
            }
            MinecraftServer server = player.level().getServer();
            boolean allowed = player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                    || (server != null && server.isSingleplayerOwner(player.nameAndId()));
            if (!allowed) {
                ModNetwork.sendToPlayer(player, S2CLaunchPolicyPacket.fromConfig(
                        "config.control_your_star.note.policy_denied", true));
                return;
            }

            if (msg.clearCooldowns) {
                TssBridge.clearCooldowns(player);
                ModNetwork.sendToPlayer(player, S2CLaunchPolicyPacket.fromConfig(
                        "config.control_your_star.note.cooldowns_cleared", false));
                return;
            }

            int secs = ModConfig.clampCooldownSeconds(msg.cooldownSeconds);
            ModConfig.COOLDOWN_SECONDS.set(secs);
            ModConfig.COOLDOWN_SCOPE.set(msg.perSkillScope
                    ? ModConfig.CooldownScope.PER_SKILL
                    : ModConfig.CooldownScope.GLOBAL);
            ModConfig.BLOCK_WHILE_STRIKE_ACTIVE.set(msg.blockWhileStrikeActive);
            ModConfig.APPLY_COOLDOWN_IN_CREATIVE.set(msg.applyInCreative);
            try {
                ModConfig.save();
            } catch (Throwable t) {
                ControlYourStar.LOGGER.warn("Failed to persist launch policy config immediately: {}", t.getMessage());
            }

            ControlYourStar.LOGGER.info("Launch policy updated by {}: cooldown={}s, scope={}, blockWhileActive={}, applyInCreative={}",
                    player.getScoreboardName(),
                    secs,
                    msg.perSkillScope ? "PER_SKILL" : "GLOBAL",
                    msg.blockWhileStrikeActive,
                    msg.applyInCreative);

            ModNetwork.sendToPlayer(player, S2CLaunchPolicyPacket.fromConfig(
                    "config.control_your_star.note.policy_saved", false));
            if (server != null) {
                S2CLaunchPolicyPacket broadcast = S2CLaunchPolicyPacket.fromConfig();
                for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                    if (other != player) {
                        ModNetwork.sendToPlayer(other, broadcast);
                    }
                }
            }
    }
}

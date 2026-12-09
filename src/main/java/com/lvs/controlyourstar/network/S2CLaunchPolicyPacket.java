package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import com.lvs.controlyourstar.config.ModConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;



public record S2CLaunchPolicyPacket(
        int cooldownSeconds,
        boolean perSkillScope,
        boolean blockWhileStrikeActive,
        boolean applyInCreative,
        String noteKey,
        boolean noteError
)  implements CustomPacketPayload {
    public static final Type<S2CLaunchPolicyPacket> TYPE = ModNetwork.type("s2c_launch_policy");
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CLaunchPolicyPacket> STREAM_CODEC =
            ModNetwork.codec(S2CLaunchPolicyPacket::encode, S2CLaunchPolicyPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static S2CLaunchPolicyPacket fromConfig() {
        return fromConfig("", false);
    }

    public static S2CLaunchPolicyPacket fromConfig(String noteKey, boolean noteError) {
        return new S2CLaunchPolicyPacket(
                ModConfig.clampCooldownSeconds(ModConfig.COOLDOWN_SECONDS.get()),
                ModConfig.COOLDOWN_SCOPE.get() == ModConfig.CooldownScope.PER_SKILL,
                ModConfig.BLOCK_WHILE_STRIKE_ACTIVE.get(),
                ModConfig.APPLY_COOLDOWN_IN_CREATIVE.get(),
                noteKey != null ? noteKey : "",
                noteError
        );
    }

    public static void encode(S2CLaunchPolicyPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.cooldownSeconds);
        buf.writeBoolean(msg.perSkillScope);
        buf.writeBoolean(msg.blockWhileStrikeActive);
        buf.writeBoolean(msg.applyInCreative);
        buf.writeUtf(msg.noteKey != null ? msg.noteKey : "", 128);
        buf.writeBoolean(msg.noteError);
    }

    public static S2CLaunchPolicyPacket decode(FriendlyByteBuf buf) {
        return new S2CLaunchPolicyPacket(
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readUtf(128),
                buf.readBoolean()
        );
    }

    public static void handleClient(S2CLaunchPolicyPacket msg) {
        ClientPacketHandler.handleLaunchPolicy(msg);
    }
}

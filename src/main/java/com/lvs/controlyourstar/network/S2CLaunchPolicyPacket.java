package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.client.ClientPacketHandler;
import com.lvs.controlyourstar.config.ModConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record S2CLaunchPolicyPacket(
        int cooldownSeconds,
        boolean perSkillScope,
        boolean blockWhileStrikeActive,
        boolean applyInCreative,
        String noteKey,
        boolean noteError
) {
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

    public static void handle(S2CLaunchPolicyPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleLaunchPolicy(msg)));
        ctx.setPacketHandled(true);
    }
}

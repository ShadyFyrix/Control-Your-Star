package com.lvs.controlyourstar.mixin;

import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "cyou.rimuru.shootingstardemo.ll1i1i1iil1", remap = false)
public abstract class TssBroadcastMixin {
    @Inject(
            method = "liiillli1l(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;DLnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",
            at = @At("TAIL"),
            require = 0
    )
    private static void cys$forwardToOrbitalCameras(
            ServerLevel level,
            Vec3 pos,
            double radius,
            CustomPacketPayload payload,
            CallbackInfo ci
    ) {
        if (level == null || pos == null || payload == null) {
            return;
        }
        double radiusSq = radius * radius;
        for (ServerPlayer player : level.players()) {
            // Only forward to players whose physical body was outside radius (so not already sent)
            // but whose Orbital Satellite Camera / launch cutscene view IS within range.
            if (player.distanceToSqr(pos) > radiusSq
                    && OrbitalCameraManager.distanceToSqrForBroadcast(player, pos) <= radiusSq) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }
}

package com.lvs.controlyourstar.mixin;

import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "cyou.rimuru.shootingstardemo.mc1201.illi1lii11l", remap = false)
public abstract class TssBroadcastMixin {
    @Redirect(
            method = "liiillli1l(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;DLjava/lang/Object;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;m_20238_(Lnet/minecraft/world/phys/Vec3;)D",
                    remap = false
            ),
            require = 0,
            remap = false
    )
    private static double cys$redirectBroadcastDistance(ServerPlayer player, Vec3 target) {
        return OrbitalCameraManager.distanceToSqrForBroadcast(player, target);
    }
}

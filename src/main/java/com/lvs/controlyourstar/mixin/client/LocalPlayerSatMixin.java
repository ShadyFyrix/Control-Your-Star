package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents client-side gravity/falling on the local player body while the client's
 * chunk cache center is temporarily focused far away by the Orbital Satellite Camera,
 * plus a short exit grace window until the player's local chunk finishes reloading.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerSatMixin {
    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    private void cys$freezeLocalPhysicsDuringSatCam(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (ClientSatelliteCamera.shouldFreezeLocalPlayer(self)) {
            self.setDeltaMovement(Vec3.ZERO);
            ci.cancel();
        }
    }
}

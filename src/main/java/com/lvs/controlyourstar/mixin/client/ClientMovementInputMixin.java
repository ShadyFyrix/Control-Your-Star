package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class ClientMovementInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void cys$freezeMovementDuringSatOrCutscene(boolean isSneaking, float sneakSpeed, CallbackInfo ci) {
        if (ClientSatelliteCamera.isActive() || ClientLaunchCutscene.isBlockingControl()) {
            Input self = (Input) (Object) this;
            self.forwardImpulse = 0.0f;
            self.leftImpulse = 0.0f;
            self.jumping = false;
            self.shiftKeyDown = false;
        }
    }
}

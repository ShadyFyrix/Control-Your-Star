package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Restores vanilla arm pose after TSS PlayerModelPoseMixin (priority 1000) during
 * console-initiated orbital strikes so the operator does not falsely raise a remote.
 */
@Mixin(value = HumanoidModel.class, priority = 1200)
public abstract class CastPosePostMixin<T extends HumanoidRenderState> {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void cys$restoreArmPose(T state, CallbackInfo ci) {
        ClientLaunchCutscene.restoreArmPoseIfSuppressed((HumanoidModel<?>) (Object) this, state);
    }
}

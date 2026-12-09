package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Snapshots vanilla arm pose before TSS PlayerModelPoseMixin (priority 1000) applies its arm-raise
 * remote casting animation when a strike is launched from the Orbital Console.
 */
@Mixin(value = HumanoidModel.class, priority = 800)
public abstract class CastPosePreMixin<T extends HumanoidRenderState> {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void cys$snapshotArmPose(T state, CallbackInfo ci) {
        ClientLaunchCutscene.snapshotArmPose((HumanoidModel<?>) (Object) this, state);
    }
}

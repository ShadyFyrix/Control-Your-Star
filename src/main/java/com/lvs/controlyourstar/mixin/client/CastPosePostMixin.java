package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Restores vanilla arm pose after TSS PlayerModelPoseMixin (priority 1000) during
 * console-initiated orbital strikes so the operator does not falsely raise a remote.
 */
@Mixin(value = HumanoidModel.class, priority = 1200)
public abstract class CastPosePostMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void cys$restoreArmPose(
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        ClientLaunchCutscene.restoreArmPoseIfSuppressed((HumanoidModel<?>) (Object) this, entity);
    }
}

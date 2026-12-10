package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Restores vanilla arm + sleeve pose on PlayerModel.setupAnim TAIL (priority 1500) after TSS
 * PlayerModelPoseMixin and addon PlayerModelMixin (priority 1000) during console-initiated
 * orbital strikes so the operator never falsely raises a handheld remote.
 */
@Mixin(value = PlayerModel.class, priority = 1500)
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
        ClientLaunchCutscene.restoreArmPoseIfSuppressed((PlayerModel<?>) (Object) this, entity);
    }
}

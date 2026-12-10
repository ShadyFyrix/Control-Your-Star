package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Snapshots vanilla arm pose on PlayerModel.setupAnim TAIL (priority 800) before TSS
 * PlayerModelPoseMixin and addon PlayerModelMixin (priority 1000) apply their remote-raise
 * casting animations when a strike is launched from the Orbital Console.
 */
@Mixin(value = PlayerModel.class, priority = 800)
public abstract class CastPosePreMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void cys$snapshotArmPose(
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        ClientLaunchCutscene.snapshotArmPose((PlayerModel<?>) (Object) this, entity);
    }
}

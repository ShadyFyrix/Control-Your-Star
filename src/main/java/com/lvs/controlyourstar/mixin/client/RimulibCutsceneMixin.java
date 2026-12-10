package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import cyou.rimuru.rimulib.mc1201.client.cinematic.CameraPose;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Cutscene;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Shot;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Subject;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Skips trimmed opening player-closeup shots on console-launched TSS cutscenes without
 * blending back into the skipped intro shot.
 */
@Mixin(value = Cutscene.class, remap = false)
public abstract class RimulibCutsceneMixin {
    @Shadow(remap = false)
    @Final
    public List<Shot> shots;

    @Shadow(remap = false)
    @Final
    public Subject subject;

    @Shadow(remap = false)
    public abstract float time(float partial);

    @Inject(method = "shotIndexAt", at = @At("RETURN"), cancellable = true, remap = false)
    private void cys$enforceMinShotIndex(float t, CallbackInfoReturnable<Integer> cir) {
        Cutscene self = (Cutscene) (Object) this;
        int minIdx = ClientLaunchCutscene.getMinShotIndex(self);
        if (minIdx > cir.getReturnValueI() && shots != null && minIdx < shots.size()) {
            cir.setReturnValue(minIdx);
        }
    }

    @Inject(method = "weight", at = @At("RETURN"), cancellable = true, remap = false)
    private void cys$unifyCutsceneExitWeight(float partial, CallbackInfoReturnable<Float> cir) {
        Cutscene self = (Cutscene) (Object) this;
        float adjusted = ClientLaunchCutscene.overrideCutsceneWeight(self, partial, cir.getReturnValueF());
        if (adjusted != cir.getReturnValueF()) {
            cir.setReturnValue(adjusted);
        }
    }

    @Inject(method = "pose", at = @At("HEAD"), cancellable = true, remap = false)
    private void cys$avoidBlendingFromSkippedShot(float partial, CallbackInfoReturnable<CameraPose> cir) {
        Cutscene self = (Cutscene) (Object) this;
        int minIdx = ClientLaunchCutscene.getMinShotIndex(self);
        if (minIdx <= 0 || shots == null || minIdx >= shots.size() || subject == null) {
            return;
        }
        float t = this.time(partial);
        Shot minShot = this.shots.get(minIdx);
        if (t < minShot.start() + minShot.blendIn()) {
            float effectiveT = Math.max(t, (float) minShot.start());
            float u = Mth.clamp(
                    (effectiveT - minShot.start()) / Math.max(1.0f, (float) (minShot.end() - minShot.start())),
                    0.0f,
                    1.0f
            );
            cir.setReturnValue(minShot.path().pose(this.subject, partial, Cutscene.easeInOut(u)));
        }
    }
}

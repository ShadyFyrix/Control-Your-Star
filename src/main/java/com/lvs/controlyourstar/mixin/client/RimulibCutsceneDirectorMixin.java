package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import cyou.rimuru.rimulib.mc1211.client.cinematic.Cutscene;
import cyou.rimuru.rimulib.mc1211.client.cinematic.CutsceneDirector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts Rimulib CutsceneDirector.play when an orbital strike is launched from the
 * Orbital Console so initial player-closeup remote-raise shots are trimmed cleanly.
 */
@Mixin(value = CutsceneDirector.class, remap = false)
public abstract class RimulibCutsceneDirectorMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cys$onPlayCutscene(Cutscene cutscene, CallbackInfo ci) {
        if (ClientLaunchCutscene.shouldSuppressExternalCutscene(cutscene)) {
            ci.cancel();
            return;
        }
        ClientLaunchCutscene.onExternalCutscenePlay(cutscene);
    }
}

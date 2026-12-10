package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.ClientInit;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class ClientGameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void cys$onRenderTickStart(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        ClientInit.onRenderTickStart(deltaTracker.getGameTimeDeltaPartialTick(true));
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void cys$hideHandDuringSatOrCutscene(float partialTick, boolean sleeping, Matrix4f projection, CallbackInfo ci) {
        if (ClientSatelliteCamera.isActive() || ClientLaunchCutscene.isBlockingControl()) {
            ci.cancel();
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void cys$applySatCamFov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
        if (ClientSatelliteCamera.isActive()) {
            float fov = cir.getReturnValueF() / Math.max(0.55f, ClientSatelliteCamera.getRenderZoom(partialTick));
            cir.setReturnValue(Math.max(22.0f, Math.min(92.0f, fov)));
        }
    }
}

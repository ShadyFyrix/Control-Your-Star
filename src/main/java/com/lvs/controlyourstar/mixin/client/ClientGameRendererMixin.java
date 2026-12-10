package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.ClientInit;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class ClientGameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void cys$onRenderTickStart(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        ClientInit.onRenderTickStart(partialTick);
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void cys$hideHandDuringSatOrCutscene(PoseStack poseStack, Camera camera, float partialTick, CallbackInfo ci) {
        if (ClientSatelliteCamera.isActive() || ClientLaunchCutscene.isBlockingControl()) {
            ci.cancel();
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void cys$applySatCamFov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Double> cir) {
        if (ClientSatelliteCamera.isActive()) {
            double fov = cir.getReturnValueD() / Math.max(0.55f, ClientSatelliteCamera.getRenderZoom(partialTick));
            cir.setReturnValue(Math.max(22.0, Math.min(92.0, fov)));
        }
    }
}

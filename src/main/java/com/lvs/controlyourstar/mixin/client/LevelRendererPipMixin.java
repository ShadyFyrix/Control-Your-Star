package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides clouds during fullscreen {@code SAT CAM} ({@link ClientSatelliteCamera}) so high-altitude
 * orbital views remain clear.
 */
@Mixin(CloudRenderer.class)
public abstract class LevelRendererPipMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void cys$hideCloudsInSatViews(CloudStatus cloudStatus, RenderPass renderPass, CallbackInfo ci) {
        if (ClientSatelliteCamera.isActive()) {
            ci.cancel();
        }
    }
}

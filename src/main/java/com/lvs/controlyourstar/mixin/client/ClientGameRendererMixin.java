package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.ClientInit;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class ClientGameRendererMixin {
    @Inject(method = "extract", at = @At("HEAD"))
    private void cys$onRenderTickStart(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        ClientInit.onRenderTickStart(deltaTracker.getGameTimeDeltaPartialTick(true));
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void cys$hideHandDuringSatOrCutscene(
            CameraRenderState cameraState,
            PlayerRenderState playerState,
            GpuTextureView lightmap,
            CallbackInfo ci
    ) {
        if (ClientSatelliteCamera.isActive() || ClientLaunchCutscene.isBlockingControl()) {
            ci.cancel();
        }
    }
}

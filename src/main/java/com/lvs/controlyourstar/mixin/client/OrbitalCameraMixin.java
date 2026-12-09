package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Camera.class, priority = 1200)
public abstract class OrbitalCameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void cys$applySatelliteCamera(float partialTick, CallbackInfo ci) {
        if (ClientLaunchCutscene.isPressPhaseActive()) {
            this.detached = true;
        }
        if (!ClientSatelliteCamera.isActive()) {
            return;
        }
        this.detached = true;
        this.setRotation(
                ClientSatelliteCamera.getRenderYaw(partialTick),
                ClientSatelliteCamera.getRenderPitch(partialTick)
        );
        this.setPosition(
                ClientSatelliteCamera.getRenderX(partialTick),
                ClientSatelliteCamera.getRenderY(partialTick),
                ClientSatelliteCamera.getRenderZ(partialTick)
        );
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void cys$applySatCamFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (ClientSatelliteCamera.isActive()) {
            float fov = cir.getReturnValueF() / Math.max(0.55f, ClientSatelliteCamera.getZoom());
            cir.setReturnValue(Math.max(22.0f, Math.min(92.0f, fov)));
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cys$captureRenderMatrices(CameraRenderState state, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (state == null || state.viewRotationMatrix == null || state.projectionMatrix == null) {
            return;
        }
        Camera self = (Camera) (Object) this;
        if (ClientSatelliteCamera.isActive()) {
            ClientSatelliteCamera.updateRenderMatrices(self, state.viewRotationMatrix, state.projectionMatrix);
        } else if (OrbitalConsoleScreen.isScreenOpen()) {
            OrbitalConsoleScreen.updateRenderMatrices(self, state.viewRotationMatrix, state.projectionMatrix);
        }
    }
}

package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import cyou.rimuru.rimulib.mc1201.client.cinematic.CutsceneDirector;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 1200)
public abstract class OrbitalCameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void cys$applySatelliteCamera(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean thirdPersonReverse,
            float partialTick,
            CallbackInfo ci
    ) {
        if (ClientLaunchCutscene.isPressPhaseActive()) {
            this.detached = true;
        } else if (!detached
                && (OrbitalConsoleScreen.isScreenOpen()
                || OrbitalConsoleScreen.isExitGlideActive()
                || OrbitalConsoleScreen.isSeamlessReturnPending())
                && !ClientLaunchCutscene.isActive()
                && !ClientSatelliteCamera.isActive()
                && !CutsceneDirector.active()) {
            // Keep first-person camera non-detached during seated console, exit glide, and
            // cutscene-to-desk handoff so LocalPlayer's 3rd-person body never clips the view.
            this.detached = false;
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
}

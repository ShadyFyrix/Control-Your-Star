package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class ClientGuiMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void cys$hideHudDuringConsoleOrSatCam(DeltaTracker deltaTracker, boolean renderLevel, boolean showDebug, CallbackInfo ci) {
        if (ClientSatelliteCamera.isActive() || OrbitalConsoleScreen.isScreenOpen()) {
            ci.cancel();
        }
    }
}

package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Centers ViewArea chunk rendering around the satellite camera focal point instead of
 * LocalPlayer's physical body when SAT CAM is active, and suppresses block outline wireframes
 * while operating the Orbital Command Console.
 */
@Mixin(LevelRenderer.class)
public abstract class OrbitalLevelRendererMixin {
    @Redirect(
            method = "repositionCamera",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"
            ),
            require = 0
    )
    private double cys$redirectViewAreaX(LocalPlayer player) {
        return ClientSatelliteCamera.getViewAreaX(player);
    }

    @Redirect(
            method = "repositionCamera",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getY()D"
            ),
            require = 0
    )
    private double cys$redirectViewAreaY(LocalPlayer player) {
        return ClientSatelliteCamera.getViewAreaY(player);
    }

    @Redirect(
            method = "repositionCamera",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"
            ),
            require = 0
    )
    private double cys$redirectViewAreaZ(LocalPlayer player) {
        return ClientSatelliteCamera.getViewAreaZ(player);
    }

    @Inject(method = "renderBlockOutline", at = @At("HEAD"), cancellable = true, require = 0)
    private void cys$hideBlockOutlineDuringConsole(CallbackInfo ci) {
        if (OrbitalConsoleScreen.isScreenOpen()
                || OrbitalConsoleScreen.isExitGlideActive()
                || OrbitalConsoleScreen.isSeamlessReturnPending()
                || ClientLaunchCutscene.isActive()
                || ClientSatelliteCamera.isActive()) {
            ci.cancel();
        }
    }
}

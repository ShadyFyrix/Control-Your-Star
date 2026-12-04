package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Centers ViewArea chunk rendering around the satellite camera focal point instead of
 * LocalPlayer's physical body when SAT CAM is active.
 */
@Mixin(LevelRenderer.class)
public abstract class OrbitalLevelRendererMixin {
    @Redirect(
            method = "setupRender",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"
            )
    )
    private double cys$redirectViewAreaX(LocalPlayer player) {
        return ClientSatelliteCamera.getViewAreaX(player);
    }

    @Redirect(
            method = "setupRender",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getY()D"
            )
    )
    private double cys$redirectViewAreaY(LocalPlayer player) {
        return ClientSatelliteCamera.getViewAreaY(player);
    }

    @Redirect(
            method = "setupRender",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"
            )
    )
    private double cys$redirectViewAreaZ(LocalPlayer player) {
        return ClientSatelliteCamera.getViewAreaZ(player);
    }
}

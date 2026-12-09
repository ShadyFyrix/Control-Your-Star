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
}

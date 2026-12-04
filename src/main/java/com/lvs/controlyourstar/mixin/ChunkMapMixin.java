package com.lvs.controlyourstar.mixin;

import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
    @Redirect(
            method = {"updatePlayerPos", "move"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/SectionPos;of(Lnet/minecraft/world/level/entity/EntityAccess;)Lnet/minecraft/core/SectionPos;"
            )
    )
    private SectionPos cys$redirectSectionPos(EntityAccess entity) {
        return OrbitalCameraManager.getViewSectionPos(entity);
    }

    @Redirect(
            method = "move",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;getBlockX()I"
            )
    )
    private int cys$redirectBlockX(ServerPlayer player) {
        return OrbitalCameraManager.getViewBlockX(player);
    }

    @Redirect(
            method = "move",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;getBlockZ()I"
            )
    )
    private int cys$redirectBlockZ(ServerPlayer player) {
        return OrbitalCameraManager.getViewBlockZ(player);
    }
}

package com.lvs.controlyourstar.mixin;

import com.lvs.controlyourstar.bridge.RemoteCastContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Overrides Rimulib {@code AimApi.ground(ServerPlayer, double, double)} while an orbital strike
 * is being cast from an Orbital Command Console, ensuring third-party Rimulib addons such as
 * SX-01 Solar Flare and ST-16 Metal Star strike the console's target coordinates rather than
 * raycasting the console block in front of the operator.
 */
@Mixin(targets = "cyou.rimuru.rimulib.mc1201.api.AimApi", remap = false)
public final class AimApiTargetMixin {
    @Inject(
            method = "ground(Lnet/minecraft/server/level/ServerPlayer;DD)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void controlYourStar$overrideAimGround(
            ServerPlayer player,
            double maxDist,
            double fallbackDist,
            CallbackInfoReturnable<Vec3> cir
    ) {
        RemoteCastContext.TargetOverride override = RemoteCastContext.current();
        if (override == null) {
            return;
        }
        if (!override.autoSurfaceY()) {
            cir.setReturnValue(new Vec3(override.x(), override.y(), override.z()));
            return;
        }

        ServerLevel level = player.serverLevel();
        int bx = Mth.floor(override.x());
        int bz = Mth.floor(override.z());
        LevelChunk chunk = level.getChunk(SectionPos.blockToSectionCoord(bx), SectionPos.blockToSectionCoord(bz));
        Heightmap.Types type = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        int y = Math.min(level.getMaxBuildHeight() - 1, chunk.getHeight(type, bx & 15, bz & 15) + 1);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (y > level.getMinBuildHeight()) {
            cursor.set(bx, y - 1, bz);
            if (type.isOpaque().test(chunk.getBlockState(cursor))) {
                break;
            }
            y--;
        }
        cir.setReturnValue(new Vec3(override.x(), y, override.z()));
    }
}

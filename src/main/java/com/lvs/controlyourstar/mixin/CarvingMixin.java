package com.lvs.controlyourstar.mixin;

import com.lvs.controlyourstar.bridge.NoBreakZoneTracker;
import cyou.rimuru.rimulib.mc1211.terrain.Carving;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/**
 * Intercepts Rimulib's terrain {@link Carving} when an Orbital Console strike was launched with
 * {@code breakBlocks = false}, preserving terrain and builds while letting beam FX and entity damage run.
 */
@Mixin(value = Carving.class, remap = false)
public abstract class CarvingMixin {
    @Shadow
    private ServerLevel level;

    @Shadow
    private List<ChunkPos> chunks;

    @Unique
    public boolean controlYourStar$suppressed() {
        return level != null && NoBreakZoneTracker.isAnyChunkProtected(level, chunks);
    }

    @Inject(method = "done()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void controlYourStar$suppressDone(CallbackInfoReturnable<Boolean> cir) {
        if (controlYourStar$suppressed()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "ready()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void controlYourStar$suppressReady(CallbackInfoReturnable<Boolean> cir) {
        if (controlYourStar$suppressed()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void controlYourStar$suppressTick(CallbackInfo ci) {
        if (controlYourStar$suppressed()) {
            ci.cancel();
        }
    }

    @Inject(method = "tick(D)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void controlYourStar$suppressTickFront(double front, CallbackInfo ci) {
        if (controlYourStar$suppressed()) {
            ci.cancel();
        }
    }

    @Inject(method = "finish()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void controlYourStar$suppressFinish(CallbackInfo ci) {
        if (controlYourStar$suppressed()) {
            ci.cancel();
        }
    }

    @Inject(method = "buildAhead(D)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void controlYourStar$suppressBuildAhead(double front, CallbackInfo ci) {
        if (controlYourStar$suppressed()) {
            ci.cancel();
        }
    }

    @Inject(method = "cutSome(DZJ)I", at = @At("HEAD"), cancellable = true, remap = false)
    private void controlYourStar$suppressCutSome(double front, boolean force, long budget, CallbackInfoReturnable<Integer> cir) {
        if (controlYourStar$suppressed()) {
            cir.setReturnValue(0);
        }
    }

    @Inject(method = "prepare(Lcyou/rimuru/rimulib/mc1211/terrain/Carving;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void controlYourStar$suppressPrepare(Carving c, CallbackInfo ci) {
        if (c != null && ((CarvingMixin) (Object) c).controlYourStar$suppressed()) {
            ci.cancel();
        }
    }

    @Inject(method = "linger(Lcyou/rimuru/rimulib/mc1211/terrain/Carving;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void controlYourStar$suppressLinger(Carving c, CallbackInfo ci) {
        if (c != null && ((CarvingMixin) (Object) c).controlYourStar$suppressed()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "paint(Lnet/minecraft/server/level/ServerLevel;Ljava/util/Map;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void controlYourStar$suppressPaint(
            ServerLevel level,
            Map<BlockPos, BlockState> blocks,
            CallbackInfo ci
    ) {
        if (level != null && blocks != null && !blocks.isEmpty()
                && NoBreakZoneTracker.isAnyPosProtected(level, blocks.keySet())) {
            ci.cancel();
        }
    }

    @Inject(
            method = "swap(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;[Lnet/minecraft/world/level/chunk/LevelChunkSection;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void controlYourStar$suppressSwap(
            ServerLevel level,
            LevelChunk chunk,
            LevelChunkSection[] sections,
            CallbackInfo ci
    ) {
        if (level != null && chunk != null && NoBreakZoneTracker.isChunkProtected(level, chunk.getPos())) {
            ci.cancel();
        }
    }
}

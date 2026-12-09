package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.jetbrains.annotations.Nullable;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * Populates frustum-visible compiled chunks synchronously and hides clouds during fullscreen {@code SAT CAM}
 * ({@link ClientSatelliteCamera}) so high-altitude orbital views render cleanly without missing terrain slices.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererPipMixin {
    @SuppressWarnings("rawtypes")
    @Shadow
    @Final
    private ObjectArrayList renderChunksInFrustum;

    @Shadow
    @Nullable
    private ViewArea viewArea;

    @Unique
    private final IdentityHashMap<ChunkRenderDispatcher.RenderChunk, Object> cys$infoCache = new IdentityHashMap<>();

    @Unique
    private final ArrayList<ChunkRenderDispatcher.RenderChunk> cys$visibleScratch = new ArrayList<>(512);

    @Unique
    private static Constructor<?> cys$renderChunkInfoCtor;

    @Unique
    private static boolean cys$ctorLookupFailed = false;

    @Unique
    private static final boolean CYS_HAS_EMBEDDIUM =
            net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("embeddium")
                    || net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("rubidium");

    @Inject(method = "setupRender", at = @At("TAIL"))
    private void cys$satCamEnsureVisibleChunks(
            Camera camera,
            Frustum frustum,
            boolean hasCapturedFrustum,
            boolean isSpectator,
            CallbackInfo ci
    ) {
        if (!CYS_HAS_EMBEDDIUM && ClientSatelliteCamera.isActive()) {
            this.renderChunksInFrustum.clear();
            cys$populateVisibleChunks(camera, frustum);
        }
    }

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void cys$hideCloudsInSatViews(
            PoseStack poseStack,
            Matrix4f projectionMatrix,
            float partialTick,
            double camX,
            double camY,
            double camZ,
            CallbackInfo ci
    ) {
        if (ClientSatelliteCamera.isActive()) {
            ci.cancel();
        }
    }

    @SuppressWarnings("unchecked")
    @Unique
    private void cys$populateVisibleChunks(Camera camera, Frustum frustum) {
        if (this.viewArea == null || this.viewArea.chunks == null || camera == null || frustum == null) {
            return;
        }
        Vec3 camPos = camera.getPosition();
        ChunkRenderDispatcher.RenderChunk[] chunks = this.viewArea.chunks;
        List<ChunkRenderDispatcher.RenderChunk> visible = this.cys$visibleScratch;
        visible.clear();
        for (ChunkRenderDispatcher.RenderChunk chunk : chunks) {
            if (chunk == null || chunk.getCompiledChunk().hasNoRenderableLayers()) {
                continue;
            }
            AABB bb = chunk.getBoundingBox();
            if (bb != null && frustum.isVisible(bb)) {
                visible.add(chunk);
            }
        }
        visible.sort((a, b) -> Double.compare(cys$distSq(camPos, a.getBoundingBox()), cys$distSq(camPos, b.getBoundingBox())));

        for (ChunkRenderDispatcher.RenderChunk chunk : visible) {
            Object info = cys$getOrCreateInfo(chunk);
            if (info != null) {
                this.renderChunksInFrustum.add(info);
            }
        }
    }

    @Unique
    private static double cys$distSq(Vec3 camPos, AABB box) {
        double cx = (box.minX + box.maxX) * 0.5 - camPos.x;
        double cy = (box.minY + box.maxY) * 0.5 - camPos.y;
        double cz = (box.minZ + box.maxZ) * 0.5 - camPos.z;
        return cx * cx + cy * cy + cz * cz;
    }

    @Unique
    private Object cys$getOrCreateInfo(ChunkRenderDispatcher.RenderChunk chunk) {
        if (this.cys$infoCache.size() > 16384) {
            this.cys$infoCache.clear();
        }
        Object cached = this.cys$infoCache.get(chunk);
        if (cached != null) {
            return cached;
        }
        if (cys$ctorLookupFailed) {
            return null;
        }
        try {
            if (cys$renderChunkInfoCtor == null) {
                Class<?> infoCls = Class.forName("net.minecraft.client.renderer.LevelRenderer$RenderChunkInfo");
                Constructor<?> ctor = infoCls.getDeclaredConstructor(
                        ChunkRenderDispatcher.RenderChunk.class,
                        Direction.class,
                        int.class
                );
                ctor.setAccessible(true);
                cys$renderChunkInfoCtor = ctor;
            }
            Object created = cys$renderChunkInfoCtor.newInstance(chunk, null, 0);
            this.cys$infoCache.put(chunk, created);
            return created;
        } catch (Throwable t) {
            cys$ctorLookupFailed = true;
            return null;
        }
    }
}

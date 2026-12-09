package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Populates frustum-visible compiled sections synchronously, captures world render matrices,
 * and hides clouds during fullscreen {@code SAT CAM} ({@link ClientSatelliteCamera}).
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererPipMixin {
    @Shadow
    @Final
    private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;

    @Shadow
    @Nullable
    private ViewArea viewArea;

    @Unique
    private final ArrayList<SectionRenderDispatcher.RenderSection> cys$visibleScratch = new ArrayList<>(512);

    @Unique
    private static final boolean CYS_HAS_SODIUM =
            FabricLoader.getInstance().isModLoaded("sodium")
                    || FabricLoader.getInstance().isModLoaded("embeddium");

    @Inject(method = "cullTerrain", at = @At("TAIL"))
    private void cys$satCamEnsureVisibleSections(
            Camera camera,
            Frustum frustum,
            boolean isSpectator,
            CallbackInfo ci
    ) {
        if (!CYS_HAS_SODIUM && ClientSatelliteCamera.isActive()) {
            this.visibleSections.clear();
            cys$populateVisibleSections(camera, frustum);
        }
    }

    @Inject(method = "addCloudsPass", at = @At("HEAD"), cancellable = true)
    private void cys$hideCloudsInSatViews(
            FrameGraphBuilder frameGraphBuilder,
            CloudStatus cloudStatus,
            Vec3 cameraPos,
            long time,
            float partialTick,
            int cloudColor,
            float cloudHeight,
            CallbackInfo ci
    ) {
        if (ClientSatelliteCamera.isActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void cys$captureRenderMatrices(
            GraphicsResourceAllocator allocator,
            DeltaTracker deltaTracker,
            boolean renderBlockOutline,
            Camera camera,
            Matrix4f frustumMatrix,
            Matrix4f projectionMatrix,
            Matrix4f cullProjectionMatrix,
            GpuBufferSlice fogBuffer,
            Vector4f fogColor,
            boolean renderSky,
            CallbackInfo ci
    ) {
        if (ClientSatelliteCamera.isActive()) {
            ClientSatelliteCamera.updateRenderMatrices(camera, frustumMatrix, projectionMatrix);
        } else if (OrbitalConsoleScreen.isScreenOpen()) {
            OrbitalConsoleScreen.updateRenderMatrices(camera, frustumMatrix, projectionMatrix);
        }
    }

    @Unique
    private void cys$populateVisibleSections(Camera camera, Frustum frustum) {
        if (this.viewArea == null || this.viewArea.sections == null || camera == null || frustum == null) {
            return;
        }
        Vec3 camPos = camera.position();
        SectionRenderDispatcher.RenderSection[] sections = this.viewArea.sections;
        List<SectionRenderDispatcher.RenderSection> visible = this.cys$visibleScratch;
        visible.clear();
        for (SectionRenderDispatcher.RenderSection section : sections) {
            if (section == null || !section.hasAllNeighbors()) {
                continue;
            }
            AABB bb = section.getBoundingBox();
            if (bb != null && frustum.isVisible(bb)) {
                visible.add(section);
            }
        }
        visible.sort((a, b) -> Double.compare(cys$distSq(camPos, a.getBoundingBox()), cys$distSq(camPos, b.getBoundingBox())));
        this.visibleSections.addAll(visible);
    }

    @Unique
    private static double cys$distSq(Vec3 camPos, AABB box) {
        double cx = (box.minX + box.maxX) * 0.5 - camPos.x;
        double cy = (box.minY + box.maxY) * 0.5 - camPos.y;
        double cz = (box.minZ + box.maxZ) * 0.5 - camPos.z;
        return cx * cx + cy * cy + cz * cz;
    }
}

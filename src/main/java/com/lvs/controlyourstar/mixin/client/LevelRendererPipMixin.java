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
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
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

    @Shadow
    @Nullable
    private ClientLevel level;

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
        ClientLevel clientLevel = this.level;
        for (SectionRenderDispatcher.RenderSection section : sections) {
            if (section == null || !section.hasAllNeighbors()) {
                continue;
            }
            SectionMesh mesh = section.getSectionMesh();
            boolean hasRenderable = mesh != null && mesh.hasRenderableLayers();
            if (!hasRenderable) {
                boolean needsCompile = section.isDirty() || mesh == CompiledSectionMesh.UNCOMPILED;
                if (!needsCompile || !cys$hasNonEmptyLitSection(clientLevel, section)) {
                    continue;
                }
            }
            AABB bb = section.getBoundingBox();
            if (bb != null && frustum.isVisible(bb)) {
                visible.add(section);
            }
        }
        visible.sort((a, b) -> Double.compare(cys$horizontalPriority(camPos, a.getBoundingBox()), cys$horizontalPriority(camPos, b.getBoundingBox())));
        this.visibleSections.addAll(visible);
    }

    @Unique
    private static boolean cys$hasNonEmptyLitSection(@Nullable ClientLevel clientLevel, SectionRenderDispatcher.RenderSection section) {
        if (clientLevel == null) {
            return false;
        }
        BlockPos origin = section.getRenderOrigin();
        int secX = origin.getX() >> 4;
        int secY = origin.getY() >> 4;
        int secZ = origin.getZ() >> 4;
        LevelChunk levelChunk = clientLevel.getChunkSource().getChunkNow(secX, secZ);
        if (levelChunk == null || levelChunk.isEmpty()) {
            return false;
        }
        int secIdx = levelChunk.getSectionIndexFromSectionY(secY);
        if (secIdx < 0 || secIdx >= levelChunk.getSectionsCount()) {
            return false;
        }
        LevelChunkSection chunkSection = levelChunk.getSection(secIdx);
        if (chunkSection == null || chunkSection.hasOnlyAir()) {
            return false;
        }
        return clientLevel.getLightEngine().lightOnInColumn(ChunkPos.asLong(secX, secZ));
    }

    @Unique
    private static double cys$horizontalPriority(Vec3 camPos, AABB box) {
        double cx = (box.minX + box.maxX) * 0.5 - camPos.x;
        double cz = (box.minZ + box.maxZ) * 0.5 - camPos.z;
        double cy = (box.minY + box.maxY) * 0.5 - camPos.y;
        return cx * cx + cz * cz + cy * cy * 0.04;
    }
}

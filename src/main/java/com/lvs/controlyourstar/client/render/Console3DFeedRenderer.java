package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.map.ServerLive3DScanner;
import com.lvs.controlyourstar.network.S2CLive3DPacket;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Renders a live 32x28x32 3D world patch (blocks + moving entities) into an offscreen
 * TextureTarget FBO once on RenderTickEvent.Phase.START whenever a new snapshot or zoom
 * arrives, exposing it as {@link #TEXTURE_ID} for display directly on the 3D Console Hub screen.
 */
public final class Console3DFeedRenderer {
    public static final int FBO_W = 656;
    public static final int FBO_H = 436;
    public static final ResourceLocation TEXTURE_ID =
            new ResourceLocation(ControlYourStar.MOD_ID, "live_3d_feed");
    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/misc/white.png");

    private record Voxel(int dx, int dy, int dz, BlockState state) {
    }

    private record Snapshot(
            BlockPos consolePos,
            int centerX,
            int minY,
            int baseY,
            int centerZ,
            BlockState[][][] grid,
            List<Voxel> voxels,
            List<S2CLive3DPacket.EntityEntry> entities
    ) {
    }

    private static final long LOCAL_REFRESH_INTERVAL_MS = 250L;
    private static final BufferBuilder SHARED_BUFFER = new BufferBuilder(262144);
    private static final MultiBufferSource.BufferSource IMMEDIATE_SOURCE = MultiBufferSource.immediate(SHARED_BUFFER);
    private static final Set<Block> LOGGED_RENDER_FAILURES = new HashSet<>();

    private static TextureTarget fbo;
    private static boolean textureRegistered = false;
    private static boolean dirty = false;
    private static boolean hasRenderedFrame = false;
    private static Snapshot snapshot;
    private static float zoom = 1.25f;
    private static Level lastLevelRef;
    private static BlockPos requestedConsolePos;
    private static int requestedCenterX;
    private static int requestedCenterZ;
    private static long requestedUntilMs = 0L;
    private static long lastLocalScanMs = 0L;
    private static boolean needsServerFallback = false;
    private static int renderVersion = 0;

    private static final Matrix4f VIEW_PROJ = new Matrix4f();
    private static final Matrix4f INV_VIEW_PROJ = new Matrix4f();
    private static boolean hasMatrix = false;

    private Console3DFeedRenderer() {
    }

    public static void requestUpdate(BlockPos consolePos, int centerX, int centerZ) {
        requestedConsolePos = consolePos != null ? consolePos.immutable() : null;
        requestedUntilMs = System.currentTimeMillis() + 750L;
        if (requestedConsolePos != null && (snapshot == null
                || !requestedConsolePos.equals(snapshot.consolePos)
                || centerX != requestedCenterX
                || centerZ != requestedCenterZ)) {
            requestedCenterX = centerX;
            requestedCenterZ = centerZ;
            lastLocalScanMs = 0L;
        }
    }

    public static boolean needsServerFallback() {
        return needsServerFallback;
    }

    public static int getRenderVersion() {
        return renderVersion;
    }

    public static void acceptSnapshot(S2CLive3DPacket pkt) {
        if (pkt == null) {
            return;
        }
        int size = ServerLive3DScanner.PATCH_SIZE;
        int heightSpan = ServerLive3DScanner.HEIGHT_SPAN;
        BlockState[][][] grid = new BlockState[size][heightSpan][size];
        int[] paletteIds = pkt.paletteStateIds();
        BlockState[] palette = new BlockState[paletteIds.length];
        for (int i = 0; i < paletteIds.length; i++) {
            palette[i] = Block.stateById(paletteIds[i]);
        }

        int[] packed = pkt.packedVoxels();
        List<Voxel> voxels = new ArrayList<>(packed.length);
        for (int p : packed) {
            int dx = ServerLive3DScanner.unpackX(p);
            int dy = ServerLive3DScanner.unpackY(p);
            int dz = ServerLive3DScanner.unpackZ(p);
            int palIdx = ServerLive3DScanner.unpackPaletteIndex(p);
            if (dx < 0 || dx >= size || dz < 0 || dz >= size || dy < 0 || dy >= heightSpan) {
                continue;
            }
            if (palIdx < 0 || palIdx >= palette.length) {
                continue;
            }
            BlockState st = palette[palIdx];
            if (st == null || st.isAir()) {
                continue;
            }
            grid[dx][dy][dz] = st;
            voxels.add(new Voxel(dx, dy, dz, st));
        }

        snapshot = new Snapshot(
                pkt.consolePos(),
                pkt.centerX(),
                pkt.minY(),
                pkt.baseY(),
                pkt.centerZ(),
                grid,
                voxels,
                pkt.entities()
        );
        dirty = true;
    }

    public static boolean hasSnapshotFor(BlockPos pos) {
        return hasRenderedFrame && snapshot != null && pos != null && pos.equals(snapshot.consolePos);
    }

    public static boolean hasReadyFrame() {
        return hasRenderedFrame && snapshot != null;
    }

    public static float getZoom() {
        return zoom;
    }

    public static void adjustZoom(float delta) {
        float next = Mth.clamp(zoom + delta, 0.95f, 2.4f);
        if (Math.abs(next - zoom) > 1.0e-4f) {
            zoom = next;
            if (snapshot != null) {
                dirty = true;
            }
        }
    }

    public static int getEntityCount() {
        return snapshot != null ? snapshot.entities.size() : 0;
    }

    public static int getCenterX() {
        return snapshot != null ? snapshot.centerX : 0;
    }

    public static int getCenterZ() {
        return snapshot != null ? snapshot.centerZ : 0;
    }

    public static int getBaseY() {
        return snapshot != null ? snapshot.baseY : 64;
    }

    public static List<S2CLive3DPacket.EntityEntry> getEntities() {
        return snapshot != null ? snapshot.entities : List.of();
    }

    /**
     * Converts a 3D world position inside the current snapshot patch into normalized [0..1]
     * screen coordinates matching top-down rendering (uNorm: 0=left..1=right, vNorm: 0=top..1=bottom),
     * or null if outside view / matrix unavailable.
     */
    public static double[] projectWorldToViewport(double wx, double wy, double wz) {
        Snapshot snap = snapshot;
        if (!hasMatrix || snap == null) {
            return null;
        }
        float lx = (float) (wx - (snap.centerX - ServerLive3DScanner.PATCH_HALF));
        float ly = (float) (wy - snap.minY);
        float lz = (float) (wz - (snap.centerZ - ServerLive3DScanner.PATCH_HALF));
        Vector4f clip = new Vector4f(lx, ly, lz, 1.0f).mul(VIEW_PROJ);
        if (clip.w <= 0.01f) {
            return null;
        }
        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;
        double uNorm = ndcX * 0.5 + 0.5;
        double vNorm = 0.5 - ndcY * 0.5;
        if (uNorm < 0.0 || uNorm > 1.0 || vNorm < 0.0 || vNorm > 1.0) {
            return null;
        }
        return new double[]{uNorm, vNorm};
    }

    /**
     * Picks the exact block (wx, wy, wz) under normalized screen coordinates uNorm in [0..1], vNorm in [0..1].
     */
    public static int[] pickWorldBlock(double uNorm, double vNorm) {
        Snapshot snap = snapshot;
        if (snap == null || !hasMatrix) {
            return null;
        }
        float ndcX = (float) (Mth.clamp(uNorm, 0.0, 1.0) * 2.0 - 1.0);
        float ndcY = (float) (1.0 - Mth.clamp(vNorm, 0.0, 1.0) * 2.0);

        Vector4f nearPt = new Vector4f(ndcX, ndcY, -1.0f, 1.0f).mul(INV_VIEW_PROJ);
        Vector4f farPt = new Vector4f(ndcX, ndcY, 1.0f, 1.0f).mul(INV_VIEW_PROJ);
        if (Math.abs(nearPt.w) < 1.0e-5f || Math.abs(farPt.w) < 1.0e-5f) {
            return null;
        }
        nearPt.div(nearPt.w);
        farPt.div(farPt.w);

        Vec3 rayStart = new Vec3(nearPt.x, nearPt.y, nearPt.z);
        Vec3 rayDir = new Vec3(farPt.x - nearPt.x, farPt.y - nearPt.y, farPt.z - nearPt.z);
        if (rayDir.lengthSqr() < 1.0e-10) {
            return null;
        }
        rayDir = rayDir.normalize();

        int size = ServerLive3DScanner.PATCH_SIZE;
        int heightSpan = ServerLive3DScanner.HEIGHT_SPAN;
        int originX = snap.centerX - ServerLive3DScanner.PATCH_HALF;
        int originZ = snap.centerZ - ServerLive3DScanner.PATCH_HALF;

        // Check entity proximity along ray first so hovering over an entity locks onto its feet block
        for (S2CLive3DPacket.EntityEntry e : snap.entities) {
            double ex = e.x() - originX;
            double ey = (e.y() + 1.0) - snap.minY;
            double ez = e.z() - originZ;
            Vec3 toEntity = new Vec3(ex - rayStart.x, ey - rayStart.y, ez - rayStart.z);
            double along = toEntity.dot(rayDir);
            if (along > 0.0) {
                double distSq = toEntity.subtract(rayDir.scale(along)).lengthSqr();
                if (distSq <= 1.25) {
                    return new int[]{Mth.floor(e.x()), Mth.floor(e.y()), Mth.floor(e.z())};
                }
            }
        }

        // Raymarch across the 32x28x32 local voxel grid
        for (double dist = 0.0; dist <= 120.0; dist += 0.35) {
            double px = rayStart.x + rayDir.x * dist;
            double py = rayStart.y + rayDir.y * dist;
            double pz = rayStart.z + rayDir.z * dist;
            int dx = Mth.floor(px);
            int dy = Mth.floor(py);
            int dz = Mth.floor(pz);
            if (dx >= 0 && dx < size && dy >= 0 && dy < heightSpan && dz >= 0 && dz < size) {
                BlockState st = snap.grid[dx][dy][dz];
                if (st != null && !st.isAir()) {
                    return new int[]{originX + dx, snap.minY + dy, originZ + dz};
                }
            }
        }

        // Fallback plane intersection at baseY
        if (Math.abs(rayDir.y) > 0.01) {
            double localBaseY = snap.baseY - snap.minY;
            double t = (localBaseY - rayStart.y) / rayDir.y;
            if (t > 0.0 && t < 180.0) {
                double px = rayStart.x + rayDir.x * t;
                double pz = rayStart.z + rayDir.z * t;
                return new int[]{
                        Mth.clamp(originX + Mth.floor(px), originX, originX + size - 1),
                        snap.baseY,
                        Mth.clamp(originZ + Mth.floor(pz), originZ, originZ + size - 1)
                };
            }
        }
        return new int[]{snap.centerX, snap.baseY, snap.centerZ};
    }

    public static void onRenderTickStart(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevelRef) {
            lastLevelRef = mc.level;
            snapshot = null;
            hasRenderedFrame = false;
            dirty = false;
            hasMatrix = false;
            needsServerFallback = false;
            lastLocalScanMs = 0L;
            LOGGED_RENDER_FAILURES.clear();
        }
        if (mc.level == null || mc.noRender) {
            return;
        }

        long now = System.currentTimeMillis();
        if (requestedConsolePos != null && now <= requestedUntilMs) {
            Snapshot current = snapshot;
            if (current == null
                    || !requestedConsolePos.equals(current.consolePos)
                    || current.centerX != requestedCenterX
                    || current.centerZ != requestedCenterZ
                    || (now - lastLocalScanMs) >= LOCAL_REFRESH_INTERVAL_MS) {
                scanLocalClientPatch(mc.level, requestedConsolePos, requestedCenterX, requestedCenterZ);
            }
        }

        Snapshot snap = snapshot;
        if (!dirty || snap == null) {
            return;
        }
        ensureFboInitialized(mc);
        if (fbo == null) {
            return;
        }

        dirty = false;
        float prevFogStart = RenderSystem.getShaderFogStart();
        float prevFogEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.backupProjectionMatrix();
        PoseStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushPose();

        try {
            fbo.bindWrite(true);
            RenderSystem.clearColor(0.11f, 0.16f, 0.24f, 1.0f);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.setShaderFogStart(240.0f);
            RenderSystem.setShaderFogEnd(480.0f);

            float focusY = (snap.baseY - snap.minY) + 0.5f;
            float invZoom = 1.0f / Math.max(0.95f, zoom);
            float centerLocal = ServerLive3DScanner.PATCH_HALF;
            float eyeX = centerLocal;
            float eyeY = focusY + 25.0f * invZoom;
            float eyeZ = centerLocal + 9.5f * invZoom;

            Matrix4f proj = new Matrix4f().perspective(
                    (float) Math.toRadians(42.0),
                    FBO_W / (float) FBO_H,
                    1.0f,
                    180.0f
            );
            Matrix4f view = new Matrix4f().lookAt(
                    eyeX, eyeY, eyeZ,
                    centerLocal, focusY, centerLocal,
                    0.0f, 1.0f, 0.0f
            );

            VIEW_PROJ.set(proj).mul(view);
            VIEW_PROJ.invert(INV_VIEW_PROJ);
            hasMatrix = true;

            RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
            mvStack.setIdentity();
            mvStack.mulPoseMatrix(view);
            RenderSystem.applyModelViewMatrix();

            mc.gameRenderer.lightTexture().turnOnLightLayer();
            Lighting.setupFor3DItems();

            BlockRenderDispatcher dispatcher = mc.getBlockRenderer();
            PoseStack blockPose = new PoseStack();

            int heightSpan = ServerLive3DScanner.HEIGHT_SPAN;
            for (Voxel v : snap.voxels) {
                BlockState st = v.state;
                if (!st.getFluidState().isEmpty() && st.getRenderShape() == RenderShape.INVISIBLE) {
                    boolean fluidAbove = v.dy + 1 < heightSpan && snap.grid[v.dx][v.dy + 1][v.dz] != null
                            && !snap.grid[v.dx][v.dy + 1][v.dz].getFluidState().isEmpty();
                    if (!fluidAbove) {
                        int fluidCol = st.getFluidState().is(FluidTags.LAVA) ? 0xEEFF6A00 : 0xCC3F76E4;
                        emitTopQuad(
                                blockPose,
                                IMMEDIATE_SOURCE.getBuffer(RenderType.entityTranslucent(WHITE_TEX)),
                                v.dx, v.dy + 0.88f, v.dz,
                                fluidCol
                        );
                    }
                    continue;
                }
                if (st.getRenderShape() == RenderShape.INVISIBLE) {
                    continue;
                }
                blockPose.pushPose();
                blockPose.translate(v.dx, v.dy, v.dz);
                try {
                    dispatcher.renderSingleBlock(
                            st,
                            blockPose,
                            IMMEDIATE_SOURCE,
                            LightTexture.FULL_BRIGHT,
                            OverlayTexture.NO_OVERLAY,
                            ModelData.EMPTY,
                            null
                    );
                } catch (Throwable blockErr) {
                    if (LOGGED_RENDER_FAILURES.add(st.getBlock())) {
                        ControlYourStar.LOGGER.warn("Console3DFeedRenderer skipped block {}: {}", st, blockErr.toString());
                    }
                } finally {
                    blockPose.popPose();
                }
            }

            // Render live entities inside the patch as bright 3D holographic telemetry beacons
            int originX = snap.centerX - ServerLive3DScanner.PATCH_HALF;
            int originZ = snap.centerZ - ServerLive3DScanner.PATCH_HALF;
            VertexConsumer beaconVc = IMMEDIATE_SOURCE.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
            for (S2CLive3DPacket.EntityEntry e : snap.entities) {
                float ex = e.x() - originX;
                float ey = e.y() - snap.minY;
                float ez = e.z() - originZ;
                int col;
                if (e.player()) {
                    col = 0xFF22C55E;
                } else if (e.moving()) {
                    col = e.hostile() ? 0xFFFF3B30 : 0xFFFACC15;
                } else {
                    col = e.hostile() ? 0xFFEA580C : 0xFF38BDF8;
                }
                emitMarkerColumn(blockPose, beaconVc, ex, ey, ez, col);
            }

            IMMEDIATE_SOURCE.endBatch();
            hasRenderedFrame = true;
            renderVersion++;
        } catch (Throwable t) {
            ControlYourStar.LOGGER.error("Console3DFeedRenderer FBO render failed", t);
        } finally {
            mc.gameRenderer.lightTexture().turnOffLightLayer();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            mvStack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderFogStart(prevFogStart);
            RenderSystem.setShaderFogEnd(prevFogEnd);
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private static boolean scanLocalClientPatch(ClientLevel level, BlockPos consolePos, int centerX, int centerZ) {
        int size = ServerLive3DScanner.PATCH_SIZE;
        int half = ServerLive3DScanner.PATCH_HALF;
        int heightSpan = ServerLive3DScanner.HEIGHT_SPAN;

        int centerChunkX = SectionPos.blockToSectionCoord(centerX);
        int centerChunkZ = SectionPos.blockToSectionCoord(centerZ);
        LevelChunk centerChunk = level.getChunkSource().getChunkNow(centerChunkX, centerChunkZ);
        if (centerChunk == null) {
            needsServerFallback = true;
            return false;
        }
        needsServerFallback = false;

        int originX = centerX - half;
        int originZ = centerZ - half;
        int minChunkX = SectionPos.blockToSectionCoord(originX);
        int maxChunkX = SectionPos.blockToSectionCoord(originX + size - 1);
        int minChunkZ = SectionPos.blockToSectionCoord(originZ);
        int maxChunkZ = SectionPos.blockToSectionCoord(originZ + size - 1);

        int chunkCols = maxChunkX - minChunkX + 1;
        int chunkRows = maxChunkZ - minChunkZ + 1;
        LevelChunk[][] chunks = new LevelChunk[chunkCols][chunkRows];
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                chunks[cx - minChunkX][cz - minChunkZ] = level.getChunkSource().getChunkNow(cx, cz);
            }
        }

        int centerSurface = centerChunk.getHeight(Heightmap.Types.WORLD_SURFACE, centerX & 15, centerZ & 15);
        boolean isNether = level.dimensionType().hasCeiling();
        int baseY = isNether ? Mth.clamp(centerSurface, level.getMinBuildHeight() + 12, 112) : centerSurface;
        int minY = Mth.clamp(baseY - 10, level.getMinBuildHeight(), Math.max(level.getMinBuildHeight(), level.getMaxBuildHeight() - heightSpan));

        BlockState[][][] grid = new BlockState[size][heightSpan][size];
        boolean[][][] solidMask = new boolean[size][heightSpan][size];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int dx = 0; dx < size; dx++) {
            int wx = originX + dx;
            int ci = SectionPos.blockToSectionCoord(wx) - minChunkX;
            for (int dz = 0; dz < size; dz++) {
                int wz = originZ + dz;
                int cj = SectionPos.blockToSectionCoord(wz) - minChunkZ;
                LevelChunk chunk = chunks[ci][cj];
                if (chunk == null) {
                    continue;
                }
                for (int dy = 0; dy < heightSpan; dy++) {
                    int wy = minY + dy;
                    cursor.set(wx, wy, wz);
                    BlockState st = chunk.getBlockState(cursor);
                    if (!st.isAir()) {
                        grid[dx][dy][dz] = st;
                        solidMask[dx][dy][dz] = st.isSolidRender(level, cursor);
                    }
                }
            }
        }

        List<Voxel> voxels = new ArrayList<>(Math.min(ServerLive3DScanner.MAX_VOXELS, size * size));
        outer:
        for (int dy = heightSpan - 1; dy >= 0; dy--) {
            for (int dz = 0; dz < size; dz++) {
                for (int dx = 0; dx < size; dx++) {
                    BlockState st = grid[dx][dy][dz];
                    if (st == null) {
                        continue;
                    }
                    if (solidMask[dx][dy][dz] && isFullyOccludedInPatch(solidMask, size, heightSpan, dx, dy, dz)) {
                        continue;
                    }
                    voxels.add(new Voxel(dx, dy, dz, st));
                    if (voxels.size() >= ServerLive3DScanner.MAX_VOXELS) {
                        break outer;
                    }
                }
            }
        }

        AABB bounds = new AABB(
                originX, minY - 2.0, originZ,
                originX + size, minY + heightSpan + 8.0, originZ + size
        );
        List<S2CLive3DPacket.EntityEntry> entities = new ArrayList<>();
        for (Entity raw : level.entitiesForRendering()) {
            if (!(raw instanceof LivingEntity e) || !e.isAlive() || e.isSpectator()) {
                continue;
            }
            if (!bounds.contains(e.getX(), e.getY(), e.getZ())) {
                continue;
            }
            Vec3 vel = e.getDeltaMovement();
            double horizSq = vel.x * vel.x + vel.z * vel.z;
            double stepX = e.getX() - e.xOld;
            double stepZ = e.getZ() - e.zOld;
            boolean moving = horizSq > 0.0004 || (stepX * stepX + stepZ * stepZ) > 0.0004;
            boolean isPlayer = e instanceof Player;
            boolean hostile = e instanceof Enemy;
            String shortName = e.getName().getString();
            if (shortName.length() > 14) {
                shortName = shortName.substring(0, 14);
            }
            entities.add(new S2CLive3DPacket.EntityEntry(
                    e.getId(),
                    (float) e.getX(),
                    (float) e.getY(),
                    (float) e.getZ(),
                    e.getYRot(),
                    hostile,
                    moving,
                    isPlayer,
                    shortName
            ));
            if (entities.size() >= ServerLive3DScanner.MAX_ENTITIES) {
                break;
            }
        }

        snapshot = new Snapshot(
                consolePos.immutable(),
                centerX,
                minY,
                baseY,
                centerZ,
                grid,
                voxels,
                entities
        );
        dirty = true;
        lastLocalScanMs = System.currentTimeMillis();
        return true;
    }

    private static boolean isFullyOccludedInPatch(boolean[][][] solid, int size, int heightSpan, int dx, int dy, int dz) {
        if (dx <= 0 || dx >= size - 1 || dz <= 0 || dz >= size - 1 || dy >= heightSpan - 1) {
            return false;
        }
        return solid[dx][dy + 1][dz]
                && solid[dx - 1][dy][dz]
                && solid[dx + 1][dy][dz]
                && solid[dx][dy][dz - 1]
                && solid[dx][dy][dz + 1];
    }

    private static void ensureFboInitialized(Minecraft mc) {
        if (fbo == null) {
            fbo = new TextureTarget(FBO_W, FBO_H, true, Minecraft.ON_OSX);
            fbo.setFilterMode(GL11.GL_LINEAR);
        }
        if (!textureRegistered) {
            textureRegistered = true;
            mc.getTextureManager().register(TEXTURE_ID, new AbstractTexture() {
                @Override
                public int getId() {
                    return fbo != null ? fbo.getColorTextureId() : -1;
                }

                @Override
                public void bind() {
                    if (fbo != null) {
                        fbo.bindRead();
                    }
                }

                @Override
                public void load(ResourceManager resourceManager) {
                }

                @Override
                public void close() {
                }
            });
        }
    }

    private static void emitTopQuad(PoseStack poseStack, VertexConsumer vc, float x, float y, float z, int argb) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        vc.vertex(m, x, y, z + 1f).color(r, g, b, a).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x + 1f, y, z + 1f).color(r, g, b, a).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x + 1f, y, z).color(r, g, b, a).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
    }

    private static void emitMarkerColumn(PoseStack poseStack, VertexConsumer vc, float cx, float y0, float cz, int argb) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        float w = 0.34f;
        float y1 = y0 + 2.6f;

        // Vertical glowing core + top cap diamond
        vc.vertex(m, cx - w, y0, cz).color(r, g, b, 235).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 0f, 1f).endVertex();
        vc.vertex(m, cx + w, y0, cz).color(r, g, b, 235).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 0f, 1f).endVertex();
        vc.vertex(m, cx + w, y1, cz).color(r, g, b, 235).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 0f, 1f).endVertex();
        vc.vertex(m, cx - w, y1, cz).color(r, g, b, 235).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 0f, 1f).endVertex();

        vc.vertex(m, cx, y0, cz - w).color(r, g, b, 235).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1f, 0f, 0f).endVertex();
        vc.vertex(m, cx, y0, cz + w).color(r, g, b, 235).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1f, 0f, 0f).endVertex();
        vc.vertex(m, cx, y1, cz + w).color(r, g, b, 235).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1f, 0f, 0f).endVertex();
        vc.vertex(m, cx, y1, cz - w).color(r, g, b, 235).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 1f, 0f, 0f).endVertex();

        float cap = 0.55f;
        vc.vertex(m, cx - cap, y1, cz + cap).color(r, g, b, 245).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, cx + cap, y1, cz + cap).color(r, g, b, 245).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, cx + cap, y1, cz - cap).color(r, g, b, 245).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, cx - cap, y1, cz - cap).color(r, g, b, 245).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0f, 1f, 0f).endVertex();
    }
}

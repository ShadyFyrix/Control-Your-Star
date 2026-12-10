package com.lvs.controlyourstar.client.camera;

import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.client.ClientConsoleState;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.gui.SatelliteCameraScreen;
import com.lvs.controlyourstar.client.render.SatCamPipRenderer;
import com.lvs.controlyourstar.compat.cinematic.CinematicCompat;
import com.lvs.controlyourstar.network.C2SOpenConsolePacket;
import com.lvs.controlyourstar.network.C2SSatelliteCameraPacket;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CSatelliteCameraPacket;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Client-side controller for the real 3D Top-Down Satellite Camera view.
 */
public final class ClientSatelliteCamera {
    private static volatile boolean active = false;
    private static BlockPos consolePos = BlockPos.ZERO;
    private static boolean reopenConsoleOnExit = false;

    private static double camX;
    private static double camY = 128.0;
    private static double camZ;
    private static double prevCamX;
    private static double prevCamY = 128.0;
    private static double prevCamZ;
    private static double renderCamX;
    private static double renderCamY = 128.0;
    private static double renderCamZ;

    private static float yaw = 180.0f;
    private static float prevYaw = 180.0f;
    private static float targetYaw = 180.0f;
    private static float pitch = 89.5f;
    private static float prevPitch = 89.5f;
    private static boolean obliqueMode = false;
    private static boolean nightVision = false;
    private static float zoom = 1.0f;
    private static float prevZoom = 1.0f;
    private static float targetZoom = 1.0f;
    private static double targetCamY = 128.0;
    private static float pendingInitialZoom = 1.0f;
    private static int lockedEntityId = -1;

    // Smooth pan velocity, inertial throw, and glide-to-target state
    private static double velX = 0.0;
    private static double velZ = 0.0;
    private static boolean panInputActive = false;
    private static boolean glideActive = false;
    private static double glideTargetX = 0.0;
    private static double glideTargetZ = 0.0;
    private static final double GLIDE_MAX_DIST = 280.0;

    private static int syncCooldown = 0;
    private static int exitGraceTicks = 0;
    private static BlockPos pendingReopenConsolePos = null;
    private static int pendingReopenTicks = 0;

    // Captured every frame during RenderLevelStageEvent for exact 3D <-> 2D projection
    private static final Matrix4f VIEW_PROJ_MATRIX = new Matrix4f();
    private static final Matrix4f INV_VIEW_PROJ_MATRIX = new Matrix4f();
    private static volatile boolean hasProjectionMatrix = false;

    // Camera basis vectors (kept updated from Camera in RenderLevelStageEvent)
    private static float screenUpX = 0.0f;
    private static float screenUpZ = -1.0f;
    private static float screenRightX = 1.0f;
    private static float screenRightZ = 0.0f;

    private ClientSatelliteCamera() {
    }

    public static boolean isActive() {
        return active;
    }

    public static BlockPos getConsolePos() {
        return consolePos;
    }

    public static float getYaw() {
        return yaw;
    }

    public static float getPitch() {
        return pitch;
    }

    public static float getRenderYaw(float partialTick) {
        return Mth.rotLerp(Mth.clamp(partialTick, 0.0f, 1.0f), prevYaw, yaw);
    }

    public static float getRenderPitch(float partialTick) {
        return Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), prevPitch, pitch);
    }

    public static boolean isObliqueMode() {
        return obliqueMode;
    }

    public static boolean toggleObliqueMode() {
        obliqueMode = !obliqueMode;
        return obliqueMode;
    }

    public static void rotateYaw(float deltaDeg) {
        targetYaw = Mth.wrapDegrees(targetYaw + deltaDeg);
    }

    public static void resetGimbal() {
        obliqueMode = false;
        targetYaw = 180.0f;
    }

    public static boolean isNightVisionEnabled() {
        return nightVision;
    }

    public static boolean toggleNightVision() {
        nightVision = !nightVision;
        return nightVision;
    }

    public static float getZoom() {
        return zoom;
    }

    public static float getRenderZoom(float partialTick) {
        return Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), prevZoom, zoom);
    }

    public static double getCamX() {
        return camX;
    }

    public static double getCamY() {
        return camY;
    }

    public static double getCamZ() {
        return camZ;
    }

    public static double getRenderX(float partialTick) {
        return Mth.lerp(partialTick, prevCamX, camX);
    }

    public static double getRenderY(float partialTick) {
        return Mth.lerp(partialTick, prevCamY, camY);
    }

    public static double getRenderZ(float partialTick) {
        return Mth.lerp(partialTick, prevCamZ, camZ);
    }

    public static int getLockedEntityId() {
        return lockedEntityId;
    }

    public static void requestEnter(BlockPos pos, int targetX, int targetY, int targetZ, boolean autoY, boolean reopenOnExit) {
        requestEnter(pos, targetX, targetY, targetZ, autoY, reopenOnExit, 1.0f);
    }

    public static void requestEnter(
            BlockPos pos,
            int targetX,
            int targetY,
            int targetZ,
            boolean autoY,
            boolean reopenOnExit,
            float initialZoom
    ) {
        reopenConsoleOnExit = reopenOnExit;
        pendingInitialZoom = Mth.clamp(initialZoom, 0.55f, 3.0f);
        pendingReopenConsolePos = null;
        pendingReopenTicks = 0;
        consolePos = pos;
        CinematicCompat.dropActiveScene();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> && mc.player != null) {
            mc.player.closeContainer();
        } else if (mc.screen != null) {
            mc.setScreen(null);
        }
        ModNetwork.sendToServer(C2SSatelliteCameraPacket.enter(pos, targetX, targetY, targetZ, autoY));
    }

    public static void requestExit() {
        if (active) {
            ModNetwork.sendToServer(C2SSatelliteCameraPacket.exit(consolePos));
        }
        deactivateClient(reopenConsoleOnExit);
    }

    public static void applyServerState(S2CSatelliteCameraPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        if (!pkt.active()) {
            deactivateClient(false);
            return;
        }

        boolean wasActive = active;
        active = true;
        consolePos = pkt.consolePos();
        if (!wasActive) {
            camX = prevCamX = renderCamX = pkt.camX();
            camY = prevCamY = renderCamY = targetCamY = pkt.camY();
            camZ = prevCamZ = renderCamZ = pkt.camZ();
            yaw = prevYaw = targetYaw = 180.0f;
            pitch = prevPitch = obliqueMode ? 62.0f : 89.5f;
            zoom = prevZoom = targetZoom = pendingInitialZoom;
            pendingInitialZoom = 1.0f;
            lockedEntityId = pkt.lockedEntityId();
            velX = 0.0;
            velZ = 0.0;
            panInputActive = false;
            glideActive = false;
            exitGraceTicks = 0;
            hasProjectionMatrix = false;
            if (Math.abs(zoom - pkt.zoom()) > 0.01f) {
                pushMovePacketImmediate();
            }
            if (!(mc.screen instanceof SatelliteCameraScreen)) {
                mc.setScreen(new SatelliteCameraScreen(consolePos));
            }
        } else {
            // Smoothly accept server entity tracking position when locked
            if (pkt.lockedEntityId() >= 0) {
                lockedEntityId = pkt.lockedEntityId();
                glideActive = false;
                camX = pkt.camX();
                camY = targetCamY = Math.max(camY, pkt.camY());
                camZ = pkt.camZ();
            }
        }
    }

    private static void deactivateClient(boolean reopenConsole) {
        boolean wasActive = active;
        BlockPos targetConsole = consolePos;
        active = false;
        lockedEntityId = -1;
        hasProjectionMatrix = false;
        if (wasActive) {
            SatCamPipRenderer.setZoom(zoom);
            exitGraceTicks = 40;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SatelliteCameraScreen) {
            mc.setScreen(null);
        }
        reopenConsoleOnExit = false;

        if (reopenConsole && wasActive && targetConsole != null && mc.player != null && mc.level != null
                && !ClientLaunchCutscene.isActive()
                && mc.player.distanceToSqr(targetConsole.getX() + 0.5, targetConsole.getY() + 0.5, targetConsole.getZ() + 0.5) <= 64.0) {
            int cx = SectionPos.blockToSectionCoord(targetConsole.getX());
            int cz = SectionPos.blockToSectionCoord(targetConsole.getZ());
            if (mc.level.hasChunk(cx, cz)) {
                reopenConsoleForPos(targetConsole);
                pendingReopenConsolePos = null;
                pendingReopenTicks = 0;
            } else {
                pendingReopenConsolePos = targetConsole.immutable();
                pendingReopenTicks = 30;
            }
        }
    }

    private static void reopenConsoleForPos(BlockPos pos) {
        if (pos == null) {
            return;
        }
        if (CinematicCompat.isLoaded()) {
            CinematicCompat.reopenDeskSceneInstant(pos);
        } else {
            ModNetwork.sendToServer(new C2SOpenConsolePacket(pos));
        }
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (!active) {
            if (exitGraceTicks > 0) {
                exitGraceTicks--;
                if (mc.player != null && mc.level != null
                        && mc.level.hasChunk(mc.player.chunkPosition().x, mc.player.chunkPosition().z)) {
                    exitGraceTicks = 0;
                }
            }
            if (pendingReopenConsolePos != null) {
                pendingReopenTicks--;
                if (ClientLaunchCutscene.isActive() || mc.level == null || mc.player == null || mc.screen != null || pendingReopenTicks <= 0) {
                    pendingReopenConsolePos = null;
                    pendingReopenTicks = 0;
                } else if (mc.player.distanceToSqr(
                        pendingReopenConsolePos.getX() + 0.5,
                        pendingReopenConsolePos.getY() + 0.5,
                        pendingReopenConsolePos.getZ() + 0.5) <= 64.0) {
                    int cx = SectionPos.blockToSectionCoord(pendingReopenConsolePos.getX());
                    int cz = SectionPos.blockToSectionCoord(pendingReopenConsolePos.getZ());
                    if (mc.level.hasChunk(cx, cz)) {
                        BlockPos posToOpen = pendingReopenConsolePos;
                        pendingReopenConsolePos = null;
                        pendingReopenTicks = 0;
                        reopenConsoleForPos(posToOpen);
                    }
                }
            }
            return;
        }
        if (mc.level == null || mc.player == null || !(mc.screen instanceof SatelliteCameraScreen)) {
            if (mc.player != null && mc.level != null) {
                ModNetwork.sendToServer(C2SSatelliteCameraPacket.exit(consolePos));
            }
            active = false;
            lockedEntityId = -1;
            exitGraceTicks = 40;
            return;
        }

        prevCamX = camX;
        prevCamY = camY;
        prevCamZ = camZ;
        prevYaw = yaw;
        prevPitch = pitch;
        prevZoom = zoom;

        float targetPitch = obliqueMode ? 62.0f : 89.5f;
        pitch += (targetPitch - pitch) * 0.28f;
        if (Math.abs(targetPitch - pitch) < 0.05f) {
            pitch = targetPitch;
        }
        float yawDiff = Mth.wrapDegrees(targetYaw - yaw);
        yaw = Mth.wrapDegrees(yaw + yawDiff * 0.32f);
        if (Math.abs(yawDiff) < 0.05f) {
            yaw = targetYaw;
        }

        // Smooth optical altitude & zoom damping
        boolean moved = false;
        double yDiff = targetCamY - camY;
        if (Math.abs(yDiff) > 0.02) {
            camY += yDiff * 0.34;
            moved = true;
        } else {
            camY = targetCamY;
        }
        float zDiff = targetZoom - zoom;
        if (Math.abs(zDiff) > 0.002f) {
            zoom += zDiff * 0.34f;
            moved = true;
        } else {
            zoom = targetZoom;
        }

        if (lockedEntityId >= 0) {
            glideActive = false;
            velX = 0.0;
            velZ = 0.0;
            Entity tracked = mc.level.getEntity(lockedEntityId);
            if (tracked != null && tracked.isAlive() && !tracked.isRemoved()) {
                camX = Mth.lerp(0.45, camX, tracked.getX());
                camZ = Mth.lerp(0.45, camZ, tracked.getZ());
                targetCamY = Math.max(targetCamY, tracked.getY() + 14.0);
                camY = Math.max(camY, tracked.getY() + 14.0);
            } else {
                lockedEntityId = -1;
            }
        } else if (glideActive) {
            double gx = glideTargetX - camX;
            double gz = glideTargetZ - camZ;
            double distSq = gx * gx + gz * gz;
            if (distSq < 0.04) {
                camX = glideTargetX;
                camZ = glideTargetZ;
                glideActive = false;
            } else {
                camX += gx * 0.30;
                camZ += gz * 0.30;
            }
            moved = true;
        } else {
            // Apply smooth velocity + inertial glide decay
            if (Math.abs(velX) > 0.004 || Math.abs(velZ) > 0.004) {
                camX += velX;
                camZ += velZ;
                moved = true;
                if (!panInputActive) {
                    velX *= 0.72;
                    velZ *= 0.72;
                }
            } else {
                velX = 0.0;
                velZ = 0.0;
            }
        }
        panInputActive = false;

        if (moved) {
            clampLocalAltitude();
            pushMovePacketThrottled();
        }

        if (syncCooldown > 0) {
            syncCooldown--;
        }
    }

    /**
     * Smoothly accelerates horizontal orbital pan from normalized keyboard axes with inertia.
     */
    public static void acceleratePan(double rightAxis, double upAxis, double maxSpeed) {
        if (!active) {
            return;
        }
        double mag = Math.hypot(rightAxis, upAxis);
        if (mag < 1.0e-4) {
            return;
        }
        lockedEntityId = -1;
        glideActive = false;
        panInputActive = true;
        double nr = rightAxis / mag;
        double nu = upAxis / mag;
        double desiredVx = (nr * screenRightX + nu * screenUpX) * maxSpeed;
        double desiredVz = (nr * screenRightZ + nu * screenUpZ) * maxSpeed;
        velX = Mth.lerp(0.38, velX, desiredVx);
        velZ = Mth.lerp(0.38, velZ, desiredVz);
    }

    /**
     * Directly translates the camera on the horizontal plane by a world-space delta (used by 1:1
     * ground-plane grab-and-drag) and records clamped release velocity for smooth throw inertia.
     */
    public static void applyWorldDragDelta(double worldDx, double worldDz) {
        if (!active) {
            return;
        }
        lockedEntityId = -1;
        glideActive = false;
        panInputActive = true;
        camX += worldDx;
        camZ += worldDz;
        double speed = Math.hypot(worldDx, worldDz);
        double maxThrow = 14.0;
        double vx = speed > maxThrow ? (worldDx / speed) * maxThrow : worldDx;
        double vz = speed > maxThrow ? (worldDz / speed) * maxThrow : worldDz;
        velX = Mth.lerp(0.55, velX, vx * 0.65);
        velZ = Mth.lerp(0.55, velZ, vz * 0.65);
        clampLocalAltitude();
        pushMovePacketThrottled();
    }

    public static void panScreen(double rightAmount, double upAmount) {
        if (!active) {
            return;
        }
        lockedEntityId = -1;
        glideActive = false;
        double dx = rightAmount * screenRightX + upAmount * screenUpX;
        double dz = rightAmount * screenRightZ + upAmount * screenUpZ;
        applyWorldDragDelta(dx, dz);
    }

    public static void adjustAltitude(double deltaY, float zoomDelta) {
        if (!active) {
            return;
        }
        targetCamY += deltaY;
        targetZoom = Mth.clamp(targetZoom + zoomDelta, 0.55f, 3.0f);
        clampTargetAltitude();
        pushMovePacketThrottled();
    }

    /**
     * Smoothly zooms altitude/FOV and pulls the orbital focus toward the hovered ground coordinate
     * when zooming in so points under the cursor stay anchored on screen.
     */
    public static void adjustAltitudeTowardCursor(
            double deltaY,
            float zoomDelta,
            double mouseX,
            double mouseY,
            int guiW,
            int guiH,
            double referencePlaneY
    ) {
        if (!active) {
            return;
        }
        float oldTargetZoom = targetZoom;
        double oldTargetY = targetCamY;
        targetCamY += deltaY;
        targetZoom = Mth.clamp(targetZoom + zoomDelta, 0.55f, 3.0f);
        clampTargetAltitude();

        if (deltaY < 0.0 && lockedEntityId < 0) {
            Vec3 hoverGround = pickGroundPointAtScreen(mouseX, mouseY, guiW, guiH, referencePlaneY);
            if (hoverGround != null) {
                double distSq = (hoverGround.x - camX) * (hoverGround.x - camX)
                        + (hoverGround.z - camZ) * (hoverGround.z - camZ);
                if (distSq > 0.25 && distSq < 260.0 * 260.0) {
                    double zoomRatio = (targetZoom - oldTargetZoom) / Math.max(0.55, targetZoom);
                    double altRatio = (oldTargetY - targetCamY) / Math.max(24.0, oldTargetY - referencePlaneY);
                    double pull = Mth.clamp(Math.max(zoomRatio, altRatio) * 0.72, 0.0, 0.32);
                    if (pull > 0.005) {
                        glideActive = false;
                        velX = 0.0;
                        velZ = 0.0;
                        camX = Mth.lerp(pull, camX, hoverGround.x);
                        camZ = Mth.lerp(pull, camZ, hoverGround.z);
                    }
                }
            }
        }
        pushMovePacketThrottled();
    }

    /**
     * Intersects a screen-space cursor ray against a horizontal world plane at {@code planeY} for
     * accurate 1:1 grab-and-drag map panning and zoom-to-cursor anchoring.
     */
    public static Vec3 pickGroundPointAtScreen(double mouseX, double mouseY, int guiW, int guiH, double planeY) {
        if (!hasProjectionMatrix || guiW <= 0 || guiH <= 0) {
            return null;
        }
        float ndcX = (float) ((mouseX / guiW) * 2.0 - 1.0);
        float ndcY = (float) (1.0 - (mouseY / guiH) * 2.0);
        Vector4f nearWorld = new Vector4f(ndcX, ndcY, -1.0f, 1.0f).mul(INV_VIEW_PROJ_MATRIX);
        Vector4f farWorld = new Vector4f(ndcX, ndcY, 1.0f, 1.0f).mul(INV_VIEW_PROJ_MATRIX);
        if (Math.abs(nearWorld.w) < 1.0e-5f || Math.abs(farWorld.w) < 1.0e-5f) {
            return null;
        }
        nearWorld.div(nearWorld.w);
        farWorld.div(farWorld.w);
        double dx = farWorld.x - nearWorld.x;
        double dy = farWorld.y - nearWorld.y;
        double dz = farWorld.z - nearWorld.z;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0e-5 || Math.abs(dy / len) < 0.06) {
            return null;
        }
        double dirX = dx / len;
        double dirY = dy / len;
        double dirZ = dz / len;
        double t = (planeY - renderCamY) / dirY;
        if (t <= 0.0 || t > 640.0) {
            return null;
        }
        return new Vec3(renderCamX + dirX * t, planeY, renderCamZ + dirZ * t);
    }

    /**
     * Pure pan speed calculation helper (unit-tested): scales cleanly with altitude, optical zoom,
     * Shift turbo sprint, and Ctrl precision crawl.
     */
    public static double computePanSpeed(double altitudeAboveTarget, float currentZoom, boolean turbo, boolean precision) {
        double altScale = Math.max(0.55, Math.abs(altitudeAboveTarget) / 42.0);
        double base = 1.65 * altScale / Math.max(0.55, currentZoom);
        if (turbo && !precision) {
            return base * 2.8;
        }
        if (precision && !turbo) {
            return base * 0.35;
        }
        return base;
    }

    public static boolean shouldSmoothGlide(double distanceBlocks) {
        return distanceBlocks > 0.25 && distanceBlocks < GLIDE_MAX_DIST;
    }

    public static void lockEntity(int entityId) {
        if (!active) {
            return;
        }
        lockedEntityId = entityId;
        glideActive = false;
        velX = 0.0;
        velZ = 0.0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && entityId >= 0) {
            Entity e = mc.level.getEntity(entityId);
            if (e != null) {
                camX = e.getX();
                camZ = e.getZ();
                targetCamY = Math.max(targetCamY, e.getY() + 14.0);
                camY = Math.max(camY, e.getY() + 14.0);
            }
        }
        pushMovePacketImmediate();
    }

    public static void unlockEntity() {
        if (lockedEntityId >= 0) {
            lockedEntityId = -1;
            pushMovePacketImmediate();
        }
    }

    public static void jumpCameraTo(double x, double z) {
        if (!active) {
            return;
        }
        lockedEntityId = -1;
        velX = 0.0;
        velZ = 0.0;
        double dist = Math.hypot(x - camX, z - camZ);
        if (shouldSmoothGlide(dist)) {
            glideTargetX = x;
            glideTargetZ = z;
            glideActive = true;
            pushMovePacketThrottled();
        } else {
            glideActive = false;
            camX = x;
            camZ = z;
            pushMovePacketImmediate();
        }
    }

    private static void clampTargetAltitude() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            int surfY = SatCamPipRenderer.resolveSafeCameraSurfaceY(camX, camZ, mc.level.getMinBuildHeight());
            double minY = Math.max(mc.level.getMinBuildHeight() + 20.0, surfY + 20.0);
            double maxY = Math.max(minY, Math.min(mc.level.getMaxBuildHeight() + 48.0, SatCamPipRenderer.MAX_SAFE_CAM_Y));
            targetCamY = Mth.clamp(targetCamY, minY, maxY);
        } else {
            targetCamY = Mth.clamp(targetCamY, -48.0, SatCamPipRenderer.MAX_SAFE_CAM_Y);
        }
    }

    private static void clampLocalAltitude() {
        clampTargetAltitude();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            int surfY = SatCamPipRenderer.resolveSafeCameraSurfaceY(camX, camZ, mc.level.getMinBuildHeight());
            double minY = Math.max(mc.level.getMinBuildHeight() + 20.0, surfY + 20.0);
            double maxY = Math.max(minY, Math.min(mc.level.getMaxBuildHeight() + 48.0, SatCamPipRenderer.MAX_SAFE_CAM_Y));
            camY = Mth.clamp(camY, minY, maxY);
        } else {
            camY = Mth.clamp(camY, -48.0, SatCamPipRenderer.MAX_SAFE_CAM_Y);
        }
    }

    private static void pushMovePacketThrottled() {
        if (syncCooldown <= 0) {
            pushMovePacketImmediate();
            syncCooldown = 2;
        }
    }

    private static void pushMovePacketImmediate() {
        ModNetwork.sendToServer(C2SSatelliteCameraPacket.move(consolePos, camX, camY, camZ, lockedEntityId, zoom));
    }

    public static void updateRenderMatrices(Camera camera, Matrix4f modelView, Matrix4f projection) {
        if (!active) {
            return;
        }
        Vec3 cPos = camera.getPosition();
        renderCamX = cPos.x;
        renderCamY = cPos.y;
        renderCamZ = cPos.z;
        VIEW_PROJ_MATRIX.set(projection).mul(modelView);
        VIEW_PROJ_MATRIX.invert(INV_VIEW_PROJ_MATRIX);
        hasProjectionMatrix = true;

        Vector3f up = pitch < 80.0f ? camera.getLookVector() : camera.getUpVector();
        double upLen = Math.hypot(up.x(), up.z());
        if (upLen > 1.0e-4) {
            screenUpX = (float) (up.x() / upLen);
            screenUpZ = (float) (up.z() / upLen);
        }
        Vector3f left = camera.getLeftVector();
        double rightLen = Math.hypot(-left.x(), -left.z());
        if (rightLen > 1.0e-4) {
            screenRightX = (float) (-left.x() / rightLen);
            screenRightZ = (float) (-left.z() / rightLen);
        }
    }

    public static double getViewAreaX(LocalPlayer player) {
        if (active) {
            return camX;
        }
        if (ClientLaunchCutscene.isActive()) {
            return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().x;
        }
        return player.getX();
    }

    public static double getViewAreaY(LocalPlayer player) {
        if (active) {
            return 64.0;
        }
        if (ClientLaunchCutscene.isActive()) {
            return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().y;
        }
        return player.getY();
    }

    public static double getViewAreaZ(LocalPlayer player) {
        if (active) {
            return camZ;
        }
        if (ClientLaunchCutscene.isActive()) {
            return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().z;
        }
        return player.getZ();
    }

    public static boolean shouldFreezeLocalPlayer(LocalPlayer player) {
        if (player == null || player != Minecraft.getInstance().player) {
            return false;
        }
        if (active || ClientLaunchCutscene.shouldFreezeLocalPlayer(player)) {
            return true;
        }
        return exitGraceTicks > 0 && !player.level().hasChunk(player.chunkPosition().x, player.chunkPosition().z);
    }

    /**
     * Projects a world coordinate into GUI screen coordinates [0..guiW, 0..guiH],
     * returning null if behind the camera or projection matrix isn't ready yet.
     */
    public static ScreenPoint projectWorldToScreen(double wx, double wy, double wz, int guiW, int guiH) {
        if (!hasProjectionMatrix) {
            return null;
        }
        float rx = (float) (wx - renderCamX);
        float ry = (float) (wy - renderCamY);
        float rz = (float) (wz - renderCamZ);
        Vector4f clip = new Vector4f(rx, ry, rz, 1.0f).mul(VIEW_PROJ_MATRIX);
        if (clip.w <= 0.001f) {
            return null;
        }
        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;
        if (ndcX < -1.5f || ndcX > 1.5f || ndcY < -1.5f || ndcY > 1.5f) {
            return null;
        }
        float sx = (ndcX * 0.5f + 0.5f) * guiW;
        float sy = (0.5f - ndcY * 0.5f) * guiH;
        return new ScreenPoint(sx, sy, clip.w);
    }

    /**
     * Raycasts from a 2D mouse coordinate on the live satellite feed into the real client level.
     */
    public static BlockHitResult pickBlockAtScreen(double mouseX, double mouseY, int guiW, int guiH) {
        if (!hasProjectionMatrix || guiW <= 0 || guiH <= 0) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return null;
        }

        float ndcX = (float) ((mouseX / guiW) * 2.0 - 1.0);
        float ndcY = (float) (1.0 - (mouseY / guiH) * 2.0);

        Vector4f nearWorld = new Vector4f(ndcX, ndcY, -1.0f, 1.0f).mul(INV_VIEW_PROJ_MATRIX);
        Vector4f farWorld = new Vector4f(ndcX, ndcY, 1.0f, 1.0f).mul(INV_VIEW_PROJ_MATRIX);
        if (Math.abs(nearWorld.w) < 1.0e-5f || Math.abs(farWorld.w) < 1.0e-5f) {
            return null;
        }
        nearWorld.div(nearWorld.w);
        farWorld.div(farWorld.w);

        Vec3 dir = new Vec3(
                farWorld.x - nearWorld.x,
                farWorld.y - nearWorld.y,
                farWorld.z - nearWorld.z
        ).normalize();
        Vec3 start = new Vec3(renderCamX, renderCamY, renderCamZ);
        Vec3 end = start.add(dir.scale(480.0));
        BlockHitResult hit = mc.level.clip(new ClipContext(
                start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, mc.player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit;
        }
        // Fallback plane intersection at targetY when looking over sky/void
        int fallbackY = 64;
        if (mc.level.getBlockEntity(consolePos) instanceof OrbitalConsoleBlockEntity console) {
            fallbackY = console.getTargetY();
        }
        if (Math.abs(dir.y) > 0.01) {
            double t = (fallbackY - renderCamY) / dir.y;
            if (t > 0.0 && t < 500.0) {
                Vec3 planeHit = start.add(dir.scale(t));
                BlockPos bp = BlockPos.containing(planeHit);
                return new BlockHitResult(planeHit, net.minecraft.core.Direction.UP, bp, false);
            }
        }
        return null;
    }

    public record ScreenPoint(float x, float y, float depth) {
    }
}

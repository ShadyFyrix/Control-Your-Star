package com.lvs.controlyourstar.client.cutscene;

import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.ClientTssAudio;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelPlane;
import com.lvs.controlyourstar.client.render.SupercomputerAnimState;
import com.lvs.controlyourstar.compat.cinematic.CinematicCompat;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import com.lvs.controlyourstar.network.C2SLaunchCutscenePacket;
import com.lvs.controlyourstar.network.C2SOpenConsolePacket;
import com.lvs.controlyourstar.network.C2SRequestLive3DPacket;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CLaunchCutscenePacket;
import com.lvs.controlyourstar.registry.ModRegistry;
import cyou.rimuru.rimulib.client.ClientHooks;
import cyou.rimuru.rimulib.client.api.FilmApi;
import cyou.rimuru.rimulib.client.api.FxApi;
import cyou.rimuru.rimulib.client.cinematic.CameraPose;
import cyou.rimuru.rimulib.client.cinematic.Cutscene;
import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.client.cinematic.Shot;
import cyou.rimuru.rimulib.client.cinematic.Subject;
import cyou.rimuru.rimulib.client.render.ScreenFx;
import cyou.rimuru.rimulib.math.Recolor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.util.List;

/**
 * Client-side 3-phase orbital strike cutscene player powered by Rimulib FilmApi/CutsceneDirector:
 * 1. PRESS: First-person hand slams the 3D crimson mushroom button right on the desk (or tight close-up)
 * 2. STRIKE_LIVE: Forces Rimulib cutscenes active so The Shooting Star plays its authentic orbital cutscene
 * 3. AFTERMATH: Smoothly pulls out from Target POV through the 3D Console's monitor back into player POV
 */
public final class ClientLaunchCutscene {
    public enum Phase {
        IDLE,
        PRESS,
        STRIKE_LIVE,
        AFTERMATH
    }

    private static final int AFTERMATH_PULLBACK_TICKS = 16;
    public static final float PRESS_SHOT1_END_TICK = 12.0f;
    private static final float PRESS_IMPACT_START_TICK = 14.0f;
    private static final float PRESS_IMPACT_END_TICK = 18.0f;

    private static volatile Phase phase = Phase.IDLE;
    private static BlockPos consolePos = BlockPos.ZERO;
    private static int targetX;
    private static int targetY = 64;
    private static int targetZ;
    private static String skillTitle = "Orbital Strike";
    private static int accentColor = 0x38BDF8;
    private static boolean startedFromDesk = false;

    private static int phaseTicks = 0;
    private static int estStrikeTicks = 120;
    private static boolean aftermathQueued = false;
    private static boolean sawTssCutscene = false;
    private static boolean sawExternalDuringPress = false;
    private static boolean isGravitiaLaunch = false;
    private static int tssCutsceneEndedTicks = 0;
    private static boolean lastStreamTarget = false;
    private static int exitGraceTicks = 0;
    private static Cutscene activeOurCutscene = null;
    private static boolean hooksRegistered = false;

    private static boolean hasSavedDirectorSettings = false;
    private static boolean savedDirectorEnabled = true;
    private static boolean savedDirectorAutomatic = true;

    private static long suppressCastPoseUntilMs = 0L;
    private static volatile long suppressExternalCutscenesUntilMs = 0L;
    private static volatile long suppressPostAftermathUntilMs = 0L;
    private static WeakReference<Cutscene> trimmedCutsceneRef = new WeakReference<>(null);
    private static int trimmedMinShotIdx = 0;

    private static boolean hasArmSnapshot = false;
    private static float savedRightX, savedRightY, savedRightZ;
    private static float savedRightPosX, savedRightPosY, savedRightPosZ;
    private static float savedLeftX, savedLeftY, savedLeftZ;
    private static float savedLeftPosX, savedLeftPosY, savedLeftPosZ;
    private static float savedBodyX, savedBodyY, savedBodyZ;

    private ClientLaunchCutscene() {
    }

    public static boolean isPressTimedOut(int currentPhaseTicks) {
        return LaunchCutsceneManager.isClientPressTimedOut(currentPhaseTicks);
    }

    public static boolean isStrikeLiveTimedOut(int currentPhaseTicks, int estimatedTicks) {
        return LaunchCutsceneManager.isClientStrikeLiveTimedOut(currentPhaseTicks, estimatedTicks);
    }

    private static void closeContainerScreenCleanly(Minecraft mc) {
        if (mc == null || mc.gui.screen() == null) {
            return;
        }
        if (mc.gui.screen() instanceof AbstractContainerScreen<?> && mc.player != null) {
            mc.player.closeContainer();
        } else {
            mc.gui.setScreen(null);
        }
    }

    public static void registerHooks() {
        hooksRegistered = true;
    }

    public static void applyFxFrame(FxApi.Frame frame) {
        ScreenFx fx = frame.screen();
        if (phase == Phase.PRESS) {
            float press = getButtonPressProgress(consolePos, frame.partial());
            if (press > 0.05f) {
                fx.shake = Math.max(fx.shake, 0.28f * press);
                fx.zoomBlur = Math.max(fx.zoomBlur, 0.12f * press);
                fx.bloom = Math.max(fx.bloom, 0.16f * press);
                fx.aberration = Math.max(fx.aberration, 0.06f * press);
            }
            if (phaseTicks == 17) {
                Recolor tint = Recolor.of(0xFF38BDF8, accentColor);
                fx.addImpact(0.45f, 1, 0.5f, 0.5f, tint.shader());
            }
        } else if (phase == Phase.AFTERMATH) {
            float t = phaseTicks + frame.partial();
            if (t >= 0.0f && t <= 16.0f) {
                float u = t / 16.0f;
                float bell = Mth.sin(u * Mth.PI);
                float entryFlash = t < 5.0f ? (1.0f - t / 5.0f) : 0.0f;
                fx.zoomBlur = Math.max(fx.zoomBlur, 0.18f * bell);
                fx.bloom = Math.max(fx.bloom, 0.24f * entryFlash);
                fx.aberration = Math.max(fx.aberration, 0.09f * bell);
                fx.vignette = Math.max(fx.vignette, 0.22f * (1.0f - u * 0.4f));
            }
        }
    }

    public static boolean isActive() {
        return phase != Phase.IDLE;
    }

    /**
     * Returns true only while a launch cutscene (our 2-shot PRESS or an active TSS/Addon/fallback
     * camera) is actually driving the viewport, so player movement and first-person hands restore
     * the exact frame TSS's outcam lands back on the player.
     */
    public static boolean isBlockingControl() {
        if (phase == Phase.PRESS) {
            return true;
        }
        if (phase == Phase.STRIKE_LIVE) {
            if (isExternalCutscenePlaying() || (activeOurCutscene != null && !activeOurCutscene.finished())) {
                return true;
            }
            return !sawTssCutscene && phaseTicks < 22;
        }
        return false;
    }

    public static boolean isPressPhaseActive() {
        return phase == Phase.PRESS;
    }

    public static boolean isCameraOverrideActive() {
        return phase == Phase.STRIKE_LIVE || phase == Phase.AFTERMATH || (phase == Phase.PRESS && activeOurCutscene != null);
    }

    public static int getActiveAccentColor() {
        return accentColor;
    }

    public static float getButtonPressProgress(BlockPos pos, float partialTick) {
        if (phase != Phase.PRESS || pos == null || !pos.equals(consolePos)) {
            return 0.0f;
        }
        float t = phaseTicks + partialTick;
        if (t <= PRESS_IMPACT_START_TICK) {
            return 0.0f;
        }
        if (t >= PRESS_IMPACT_END_TICK) {
            return 1.0f;
        }
        return smoothStep((t - PRESS_IMPACT_START_TICK) / (PRESS_IMPACT_END_TICK - PRESS_IMPACT_START_TICK));
    }

    /**
     * Returns -1f during Shot 1 (front of player lowering hand), and [0..1] during Shot 2
     * (left-side close-up of the button as the player's hand descends and presses it).
     */
    public static float getPressShot2ArmProgress(BlockPos pos, float partialTick) {
        if (phase != Phase.PRESS || pos == null || !pos.equals(consolePos)) {
            return -1.0f;
        }
        float t = phaseTicks + partialTick;
        if (t < PRESS_SHOT1_END_TICK) {
            return -1.0f;
        }
        float shot2Len = Math.max(1.0f, LaunchCutsceneManager.PRESS_DURATION_TICKS - PRESS_SHOT1_END_TICK);
        return Mth.clamp((t - PRESS_SHOT1_END_TICK) / shot2Len, 0.0f, 1.0f);
    }

    public static float getPressNormalizedProgress(BlockPos pos, float partialTick) {
        if (phase != Phase.PRESS || pos == null || !pos.equals(consolePos)) {
            return -1.0f;
        }
        return Mth.clamp((phaseTicks + partialTick) / (float) LaunchCutsceneManager.PRESS_DURATION_TICKS, 0.0f, 1.0f);
    }

    public static float getUplinkBeamIntensity(BlockPos pos, float partialTick) {
        if (phase != Phase.PRESS || pos == null || !pos.equals(consolePos)) {
            return 0.0f;
        }
        float t = phaseTicks + partialTick;
        if (t < 16.5f || t > LaunchCutsceneManager.PRESS_DURATION_TICKS + 4.0f) {
            return 0.0f;
        }
        if (t < 21.0f) {
            float u = (t - 16.5f) / 4.5f;
            return u * u;
        }
        return 0.85f + 0.15f * Mth.sin((t - 21.0f) * 0.9f);
    }

    public static boolean shouldFreezeLocalPlayer(LocalPlayer player) {
        if (player == null || player != Minecraft.getInstance().player) {
            return false;
        }
        if (phase == Phase.PRESS) {
            return true;
        }
        if (phase == Phase.STRIKE_LIVE) {
            // Release movement immediately once TSS/Addon's own outcam finishes returning to the player
            return isExternalCutscenePlaying() || (activeOurCutscene != null && !activeOurCutscene.finished());
        }
        return exitGraceTicks > 0 && !player.level().hasChunk(player.chunkPosition().x(), player.chunkPosition().z());
    }

    public static void handleServerPacket(S2CLaunchCutscenePacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        switch (pkt.phase()) {
            case PRESS -> {
                consolePos = pkt.consolePos();
                targetX = pkt.targetX();
                targetY = pkt.targetY();
                targetZ = pkt.targetZ();
                skillTitle = pkt.skillTitle();
                accentColor = pkt.color() != 0 ? pkt.color() : 0x38BDF8;
                startedFromDesk = pkt.fromDesk();
                phase = Phase.PRESS;
                phaseTicks = 0;
                estStrikeTicks = 120;
                aftermathQueued = false;
                sawTssCutscene = false;
                sawExternalDuringPress = false;
                tssCutsceneEndedTicks = 0;
                lastStreamTarget = false;
                exitGraceTicks = 0;
                suppressExternalCutscenesUntilMs = 0L;
                suppressPostAftermathUntilMs = 0L;
                suppressCastPoseUntilMs = System.currentTimeMillis() + 6500L;
                trimmedCutsceneRef = new WeakReference<>(null);
                trimmedMinShotIdx = 0;

                // Ensure Rimulib CutsceneDirector is armed so TSS's cutscene ALWAYS plays on strike
                if (!hasSavedDirectorSettings) {
                    savedDirectorEnabled = CutsceneDirector.enabled();
                    savedDirectorAutomatic = CutsceneDirector.automatic();
                    hasSavedDirectorSettings = true;
                }
                CutsceneDirector.setEnabled(true);
                CutsceneDirector.setAutomatic(true);

                isGravitiaLaunch = skillTitle != null && skillTitle.toLowerCase(java.util.Locale.ROOT).contains("gravitia");
                SupercomputerAnimState.setActiveLaunchIsGravitia(isGravitiaLaunch);

                // Always transition to the 3rd-person Hero Operator + Console Launch Cutscene showing the full player!
                CinematicCompat.dropActiveScene();
                closeContainerScreenCleanly(mc);
                playNonDeskButtonCloseup(mc);
            }
            case STRIKE_LIVE -> {
                if (phase == Phase.IDLE) {
                    consolePos = pkt.consolePos();
                }
                targetX = pkt.targetX();
                targetY = pkt.targetY();
                targetZ = pkt.targetZ();
                skillTitle = pkt.skillTitle();
                accentColor = pkt.color() != 0 ? pkt.color() : 0x38BDF8;
                startedFromDesk = pkt.fromDesk();
                estStrikeTicks = Math.max(40, pkt.estTicks());
                isGravitiaLaunch = isGravitiaLaunch
                        || (skillTitle != null && skillTitle.toLowerCase(java.util.Locale.ROOT).contains("gravitia"));

                // Drop desk scene & only clear our intro cutscene so TSS's cutscene runs uninterrupted
                CinematicCompat.dropActiveScene();
                closeContainerScreenCleanly(mc);
                if (activeOurCutscene != null) {
                    if (!sawExternalDuringPress) {
                        CutsceneDirector.clear();
                    }
                    activeOurCutscene = null;
                }

                phase = Phase.STRIKE_LIVE;
                phaseTicks = 0;
                // Preserve any external TSS cutscene that queued while PRESS was finishing (prevents race on Gravitia)
                sawTssCutscene = sawExternalDuringPress || CutsceneDirector.active() || ClientHooks.staged();
                tssCutsceneEndedTicks = 0;
                lastStreamTarget = !isGravitiaLaunch;
                suppressCastPoseUntilMs = Math.max(
                        suppressCastPoseUntilMs,
                        System.currentTimeMillis() + (isGravitiaLaunch ? 120_000L : Math.max(15_000L, estStrikeTicks * 50L + 4000L))
                );
            }
            case AFTERMATH -> {
                if (phase == Phase.IDLE || phase == Phase.AFTERMATH) {
                    return;
                }
                targetX = pkt.targetX();
                targetY = pkt.targetY();
                targetZ = pkt.targetZ();
                skillTitle = pkt.skillTitle();
                accentColor = pkt.color() != 0 ? pkt.color() : 0x38BDF8;
                startedFromDesk = pkt.fromDesk();
                aftermathQueued = true;
            }
            case END -> {
                if (phase == Phase.IDLE) {
                    return;
                }
                // Let TSS/Addon's own outcam finish cleanly back to the player without hard-cutting into a monitor zoom.
                boolean stillPlayingExternal = phase == Phase.STRIKE_LIVE && isExternalCutscenePlaying();
                if (stillPlayingExternal) {
                    aftermathQueued = true;
                    return;
                }
                endLocalCutscene(false, false);
            }
        }
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (phase == Phase.IDLE) {
            if (exitGraceTicks > 0) {
                exitGraceTicks--;
                if (mc.player != null && mc.level != null
                        && mc.level.hasChunk(mc.player.chunkPosition().x(), mc.player.chunkPosition().z())) {
                    exitGraceTicks = 0;
                }
            }
            return;
        }

        if (mc.level == null || mc.player == null) {
            endLocalCutscene(false, false);
            return;
        }
        if (mc.isPaused()) {
            return;
        }

        phaseTicks++;

        switch (phase) {
            case PRESS -> {
                facePlayerTowardConsole(mc);
                spawnConsolePressParticles(mc);
                if (isPressTimedOut(phaseTicks)) {
                    ControlYourStar.LOGGER.warn("Client launch PRESS phase timed out after {} ticks for console {}; restoring control", phaseTicks, consolePos);
                    BlockPos exitConsole = consolePos;
                    endLocalCutscene(true, false);
                    ModNetwork.sendToServer(C2SLaunchCutscenePacket.exit(exitConsole));
                }
            }
            case STRIKE_LIVE -> tickStrikeLive(mc);
            case AFTERMATH -> {
                if ((activeOurCutscene != null && activeOurCutscene.finished()) || phaseTicks >= AFTERMATH_PULLBACK_TICKS) {
                    boolean returnToDesk = startedFromDesk && mc.player.distanceToSqr(
                            consolePos.getX() + 0.5, consolePos.getY() + 0.5, consolePos.getZ() + 0.5) <= 64.0;
                    BlockPos exitConsole = consolePos;
                    if (returnToDesk) {
                        HubBasisAnchor anchor = computeConsoleAnchor(mc, exitConsole);
                        Vec3 seatedEye = ConsoleHubLayout.seatedEye(anchor.hubBasis);
                        Vec3 seatedLook = ConsoleHubLayout.seatedLookTarget(anchor.hubBasis);
                        OrbitalConsoleScreen.armSeamlessCutsceneReturn(
                                exitConsole, seatedEye, seatedLook, (float) ConsoleHubLayout.SEATED_FOV_DEG);
                    } else {
                        beginSmoothExitFromLiveCamera(mc);
                    }
                    endLocalCutscene(true, returnToDesk);
                    ModNetwork.sendToServer(C2SLaunchCutscenePacket.exit(exitConsole));
                }
            }
            default -> {
            }
        }
    }

    public static void skipOrExit() {
        if (phase == Phase.IDLE) {
            return;
        }
        BlockPos exitConsole = consolePos;
        boolean letRimulibSmoothSkip = phase == Phase.STRIKE_LIVE && CutsceneDirector.active() && activeOurCutscene == null;
        if (letRimulibSmoothSkip) {
            // Use Rimulib's native 14-tick smooth skip outcam back to the player instead of hard-clearing!
            CutsceneDirector.skip();
            endLocalCutscene(false, false);
        } else {
            endLocalCutscene(true, false);
        }
        ModNetwork.sendToServer(C2SLaunchCutscenePacket.exit(exitConsole));
    }

    private static void beginSmoothExitFromLiveCamera(Minecraft mc) {
        if (mc == null || mc.gameRenderer == null || mc.player == null) {
            return;
        }
        var cam = mc.gameRenderer.mainCamera();
        if (cam == null) {
            return;
        }
        Vec3 camPos = cam.position();
        if (camPos.distanceToSqr(mc.player.getEyePosition()) > 36.0 * 36.0) {
            // Far orbital/space shot: don't fly 500 blocks through terrain; start smooth settle near console/player
            if (consolePos != null && !BlockPos.ZERO.equals(consolePos)
                    && mc.player.distanceToSqr(consolePos.getX() + 0.5, consolePos.getY() + 0.5, consolePos.getZ() + 0.5) <= 64.0) {
                HubBasisAnchor anchor = computeConsoleAnchor(mc, consolePos);
                OrbitalConsoleScreen.beginSmoothExitFromPose(
                        ConsoleHubLayout.seatedEye(anchor.hubBasis),
                        ConsoleHubLayout.seatedLookTarget(anchor.hubBasis),
                        (float) ConsoleHubLayout.SEATED_FOV_DEG,
                        0.0f
                );
            }
            return;
        }
        org.joml.Vector3fc lv = cam.forwardVector();
        Vec3 camLook = camPos.add(lv.x() * 2.4, lv.y() * 2.4, lv.z() * 2.4);
        float fov = mc.options != null ? mc.options.fov().get().floatValue() : 66.0f;
        OrbitalConsoleScreen.beginSmoothExitFromPose(camPos, camLook, fov, CutsceneDirector.roll());
    }

    /**
     * Prevents Rimulib's built-in 14-tick trailing FADE_OUT from pulling TSS/Addon cutscenes or our
     * own AFTERMATH monitor pullback half-way back to the player's standing body behind the console.
     * That keeps every single TSS & Addon skill exit 100% unified through AFTERMATH -> seatedEye.
     */
    public static float overrideCutsceneWeight(Cutscene cutscene, float partial, float originalWeight) {
        if (cutscene == null || cutscene.skipped || phase == Phase.IDLE) {
            return originalWeight;
        }
        float t = cutscene.time(partial);
        if (t <= 0.0f) {
            return originalWeight;
        }
        if (phase == Phase.AFTERMATH && cutscene == activeOurCutscene) {
            // Keep AFTERMATH locked at full camera weight right through seatedEye arrival (no fade back to player eye)
            float fadeInWeight = cutscene.fadeIn > 0 ? Cutscene.smooth(t / (float) cutscene.fadeIn) : 1.0f;
            return Math.max(originalWeight, fadeInWeight);
        }
        if (phase == Phase.STRIKE_LIVE && startedFromDesk && cutscene != activeOurCutscene) {
            // Once past fade-in, suppress TSS/Addon trailing FADE_OUT drift toward player eye so
            // the shot holds steady until our unified AFTERMATH monitor pullback takes over cleanly.
            float fadeInEnd = Math.max(4.0f, (float) cutscene.fadeIn);
            if (t >= fadeInEnd && originalWeight < 1.0f && !cutscene.finished()) {
                return 1.0f;
            }
        }
        return originalWeight;
    }

    private static void endLocalCutscene(boolean clearDirector, boolean reopenDesk) {
        boolean wasActive = phase != Phase.IDLE;
        BlockPos targetConsole = consolePos;
        phase = Phase.IDLE;
        phaseTicks = 0;
        aftermathQueued = false;
        sawTssCutscene = false;
        sawExternalDuringPress = false;
        isGravitiaLaunch = false;
        tssCutsceneEndedTicks = 0;
        activeOurCutscene = null;
        trimmedCutsceneRef = new WeakReference<>(null);
        trimmedMinShotIdx = 0;
        hasArmSnapshot = false;
        if (wasActive) {
            suppressCastPoseUntilMs = Math.max(suppressCastPoseUntilMs, System.currentTimeMillis() + 3000L);
            suppressPostAftermathUntilMs = System.currentTimeMillis() + 1200L;
        }

        if (clearDirector) {
            CutsceneDirector.clear();
        }
        if (hasSavedDirectorSettings) {
            CutsceneDirector.setEnabled(savedDirectorEnabled);
            CutsceneDirector.setAutomatic(savedDirectorAutomatic);
            hasSavedDirectorSettings = false;
        }
        if (wasActive) {
            exitGraceTicks = 40;
            if (targetConsole != null && !BlockPos.ZERO.equals(targetConsole)) {
                SupercomputerAnimState.triggerPostLaunchCooldown(targetConsole);
            }
            CinematicCompat.dropActiveScene();
        }
    }

    private static void tickStrikeLive(Minecraft mc) {
        boolean tssPlaying = isExternalCutscenePlaying();
        if (tssPlaying) {
            sawTssCutscene = true;
            tssCutsceneEndedTicks = 0;
        } else if (sawTssCutscene) {
            tssCutsceneEndedTicks++;
        }

        // Only play fallback watch camera for non-Gravitia strikes if TSS didn't start a cutscene within 20 ticks
        if (!isGravitiaLaunch && phaseTicks == 20 && !sawTssCutscene && !tssPlaying) {
            playFallbackTargetObservation();
        }

        if (phaseTicks % 4 == 0) {
            boolean shouldStream;
            Vec3 targetCenter = new Vec3(targetX + 0.5, targetY, targetZ + 0.5);
            if (isGravitiaLaunch) {
                // Gravitia orbits the player's own position — never stream chunks away to distant target coords
                shouldStream = false;
            } else {
                Vec3 camPos = mc.gameRenderer.mainCamera().position();
                Vec3 consoleCenter = Vec3.atCenterOf(consolePos);
                double distConsoleSq = camPos.distanceToSqr(consoleCenter);
                double distTargetSq = camPos.distanceToSqr(targetCenter);
                shouldStream = (distTargetSq < distConsoleSq) || (distConsoleSq > 64.0 * 64.0) || !tssPlaying;
            }
            if (shouldStream != lastStreamTarget || (shouldStream && phaseTicks % 12 == 0)) {
                lastStreamTarget = shouldStream;
                ModNetwork.sendToServer(C2SLaunchCutscenePacket.focus(
                        consolePos, shouldStream, targetCenter.x, targetY + 42.0, targetCenter.z));
            }
        }

        // Wait cleanly for TSS/Addon's own outcam (or our fallback watch cam) to finish returning to the player.
        // Never inject a competing monitor zoom-out or force-reopen the console on top of TSS's outcam!
        boolean fallbackFinished = activeOurCutscene != null && activeOurCutscene.finished();
        boolean externalCalmlyEnded = sawTssCutscene && !tssPlaying && tssCutsceneEndedTicks >= 10;
        int hardLimit = LaunchCutsceneManager.computeStrikeLiveHardLimitTicks(estStrikeTicks, isGravitiaLaunch);
        if (phaseTicks > hardLimit + 40) {
            ControlYourStar.LOGGER.warn("Client launch STRIKE_LIVE exceeded hard limit ({} ticks, gravitia={}) for console {}; exiting cutscene",
                    phaseTicks, isGravitiaLaunch, consolePos);
            BlockPos exitConsole = consolePos;
            endLocalCutscene(false, false);
            ModNetwork.sendToServer(C2SLaunchCutscenePacket.exit(exitConsole));
            return;
        }
        boolean timedOutWithoutTss = !tssPlaying && activeOurCutscene == null
                && LaunchCutsceneManager.isClientStrikeLiveTimedOut(phaseTicks, estStrikeTicks, isGravitiaLaunch);
        if (fallbackFinished || externalCalmlyEnded || (aftermathQueued && !tssPlaying && tssCutsceneEndedTicks >= 6) || timedOutWithoutTss) {
            BlockPos exitConsole = consolePos;
            if (exitConsole != null && !BlockPos.ZERO.equals(exitConsole)) {
                ModNetwork.sendToServer(C2SLaunchCutscenePacket.focus(
                        exitConsole, false, exitConsole.getX() + 0.5, exitConsole.getY() + 1.0, exitConsole.getZ() + 0.5));
                ModNetwork.sendToServer(new C2SRequestLive3DPacket(exitConsole, targetX, targetZ));
            }
            endLocalCutscene(false, false);
            ModNetwork.sendToServer(C2SLaunchCutscenePacket.exit(exitConsole));
        }
    }

    private static boolean isExternalCutscenePlaying() {
        if (ClientHooks.staged() && !OrbitalConsoleScreen.isScreenOpen()) {
            return true;
        }
        return CutsceneDirector.active() && activeOurCutscene == null;
    }

    /**
     * Returns true when a shot camera position is a close-up near the player body
     * (e.g. TSS's opening shot of the player raising the remote).
     */
    public static boolean isPlayerCloseupPose(Vec3 camPos, Vec3 playerFeet) {
        return LaunchCutsceneManager.isPlayerCloseupPose(camPos, playerFeet);
    }

    public static void armSilentLaunchSuppression(long durationMs) {
        long now = System.currentTimeMillis();
        suppressExternalCutscenesUntilMs = Math.max(
                suppressExternalCutscenesUntilMs,
                now + Math.max(0L, durationMs)
        );
        suppressCastPoseUntilMs = Math.max(
                suppressCastPoseUntilMs,
                now + Math.max(12_000L, durationMs)
        );
        if (!ClientRimulibIntegration.isConsoleCutscenesEnabled() && CutsceneDirector.active()) {
            CutsceneDirector.clear();
        }
    }

    public static boolean shouldSuppressExternalCutscene(Cutscene cutscene) {
        if (cutscene == null) {
            return false;
        }
        return LaunchCutsceneManager.shouldSuppressExternalCutscene(
                cutscene == activeOurCutscene,
                ClientRimulibIntegration.isConsoleCutscenesEnabled(),
                OrbitalConsoleScreen.isScreenOpen(),
                System.currentTimeMillis() < suppressExternalCutscenesUntilMs
        );
    }

    /**
     * Called when Rimulib {@link CutsceneDirector#play(Cutscene)} starts an external cutscene.
     * When launched from our Orbital Console, skip initial player-closeup shots so our desk button
     * slam transitions smoothly straight to the orbital sky / impact camera shots.
     */
    public static void onExternalCutscenePlay(Cutscene cutscene) {
        if (cutscene == null || phase == Phase.IDLE || cutscene == activeOurCutscene) {
            return;
        }
        sawTssCutscene = true;
        if (phase == Phase.PRESS) {
            sawExternalDuringPress = true;
        }
        // Never trim Gravitia or Clock-synchronized external cutscenes — their timeline drives world visuals
        if (isGravitiaLaunch || cutscene.clock != null) {
            return;
        }
        if (cutscene.shots == null || cutscene.shots.size() < 2 || cutscene.subject == null) {
            return;
        }
        try {
            Vec3 playerFeet = cutscene.subject.feet(0.0f);
            int minIdx = 0;
            for (int i = 0; i < cutscene.shots.size() - 1; i++) {
                Shot shot = cutscene.shots.get(i);
                var p0 = shot.path().pose(cutscene.subject, 0.0f, 0.25f);
                var p1 = shot.path().pose(cutscene.subject, 0.0f, 0.75f);
                if (isExternalClockDrivenShot(p0.position(), p0.yaw(), p0.pitch(), p1.position(), p1.yaw(), p1.pitch())) {
                    // Addon cutscenes such as ST-16 Metal Star / SA-Series ignore shot parameter u and drive
                    // camera poses from FilmApi.time(); never trim or fast-forward their synchronized timeline.
                    minIdx = 0;
                    break;
                }
                if (isPlayerCloseupPose(p0.position(), playerFeet) || isPlayerCloseupPose(p1.position(), playerFeet)) {
                    minIdx = i + 1;
                } else {
                    break;
                }
            }
            if (minIdx > 0 && minIdx < cutscene.shots.size()) {
                trimmedCutsceneRef = new WeakReference<>(cutscene);
                trimmedMinShotIdx = minIdx;
                cutscene.fadeIn = Math.min(cutscene.fadeIn, 2);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Returns true when evaluating a shot at u=0.25 vs u=0.75 yields the exact same position and orientation,
     * indicating an external-clock / FilmApi.time()-driven addon cutscene whose timeline must not be trimmed.
     */
    public static boolean isExternalClockDrivenShot(
            Vec3 pos0, float yaw0, float pitch0,
            Vec3 pos1, float yaw1, float pitch1
    ) {
        return LaunchCutsceneManager.isExternalClockDrivenShot(pos0, yaw0, pitch0, pos1, yaw1, pitch1);
    }

    public static int getMinShotIndex(Cutscene cutscene) {
        if (cutscene != null && trimmedCutsceneRef.get() == cutscene) {
            return trimmedMinShotIdx;
        }
        return 0;
    }

    public static boolean isLocalPlayerRenderState(net.minecraft.client.renderer.entity.state.HumanoidRenderState state) {
        if (!(state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.player != null && avatar.id == mc.player.getId();
    }

    public static boolean shouldSuppressLocalPlayerCastPose(net.minecraft.client.renderer.entity.state.HumanoidRenderState state) {
        if (!isLocalPlayerRenderState(state)) {
            return false;
        }
        return phase != Phase.IDLE || System.currentTimeMillis() < suppressCastPoseUntilMs;
    }

    public static void snapshotArmPose(PlayerModel model, net.minecraft.client.renderer.entity.state.HumanoidRenderState state) {
        if (shouldSuppressLocalPlayerCastPose(state)) {
            savedRightX = model.rightArm.xRot;
            savedRightY = model.rightArm.yRot;
            savedRightZ = model.rightArm.zRot;
            savedRightPosX = model.rightArm.x;
            savedRightPosY = model.rightArm.y;
            savedRightPosZ = model.rightArm.z;
            savedLeftX = model.leftArm.xRot;
            savedLeftY = model.leftArm.yRot;
            savedLeftZ = model.leftArm.zRot;
            savedLeftPosX = model.leftArm.x;
            savedLeftPosY = model.leftArm.y;
            savedLeftPosZ = model.leftArm.z;
            savedBodyX = model.body.xRot;
            savedBodyY = model.body.yRot;
            savedBodyZ = model.body.zRot;
            hasArmSnapshot = true;
        } else {
            hasArmSnapshot = false;
        }
    }

    public static void restoreArmPoseIfSuppressed(PlayerModel model, net.minecraft.client.renderer.entity.state.HumanoidRenderState state) {
        boolean restored = false;
        if (hasArmSnapshot && shouldSuppressLocalPlayerCastPose(state)) {
            model.rightArm.xRot = savedRightX;
            model.rightArm.yRot = savedRightY;
            model.rightArm.zRot = savedRightZ;
            model.rightArm.x = savedRightPosX;
            model.rightArm.y = savedRightPosY;
            model.rightArm.z = savedRightPosZ;
            model.leftArm.xRot = savedLeftX;
            model.leftArm.yRot = savedLeftY;
            model.leftArm.zRot = savedLeftZ;
            model.leftArm.x = savedLeftPosX;
            model.leftArm.y = savedLeftPosY;
            model.leftArm.z = savedLeftPosZ;
            model.body.xRot = savedBodyX;
            model.body.yRot = savedBodyY;
            model.body.zRot = savedBodyZ;
            hasArmSnapshot = false;
            restored = true;
        }
        // Animate the real LocalPlayer seamlessly across PRESS -> STRIKE_LIVE so the operator
        // actively presses the physical launch deck and then gazes upward watching the orbital strike
        // (never falsely raising a handheld remote, and never freezing motionless like a statue).
        if ((phase == Phase.PRESS || phase == Phase.STRIKE_LIVE) && isLocalPlayerRenderState(state)) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                float t = phaseTicks + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
                if (phase == Phase.PRESS) {
                    float rightX;
                    float rightY;
                    float rightZ;
                    float leftX;
                    float bodyX;
                    float bodyY;
                    float headPitch;
                    if (t < PRESS_SHOT1_END_TICK) {
                        float k = smoothStep(t / PRESS_SHOT1_END_TICK);
                        rightX = Mth.lerp(k, -2.28f, -1.38f);
                        rightY = Mth.lerp(k, -0.08f, -0.24f);
                        rightZ = Mth.lerp(k, 0.26f, 0.08f);
                        leftX = Mth.lerp(k, -0.28f, -0.72f);
                        bodyX = Mth.lerp(k, 0.02f, 0.14f);
                        bodyY = Mth.lerp(k, 0.04f, -0.09f);
                        headPitch = Mth.lerp(k, 0.00f, 0.24f);
                    } else if (t < PRESS_IMPACT_END_TICK) {
                        float k = smoothStep((t - PRESS_SHOT1_END_TICK) / (PRESS_IMPACT_END_TICK - PRESS_SHOT1_END_TICK));
                        rightX = Mth.lerp(k, -1.38f, -0.96f);
                        rightY = Mth.lerp(k, -0.24f, -0.28f);
                        rightZ = Mth.lerp(k, 0.08f, 0.02f);
                        leftX = -0.72f;
                        bodyX = Mth.lerp(k, 0.14f, 0.20f);
                        bodyY = -0.09f;
                        headPitch = Mth.lerp(k, 0.24f, 0.30f);
                    } else {
                        float recoil = Mth.sin(Mth.clamp((t - PRESS_IMPACT_END_TICK) / 8.0f, 0.0f, 1.0f) * Mth.PI) * 0.07f;
                        rightX = -0.96f + recoil;
                        rightY = -0.28f;
                        rightZ = 0.02f;
                        leftX = -0.72f;
                        bodyX = 0.17f - recoil * 0.4f;
                        bodyY = -0.08f;
                        headPitch = 0.28f;
                    }
                    model.rightArm.xRot = rightX;
                    model.rightArm.yRot = rightY;
                    model.rightArm.zRot = rightZ;
                    model.leftArm.xRot = leftX;
                    model.leftArm.yRot = 0.22f;
                    model.leftArm.zRot = -0.06f;
                    model.body.xRot = bodyX;
                    model.body.yRot = bodyY;
                    model.head.xRot = headPitch;
                } else if (isExternalCutscenePlaying() || (activeOurCutscene != null && !activeOurCutscene.finished())) {
                    // Post-press Orbital Command Watch pose: smoothly lifts hand off desk & tilts head
                    // skyward with living breathing sway while watching the orbital strike charge/descend.
                    float rise = smoothStep(Mth.clamp(t / 14.0f, 0.0f, 1.0f));
                    float breath = Mth.sin(t * 0.14f);
                    float slowDrift = Mth.sin(t * 0.06f);
                    float gazeUp = smoothStep(Mth.clamp((t - 2.0f) / 18.0f, 0.0f, 1.0f));
                    model.rightArm.xRot = Mth.lerp(rise, -0.96f, -0.30f) + breath * 0.045f;
                    model.rightArm.yRot = Mth.lerp(rise, -0.28f, -0.10f);
                    model.rightArm.zRot = Mth.lerp(rise, 0.02f, 0.10f) + breath * 0.025f;
                    model.leftArm.xRot = Mth.lerp(rise, -0.72f, -0.16f) - breath * 0.035f;
                    model.leftArm.yRot = Mth.lerp(rise, 0.22f, 0.08f);
                    model.leftArm.zRot = Mth.lerp(rise, -0.06f, -0.09f) - breath * 0.02f;
                    model.body.xRot = Mth.lerp(rise, 0.16f, -0.06f) + breath * 0.015f;
                    model.body.yRot = Mth.lerp(rise, -0.08f, slowDrift * 0.05f);
                    model.head.xRot = Mth.lerp(gazeUp, 0.26f, -0.52f) + slowDrift * 0.045f;
                    model.head.yRot = slowDrift * 0.12f;
                }
            }
        }
    }

    private static float smoothStep(float t) {
        float c = Mth.clamp(t, 0.0f, 1.0f);
        return c * c * (3.0f - 2.0f * c);
    }

    private static void facePlayerTowardConsole(Minecraft mc) {
        if (mc == null || mc.player == null || consolePos == null || BlockPos.ZERO.equals(consolePos)) {
            return;
        }
        HubBasisAnchor anchor = computeConsoleAnchor(mc, consolePos);
        Vec3 p = mc.player.position();
        Vec3 b = anchor.buttonPos;
        double dx = b.x - p.x;
        double dz = b.z - p.z;
        if (dx * dx + dz * dz < 1.0e-4) {
            return;
        }
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        mc.player.setYRot(yaw);
        mc.player.yRotO = yaw;
        mc.player.yBodyRot = yaw;
        mc.player.yBodyRotO = yaw;
        mc.player.yHeadRot = yaw;
        mc.player.yHeadRotO = yaw;
    }

    private static void playNonDeskButtonCloseup(Minecraft mc) {
        HubBasisAnchor anchor = computeConsoleAnchor(mc, consolePos);
        ConsoleBasis basis = anchor.hubBasis;
        Vec3 buttonPos = anchor.buttonPos;
        facePlayerTowardConsole(mc);

        boolean playerNear = mc.player != null && mc.player.distanceToSqr(buttonPos) <= 49.0;
        Vec3 playerFeet = playerNear ? mc.player.position() : basis.worldPoint(0.0, -1.25, 0.0);
        Vec3 horizFromBtn = new Vec3(playerFeet.x - buttonPos.x, 0.0, playerFeet.z - buttonPos.z);
        Vec3 dirFromBtn = horizFromBtn.lengthSqr() > 0.04 ? horizFromBtn.normalize() : basis.forwardVec().scale(-1.0);
        Vec3 sideRight = dirFromBtn.cross(new Vec3(0.0, 1.0, 0.0));
        sideRight = sideRight.lengthSqr() > 1.0e-4 ? sideRight.normalize() : basis.rightVec();

        Subject consoleSubject = new Subject() {
            @Override
            public Vec3 feet(float partialTick) {
                return playerFeet;
            }

            @Override
            public Vec3 target() {
                return buttonPos;
            }

            @Override
            public Vec3 forward() {
                return basis.forwardVec();
            }
        };

        boolean isGrav = SupercomputerAnimState.isActiveLaunchGravitia();
        double btnU = isGrav ? ConsoleHubLayout.GRAV_U : ConsoleHubLayout.LAUNCH_U;
        double btnV = isGrav ? ConsoleHubLayout.GRAV_V : ConsoleHubLayout.LAUNCH_V;

        // Shot 1 (0..12t): Higher, wider front shot in front of the player showing face, torso & right hand gradually lowering down!
        Vec3 dirToConsole = dirFromBtn.scale(-1.0);
        Vec3 playerFace = playerFeet.add(0.0, 1.54, 0.0);
        Vec3 faceCamStart = playerFace.add(dirToConsole.scale(2.05)).add(sideRight.scale(0.24)).add(0.0, 0.36, 0.0);
        Vec3 faceCamEnd = playerFace.add(dirToConsole.scale(1.80)).add(sideRight.scale(0.18)).add(0.0, 0.26, 0.0);
        Vec3 faceTargetStart = playerFace.add(0.0, -0.04, 0.0);
        Vec3 faceTargetEnd = playerFace.add(0.0, -0.14, 0.0);

        Shot frontPlayerLowerHandShot = FilmApi.cut(0, 12, (subj, partialTick, eased) -> {
            double k = Cutscene.easeInOut(eased);
            float fov = Mth.lerp((float) k, 46.0f, 42.0f);
            float roll = (float) Math.sin(k * Math.PI * 0.5) * -1.2f;
            return new CameraPose(faceCamStart.lerp(faceCamEnd, k), faceTargetStart.lerp(faceTargetEnd, k), fov, roll);
        });

        // Shot 2 (12..56t: slam finishes at 26t & holds at full weight 1.0 past 42t until server STRIKE_LIVE cuts to TSS/Addon):
        Vec3 leftSideCamStart = basis.worldPoint(btnU - 0.56, btnV - 0.24, ConsoleHubLayout.DECK_Y + 0.24);
        Vec3 leftSideCamEnd = basis.worldPoint(btnU - 0.44, btnV - 0.16, ConsoleHubLayout.DECK_Y + 0.18);
        Shot leftSideButtonPressShot = FilmApi.cut(12, 56, (subj, partialTick, eased) -> {
            float pressTick = 12.0f + eased * 44.0f;
            double k = Cutscene.easeInOut(Mth.clamp((pressTick - 12.0f) / 14.0f, 0.0f, 1.0f));
            float pressNorm = pressTick <= PRESS_IMPACT_START_TICK ? 0.0f
                    : (pressTick >= PRESS_IMPACT_END_TICK ? 1.0f
                    : smoothStep((pressTick - PRESS_IMPACT_START_TICK) / (PRESS_IMPACT_END_TICK - PRESS_IMPACT_START_TICK)));
            double dip = pressNorm * 0.032;
            Vec3 look = buttonPos.add(0.0, 0.025 - dip, 0.0);
            float fov = Mth.lerp((float) k, 42.0f, 35.0f);
            float roll = Mth.lerp((float) k, -2.2f, 0.0f);
            return new CameraPose(leftSideCamStart.lerp(leftSideCamEnd, k), look, fov, roll);
        });

        CutsceneDirector.clear();
        Cutscene intro = FilmApi.film(consoleSubject, "ORBITAL UPLINK", skillTitle, accentColor,
                        List.of(frontPlayerLowerHandShot, leftSideButtonPressShot))
                .always()
                .priority(-10)
                .hint(ClientRimulibIntegration.filmSkipHintLabel("Skip"));
        activeOurCutscene = intro;
        FilmApi.play(intro);
    }

    private static void playFallbackTargetObservation() {
        Vec3 impact = new Vec3(targetX + 0.5, targetY, targetZ + 0.5);
        Subject targetSubj = fixedTargetSubject(impact);

        Shot watchShot = FilmApi.cut(0, 110, (subj, partialTick, eased) -> {
            double k = eased;
            double ang = -0.65 + k * 1.45;
            double r = Mth.lerp((float) k, 58.0f, 40.0f);
            double h = Mth.lerp((float) k, 44.0f, 27.0f);
            Vec3 pos = impact.add(Math.cos(ang) * r, h, Math.sin(ang) * r);
            float fov = Mth.lerp((float) k, 64.0f, 54.0f);
            float roll = (float) Math.sin(k * Math.PI) * -2.2f;
            return new CameraPose(pos, impact.add(0.0, 2.0, 0.0), fov, roll);
        });

        CutsceneDirector.clear();
        Cutscene watch = FilmApi.film(targetSubj, "STRIKE TELEMETRY", skillTitle, accentColor, List.of(watchShot))
                .always()
                .priority(-10)
                .hint(ClientRimulibIntegration.filmSkipHintLabel("Skip"));
        activeOurCutscene = watch;
        FilmApi.play(watch);
    }

    private static void startAftermathCutscene(Minecraft mc) {
        phase = Phase.AFTERMATH;
        phaseTicks = 0;
        aftermathQueued = false;

        Vec3 crater = new Vec3(targetX + 0.5, targetY, targetZ + 0.5);
        HubBasisAnchor anchor = computeConsoleAnchor(mc, consolePos);
        ConsoleBasis basis = anchor.hubBasis;
        PanelPlane centerPlane = ConsoleHubLayout.centerPanel(basis);
        Vec3 monitorCenter = centerPlane.center();
        Vec3 insideMonitorCam = centerPlane.panelPoint(0.0, 0.0, 0.26);
        Vec3 playerConsoleEye = ConsoleHubLayout.seatedEye(basis);
        Vec3 seatedLook = ConsoleHubLayout.seatedLookTarget(basis);

        ModNetwork.sendToServer(C2SLaunchCutscenePacket.focus(
                consolePos, false, consolePos.getX() + 0.5, consolePos.getY() + 1.0, consolePos.getZ() + 0.5));
        ModNetwork.sendToServer(new C2SRequestLive3DPacket(consolePos, targetX, targetZ));
        CinematicCompat.preferLive3DOnNextOpen(consolePos);
        SupercomputerAnimState.triggerPostLaunchCooldown(consolePos);

        Subject craterSubj = fixedTargetSubject(crater);

        Shot pullBackFromMonitor = FilmApi.cut(0, AFTERMATH_PULLBACK_TICKS, (subj, partialTick, eased) -> {
            float smooth = Cutscene.easeInOut(eased);
            Vec3 pos = insideMonitorCam.lerp(playerConsoleEye, smooth);
            Vec3 look = monitorCenter.lerp(seatedLook, smooth);
            float fov = Mth.lerp(smooth, 42.0f, (float) ConsoleHubLayout.SEATED_FOV_DEG);
            return FilmApi.pose(pos, look, fov);
        });

        CutsceneDirector.clear();
        Cutscene aftermath = FilmApi.film(craterSubj, "IMPACT CONFIRMED", skillTitle, accentColor,
                        List.of(pullBackFromMonitor))
                .always()
                .hardCut()
                .priority(10)
                .hint(ClientRimulibIntegration.filmSkipHintLabel("Console"));
        aftermath.fadeIn = 2;
        activeOurCutscene = aftermath;
        FilmApi.play(aftermath);
    }

    private static Subject fixedTargetSubject(Vec3 target) {
        return new Subject() {
            @Override
            public Vec3 feet(float partialTick) {
                return target;
            }

            @Override
            public Vec3 target() {
                return target;
            }

            @Override
            public Vec3 forward() {
                return new Vec3(0.0, 0.0, 1.0);
            }
        };
    }

    private static void spawnConsolePressParticles(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        if (phaseTicks == 17) {
            boolean isGrav = SupercomputerAnimState.isActiveLaunchGravitia();
            SupercomputerAnimState.triggerLaunchShockwave(consolePos, isGrav);
            ClientTssAudio.playEffectAt(consolePos, TssSounds.launchPress(), 1.0f, isGrav ? 0.88f : 1.0f);
        }
        HubBasisAnchor anchor = computeConsoleAnchor(mc, consolePos);
        if (phaseTicks >= 16 && phaseTicks <= 24) {
            mc.level.addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    anchor.buttonPos.x + (mc.level.getRandom().nextDouble() - 0.5) * 0.14,
                    anchor.buttonPos.y + 0.04,
                    anchor.buttonPos.z + (mc.level.getRandom().nextDouble() - 0.5) * 0.14,
                    0.0, 0.06, 0.0
            );
        }
    }

    private record HubBasisAnchor(ConsoleBasis hubBasis, Vec3 buttonPos) {
    }

    private static HubBasisAnchor computeConsoleAnchor(Minecraft mc, BlockPos pos) {
        Direction facing = Direction.NORTH;
        if (mc.level != null) {
            BlockState st = mc.level.getBlockState(pos);
            if (st.hasProperty(OrbitalConsoleBlock.FACING)) {
                facing = st.getValue(OrbitalConsoleBlock.FACING);
            }
        }
        ConsoleBasis hubBasis = ConsoleHubLayout.computeBasis(pos, facing);
        boolean isGrav = SupercomputerAnimState.isActiveLaunchGravitia();
        Vec3 buttonPos = hubBasis.worldPoint(
                isGrav ? ConsoleHubLayout.GRAV_U : ConsoleHubLayout.LAUNCH_U,
                isGrav ? ConsoleHubLayout.GRAV_V : ConsoleHubLayout.LAUNCH_V,
                ConsoleHubLayout.DECK_Y + 0.04
        );
        return new HubBasisAnchor(hubBasis, buttonPos);
    }
}

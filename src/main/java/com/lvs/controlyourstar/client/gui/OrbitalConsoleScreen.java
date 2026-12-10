package com.lvs.controlyourstar.client.gui;

import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.ClientConsoleState;
import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.ClientTssAudio;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.render.Console3DFeedRenderer;
import com.lvs.controlyourstar.client.render.ConsoleHandRig;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelHit;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelPlane;
import com.lvs.controlyourstar.client.render.LiveTacticalMapRenderer;
import com.lvs.controlyourstar.client.render.SatCamPipRenderer;
import com.lvs.controlyourstar.client.render.SupercomputerAnimState;
import com.lvs.controlyourstar.client.render.WhiteSpaceHubPanels;
import com.lvs.controlyourstar.client.render.WhiteSpaceHubPanels.TargetEntry;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.CenterHitKind;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHit;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHitKind;
import com.lvs.controlyourstar.config.ModConfig;
import com.lvs.controlyourstar.cutscene.OmegaAuthProtocol;
import com.lvs.controlyourstar.data.SavedWaypoint;
import com.lvs.controlyourstar.map.MapMath;
import com.lvs.controlyourstar.menu.OrbitalConsoleMenu;
import com.lvs.controlyourstar.network.C2SAbortStrikesPacket;
import com.lvs.controlyourstar.network.C2SClearCooldownsPacket;
import com.lvs.controlyourstar.network.C2SFireStrikePacket;
import com.lvs.controlyourstar.network.C2SManageWaypointPacket;
import com.lvs.controlyourstar.network.C2SRequestConsoleSyncPacket;
import com.lvs.controlyourstar.network.C2SRequestLive3DPacket;
import com.lvs.controlyourstar.network.C2SRequestMapTilePacket;
import com.lvs.controlyourstar.network.C2SUpdateConsoleStatePacket;
import com.lvs.controlyourstar.network.C2SUpdateLaunchPolicyPacket;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CLive3DPacket;
import com.lvs.controlyourstar.registry.ModRegistry;
import cyou.rimuru.rimulib.api.SkillApi;
import cyou.rimuru.rimulib.client.api.FilmApi;
import cyou.rimuru.rimulib.client.api.MenuApi;
import cyou.rimuru.rimulib.client.api.UiApi;
import cyou.rimuru.rimulib.client.cinematic.CameraPose;
import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.client.magic.ClientSkills;
import cyou.rimuru.rimulib.client.magic.SkillColors;
import cyou.rimuru.rimulib.client.magic.SkillTuning;
import cyou.rimuru.rimulib.client.ui.SaoUi;
import cyou.rimuru.rimulib.skill.Skill;
import cyou.rimuru.rimulib.skill.Tuning;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import com.mojang.blaze3d.platform.InputConstants;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Transparent 3D World-Space Interactive Orbital Command Desk Screen powered natively by Rimulib
 * ({@code ClientHooks.stage} + {@link SaoUi} + {@link UiApi}) — ZERO dependency on Cinematic Interaction.
 * <p>
 * Smoothly frames the real 3D Orbital Console in-world with TSS-style damped cursor parallax,
 * raycasts mouse coordinates directly onto the 3 curved 2x-Retina holographic wings and 3D physical
 * lower deck hardware, defaults to 60 FPS {@code 2D MAP} heightmap cache, and provides seamless
 * {@code 3D LIVE} and fullscreen {@code SAT CAM} switching.
 */
public class OrbitalConsoleScreen extends AbstractContainerScreen<OrbitalConsoleMenu> {
    private static final int DRAWER_W = 176;
    private static final int DRAWER_H = 126;

    private enum HoverZone {
        NONE,
        VIEWPORT,
        SKILL_KEY, LEFT_WING_BG,
        PAD_X, PAD_Y, PAD_Z, PAD_RECON_CENTER, PAD_LIVE_3D_REFRESH, PAD_ZOOM_OUT, PAD_ZOOM_IN, PAD_SAT_CAM,
        PAD_SAVE_WP,
        TARGET_SELECT, TARGET_DELETE, RIGHT_WING_BG,
        RESET_TUNING, RANGE_MINUS, RANGE_PLUS, RANGE_VALUE_INPUT,
        TOGGLE_BREAK_BLOCKS, TOGGLE_ERASE_ALL, TOGGLE_FILMS_ALL, TOGGLE_CUTSCENE,
        TOGGLE_PHOTOSENSITIVE, TOGGLE_LOCK_ACTIVE, TOGGLE_COOLDOWN, TOGGLE_CD_SCOPE,
        COLOR_SWATCH, COLOR_HEX_INPUT,
        SLIDER_POWER, SLIDER_DAMAGE, SLIDER_SPEED, SLIDER_WIDTH,
        PLASMA_CORE, REMOTE_DOCK, GRAVITIA_BTN, SAFETY_COVER, KEYPAD_BTN, LAUNCH_BTN, ABORT_BTN, JOG_WHEEL,
        REAR_MODE_BTN, REAR_BREAK_BTN, REAR_ERASE_BTN, REAR_FILMS_BTN, REAR_CINEMA_BTN, REAR_SATCAM_BTN
    }

    private enum ModalMode {
        NONE, EDIT_X, EDIT_Y, EDIT_Z, SAVE_WP, EDIT_POWER, EDIT_COLOR_HEX, EDIT_COOLDOWN
    }

    public enum PovPreset {
        TACTICAL("POV: HUB"),
        TABLE("POV: TABLE"),
        SCREEN("POV: SCR");

        final String label;

        PovPreset(String label) {
            this.label = label;
        }

        PovPreset next() {
            PovPreset[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    // Active screen & captured per-frame 3D camera matrices (from RenderLevelStageEvent.AFTER_WEATHER)
    private static WeakReference<OrbitalConsoleScreen> activeScreenRef = new WeakReference<>(null);
    private static final Matrix4f VIEW_PROJ_MATRIX = new Matrix4f();
    private static final Matrix4f INV_VIEW_PROJ_MATRIX = new Matrix4f();
    private static Vec3 renderCamPos = Vec3.ZERO;
    private static volatile boolean hasProjectionMatrix = false;

    // Native Rimulib camera stage intro (walk-up + settle), outro exit glide, cursor-steered POV & launch kick
    private static final float INTRO_GLIDE_MS = 640.0f;
    private static final float EXIT_GLIDE_MS = 520.0f;
    private static final long SEAMLESS_RETURN_TIMEOUT_MS = 1400L;
    private static Vec3 stageStartEye = null;
    private static Vec3 stageStartLook = null;
    private static Vec3 introControlEye = null;
    private static float stageStartFov = 70.0f;
    private static float currentIntroDurationMs = INTRO_GLIDE_MS;
    private static boolean introWalkUpActive = false;
    private static boolean introSeamlessActive = false;
    private static int introLastStepIndex = -1;
    private static long stageOpenMs = 0L;
    private static Vec3 lastStagedEye = null;
    private static Vec3 lastStagedLook = null;
    private static float lastStagedFov = 56.0f;
    private static float lastStagedRoll = 0.0f;
    private static Vec3 exitStartEye = null;
    private static Vec3 exitStartLook = null;
    private static Vec3 exitBasisForward = null;
    private static float exitStartFov = 56.0f;
    private static float exitStartRoll = 0.0f;
    private static long exitStartMs = 0L;
    private static BlockPos seamlessReturnPos = null;
    private static Vec3 seamlessReturnEye = null;
    private static Vec3 seamlessReturnLook = null;
    private static float seamlessReturnFov = (float) ConsoleHubLayout.SEATED_FOV_DEG;
    private static long seamlessReturnUntilMs = 0L;
    private static long lastParallaxNs = 0L;
    private static float parallaxX = 0.0f;
    private static float parallaxY = 0.0f;
    private static float presetBlend = 0.0f;
    private static PovPreset povPreset = PovPreset.TACTICAL;
    private static PovPreset prevPovPreset = PovPreset.TACTICAL;
    private static long povSwitchAtMs = 0L;
    private boolean stageInitialized = false;
    private boolean suppressExitGlideOnClose = false;

    private BlockPos consolePos = BlockPos.ZERO;
    private Direction consoleFacing = Direction.NORTH;
    private ConsoleBasis basis;

    // 3D raycast hover state
    private HoverZone hoverZone = HoverZone.NONE;
    private int hoverSkillSlot = -1;
    private int hoverTargetRow = -1;
    private double hoverLx;
    private double hoverLy;
    private boolean deskCursorValid = false;
    private double deskCursorU = 0.0;
    private double deskCursorV = -0.35;
    private double holoCursorU = 0.0;
    private boolean hoverViewportValid = false;
    private int hoverWorldX;
    private int hoverWorldY;
    private int hoverWorldZ;
    private boolean hoverIsReal = false;
    private double hoverNormU = 0.5;
    private double hoverNormV = 0.5;
    private double lastMouseX;
    private double lastMouseY;

    // Console state synced with BlockEntity
    private boolean initializedFromBe = false;
    private int targetX;
    private int targetY = 64;
    private int targetZ;
    private boolean autoSurfaceY = true;
    private int selectedSkillIndex = 0;
    private float power = 200.0f;
    private float damage = 100.0f;
    private float speed = 1.0f;
    private float beamWidth = 1.0f;
    private int color = 0xFF38BDF8;
    private boolean filmsForAll = false;
    private boolean armed = false;
    private boolean breakBlocks = true;
    private boolean eraseAll = false;

    // Viewport state (defaults to 60 FPS 2D MAP heightmap cache)
    private boolean live3DMode = false;
    private double viewCenterX;
    private double viewCenterZ;
    private boolean panningViewport = false;
    private double panStartLx;
    private double panStartLy;
    private double panStartCenterX;
    private double panStartCenterZ;
    private long lastPanRequestMs = 0L;
    private int lastMapReqX = Integer.MIN_VALUE;
    private int lastMapReqZ = Integer.MIN_VALUE;
    private int lastMapReqScale = -1;
    private long lastMapReqMs = 0L;

    private int activeSlider = -1;
    private long lastSliderPushMs = 0L;
    private int targetScrollOffset = 0;
    private int skillScrollOffset = 0;
    private int hoverSwatchIdx = -1;

    // Living 3D desk animations & TSS micro-interactions
    private final float[] cardHoverSprings = new float[6];
    private double armAnim = 0.0;
    private double prevArmAnim = 0.0;
    private double launchPressAnim = 0.0;
    private double prevLaunchPressAnim = 0.0;
    private long kickAtMs = 0L;
    private long flashAtMs = 0L;
    private final OmegaAuthProtocol omegaAuth = new OmegaAuthProtocol();

    private int tickCounter = 0;
    private int lastSyncVersion = -1;
    private long ignoreSyncUntilMs = 0L;
    private boolean targetLocked = false;
    private String lockedLabel = "";
    private long lockFlashUntilMs = 0L;

    // Compact dark-glass drawer & floating inline TSS input modal
    private boolean inventoryDrawerOpen = false;
    private ModalMode modalMode = ModalMode.NONE;
    private String modalBuffer = "";

    public OrbitalConsoleScreen(OrbitalConsoleMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    public static boolean isScreenOpen() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.gui.screen() instanceof OrbitalConsoleScreen;
    }

    public static OrbitalConsoleScreen getActiveFor(BlockPos pos) {
        if (pos == null) {
            return null;
        }
        OrbitalConsoleScreen screen = activeScreenRef.get();
        if (screen == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui.screen() != screen) {
            return null;
        }
        return pos.equals(screen.consolePos) ? screen : null;
    }

    public static void updateRenderMatrices(Camera camera, Matrix4f modelView, Matrix4f projection) {
        if (!isScreenOpen() || camera == null || modelView == null || projection == null) {
            return;
        }
        renderCamPos = camera.position();
        VIEW_PROJ_MATRIX.set(projection).mul(modelView);
        VIEW_PROJ_MATRIX.invert(INV_VIEW_PROJ_MATRIX);
        hasProjectionMatrix = true;
    }

    public static boolean isExitGlideActive() {
        return exitStartEye != null && (System.currentTimeMillis() - exitStartMs) < (long) EXIT_GLIDE_MS;
    }

    public static void cancelExitGlide() {
        exitStartEye = null;
        exitStartLook = null;
        exitBasisForward = null;
        exitStartMs = 0L;
    }

    public static boolean isSeamlessReturnPending() {
        return seamlessReturnEye != null && System.currentTimeMillis() < seamlessReturnUntilMs;
    }

    public static void cancelSeamlessReturn() {
        seamlessReturnPos = null;
        seamlessReturnEye = null;
        seamlessReturnLook = null;
        seamlessReturnUntilMs = 0L;
    }

    /**
     * Holds the Rimulib camera stage seamlessly at the seated console pose across the brief server
     * round-trip between a finished launch cutscene and {@link OrbitalConsoleScreen#init()}, preventing
     * any 1-frame snap back to the player's standing body or redundant walk-up replay.
     */
    public static void armSeamlessCutsceneReturn(BlockPos pos, Vec3 eye, Vec3 look, float fov) {
        if (pos == null || eye == null || look == null) {
            return;
        }
        cancelExitGlide();
        seamlessReturnPos = pos.immutable();
        seamlessReturnEye = eye;
        seamlessReturnLook = look;
        seamlessReturnFov = fov;
        seamlessReturnUntilMs = System.currentTimeMillis() + SEAMLESS_RETURN_TIMEOUT_MS;
        lastStagedEye = eye;
        lastStagedLook = look;
        lastStagedFov = fov;
        lastStagedRoll = 0.0f;
    }

    /**
     * Starts the unified smooth {@code EXIT_GLIDE} from an arbitrary cutscene camera pose back into
     * the player's first-person eye when a launch cutscene is manually skipped or launched away from desk.
     */
    public static void beginSmoothExitFromPose(Vec3 eye, Vec3 look, float fov, float roll) {
        if (eye == null || look == null) {
            return;
        }
        cancelSeamlessReturn();
        exitStartEye = eye;
        exitStartLook = look;
        exitStartFov = fov;
        exitStartRoll = roll;
        exitStartMs = System.currentTimeMillis();
        lastStagedEye = eye;
        lastStagedLook = look;
        lastStagedFov = fov;
        lastStagedRoll = roll;
    }

    public static boolean isWalkUpApproaching() {
        if (!introWalkUpActive || currentIntroDurationMs <= 1.0f) {
            return false;
        }
        float raw = (System.currentTimeMillis() - stageOpenMs) / currentIntroDurationMs;
        return raw < 0.62f;
    }

    /**
     * Scales console entry duration smoothly with walking distance from the operator's starting eye
     * to the seated console pose so distant opens show a natural walk-up approach.
     */
    public static float computeEnterDurationMs(double approachDist, boolean seamlessReturn) {
        if (seamlessReturn) {
            return 280.0f;
        }
        if (approachDist <= 0.55) {
            return INTRO_GLIDE_MS;
        }
        return (float) Math.min(1350.0, INTRO_GLIDE_MS + (approachDist - 0.55) * 190.0);
    }

    /**
     * Computes a quadratic Bezier control point for the player's walk-up approach to the console mat,
     * smoothly arcing around the side wings if the player interacts from the flank or rear so the
     * camera never clips through the armored desk geometry.
     */
    public static Vec3 computeWalkApproachControlPoint(ConsoleBasis b, Vec3 startEye, Vec3 targetEye) {
        Vec3 rel = startEye.subtract(b.origin());
        double startU = rel.dot(b.rightVec());
        double startV = rel.dot(b.forwardVec());
        double eyeY = Math.max(startEye.y, targetEye.y) + 0.05;
        if (startV > -1.05) {
            double sideSign = startU >= 0.0 ? 1.0 : -1.0;
            return b.worldPoint(sideSign * 1.42, -1.78, eyeY - b.origin().y);
        }
        Vec3 matApproach = ConsoleHubLayout.seatedEye(b).add(b.forwardVec().scale(-0.45));
        return startEye.lerp(matApproach, 0.52).add(0.0, 0.04, 0.0);
    }

    public static Vec3 getLiveCamEye() {
        return lastStagedEye;
    }

    public static Vec3 getLiveCamLook() {
        return lastStagedLook;
    }

    public static float getLiveCamFov() {
        return lastStagedFov;
    }

    public static float getLiveCamAspect() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getWindow() != null && mc.getWindow().getHeight() > 0) {
            return (float) mc.getWindow().getWidth() / (float) mc.getWindow().getHeight();
        }
        return 16.0f / 9.0f;
    }

    private static float smootherStep01(float x) {
        float t = Mth.clamp(x, 0.0f, 1.0f);
        return t * t * t * (t * (t * 6.0f - 15.0f) + 10.0f);
    }

    public static float easeOutCubic01(float x) {
        float inv = 1.0f - Mth.clamp(x, 0.0f, 1.0f);
        return 1.0f - inv * inv * inv;
    }

    /**
     * Weighted station-entry curve: responsive initial step-in with a soft, damped settle into the
     * seated posture so the camera feels physically grounded rather than gliding linearly.
     */
    public static float computeEnterPosEase(float rawT) {
        float t = Mth.clamp(rawT, 0.0f, 1.0f);
        return 0.40f * smootherStep01(t) + 0.60f * easeOutCubic01(t);
    }

    /**
     * Subtle vertical posture settle dip during the final 34% of station arrival as both hands
     * rise onto the physical console deck.
     */
    public static double computeEnterSettleDip(float rawT) {
        if (rawT <= 0.66f || rawT >= 1.0f) {
            return 0.0;
        }
        float u = (rawT - 0.66f) / 0.34f;
        return -Math.sin(u * Math.PI) * 0.036;
    }

    /**
     * Tactile close-range lean-in surge along console forward axis when opening the station from
     * straight in front (where startEye ~= seatedEye), creating a distinct physical step-in arc.
     */
    public static double computeCloseEnterLeanBack(float ease) {
        float t = Mth.clamp(ease, 0.0f, 1.0f);
        return -Math.sin(t * Math.PI) * 0.34 * (1.0 - t * 0.35);
    }

    /**
     * Tactile close-range gaze nod onto the physical launch controls before lifting up onto the
     * 3-wing holographic displays.
     */
    public static double computeCloseEnterGazeNodY(float rawT) {
        float t = Mth.clamp(rawT * 1.18f, 0.0f, 1.0f);
        return -Math.sin(t * Math.PI) * 0.30;
    }

    /**
     * Native Rimulib camera stage callback registered on {@code ClientHooks.stage}.
     * Delivers Cinematic Interactions-style enter & exit glides, cursor head-tracking with subtle roll,
     * launch recoil kick, and 3 switchable cockpit POV presets.
     */
    public static CameraPose computeCameraStagePose(float partialTick) {
        if (ClientSatelliteCamera.isActive()
                || ClientLaunchCutscene.isActive()
                || CutsceneDirector.active()) {
            cancelExitGlide();
            ConsoleHandRig.cancel();
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.player == null) {
            cancelExitGlide();
            return null;
        }
        OrbitalConsoleScreen screen = activeScreenRef.get();
        if (screen == null || mc.gui.screen() != screen) {
            if (isSeamlessReturnPending() && mc.gui.screen() == null) {
                lastStagedEye = seamlessReturnEye;
                lastStagedLook = seamlessReturnLook;
                lastStagedFov = seamlessReturnFov;
                lastStagedRoll = 0.0f;
                return new CameraPose(seamlessReturnEye, seamlessReturnLook, seamlessReturnFov, 0.0f);
            }
            if (exitStartEye != null && exitStartLook != null && mc.gui.screen() == null) {
                float rawT = (System.currentTimeMillis() - exitStartMs) / EXIT_GLIDE_MS;
                if (rawT >= 1.0f) {
                    cancelExitGlide();
                    return null;
                }
                // Crisp step-back release on position while gaze trails slightly off the console
                float posEase = easeOutCubic01(rawT);
                float lookEase = smootherStep01(rawT);
                Vec3 endEye = mc.player.getEyePosition(partialTick);
                Vec3 endLook = endEye.add(mc.player.getViewVector(partialTick).scale(2.4));
                float endFov = mc.options.fov().get().floatValue();
                double arcLift = Math.sin(posEase * Math.PI) * 0.105;
                Vec3 pushBack = exitBasisForward != null
                        ? exitBasisForward.scale(-Math.sin(posEase * Math.PI) * 0.26)
                        : Vec3.ZERO;
                double exitGazeDip = -Math.sin(lookEase * Math.PI) * 0.16;
                Vec3 curEye = exitStartEye.lerp(endEye, posEase).add(pushBack).add(0.0, arcLift, 0.0);
                Vec3 curLook = exitStartLook.lerp(endLook, lookEase).add(0.0, exitGazeDip, 0.0);
                float fovExhale = (float) (Math.sin(posEase * Math.PI) * 4.2);
                float curFov = Mth.lerp(posEase, exitStartFov, endFov) + fovExhale;
                float exitRollWave = (float) (Math.sin(posEase * Math.PI) * 2.1);
                float curRoll = Mth.lerp(posEase, exitStartRoll, 0.0f) + exitRollWave;
                lastStagedEye = curEye;
                lastStagedLook = curLook;
                lastStagedFov = curFov;
                lastStagedRoll = curRoll;
                return new CameraPose(curEye, curLook, curFov, curRoll);
            }
            if (mc.gui.screen() != null) {
                cancelExitGlide();
                cancelSeamlessReturn();
            }
            return null;
        }
        BlockPos pos = screen.consolePos;
        if (pos == null || BlockPos.ZERO.equals(pos)
                || mc.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > OrbitalConsoleBlock.MAX_INTERACT_DIST_SQ) {
            return null;
        }

        screen.refreshBasis(mc);
        ConsoleBasis b = screen.basis;
        if (b == null) {
            return null;
        }

        if (stageStartEye == null || stageStartLook == null) {
            Vec3 settledHubEye = ConsoleHubLayout.seatedEye(b).add(presetEyeOffset(b, povPreset));
            if (isSeamlessReturnPending() && seamlessReturnPos != null && seamlessReturnPos.equals(pos)) {
                stageStartEye = seamlessReturnEye;
                stageStartLook = seamlessReturnLook;
                stageStartFov = seamlessReturnFov;
                introWalkUpActive = false;
                introSeamlessActive = true;
                currentIntroDurationMs = computeEnterDurationMs(0.0, true);
                introControlEye = null;
                introLastStepIndex = -1;
                stageOpenMs = System.currentTimeMillis();
                cancelSeamlessReturn();
                ConsoleHandRig.beginEnter(pos, false);
            } else {
                stageStartEye = mc.player.getEyePosition(partialTick);
                stageStartLook = stageStartEye.add(mc.player.getViewVector(partialTick).scale(2.4));
                stageStartFov = mc.options.fov().get().floatValue();
                double approachDist = stageStartEye.distanceTo(settledHubEye);
                introWalkUpActive = approachDist > 0.55;
                introSeamlessActive = false;
                currentIntroDurationMs = computeEnterDurationMs(approachDist, false);
                introControlEye = introWalkUpActive ? computeWalkApproachControlPoint(b, stageStartEye, settledHubEye) : null;
                introLastStepIndex = -1;
                stageOpenMs = System.currentTimeMillis();
                ConsoleHandRig.beginEnter(pos, introWalkUpActive);
            }
        }

        long nowNs = System.nanoTime();
        double dt = lastParallaxNs == 0L ? 0.016 : Math.min(0.05, Math.max(0.001, (nowNs - lastParallaxNs) / 1.0e9));
        lastParallaxNs = nowNs;
        float alpha = (float) (1.0 - Math.exp(-dt * 5.2));

        boolean freezeMotion = screen.panningViewport || screen.activeSlider >= 0
                || screen.modalMode != ModalMode.NONE || screen.inventoryDrawerOpen;
        if (!freezeMotion) {
            float rawX = screen.width > 0 ? Mth.clamp((float) ((screen.lastMouseX / screen.width - 0.5) * 2.0), -1.0f, 1.0f) : 0.0f;
            float rawY = screen.height > 0 ? Mth.clamp((float) ((screen.lastMouseY / screen.height - 0.5) * 2.0), -1.0f, 1.0f) : 0.0f;
            float targetPx = Math.signum(rawX) * (float) Math.pow(Math.abs(rawX), 1.35);
            float targetPy = Math.signum(rawY) * (float) Math.pow(Math.abs(rawY), 1.35);
            parallaxX += (targetPx - parallaxX) * alpha;
            parallaxY += (targetPy - parallaxY) * alpha;
        }

        long nowMs = System.currentTimeMillis();
        float introRaw = Mth.clamp((nowMs - stageOpenMs) / Math.max(1.0f, currentIntroDurationMs), 0.0f, 1.0f);
        float introEase = computeEnterPosEase(introRaw);
        float introLookEase = easeOutCubic01(Mth.clamp(introRaw * 1.28f, 0.0f, 1.0f));
        ConsoleHandRig.syncEnterProgress(pos, introRaw, introWalkUpActive);
        boolean closeChoreo = !introWalkUpActive && !introSeamlessActive && introRaw < 1.0f;
        double introArcLift = closeChoreo
                ? (Math.sin(introEase * Math.PI) * 0.145 * (1.0 - introEase * 0.30))
                : 0.0;
        double introLeanBack = closeChoreo ? computeCloseEnterLeanBack(introEase) : 0.0;
        double introGazeNodY = closeChoreo ? computeCloseEnterGazeNodY(introRaw) : 0.0;
        double introSettleDip = introSeamlessActive ? 0.0 : computeEnterSettleDip(introRaw);

        // Smooth quintic blend between POV presets (zero hover/armed zoom)
        float rawBlend = Mth.clamp((nowMs - povSwitchAtMs) / 380.0f, 0.0f, 1.0f);
        presetBlend = smootherStep01(rawBlend);
        Vec3 fromEye = presetEyeOffset(b, prevPovPreset);
        Vec3 toEye = presetEyeOffset(b, povPreset);
        Vec3 presetEye = fromEye.lerp(toEye, presetBlend);

        Vec3 fromLook = presetLookOffset(b, prevPovPreset);
        Vec3 toLook = presetLookOffset(b, povPreset);
        Vec3 presetLook = fromLook.lerp(toLook, presetBlend);

        float presetFov = Mth.lerp(presetBlend, presetFov(prevPovPreset), presetFov(povPreset));

        // Launch recoil kick only (no hover/click zoom)
        double kick = 0.0;
        long kickDt = nowMs - screen.kickAtMs;
        if (kickDt >= 0L && kickDt <= 350L) {
            kick = Math.sin((kickDt / 350.0) * Math.PI) * 0.050;
        }

        // Keep current camera pose completely locked while dragging a slider/panning/modal
        // (do NOT drop headScale to 0.25, which previously yanked the camera back toward center and cut off the side wings!)
        float tableWeight = Mth.lerp(presetBlend,
                prevPovPreset == PovPreset.TABLE ? 1.0f : 0.0f,
                povPreset == PovPreset.TABLE ? 1.0f : 0.0f);
        float screenWeight = Mth.lerp(presetBlend,
                prevPovPreset == PovPreset.SCREEN ? 1.0f : 0.0f,
                povPreset == PovPreset.SCREEN ? 1.0f : 0.0f);
        double nonTableEyeX = Mth.lerp(screenWeight, 0.22, 0.24);
        double nonTableLookX = Mth.lerp(screenWeight, 0.88, 0.96);
        double nonTableBack = Mth.lerp(screenWeight, 0.10, 0.14);

        double eyePanX = Mth.lerp(tableWeight, nonTableEyeX, 0.42);
        double eyePanY = Mth.lerp(tableWeight, 0.05, 0.035);
        double lookPanX = Mth.lerp(tableWeight, nonTableLookX, 1.05);
        double lookPanY = Mth.lerp(tableWeight, 0.24, 0.19);
        double wingCurveBack = -Math.abs(parallaxX) * Mth.lerp(tableWeight, nonTableBack, 0.20);

        screen.pushHandRigHoverContext(screenWeight);
        double breathSec = nowMs * 0.001;
        double camBreathY = Math.sin(breathSec * 1.65) * 0.0045 * introEase;
        double camBreathV = Math.cos(breathSec * 1.15) * 0.0025 * introEase;
        double reachLeanU = ConsoleHandRig.getCameraReachLeanU() * introEase;
        double reachLeanV = ConsoleHandRig.getCameraReachLeanV() * introEase;

        Vec3 baseEye = ConsoleHubLayout.seatedEye(b).add(presetEye);
        Vec3 baseLook = ConsoleHubLayout.seatedLookTarget(b).add(presetLook);
        Vec3 targetEye = baseEye
                .add(b.rightVec().scale(parallaxX * eyePanX + reachLeanU))
                .add(b.forwardVec().scale(wingCurveBack + camBreathV + reachLeanV))
                .add(0.0, -parallaxY * eyePanY + camBreathY - kick, 0.0);
        Vec3 targetLook = baseLook
                .add(b.rightVec().scale(parallaxX * lookPanX + reachLeanU * 0.5))
                .add(b.forwardVec().scale(wingCurveBack * 1.45))
                .add(0.0, -parallaxY * lookPanY + camBreathY * 0.6 + kick * 0.65, 0.0);

        Vec3 curEye;
        Vec3 curLook;
        float walkRoll = 0.0f;
        if (introWalkUpActive && introRaw < 1.0f && introControlEye != null) {
            double oneMinus = 1.0 - introEase;
            curEye = stageStartEye.scale(oneMinus * oneMinus)
                    .add(introControlEye.scale(2.0 * oneMinus * introEase))
                    .add(targetEye.scale(introEase * introEase));
            double walkT = Mth.clamp(introRaw / 0.80, 0.0, 1.0);
            int steps = Mth.clamp((int) Math.round(stageStartEye.distanceTo(targetEye) / 0.72), 2, 6);
            double walkEnv = Math.sin(walkT * Math.PI);
            double stepPhase = walkT * steps * Math.PI;
            double bobY = Math.abs(Math.sin(stepPhase)) * 0.052 * walkEnv;
            double strideSway = Math.sin(stepPhase) * 0.024 * walkEnv;
            Vec3 moveDir = targetEye.subtract(stageStartEye);
            Vec3 horizDir = new Vec3(moveDir.x, 0.0, moveDir.z);
            Vec3 walkRight = horizDir.lengthSqr() > 1.0e-4
                    ? horizDir.normalize().cross(new Vec3(0.0, 1.0, 0.0)).normalize()
                    : b.rightVec();
            curEye = curEye.add(walkRight.scale(strideSway)).add(0.0, bobY, 0.0);
            walkRoll = (float) (Math.sin(stepPhase) * 1.10 * walkEnv);
            int stepIdx = (int) Math.floor(walkT * steps);
            if (stepIdx > introLastStepIndex && stepIdx < steps && mc.level != null) {
                introLastStepIndex = stepIdx;
                BlockPos belowPos = BlockPos.containing(curEye.x, mc.player.getY() - 0.2, curEye.z);
                SoundEvent stepSound = mc.level.getBlockState(belowPos).getSoundType().getStepSound();
                ClientTssAudio.playFootstep(curEye.add(0.0, -1.4, 0.0), stepSound, 0.32f, 0.96f + (stepIdx % 2) * 0.08f);
            }
            float lookEase = easeOutCubic01(Mth.clamp(introRaw * 1.28f, 0.0f, 1.0f));
            curLook = stageStartLook.lerp(targetLook, lookEase).add(0.0, bobY * 0.45 + introSettleDip * 0.4, 0.0);
        } else {
            if (introRaw >= 1.0f) {
                introWalkUpActive = false;
                introSeamlessActive = false;
            }
            curEye = stageStartEye.lerp(targetEye, introEase)
                    .add(b.forwardVec().scale(introLeanBack))
                    .add(0.0, introArcLift + introSettleDip, 0.0);
            curLook = stageStartLook.lerp(targetLook, introLookEase)
                    .add(0.0, introGazeNodY + introSettleDip * 0.4, 0.0);
        }
        float enterFovBreath = introSeamlessActive ? 0.0f
                : (float) (Math.sin(introEase * Math.PI) * (introWalkUpActive ? 2.6 : 6.5));
        float curFov = Mth.lerp(introEase, stageStartFov, presetFov) + enterFovBreath;
        float introRoll = introSeamlessActive ? 0.0f
                : (introWalkUpActive ? walkRoll
                        : (float) (Math.sin(introEase * Math.PI) * -2.6 + Math.sin(introEase * Math.PI * 2.0) * 0.65));
        float curRoll = parallaxX * -0.85f * introEase + introRoll;
        lastStagedEye = curEye;
        lastStagedLook = curLook;
        lastStagedFov = curFov;
        lastStagedRoll = curRoll;
        return new CameraPose(curEye, curLook, curFov, curRoll);
    }

    private static Vec3 presetEyeOffset(ConsoleBasis b, PovPreset p) {
        return switch (p) {
            case TABLE -> b.forwardVec().scale(1.16).add(0.0, 0.34, 0.0);
            case SCREEN -> b.forwardVec().scale(0.28).add(0.0, 0.14, 0.0);
            default -> b.forwardVec().scale(0.10).add(0.0, 0.25, 0.0);
        };
    }

    private static Vec3 presetLookOffset(ConsoleBasis b, PovPreset p) {
        return switch (p) {
            case TABLE -> b.forwardVec().scale(-0.14).add(0.0, -0.35, 0.0);
            case SCREEN -> new Vec3(0.0, 0.44, 0.0);
            default -> new Vec3(0.0, 0.03, 0.0);
        };
    }

    private static float presetFov(PovPreset p) {
        return switch (p) {
            case TABLE -> 43.0f;
            case SCREEN -> 50.0f;
            default -> 59.0f;
        };
    }

    private void cyclePovPreset() {
        prevPovPreset = povPreset;
        povPreset = povPreset.next();
        povSwitchAtMs = System.currentTimeMillis();
        playDeskSound(TssSounds.uiClick(), 0.5f, 1.25f);
    }

    @Override
    protected void init() {
        super.init();
        ClientRimulibIntegration.closeExternalWhiteSpace();
        BlockPos menuPos = menu.getConsolePos();
        if (menuPos != null && !BlockPos.ZERO.equals(menuPos)) {
            this.consolePos = menuPos;
        } else if (menu.getBlockEntity() != null) {
            this.consolePos = menu.getBlockEntity().getBlockPos();
        } else if (ClientConsoleState.getSyncedPos() != null) {
            this.consolePos = ClientConsoleState.getSyncedPos();
        }

        refreshBasis(minecraft);
        pullFromBlockEntity();
        ModNetwork.sendToServer(new C2SRequestConsoleSyncPacket(consolePos));

        this.live3DMode = ClientRimulibIntegration.isDefaultLive3D();
        if (this.live3DMode) {
            requestLive3DUpdate(true);
        } else {
            LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
            if (LiveTacticalMapRenderer.needsServerFallback()) {
                requestMapTileForCurrentZoom(false);
            }
        }

        this.lastMouseX = width * 0.5;
        this.lastMouseY = height * 0.5;
        activeScreenRef = new WeakReference<>(this);
        cancelExitGlide();
        if (!stageInitialized) {
            stageInitialized = true;
            stageStartEye = null;
            stageStartLook = null;
            introControlEye = null;
            introWalkUpActive = false;
            introLastStepIndex = -1;
            currentIntroDurationMs = INTRO_GLIDE_MS;
            stageOpenMs = System.currentTimeMillis();
            lastParallaxNs = 0L;
            parallaxX = 0.0f;
            parallaxY = 0.0f;
            povPreset = PovPreset.TACTICAL;
            prevPovPreset = PovPreset.TACTICAL;
            povSwitchAtMs = 0L;
            ConsoleHandRig.beginEnter(consolePos, false);
            playDeskSound(TssSounds.tableEnter(), 0.42f, 1.06f);
        }
        hasProjectionMatrix = false;
    }

    private void pushHandRigHoverContext(float screenWeight) {
        if (consolePos == null || BlockPos.ZERO.equals(consolePos)) {
            return;
        }
        double deckY = ConsoleHubLayout.DECK_Y + 0.05;
        boolean hasHover = true;
        boolean isPhysical = true;
        boolean useLeft = false;
        double u = 0.0;
        double v = 0.0;
        double y = deckY;
        switch (hoverZone) {
            case REMOTE_DOCK -> {
                u = ConsoleHubLayout.DOCK_U;
                v = ConsoleHubLayout.DOCK_V;
                y = ConsoleHubLayout.DECK_Y + 0.04;
                useLeft = true;
            }
            case PLASMA_CORE -> {
                u = ConsoleHubLayout.PLASMA_U;
                v = ConsoleHubLayout.PLASMA_V;
                y = ConsoleHubLayout.DECK_Y + 0.08;
                useLeft = true;
            }
            case SAFETY_COVER -> {
                u = ConsoleHubLayout.SAFE_U;
                v = ConsoleHubLayout.SAFE_V;
                y = ConsoleHubLayout.DECK_Y + 0.06;
            }
            case LAUNCH_BTN -> {
                u = ConsoleHubLayout.LAUNCH_U;
                v = ConsoleHubLayout.LAUNCH_V;
            }
            case JOG_WHEEL -> {
                u = ConsoleHubLayout.JOG_U;
                v = ConsoleHubLayout.JOG_V;
                y = ConsoleHubLayout.DECK_Y + 0.06;
            }
            case ABORT_BTN -> {
                u = ConsoleHubLayout.ABORT_U;
                v = ConsoleHubLayout.ABORT_V;
                y = ConsoleHubLayout.DECK_Y + 0.04;
            }
            case KEYPAD_BTN -> {
                u = ConsoleHubLayout.KEYPAD_U;
                v = ConsoleHubLayout.KEYPAD_V;
                y = ConsoleHubLayout.DECK_Y + 0.055;
            }
            case GRAVITIA_BTN -> {
                u = ConsoleHubLayout.GRAV_U;
                v = ConsoleHubLayout.GRAV_V;
            }
            case REAR_MODE_BTN, REAR_BREAK_BTN, REAR_ERASE_BTN, REAR_FILMS_BTN, REAR_CINEMA_BTN, REAR_SATCAM_BTN -> {
                int idx = getHoveredRearIndex();
                if (idx >= 0) {
                    double[] uv = ConsoleHubLayout.rearSwitchWorldUV(idx);
                    u = uv[0];
                    v = uv[1];
                    y = ConsoleHubLayout.DECK_Y + 0.06;
                    useLeft = u < -0.35;
                } else {
                    hasHover = false;
                }
            }
            case SKILL_KEY, LEFT_WING_BG -> {
                isPhysical = false;
                useLeft = true;
                u = Mth.clamp(holoCursorU, -1.10, -0.25);
                v = -0.34;
            }
            case NONE -> {
                if (deskCursorValid) {
                    hasHover = true;
                    isPhysical = true;
                    u = deskCursorU;
                    v = deskCursorV;
                    y = ConsoleHubLayout.DECK_Y + 0.048;
                    useLeft = deskCursorU < -0.22;
                } else {
                    hasHover = false;
                }
            }
            default -> {
                // Center Hub or Right Wing holographic interaction
                isPhysical = false;
                useLeft = false;
                u = Mth.clamp(holoCursorU, -0.25, 1.10);
                v = -0.34;
            }
        }
        ConsoleHandRig.observeContext(consolePos, hasHover, u, v, y, isPhysical, useLeft, screenWeight, parallaxX);
    }

    private static boolean isPhysicalHardwareZone(HoverZone z) {
        return switch (z) {
            case REMOTE_DOCK, PLASMA_CORE, SAFETY_COVER, LAUNCH_BTN, JOG_WHEEL, ABORT_BTN, KEYPAD_BTN, GRAVITIA_BTN,
                 REAR_MODE_BTN, REAR_BREAK_BTN, REAR_ERASE_BTN, REAR_FILMS_BTN, REAR_CINEMA_BTN, REAR_SATCAM_BTN -> true;
            default -> false;
        };
    }

    private void cleanupClientState() {
        boolean wasActive = activeScreenRef.get() == this;
        if (wasActive) {
            activeScreenRef = new WeakReference<>(null);
            if (!suppressExitGlideOnClose
                    && lastStagedEye != null && lastStagedLook != null
                    && !ClientSatelliteCamera.isActive()
                    && !ClientLaunchCutscene.isActive()
                    && !CutsceneDirector.active()) {
                exitStartEye = lastStagedEye;
                exitStartLook = lastStagedLook;
                exitBasisForward = basis != null ? basis.forwardVec() : null;
                exitStartFov = lastStagedFov;
                exitStartRoll = lastStagedRoll;
                exitStartMs = System.currentTimeMillis();
                ConsoleHandRig.beginExit(consolePos);
                playDeskSound(TssSounds.tableExit(), 0.40f, 0.96f);
            } else {
                ConsoleHandRig.cancel();
            }
        }
        omegaAuth.reset();
        SupercomputerAnimState.observeScreenSession(consolePos, false, 0, 0);
        stageInitialized = false;
        stageStartEye = null;
        stageStartLook = null;
        introControlEye = null;
        introWalkUpActive = false;
        hasProjectionMatrix = false;
    }

    @Override
    public void removed() {
        cleanupClientState();
        super.removed();
    }

    @Override
    public void onClose() {
        cleanupClientState();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Intentional no-op: keep 3D world and holographic console desk completely clear and un-dimmed.
    }

    private void refreshBasis(Minecraft mc) {
        if (mc != null && mc.level != null && consolePos != null && !BlockPos.ZERO.equals(consolePos)) {
            BlockState st = mc.level.getBlockState(consolePos);
            if (st.hasProperty(OrbitalConsoleBlock.FACING)) {
                this.consoleFacing = st.getValue(OrbitalConsoleBlock.FACING);
            }
        }
        this.basis = ConsoleHubLayout.computeBasis(consolePos, consoleFacing);
    }

    private OrbitalConsoleBlockEntity getBlockEntity() {
        if (minecraft != null && minecraft.level != null && consolePos != null
                && minecraft.level.getBlockEntity(consolePos) instanceof OrbitalConsoleBlockEntity console) {
            return console;
        }
        return menu.getBlockEntity();
    }

    public ItemStack getDockedRemoteStack() {
        ItemStack s = menu.getSlot(OrbitalConsoleMenu.REMOTE_SLOT).getItem();
        if (!s.isEmpty()) {
            return s;
        }
        OrbitalConsoleBlockEntity be = getBlockEntity();
        return be != null ? be.getDockedRemote() : ItemStack.EMPTY;
    }

    public boolean isArmed() {
        return armed;
    }

    public boolean isLive3DMode() {
        return live3DMode;
    }

    public boolean isBreakBlocks() {
        return breakBlocks;
    }

    public boolean isEraseAll() {
        return eraseAll;
    }

    public boolean isFilmsForAll() {
        return filmsForAll;
    }

    public int getHoveredRearIndex() {
        return switch (hoverZone) {
            case REAR_MODE_BTN -> 0;
            case REAR_BREAK_BTN -> 1;
            case REAR_ERASE_BTN -> 2;
            case REAR_FILMS_BTN -> 3;
            case REAR_CINEMA_BTN -> 4;
            case REAR_SATCAM_BTN -> 5;
            default -> -1;
        };
    }

    public double getArmAnim() {
        return armAnim;
    }

    public double getArmAnim(float partialTick) {
        return Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), prevArmAnim, armAnim);
    }

    public double getLaunchPressAnim() {
        return launchPressAnim;
    }

    public double getLaunchPressAnim(float partialTick) {
        return Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), prevLaunchPressAnim, launchPressAnim);
    }

    public boolean isHoverDock() {
        return hoverZone == HoverZone.REMOTE_DOCK;
    }

    public boolean isHoverSafe() {
        return hoverZone == HoverZone.SAFETY_COVER;
    }

    public boolean isHoverLaunch() {
        return hoverZone == HoverZone.LAUNCH_BTN;
    }

    public boolean isHoverAbort() {
        return hoverZone == HoverZone.ABORT_BTN;
    }

    public boolean isHoverGrav() {
        return hoverZone == HoverZone.GRAVITIA_BTN;
    }

    public boolean isHoverKeypad() {
        return hoverZone == HoverZone.KEYPAD_BTN;
    }

    public boolean isHoverPlasma() {
        return hoverZone == HoverZone.PLASMA_CORE;
    }

    public boolean isHoverJog() {
        return hoverZone == HoverZone.JOG_WHEEL;
    }

    public double getJogWheelAngle() {
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        float norm = sk != null ? sk.powerPosition(power) : 0.5f;
        return (norm - 0.5f) * Math.PI * 1.65;
    }

    public boolean isGravitiaConfirmPending() {
        return omegaAuth.isUnsealed(System.currentTimeMillis());
    }

    public int getOmegaStage() {
        long now = System.currentTimeMillis();
        return omegaAuth.isActive(now) ? omegaAuth.stage() : OmegaAuthProtocol.STAGE_IDLE;
    }

    public int getSelectedSkillIndex() {
        return selectedSkillIndex;
    }

    public float getPower() {
        return power;
    }

    public int getTargetX() {
        return targetX;
    }

    public int getTargetZ() {
        return targetZ;
    }

    public int getSkillScrollOffset() {
        return skillScrollOffset;
    }

    public int getHoverSkillSlot() {
        return hoverZone == HoverZone.SKILL_KEY ? hoverSkillSlot : -1;
    }

    public float[] getCardHoverSprings() {
        return cardHoverSprings;
    }

    public void requestActiveRendererFeed() {
        if (live3DMode) {
            Console3DFeedRenderer.requestUpdate(consolePos, (int) Math.round(viewCenterX), (int) Math.round(viewCenterZ));
        } else {
            LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
        }
    }

    private void requestLive3DUpdate(boolean sendFallbackImmediately) {
        int cx = (int) Math.round(viewCenterX);
        int cz = (int) Math.round(viewCenterZ);
        Console3DFeedRenderer.requestUpdate(consolePos, cx, cz);
        if (!sendFallbackImmediately) {
            return;
        }
        boolean chunkLoaded = minecraft != null && minecraft.level != null
                && minecraft.level.hasChunk(cx >> 4, cz >> 4);
        if (!chunkLoaded || Console3DFeedRenderer.needsServerFallback()) {
            ModNetwork.sendToServer(new C2SRequestLive3DPacket(consolePos, cx, cz));
        }
    }

    public WhiteSpaceHubPanels.PanelStateSnapshot buildPanelSnapshot(double clockSec) {
        CenterHitKind ck = switch (hoverZone) {
            case PAD_X -> CenterHitKind.COORD_X;
            case PAD_Y -> CenterHitKind.COORD_Y;
            case PAD_Z -> CenterHitKind.COORD_Z;
            case PAD_RECON_CENTER -> CenterHitKind.RECON_CENTER;
            case PAD_LIVE_3D_REFRESH -> CenterHitKind.LIVE_3D_REFRESH;
            case PAD_ZOOM_OUT -> CenterHitKind.ZOOM_OUT;
            case PAD_ZOOM_IN -> CenterHitKind.ZOOM_IN;
            case PAD_SAT_CAM -> CenterHitKind.SAT_CAM;
            case VIEWPORT -> CenterHitKind.VIEWPORT;
            default -> CenterHitKind.NONE;
        };
        RightHit rh = switch (hoverZone) {
            case RESET_TUNING -> new RightHit(RightHitKind.RESET_TUNING, -1);
            case RANGE_MINUS -> new RightHit(RightHitKind.RANGE_MINUS, -1);
            case RANGE_PLUS -> new RightHit(RightHitKind.RANGE_PLUS, -1);
            case RANGE_VALUE_INPUT -> new RightHit(RightHitKind.RANGE_VALUE_INPUT, -1);
            case TOGGLE_BREAK_BLOCKS -> new RightHit(RightHitKind.TOGGLE_BREAK_BLOCKS, -1);
            case TOGGLE_ERASE_ALL -> new RightHit(RightHitKind.TOGGLE_ERASE_ALL, -1);
            case TOGGLE_FILMS_ALL -> new RightHit(RightHitKind.TOGGLE_FILMS_ALL, -1);
            case TOGGLE_CUTSCENE -> new RightHit(RightHitKind.TOGGLE_CUTSCENE, -1);
            case TOGGLE_PHOTOSENSITIVE -> new RightHit(RightHitKind.TOGGLE_PHOTOSENSITIVE, -1);
            case TOGGLE_LOCK_ACTIVE -> new RightHit(RightHitKind.TOGGLE_LOCK_ACTIVE, -1);
            case TOGGLE_COOLDOWN -> new RightHit(RightHitKind.TOGGLE_COOLDOWN, -1);
            case TOGGLE_CD_SCOPE -> new RightHit(RightHitKind.TOGGLE_CD_SCOPE, -1);
            case COLOR_SWATCH -> new RightHit(RightHitKind.COLOR_SWATCH, hoverSwatchIdx);
            case COLOR_HEX_INPUT -> new RightHit(RightHitKind.COLOR_HEX_INPUT, -1);
            case SLIDER_POWER -> new RightHit(RightHitKind.SLIDER_POWER, 0);
            case SLIDER_DAMAGE -> new RightHit(RightHitKind.SLIDER_DAMAGE, 1);
            case SLIDER_SPEED -> new RightHit(RightHitKind.SLIDER_SPEED, 2);
            case SLIDER_WIDTH -> new RightHit(RightHitKind.SLIDER_WIDTH, 3);
            case PAD_SAVE_WP -> new RightHit(RightHitKind.SAVE_WP, -1);
            case TARGET_SELECT -> new RightHit(RightHitKind.TARGET_SELECT, hoverTargetRow);
            case TARGET_DELETE -> new RightHit(RightHitKind.TARGET_DELETE, hoverTargetRow);
            default -> new RightHit(RightHitKind.NONE, -1);
        };
        boolean remoteOk = TssBridge.isStellarRemote(getDockedRemoteStack());
        return new WhiteSpaceHubPanels.PanelStateSnapshot(
                consolePos,
                getBlockEntity(),
                targetX,
                targetY,
                targetZ,
                autoSurfaceY,
                selectedSkillIndex,
                power,
                damage,
                speed,
                remoteOk,
                armed,
                breakBlocks,
                eraseAll,
                ClientConsoleState.isAllowGravitia(),
                live3DMode,
                (int) Math.round(viewCenterX),
                (int) Math.round(viewCenterZ),
                2,
                hoverViewportValid,
                hoverWorldX,
                hoverWorldY,
                hoverWorldZ,
                hoverIsReal,
                hoverZone == HoverZone.SKILL_KEY ? hoverSkillSlot : -1,
                ck,
                rh,
                targetScrollOffset,
                clockSec,
                targetLocked,
                lockedLabel,
                Mth.clamp((lockFlashUntilMs - System.currentTimeMillis()) / 900.0f, 0.0f, 1.0f),
                beamWidth,
                color,
                filmsForAll,
                ClientRimulibIntegration.isConsoleCutscenesEnabled(),
                skillScrollOffset
        );
    }

    private void pullFromBlockEntity() {
        OrbitalConsoleBlockEntity console = getBlockEntity();
        if (console != null) {
            this.targetX = console.getTargetX();
            this.targetY = console.getTargetY();
            this.targetZ = console.getTargetZ();
            this.autoSurfaceY = console.isAutoSurfaceY();
            this.selectedSkillIndex = console.getSelectedSkillIndex();
            this.power = console.getPower();
            this.damage = console.getDamage();
            this.speed = console.getSpeed();
            this.beamWidth = console.getWidth();
            this.color = console.getColor();
            this.filmsForAll = console.isFilmsForAll();
            this.armed = console.isArmed();
            this.breakBlocks = console.isBreakBlocks();
            this.eraseAll = console.isEraseAll();
            if (!initializedFromBe) {
                this.armAnim = this.prevArmAnim = this.armed ? 1.0 : 0.0;
                this.viewCenterX = this.targetX;
                this.viewCenterZ = this.targetZ;
                this.targetLocked = true;
                this.lockedLabel = this.targetX + ", " + (this.autoSurfaceY ? "AUTO" : this.targetY) + ", " + this.targetZ;
                this.initializedFromBe = true;
            }
        }
    }

    private void pushStateToServer() {
        this.ignoreSyncUntilMs = System.currentTimeMillis() + 900L;
        ModNetwork.sendToServer(new C2SUpdateConsoleStatePacket(
                consolePos, targetX, targetY, targetZ, autoSurfaceY,
                selectedSkillIndex, power, damage, speed, beamWidth, color, filmsForAll, armed,
                breakBlocks, eraseAll
        ));
    }

    private void requestMapTileForCurrentZoom(boolean liveRecon) {
        int scale = MapMath.clampScale(Mth.clamp((int) Math.round(LiveTacticalMapRenderer.worldSpanX() / MapMath.TILE_SIZE), 1, 8));
        int cx = (int) Math.round(viewCenterX);
        int cz = (int) Math.round(viewCenterZ);
        lastMapReqX = cx;
        lastMapReqZ = cz;
        lastMapReqScale = scale;
        lastMapReqMs = System.currentTimeMillis();
        ModNetwork.sendToServer(new C2SRequestMapTilePacket(consolePos, cx, cz, scale, liveRecon));
    }

    private void playDeskSound(SoundEvent sound, float vol, float pitch) {
        if (sound == null) {
            return;
        }
        ClientTssAudio.playDeskSmart(consolePos, sound, vol, pitch);
    }


    @Override
    protected void containerTick() {
        super.containerTick();
        tickCounter++;

        int sv = ClientConsoleState.getSyncVersion();
        if (sv != lastSyncVersion && !panningViewport && activeSlider < 0 && System.currentTimeMillis() >= ignoreSyncUntilMs) {
            lastSyncVersion = sv;
            BlockPos synced = ClientConsoleState.getSyncedPos();
            if (BlockPos.ZERO.equals(consolePos) && synced != null && !BlockPos.ZERO.equals(synced)) {
                consolePos = synced;
                refreshBasis(minecraft);
            }
            pullFromBlockEntity();
        }

        for (int i = 0; i < cardHoverSprings.length; i++) {
            float targetSpring = (hoverZone == HoverZone.SKILL_KEY && hoverSkillSlot == i) ? 1.0f : 0.0f;
            cardHoverSprings[i] += (targetSpring - cardHoverSprings[i]) * 0.35f;
        }

        this.prevArmAnim = this.armAnim;
        double targetArm = armed ? 1.0 : 0.0;
        armAnim += (targetArm - armAnim) * 0.22;
        if (Math.abs(targetArm - armAnim) < 0.002) {
            armAnim = targetArm;
        }
        this.prevLaunchPressAnim = this.launchPressAnim;
        launchPressAnim = Math.max(0.0, launchPressAnim - 0.11);

        long nowMs = System.currentTimeMillis();
        if (omegaAuth.tickExpire(nowMs)) {
            playDeskSound(TssSounds.error(), 0.5f, 0.78f);
        }
        if (!armed && omegaAuth.stage() != OmegaAuthProtocol.STAGE_IDLE) {
            omegaAuth.reset();
        }
        SupercomputerAnimState.observeScreenSession(consolePos, true, omegaAuth.stage(), omegaAuth.completedPrepSteps());

        if (live3DMode) {
            int cx = (int) Math.round(viewCenterX);
            int cz = (int) Math.round(viewCenterZ);
            Console3DFeedRenderer.requestUpdate(consolePos, cx, cz);
            if (tickCounter % 10 == 0 && !panningViewport && Console3DFeedRenderer.needsServerFallback()) {
                ModNetwork.sendToServer(new C2SRequestLive3DPacket(consolePos, cx, cz));
            }
        } else if (tickCounter % 20 == 0 && !panningViewport && !ClientLaunchCutscene.isActive() && LiveTacticalMapRenderer.needsServerFallback()) {
            long now = System.currentTimeMillis();
            int cx = (int) Math.round(viewCenterX);
            int cz = (int) Math.round(viewCenterZ);
            int scale = MapMath.clampScale(Mth.clamp((int) Math.round(LiveTacticalMapRenderer.worldSpanX() / MapMath.TILE_SIZE), 1, 8));
            boolean movedOrZoomed = scale != lastMapReqScale
                    || Math.abs(cx - lastMapReqX) >= 16
                    || Math.abs(cz - lastMapReqZ) >= 16;
            if ((movedOrZoomed || (now - lastMapReqMs) >= 4000L) && (now - lastPanRequestMs) > 1000L) {
                lastPanRequestMs = now;
                requestMapTileForCurrentZoom(false);
            }
        }

        if (tickCounter % 20 == 0 && (!ClientConsoleState.getActiveStrikes().isEmpty() || ClientConsoleState.isStrikeActiveLocked())) {
            ModNetwork.sendToServer(new C2SRequestConsoleSyncPacket(consolePos));
        }
    }

    private void clear3DHover() {
        hoverZone = HoverZone.NONE;
        hoverSkillSlot = -1;
        hoverTargetRow = -1;
        hoverSwatchIdx = -1;
        hoverViewportValid = false;
        deskCursorValid = false;
    }

    private void update3DHover(double mouseX, double mouseY) {
        clear3DHover();
        if (!hasProjectionMatrix || basis == null || modalMode != ModalMode.NONE) {
            return;
        }
        if (inventoryDrawerOpen && isInsideDrawer(mouseX, mouseY)) {
            return;
        }
        if (isInsideCornerPills(mouseX, mouseY)) {
            return;
        }
        Vec3[] ray = ConsoleRayMath.screenToWorldRay(mouseX, mouseY, width, height, renderCamPos, INV_VIEW_PROJ_MATRIX);
        if (ray == null) {
            return;
        }
        PanelHit hit = ConsoleHubLayout.raycast(ray[0], ray[1], basis);
        if (hit == null) {
            return;
        }

        if (panningViewport) {
            PanelPlane centerPlane = ConsoleHubLayout.centerPanel(basis);
            hoverLx = WhiteSpaceLayout.panelToLogicalX(centerPlane, hit.px(), WhiteSpaceLayout.CENTER_W);
            hoverLy = WhiteSpaceLayout.panelToLogicalY(centerPlane, hit.py(), WhiteSpaceLayout.CENTER_H);
            hoverZone = HoverZone.VIEWPORT;
            return;
        }
        if (activeSlider >= 0) {
            PanelPlane rightWing = ConsoleHubLayout.rightWingPanel(basis);
            hoverLx = WhiteSpaceLayout.panelToLogicalX(rightWing, hit.px(), WhiteSpaceLayout.RIGHT_W);
            hoverLy = WhiteSpaceLayout.panelToLogicalY(rightWing, hit.py(), WhiteSpaceLayout.RIGHT_H);
            hoverZone = switch (activeSlider) {
                case 0 -> HoverZone.SLIDER_POWER;
                case 1 -> HoverZone.SLIDER_DAMAGE;
                case 2 -> HoverZone.SLIDER_SPEED;
                default -> HoverZone.SLIDER_WIDTH;
            };
            return;
        }

        switch (hit.panelId()) {
            case CENTER_HUB -> {
                PanelPlane centerPlane = ConsoleHubLayout.centerPanel(basis);
                hoverLx = WhiteSpaceLayout.panelToLogicalX(centerPlane, hit.px(), WhiteSpaceLayout.CENTER_W);
                hoverLy = WhiteSpaceLayout.panelToLogicalY(centerPlane, hit.py(), WhiteSpaceLayout.CENTER_H);
                holoCursorU = hit.px();
                updateCenterHubCursor(hoverLx, hoverLy);
            }
            case LEFT_WING -> {
                PanelPlane leftWing = ConsoleHubLayout.leftWingPanel(basis);
                hoverLx = WhiteSpaceLayout.panelToLogicalX(leftWing, hit.px(), WhiteSpaceLayout.LEFT_W);
                hoverLy = WhiteSpaceLayout.panelToLogicalY(leftWing, hit.py(), WhiteSpaceLayout.LEFT_H);
                holoCursorU = -0.82 + hit.px() * 0.45;
                int totalSkills = ClientConsoleState.getSkills().size();
                skillScrollOffset = Mth.clamp(skillScrollOffset, 0, Math.max(0, totalSkills - 6));
                int absIdx = WhiteSpaceLayout.hitLeftWing(hoverLx, hoverLy, totalSkills, skillScrollOffset);
                if (absIdx >= 0) {
                    hoverZone = HoverZone.SKILL_KEY;
                    hoverSkillSlot = Mth.clamp(absIdx - skillScrollOffset, 0, 5);
                } else {
                    hoverZone = HoverZone.LEFT_WING_BG;
                }
            }
            case RIGHT_WING -> {
                PanelPlane rightWing = ConsoleHubLayout.rightWingPanel(basis);
                hoverLx = WhiteSpaceLayout.panelToLogicalX(rightWing, hit.px(), WhiteSpaceLayout.RIGHT_W);
                hoverLy = WhiteSpaceLayout.panelToLogicalY(rightWing, hit.py(), WhiteSpaceLayout.RIGHT_H);
                holoCursorU = 0.82 + hit.px() * 0.45;
                updateRightWingCursor(hoverLx, hoverLy);
            }
            case DESK_LEFT -> {
                deskCursorValid = true;
                deskCursorU = ConsoleHubLayout.wingLocalToU(ConsoleHubLayout.DESK_LEFT_CENTER_U, ConsoleHubLayout.DESK_WING_YAW_DEG, hit.px(), hit.py());
                deskCursorV = ConsoleHubLayout.wingLocalToV(ConsoleHubLayout.DESK_LEFT_CENTER_V, ConsoleHubLayout.DESK_WING_YAW_DEG, hit.px(), hit.py());
                updateDeskLeftCursor(hit.px(), hit.py());
            }
            case DESK_CENTER -> {
                deskCursorValid = true;
                deskCursorU = ConsoleHubLayout.DESK_CENTER_CENTER_U + hit.px();
                deskCursorV = ConsoleHubLayout.DESK_CENTER_CENTER_V + hit.py();
                updateDeskCenterCursor(hit.px(), hit.py());
            }
            case DESK_RIGHT -> {
                deskCursorValid = true;
                deskCursorU = ConsoleHubLayout.wingLocalToU(ConsoleHubLayout.DESK_RIGHT_CENTER_U, -ConsoleHubLayout.DESK_WING_YAW_DEG, hit.px(), hit.py());
                deskCursorV = ConsoleHubLayout.wingLocalToV(ConsoleHubLayout.DESK_RIGHT_CENTER_V, -ConsoleHubLayout.DESK_WING_YAW_DEG, hit.px(), hit.py());
                updateDeskRightCursor(hit.px(), hit.py());
            }
        }
    }

    private void updateCenterHubCursor(double lx, double ly) {
        CenterHitKind ck = WhiteSpaceLayout.hitCenterHub(lx, ly);
        hoverZone = switch (ck) {
            case COORD_X -> HoverZone.PAD_X;
            case COORD_Y -> HoverZone.PAD_Y;
            case COORD_Z -> HoverZone.PAD_Z;
            case RECON_CENTER -> HoverZone.PAD_RECON_CENTER;
            case LIVE_3D_REFRESH -> HoverZone.PAD_LIVE_3D_REFRESH;
            case ZOOM_OUT -> HoverZone.PAD_ZOOM_OUT;
            case ZOOM_IN -> HoverZone.PAD_ZOOM_IN;
            case SAT_CAM -> HoverZone.PAD_SAT_CAM;
            case VIEWPORT -> HoverZone.VIEWPORT;
            default -> HoverZone.NONE;
        };
        if (ck == CenterHitKind.VIEWPORT) {
            updateViewportHover(WhiteSpaceLayout.viewportNormU(lx), WhiteSpaceLayout.viewportNormV(ly));
        }
    }

    private void updateRightWingCursor(double lx, double ly) {
        List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(consolePos, getBlockEntity());
        int offset = clampTargetOffset(entries.size());
        int visible = Math.min(WhiteSpaceLayout.TARGET_VISIBLE_ROWS, Math.max(0, entries.size() - offset));
        boolean[] deletable = new boolean[visible];
        for (int r = 0; r < visible; r++) {
            deletable[r] = entries.get(offset + r).deletable();
        }
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        boolean hasWidth = sk != null && sk.hasWidth();
        boolean hasColor = sk != null && sk.colorPicker();
        RightHit rh = WhiteSpaceLayout.hitRightWing(
                lx, ly, visible, deletable, hasWidth, hasColor, SkillColors.PRESETS.length);
        hoverZone = switch (rh.kind()) {
            case RESET_TUNING -> HoverZone.RESET_TUNING;
            case RANGE_MINUS -> HoverZone.RANGE_MINUS;
            case RANGE_PLUS -> HoverZone.RANGE_PLUS;
            case RANGE_VALUE_INPUT -> HoverZone.RANGE_VALUE_INPUT;
            case TOGGLE_BREAK_BLOCKS -> HoverZone.TOGGLE_BREAK_BLOCKS;
            case TOGGLE_ERASE_ALL -> HoverZone.TOGGLE_ERASE_ALL;
            case TOGGLE_FILMS_ALL -> HoverZone.TOGGLE_FILMS_ALL;
            case TOGGLE_CUTSCENE -> HoverZone.TOGGLE_CUTSCENE;
            case TOGGLE_PHOTOSENSITIVE -> HoverZone.TOGGLE_PHOTOSENSITIVE;
            case TOGGLE_LOCK_ACTIVE -> HoverZone.TOGGLE_LOCK_ACTIVE;
            case TOGGLE_COOLDOWN -> HoverZone.TOGGLE_COOLDOWN;
            case TOGGLE_CD_SCOPE -> HoverZone.TOGGLE_CD_SCOPE;
            case COLOR_SWATCH -> {
                hoverSwatchIdx = rh.index();
                yield HoverZone.COLOR_SWATCH;
            }
            case COLOR_HEX_INPUT -> HoverZone.COLOR_HEX_INPUT;
            case SLIDER_POWER -> HoverZone.SLIDER_POWER;
            case SLIDER_DAMAGE -> HoverZone.SLIDER_DAMAGE;
            case SLIDER_SPEED -> HoverZone.SLIDER_SPEED;
            case SLIDER_WIDTH -> HoverZone.SLIDER_WIDTH;
            case SAVE_WP -> HoverZone.PAD_SAVE_WP;
            case TARGET_SELECT -> {
                hoverTargetRow = rh.index();
                yield HoverZone.TARGET_SELECT;
            }
            case TARGET_DELETE -> {
                hoverTargetRow = rh.index();
                yield HoverZone.TARGET_DELETE;
            }
            default -> HoverZone.RIGHT_WING_BG;
        };
    }

    private void updateDeskLeftCursor(double lx, double ly) {
        double splitY = (ConsoleHubLayout.Z1_FRONT_Y1 + ConsoleHubLayout.Z1_REAR_Y0) * 0.5;
        if (ly >= ConsoleHubLayout.Z1_FRONT_Y0 - 0.04 && ly <= splitY) {
            double splitX = (ConsoleHubLayout.Z1_PLASMA_X1 + ConsoleHubLayout.Z1_DOCK_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z1_PLASMA_X0 - 0.04 && lx <= splitX) {
                hoverZone = HoverZone.PLASMA_CORE;
                return;
            }
            if (lx > splitX && lx <= ConsoleHubLayout.Z1_DOCK_X1 + 0.04) {
                hoverZone = HoverZone.REMOTE_DOCK;
                return;
            }
        }
        if (ly > splitY && ly <= ConsoleHubLayout.Z1_REAR_Y1 + 0.045) {
            double split1 = (ConsoleHubLayout.Z1_MODE_X1 + ConsoleHubLayout.Z1_SATCAM_X0) * 0.5;
            double split2 = (ConsoleHubLayout.Z1_SATCAM_X1 + ConsoleHubLayout.Z1_FILMS_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z1_MODE_X0 - 0.035 && lx <= split1) {
                hoverZone = HoverZone.REAR_MODE_BTN;
            } else if (lx > split1 && lx <= split2) {
                hoverZone = HoverZone.REAR_SATCAM_BTN;
            } else if (lx > split2 && lx <= ConsoleHubLayout.Z1_FILMS_X1 + 0.035) {
                hoverZone = HoverZone.REAR_FILMS_BTN;
            }
        }
    }

    private void updateDeskCenterCursor(double lx, double ly) {
        double abortSplitY = (ConsoleHubLayout.Z2_ABORT_Y1 + ConsoleHubLayout.Z2_MID_Y0) * 0.5;
        double rearSplitY = (ConsoleHubLayout.Z2_MID_Y1 + ConsoleHubLayout.Z2_REAR_Y0) * 0.5;
        if (ly >= ConsoleHubLayout.Z2_ABORT_Y0 - 0.045 && ly < abortSplitY
                && lx >= ConsoleHubLayout.Z2_ABORT_X0 - 0.045 && lx <= ConsoleHubLayout.Z2_ABORT_X1 + 0.045) {
            hoverZone = HoverZone.ABORT_BTN;
            return;
        }
        if (ly >= abortSplitY && ly < rearSplitY) {
            double split1 = (ConsoleHubLayout.Z2_SAFE_X1 + ConsoleHubLayout.Z2_LAUNCH_X0) * 0.5;
            double split2 = (ConsoleHubLayout.Z2_LAUNCH_X1 + ConsoleHubLayout.Z2_JOG_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z2_SAFE_X0 - 0.04 && lx <= split1) {
                hoverZone = HoverZone.SAFETY_COVER;
                return;
            }
            if (lx > split1 && lx <= split2) {
                hoverZone = HoverZone.LAUNCH_BTN;
                return;
            }
            if (lx > split2 && lx <= ConsoleHubLayout.Z2_JOG_X1 + 0.04) {
                hoverZone = HoverZone.JOG_WHEEL;
                return;
            }
        }
        if (ly >= rearSplitY && ly <= ConsoleHubLayout.Z2_REAR_Y1 + 0.05) {
            double split1 = (ConsoleHubLayout.Z2_BREAK_X1 + ConsoleHubLayout.Z2_ERASE_X0) * 0.5;
            double split2 = (ConsoleHubLayout.Z2_ERASE_X1 + ConsoleHubLayout.Z2_CINEMA_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z2_BREAK_X0 - 0.035 && lx <= split1) {
                hoverZone = HoverZone.REAR_BREAK_BTN;
            } else if (lx > split1 && lx <= split2) {
                hoverZone = HoverZone.REAR_ERASE_BTN;
            } else if (lx > split2 && lx <= ConsoleHubLayout.Z2_CINEMA_X1 + 0.035) {
                hoverZone = HoverZone.REAR_CINEMA_BTN;
            }
        }
    }

    private void updateDeskRightCursor(double lx, double ly) {
        if (ly >= ConsoleHubLayout.Z3_MAIN_Y0 - 0.045 && ly <= ConsoleHubLayout.Z3_MAIN_Y1 + 0.06) {
            double splitX = (ConsoleHubLayout.Z3_KEYPAD_X1 + ConsoleHubLayout.Z3_GRAV_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z3_KEYPAD_X0 - 0.04 && lx <= splitX) {
                hoverZone = HoverZone.KEYPAD_BTN;
                return;
            }
            if (lx > splitX && lx <= ConsoleHubLayout.Z3_GRAV_X1 + 0.04) {
                hoverZone = HoverZone.GRAVITIA_BTN;
            }
        }
    }

    private void updateViewportHover(double uNorm, double vNorm) {
        hoverNormU = uNorm;
        hoverNormV = vNorm;
        if (!live3DMode) {
            int[] hitBlock = LiveTacticalMapRenderer.pickWorldBlock(uNorm, vNorm, targetY);
            hoverWorldX = hitBlock[0];
            hoverWorldY = hitBlock[1];
            hoverWorldZ = hitBlock[2];
            hoverIsReal = hitBlock[3] != 0;
            hoverViewportValid = true;
            return;
        }
        if (Console3DFeedRenderer.hasSnapshotFor(consolePos)) {
            int[] hitBlock = Console3DFeedRenderer.pickWorldBlock(uNorm, vNorm);
            if (hitBlock != null) {
                hoverWorldX = hitBlock[0];
                hoverWorldY = hitBlock[1];
                hoverWorldZ = hitBlock[2];
                hoverIsReal = true;
                hoverViewportValid = true;
                return;
            }
        }
        hoverWorldX = (int) Math.round(viewCenterX + (uNorm - 0.5) * 32.0);
        hoverWorldZ = (int) Math.round(viewCenterZ + (vNorm - 0.5) * 32.0);
        hoverWorldY = targetY;
        hoverIsReal = false;
        hoverViewportValid = true;
    }

    private int drawerX() {
        return Math.max(8, (width - DRAWER_W) / 2);
    }

    private int drawerY() {
        return Math.max(8, height - DRAWER_H - 36);
    }

    private boolean isInsideDrawer(double mx, double my) {
        int dx = drawerX();
        int dy = drawerY();
        return mx >= dx && mx <= dx + DRAWER_W
                && my >= dy && my <= dy + DRAWER_H;
    }

    private boolean isInsidePovPill(double mx, double my) {
        int ex = width - 54;
        int ix = ex - 42;
        int rx = ix - 46;
        int px = rx - 70;
        int py = height - 24;
        return mx >= px && mx <= px + 66 && my >= py && my <= py + 17;
    }

    private boolean isInsideRimuPill(double mx, double my) {
        int ex = width - 54;
        int ix = ex - 42;
        int rx = ix - 46;
        int py = height - 24;
        return mx >= rx && mx <= rx + 42 && my >= py && my <= py + 17;
    }

    private boolean isInsideInvPill(double mx, double my) {
        int ex = width - 54;
        int ix = ex - 42;
        int py = height - 24;
        return mx >= ix && mx <= ix + 38 && my >= py && my <= py + 17;
    }

    private boolean isInsideExitPill(double mx, double my) {
        int ex = width - 54;
        int py = height - 24;
        return mx >= ex && mx <= ex + 46 && my >= py && my <= py + 17;
    }

    private boolean isInsideCornerPills(double mx, double my) {
        return isInsidePovPill(mx, my) || isInsideRimuPill(mx, my) || isInsideInvPill(mx, my) || isInsideExitPill(mx, my);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (CutsceneDirector.active() || ClientLaunchCutscene.isActive() || isWalkUpApproaching()) {
            return;
        }
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        this.leftPos = drawerX();
        this.topPos = drawerY();

        update3DHover(mouseX, mouseY);

        // Subtle launch impact flash overlay (purely transparent when idle!)
        long flashDt = System.currentTimeMillis() - flashAtMs;
        if (flashDt >= 0L && flashDt <= 250L) {
            float alpha = (1.0f - flashDt / 250.0f) * 0.28f;
            int aByte = Mth.clamp((int) (alpha * 255.0f), 0, 255);
            graphics.fill(0, 0, width, height, (aByte << 24) | 0xEF4444);
        }

        SaoUi.resolution(2.0f);

        // Minimal floating contextual hover pill (matching the clean 3D desk UX)
        boolean remoteReady = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(getDockedRemoteStack());
        String hint = switch (hoverZone) {
            case PLASMA_CORE -> {
                if (omegaAuth.isAwaitingPlasma(System.currentTimeMillis())) {
                    yield Component.translatable("tooltip.control_your_star.plasma_omega").getString();
                }
                yield Component.translatable(
                        armed ? "tooltip.control_your_star.plasma_armed"
                                : (remoteReady ? "tooltip.control_your_star.plasma_online" : "tooltip.control_your_star.plasma_standby")
                ).getString();
            }
            case REMOTE_DOCK -> Component.translatable(TssBridge.isStellarRemote(getDockedRemoteStack())
                    ? "tooltip.control_your_star.remote_dock_screen_remove"
                    : "tooltip.control_your_star.remote_dock_screen_insert").getString();
            case SAFETY_COVER -> Component.translatable(armed
                    ? "tooltip.control_your_star.safety_armed"
                    : "tooltip.control_your_star.safety_safe").getString();
            case KEYPAD_BTN -> Component.translatable("tooltip.control_your_star.keypad").getString();
            case LAUNCH_BTN -> {
                if (!remoteReady) {
                    yield Component.translatable("tooltip.control_your_star.launch_no_remote").getString();
                }
                TssBridge.SkillMetadata selSk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                boolean selGrav = selSk != null && selSk.isGravitia();
                if (!armed) {
                    yield Component.translatable(selGrav
                            ? "tooltip.control_your_star.gravitia_sealed"
                            : "tooltip.control_your_star.launch_arm_click").getString();
                }
                if (ClientConsoleState.isStrikeActiveLocked()) {
                    yield Component.translatable("tooltip.control_your_star.launch_strike_active").getString();
                }
                int cd = ClientConsoleState.getRemainingCooldownTicks(selectedSkillIndex);
                if (cd > 0) {
                    yield Component.translatable("tooltip.control_your_star.launch_cooldown", (cd + 19) / 20).getString();
                }
                if (selGrav) {
                    long nowMs = System.currentTimeMillis();
                    if (omegaAuth.isUnsealed(nowMs)) {
                        yield Component.translatable("tooltip.control_your_star.gravitia_confirm").getString();
                    }
                    if (omegaAuth.isAwaitingPlasma(nowMs)) {
                        yield Component.translatable("tooltip.control_your_star.gravitia_step_plasma").getString();
                    }
                    if (omegaAuth.isAwaitingJog(nowMs)) {
                        yield Component.translatable("tooltip.control_your_star.gravitia_step_jog").getString();
                    }
                    yield Component.translatable("tooltip.control_your_star.gravitia_ready").getString();
                }
                yield Component.translatable("tooltip.control_your_star.launch_ready").getString();
            }
            case GRAVITIA_BTN -> {
                if (!remoteReady) {
                    yield Component.translatable("tooltip.control_your_star.launch_no_remote").getString();
                }
                if (!ClientConsoleState.isAllowGravitia()) {
                    yield Component.translatable("tooltip.control_your_star.gravitia_disabled").getString();
                }
                if (!armed) {
                    yield Component.translatable("tooltip.control_your_star.gravitia_sealed").getString();
                }
                if (ClientConsoleState.isStrikeActiveLocked()) {
                    yield Component.translatable("tooltip.control_your_star.launch_strike_active").getString();
                }
                int gravIdx = ClientConsoleState.getSkills().stream()
                        .filter(TssBridge.SkillMetadata::isGravitia)
                        .mapToInt(TssBridge.SkillMetadata::index)
                        .findFirst()
                        .orElse(selectedSkillIndex);
                int cd = ClientConsoleState.getRemainingCooldownTicks(gravIdx);
                if (cd > 0) {
                    yield Component.translatable("tooltip.control_your_star.launch_cooldown", (cd + 19) / 20).getString();
                }
                long nowMs = System.currentTimeMillis();
                if (omegaAuth.isUnsealed(nowMs)) {
                    yield Component.translatable("tooltip.control_your_star.gravitia_confirm").getString();
                }
                if (omegaAuth.isAwaitingPlasma(nowMs)) {
                    yield Component.translatable("tooltip.control_your_star.gravitia_step_plasma").getString();
                }
                if (omegaAuth.isAwaitingJog(nowMs)) {
                    yield Component.translatable("tooltip.control_your_star.gravitia_step_jog").getString();
                }
                yield Component.translatable("tooltip.control_your_star.gravitia_ready").getString();
            }
            case ABORT_BTN -> Component.translatable("tooltip.control_your_star.abort").getString();
            case JOG_WHEEL -> {
                if (omegaAuth.isAwaitingJog(System.currentTimeMillis())) {
                    yield Component.translatable("tooltip.control_your_star.jog_omega").getString();
                }
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                String val = sk != null
                        ? (sk.isGravitia() ? "WORLD" : String.format(Locale.ROOT, "R=%.0fm", sk.estimateBlastRadius(power)))
                        : String.format(Locale.ROOT, "%.0f", power);
                yield "ZONE B · Main Jog Dial (" + val + ") — Scroll or Click to Tune";
            }
            case PAD_RECON_CENTER -> Component.translatable(live3DMode
                    ? "tooltip.control_your_star.center_3d"
                    : "tooltip.control_your_star.center_2d").getString();
            case PAD_LIVE_3D_REFRESH -> Component.translatable(live3DMode
                    ? "tooltip.control_your_star.mode_3d"
                    : "tooltip.control_your_star.mode_2d").getString();
            case PAD_ZOOM_OUT -> Component.translatable(live3DMode
                    ? "tooltip.control_your_star.zoom_out_3d"
                    : "tooltip.control_your_star.zoom_out_2d").getString();
            case PAD_ZOOM_IN -> Component.translatable(live3DMode
                    ? "tooltip.control_your_star.zoom_in_3d"
                    : "tooltip.control_your_star.zoom_in_2d").getString();
            case PAD_SAT_CAM -> Component.translatable("tooltip.control_your_star.sat_cam").getString();
            case RESET_TUNING -> Component.translatable("tooltip.control_your_star.reset_tuning").getString();
            case RANGE_VALUE_INPUT -> Component.translatable("tooltip.control_your_star.range_input").getString();
            case SLIDER_POWER -> Component.translatable("tooltip.control_your_star.slider_power").getString();
            case SLIDER_WIDTH -> Component.translatable("tooltip.control_your_star.slider_width").getString();
            case TOGGLE_ERASE_ALL -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                yield Component.translatable((sk != null && !sk.erasureAllowed())
                        ? "tooltip.control_your_star.erase_disabled"
                        : "tooltip.control_your_star.erase_toggle").getString();
            }
            case TOGGLE_FILMS_ALL -> Component.translatable(filmsForAll
                    ? "tooltip.control_your_star.films_all"
                    : "tooltip.control_your_star.films_self").getString();
            case TOGGLE_CUTSCENE -> Component.translatable(ClientRimulibIntegration.isConsoleCutscenesEnabled()
                    ? "tooltip.control_your_star.cutscene_on"
                    : "tooltip.control_your_star.cutscene_off").getString();
            case TOGGLE_PHOTOSENSITIVE -> Component.translatable(ClientRimulibIntegration.isPhotosensitiveMode()
                    ? "tooltip.control_your_star.photosensitive_on"
                    : "tooltip.control_your_star.photosensitive_off").getString();
            case TOGGLE_LOCK_ACTIVE -> Component.translatable(ClientConsoleState.isPolicyBlockWhileStrikeActive()
                    ? "tooltip.control_your_star.lock_active_on"
                    : "tooltip.control_your_star.lock_active_off").getString();
            case TOGGLE_COOLDOWN -> {
                int secs = ClientConsoleState.getPolicyCooldownSeconds();
                yield secs > 0
                        ? Component.translatable("tooltip.control_your_star.cooldown_on", secs).getString()
                        : Component.translatable("tooltip.control_your_star.cooldown_off").getString();
            }
            case TOGGLE_CD_SCOPE -> Component.translatable(ClientConsoleState.isPolicyPerSkillScope()
                    ? "tooltip.control_your_star.cd_scope_per_skill"
                    : "tooltip.control_your_star.cd_scope_global",
                    ClientConsoleState.isPolicyApplyInCreative() ? "ON" : "OFF").getString();
            case COLOR_SWATCH -> Component.translatable("tooltip.control_your_star.color_swatch").getString();
            case COLOR_HEX_INPUT -> Component.translatable("tooltip.control_your_star.color_hex").getString();
            case REAR_MODE_BTN -> Component.translatable(live3DMode
                    ? "tooltip.control_your_star.rear_mode_3d"
                    : "tooltip.control_your_star.rear_mode_2d").getString();
            case REAR_BREAK_BTN -> Component.translatable(breakBlocks
                    ? "tooltip.control_your_star.rear_break_on"
                    : "tooltip.control_your_star.rear_break_off").getString();
            case REAR_ERASE_BTN -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                yield Component.translatable((sk != null && !sk.erasureAllowed())
                        ? "tooltip.control_your_star.erase_disabled"
                        : (eraseAll ? "tooltip.control_your_star.rear_erase_on" : "tooltip.control_your_star.rear_erase_off")).getString();
            }
            case REAR_FILMS_BTN -> Component.translatable(filmsForAll
                    ? "tooltip.control_your_star.rear_films_all"
                    : "tooltip.control_your_star.rear_films_self").getString();
            case REAR_CINEMA_BTN -> Component.translatable("tooltip.control_your_star.rear_cinema",
                    ClientRimulibIntegration.isConsoleCutscenesEnabled() ? "ON" : "OFF").getString();
            case REAR_SATCAM_BTN -> Component.translatable("tooltip.control_your_star.rear_satcam").getString();
            case SKILL_KEY -> resolveSkillHoverHint();
            default -> null;
        };
        // Corner pills at bottom-right: [POV], [RIMU], [INV], and [EXIT]
        int ex = width - 54;
        int ix = ex - 42;
        int rx = ix - 46;
        int vx = rx - 70;
        int py = height - 24;

        // Sleek bottom-left contextual hover pill (matches UiApi.Font.LABEL dock style & never overlaps POV/RIMU/INV/EXIT)
        if (hint != null && modalMode == ModalMode.NONE && !inventoryDrawerOpen) {
            int hintRim = switch (hoverZone) {
                case LAUNCH_BTN -> armed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_AMBER;
                case GRAVITIA_BTN, REAR_SATCAM_BTN -> WhiteSpaceHubPanels.CYBER_VIOLET;
                case ABORT_BTN, REAR_ERASE_BTN -> WhiteSpaceHubPanels.CYBER_AMBER;
                case REMOTE_DOCK, REAR_BREAK_BTN -> remoteReady ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_CYAN;
                default -> WhiteSpaceHubPanels.CYBER_CYAN;
            };
            int sideAvailW = Math.max(110, vx - 18);
            float scale = 0.72f;
            List<String> lines = wrapUiTextPublic(graphics, hint, scale, sideAvailW - 18, 2);
            int maxLineW = 0;
            for (String line : lines) {
                maxLineW = Math.max(maxLineW, Math.round(UiApi.measure(graphics, UiApi.Font.LABEL, line, scale)));
            }
            int pillW = Math.min(sideAvailW, Math.max(76, maxLineW + 18));
            boolean singleLine = lines.size() <= 1;
            int pillH = singleLine ? 17 : (lines.size() * 11 + 8);
            int hy = singleLine ? py : (py + 17 - pillH);
            WhiteSpaceHubPanels.drawRoundedPlate(graphics, 8, hy, pillW, pillH,
                    WhiteSpaceHubPanels.CYBER_BG, 0.90f, hintRim, 0.86f, singleLine ? SaoUi.PILL : SaoUi.C8);
            for (int i = 0; i < lines.size(); i++) {
                float textY = singleLine ? (hy + 11.4f) : (hy + 11.2f + i * 11.0f);
                UiApi.text(graphics, UiApi.Font.LABEL, lines.get(i), 17f, textY, 0.0f, scale, 0xFFF1F5F9);
            }
        }

        // Top feedback banner strictly at top safe margin
        Component feedback = ClientConsoleState.getFeedbackMessage();
        if (feedback != null && !feedback.getString().isEmpty()) {
            drawFloatingPill(graphics, feedback.getString(), width / 2, 14,
                    ClientConsoleState.isFeedbackSuccess() ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_CRIMSON);
        }

        boolean povHot = modalMode == ModalMode.NONE && isInsidePovPill(mouseX, mouseY);
        boolean rimuHot = modalMode == ModalMode.NONE && isInsideRimuPill(mouseX, mouseY);
        boolean invHot = modalMode == ModalMode.NONE && isInsideInvPill(mouseX, mouseY);
        boolean exitHot = modalMode == ModalMode.NONE && isInsideExitPill(mouseX, mouseY);
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, vx, py, 66, 17, povPreset.label,
                povPreset == PovPreset.TACTICAL ? WhiteSpaceHubPanels.CYBER_CARD : WhiteSpaceHubPanels.CYBER_CARD_SEL,
                WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFBAE6FD, povHot);
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, rx, py, 42, 17, "RIMU",
                WhiteSpaceHubPanels.CYBER_CARD, WhiteSpaceHubPanels.CYBER_VIOLET, -1, 0xFFE9D5FF, rimuHot);
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, ix, py, 38, 17, "INV",
                inventoryDrawerOpen ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                inventoryDrawerOpen ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN,
                -1, 0xFFF1F5F9, invHot);
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, ex, py, 46, 17, "EXIT",
                WhiteSpaceHubPanels.CYBER_CARD, WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFF1F5F9, exitHot);

        if (inventoryDrawerOpen) {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            extractTooltip(graphics, mouseX, mouseY);
        }

        if (modalMode != ModalMode.NONE) {
            renderInlineModal(graphics);
        } else if (!inventoryDrawerOpen && omegaAuth.stage() != OmegaAuthProtocol.STAGE_IDLE) {
            renderOmegaAuthBanner(graphics);
        }
    }

    private void renderOmegaAuthBanner(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();
        if (omegaAuth.tickExpire(now)) {
            return;
        }
        int stage = omegaAuth.stage();
        int secs = omegaAuth.remainingSeconds(now);
        boolean unsealed = stage == OmegaAuthProtocol.STAGE_UNSEALED;
        int bw = Math.min(392, width - 20);
        int bh = 46;
        int bx = (width - bw) / 2;
        int by = 10;

        float pulse = 0.5f + 0.5f * Mth.sin((now % 900L) / 900.0f * Mth.TWO_PI);
        int rim = unsealed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_VIOLET;
        SaoUi.shadow(g, bx, by + 2, bw, bh, 0x010409, 0.72f, SaoUi.C8, false);
        WhiteSpaceHubPanels.drawRoundedPlate(g, bx, by, bw, bh,
                unsealed ? 0x260A14 : 0x130B24, 0.94f, rim, 0.75f + 0.25f * pulse, SaoUi.C8);

        String title = switch (stage) {
            case OmegaAuthProtocol.STAGE_PLASMA_OVERCHARGE ->
                    "OMEGA [1/2] · CLICK PLASMA CORE (LEFT) · " + secs + "s";
            case OmegaAuthProtocol.STAGE_JOG_CALIBRATE ->
                    "OMEGA [2/2] · CALIBRATE JOG DIAL (CENTER) · " + secs + "s";
            default ->
                    "OMEGA UNSEALED · CLICK GRAVITIA CORE / [SPACE] · " + secs + "s";
        };
        UiApi.text(g, UiApi.Font.LABEL, title, bx + bw * 0.5f, by + 12.5f, 0.5f, 0.60f,
                unsealed ? 0xFFFCA5A5 : 0xFFE9D5FF);

        // 4 visual hardware step pills: ARMED -> PLASMA -> JOG -> IGNITE
        String[] labels = {"1. ARMED", "2. PLASMA CORE", "3. JOG DIAL", "4. IGNITE"};
        int pillGap = 5;
        int pillW = (bw - 20 - pillGap * 3) / 4;
        int sx0 = bx + 10;
        int sy = by + 20;
        for (int i = 0; i < 4; i++) {
            int sx = sx0 + i * (pillW + pillGap);
            boolean done = (i == 0) || (i == 1 && stage >= OmegaAuthProtocol.STAGE_JOG_CALIBRATE)
                    || (i == 2 && stage >= OmegaAuthProtocol.STAGE_UNSEALED);
            boolean active = (i == 1 && stage == OmegaAuthProtocol.STAGE_PLASMA_OVERCHARGE)
                    || (i == 2 && stage == OmegaAuthProtocol.STAGE_JOG_CALIBRATE)
                    || (i == 3 && stage == OmegaAuthProtocol.STAGE_UNSEALED);
            int bg = done ? 0x064E3B : (active ? (unsealed ? 0x7F1D1D : 0x4C1D95) : 0x0B1324);
            int brd = done ? WhiteSpaceHubPanels.CYBER_EMERALD
                    : (active ? (unsealed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_AMBER)
                            : WhiteSpaceHubPanels.CYBER_VIOLET);
            WhiteSpaceHubPanels.drawRoundedPlate(g, sx, sy, pillW, 16, bg, 0.94f, brd,
                    done || active ? 1.0f : 0.45f, SaoUi.C4);
            UiApi.text(g, UiApi.Font.LABEL, done ? (labels[i] + " OK") : labels[i],
                    sx + pillW * 0.5f, sy + 10.8f, 0.5f, 0.56f,
                    done ? 0xFF6EE7B7 : (active ? 0xFFFFFFFF : 0xFF94A3B8));
        }
    }

    protected void renderBg(GuiGraphicsExtractor graphics, float partialTick, int mouseX, int mouseY) {
        if (!inventoryDrawerOpen) {
            return;
        }
        int dx = leftPos;
        int dy = topPos;
        int dw = DRAWER_W;
        int dh = DRAWER_H;

        SaoUi.resolution(2.0f);
        SaoUi.shadow(graphics, dx, dy + 3, dw, dh, 0x010409, 0.65f, SaoUi.C8, false);
        WhiteSpaceHubPanels.drawRoundedPlate(graphics, dx, dy, dw, dh,
                0x071320, 0.94f, WhiteSpaceHubPanels.CYBER_CYAN, 0.86f, SaoUi.C8);
        UiApi.text(graphics, UiApi.Font.LABEL, "STELLAR REMOTE DOCK", dx + dw * 0.5f, dy + 11.5f, 0.5f, 0.68f, 0xFF7DD3FC);

        boolean hasRemote = menu.getSlot(OrbitalConsoleMenu.REMOTE_SLOT).hasItem();
        WhiteSpaceHubPanels.drawRoundedPlate(graphics, dx + 79, dy + 17, 18, 18,
                0x0B1E30, 0.95f,
                hasRemote ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_AMBER, 1.0f, SaoUi.C2);

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                int sx = dx + 7 + c * 18;
                int sy = dy + 43 + r * 18;
                graphics.fill(sx, sy, sx + 18, sy + 18, 0xCC0D1B2A);
                graphics.outline(sx, sy, 18, 18, 0x4438BDF8);
            }
        }
        for (int c = 0; c < 9; c++) {
            int sx = dx + 7 + c * 18;
            int sy = dy + 101;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xCC112234);
            graphics.outline(sx, sy, 18, 18, 0x6638BDF8);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Intentionally empty: no vanilla grey container title labels.
    }

    public static List<String> wrapUiTextPublic(GuiGraphicsExtractor g, String text, float scale, int maxW, int maxLines) {
        List<String> out = new java.util.ArrayList<>();
        if (text == null || text.isEmpty() || maxW <= 20) {
            return out;
        }
        String trimmed = text.trim();
        if (UiApi.measure(g, UiApi.Font.LABEL, trimmed, scale) <= maxW) {
            out.add(trimmed);
            return out;
        }
        String[] words = trimmed.split("\\s+");
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            String candidate = cur.isEmpty() ? w : (cur + " " + w);
            if (UiApi.measure(g, UiApi.Font.LABEL, candidate, scale) <= maxW) {
                cur.setLength(0);
                cur.append(candidate);
            } else {
                if (cur.isEmpty()) {
                    String clipped = w;
                    while (clipped.length() > 3 && UiApi.measure(g, UiApi.Font.LABEL, clipped + "...", scale) > maxW) {
                        clipped = clipped.substring(0, clipped.length() - 1);
                    }
                    out.add(clipped + "...");
                } else {
                    out.add(cur.toString());
                    cur.setLength(0);
                    cur.append(w);
                }
                if (out.size() >= maxLines) {
                    String last = out.get(maxLines - 1);
                    if (!last.endsWith("...")) {
                        while (last.length() > 3 && UiApi.measure(g, UiApi.Font.LABEL, last + "...", scale) > maxW) {
                            last = last.substring(0, last.length() - 1);
                        }
                        out.set(maxLines - 1, last.trim() + "...");
                    }
                    return out;
                }
            }
        }
        if (!cur.isEmpty()) {
            String tail = cur.toString();
            if (UiApi.measure(g, UiApi.Font.LABEL, tail, scale) > maxW) {
                while (tail.length() > 3 && UiApi.measure(g, UiApi.Font.LABEL, tail + "...", scale) > maxW) {
                    tail = tail.substring(0, tail.length() - 1);
                }
                tail = tail.trim() + "...";
            }
            out.add(tail);
        }
        return out;
    }

    private void drawFloatingPill(GuiGraphicsExtractor g, String text, int centerX, int centerY, int rimRgb) {
        float scale = 0.74f;
        int maxPillW = Math.min(width - 24, 380);
        int maxTextW = Math.max(80, maxPillW - 24);
        List<String> lines = wrapUiTextPublic(g, text, scale, maxTextW, 3);
        if (lines.isEmpty()) {
            return;
        }
        int maxLineW = 0;
        for (String line : lines) {
            maxLineW = Math.max(maxLineW, Math.round(UiApi.measure(g, UiApi.Font.LABEL, line, scale)));
        }
        int pw = Math.min(maxPillW, Math.max(100, maxLineW + 24));
        boolean single = lines.size() == 1;
        int ph = single ? 18 : (lines.size() * 11 + 9);
        int x = centerX - pw / 2;
        int y = single ? (centerY - ph / 2) : Math.max(6, centerY - 9);
        int shape = single ? SaoUi.PILL : SaoUi.C8;
        SaoUi.shadow(g, x, y + 1, pw, ph, 0x010409, 0.52f, shape, false);
        WhiteSpaceHubPanels.drawRoundedPlate(g, x, y, pw, ph, 0x07121E, 0.93f, rimRgb, 0.90f, shape);
        for (int i = 0; i < lines.size(); i++) {
            float ty = single ? (y + 11.8f) : (y + 11.6f + i * 11.0f);
            UiApi.text(g, UiApi.Font.LABEL, lines.get(i), centerX, ty, 0.5f, scale, 0xFFF8FAFC);
        }
    }

    private void renderInlineModal(GuiGraphicsExtractor g) {
        int mw = Math.min(250, width - 24);
        int mh = 76;
        int mx = (width - mw) / 2;
        int my = (height - mh) / 2;

        g.fill(0, 0, width, height, 0x6602060B);
        SaoUi.shadow(g, mx, my + 3, mw, mh, 0x010409, 0.70f, SaoUi.C8, false);
        WhiteSpaceHubPanels.drawRoundedPlate(g, mx, my, mw, mh, 0x091624, 0.96f, WhiteSpaceHubPanels.CYBER_CYAN, 1.0f, SaoUi.C8);

        String title = switch (modalMode) {
            case EDIT_X -> Component.translatable("modal.control_your_star.edit_x").getString();
            case EDIT_Y -> Component.translatable("modal.control_your_star.edit_y").getString();
            case EDIT_Z -> Component.translatable("modal.control_your_star.edit_z").getString();
            case SAVE_WP -> Component.translatable("modal.control_your_star.save_wp").getString();
            case EDIT_POWER -> Component.translatable("modal.control_your_star.edit_power").getString();
            case EDIT_COLOR_HEX -> Component.translatable("modal.control_your_star.edit_color_hex").getString();
            case EDIT_COOLDOWN -> Component.translatable("modal.control_your_star.edit_cooldown").getString();
            default -> "";
        };
        UiApi.text(g, UiApi.Font.LABEL, title, mx + mw * 0.5f, my + 16.5f, 0.5f, 0.78f, 0xFF7DD3FC);

        int boxX = mx + 14;
        int boxY = my + 26;
        int boxW = mw - 28;
        WhiteSpaceHubPanels.drawRoundedPlate(g, boxX, boxY, boxW, 22, 0x050C14, 0.98f, WhiteSpaceHubPanels.CYBER_CYAN, 1.0f, SaoUi.C4);
        boolean blink = ((System.currentTimeMillis() / 450L) & 1L) == 0;
        UiApi.text(g, UiApi.Font.MONO, modalBuffer + (blink ? "_" : " "),
                boxX + 8f, boxY + 14.5f, 0f, 0.80f, 0xFFF8FAFC);

        UiApi.text(g, UiApi.Font.MONO, Component.translatable("modal.control_your_star.footer").getString(),
                mx + mw * 0.5f, my + 63.5f, 0.5f, 0.62f, 0xFF94A3B8);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (CutsceneDirector.active() || ClientLaunchCutscene.isActive()) {
            return false;
        }
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;

        if (modalMode != ModalMode.NONE) {
            if (button == 1) {
                modalMode = ModalMode.NONE;
                playDeskSound(TssSounds.uiClick(), 0.45f, 0.85f);
            }
            return true;
        }

        this.leftPos = drawerX();
        this.topPos = drawerY();
        if (inventoryDrawerOpen) {
            if (isInsideDrawer(mouseX, mouseY)) {
                return super.mouseClicked(event, isDoubleClick);
            }
            if (!isInsideInvPill(mouseX, mouseY)) {
                inventoryDrawerOpen = false;
                playDeskSound(TssSounds.uiClick(), 0.45f, 0.95f);
                return true;
            }
        }

        if (isInsidePovPill(mouseX, mouseY)) {
            cyclePovPreset();
            return true;
        }
        if (isInsideRimuPill(mouseX, mouseY)) {
            playDeskSound(TssSounds.uiClick(), 0.5f, 1.2f);
            suppressExitGlideOnClose = true;
            onClose();
            MenuApi.open();
            return true;
        }
        if (isInsideInvPill(mouseX, mouseY)) {
            inventoryDrawerOpen = !inventoryDrawerOpen;
            playDeskSound(TssSounds.uiClick(), 0.5f, inventoryDrawerOpen ? 1.25f : 0.95f);
            return true;
        }
        if (isInsideExitPill(mouseX, mouseY)) {
            onClose();
            return true;
        }

        update3DHover(mouseX, mouseY);
        if (hoverZone == HoverZone.NONE || hoverZone == HoverZone.LEFT_WING_BG || hoverZone == HoverZone.RIGHT_WING_BG) {
            return false;
        }

        if (button == 0 && !isPhysicalHardwareZone(hoverZone)) {
            boolean leftHolo = (hoverZone == HoverZone.SKILL_KEY);
            double tapU = Mth.clamp(holoCursorU * 0.72, -0.88, 0.88);
            ConsoleHandRig.triggerGesture(consolePos, ConsoleHandRig.GestureKind.TAP, tapU, -0.34, ConsoleHubLayout.DECK_Y + 0.085, leftHolo);
        }

        switch (hoverZone) {
            case VIEWPORT -> {
                if (button == 0 && hoverViewportValid) {
                    lockAtViewportHover();
                } else if (button == 1) {
                    panningViewport = true;
                    panStartLx = hoverLx;
                    panStartLy = hoverLy;
                    panStartCenterX = viewCenterX;
                    panStartCenterZ = viewCenterZ;
                }
                return true;
            }
            case SKILL_KEY -> {
                List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
                int absIdx = skillScrollOffset + hoverSkillSlot;
                if (hoverSkillSlot >= 0 && absIdx >= 0 && absIdx < skills.size()) {
                    TssBridge.SkillMetadata sm = skills.get(absIdx);
                    Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sm.index());
                    if ((minecraft != null && minecraft.hasShiftDown()) && ClientConsoleState.getRemainingCooldownTicks(sm.index()) > 0
                            && minecraft != null && minecraft.player != null
                            && (minecraft.player.isCreative() || minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))) {
                        ModNetwork.sendToServer(new C2SClearCooldownsPacket(consolePos));
                        playDeskSound(TssSounds.confirm(), 0.55f, 1.4f);
                        return true;
                    }
                    if (rimuSkill != null && ClientSkills.locked(rimuSkill)) {
                        Component reason = ClientSkills.lockReason(rimuSkill);
                        ClientConsoleState.showFeedback(false, reason != null
                                ? reason
                                : Component.translatable("message.control_your_star.skill_locked", sm.title()));
                        playDeskSound(TssSounds.error(), 0.5f, 0.65f);
                        return true;
                    }
                    if (rimuSkill != null) {
                        ClientSkills.select(rimuSkill);
                    }
                    selectedSkillIndex = sm.index();
                    Tuning saved = rimuSkill != null ? SkillTuning.of(rimuSkill) : null;
                    if (saved != null) {
                        float maxP = sm.powerEndless() ? Math.max(sm.powerMax(), saved.power()) : sm.powerMax();
                        power = Mth.clamp(saved.power(), sm.powerMin(), maxP);
                        speed = Mth.clamp(saved.speed(), sm.speedMin(), sm.speedMax());
                        beamWidth = sm.hasWidth() ? Mth.clamp(saved.width(), sm.widthMin(), sm.widthMax()) : sm.widthInitial();
                        float[] steps = sm.damageSteps();
                        if (steps != null && steps.length > 0) {
                            damage = steps[bestDamageStepIndex(sm, saved.damage())];
                        }
                    } else {
                        power = sm.powerInitial();
                        speed = sm.speedInitial();
                        beamWidth = sm.widthInitial();
                        float[] steps = sm.damageSteps();
                        if (steps != null && steps.length > 0) {
                            damage = steps[Math.min(1, steps.length - 1)];
                        }
                    }
                    if (!sm.erasureAllowed()) {
                        eraseAll = false;
                    }
                    color = ClientRimulibIntegration.resolveSkillColor(sm.index(), sm.color());
                    omegaAuth.reset();
                    if (sm.selectWarning() != null && !sm.selectWarning().isBlank()) {
                        ClientConsoleState.showFeedback(false, Component.translatable(sm.selectWarning()));
                    }
                    pushStateToServer();
                    playDeskSound(TssSounds.error(), 0.6f, 1.25f);
                }
                return true;
            }
            case PAD_X -> {
                openModal(ModalMode.EDIT_X, Integer.toString(targetX));
                return true;
            }
            case PAD_Y -> {
                if (button == 1 || (minecraft != null && minecraft.hasShiftDown())) {
                    autoSurfaceY = !autoSurfaceY;
                    pushStateToServer();
                    playDeskSound(TssSounds.uiClick(), 0.5f, 1.3f);
                } else {
                    openModal(ModalMode.EDIT_Y, Integer.toString(targetY));
                }
                return true;
            }
            case PAD_Z -> {
                openModal(ModalMode.EDIT_Z, Integer.toString(targetZ));
                return true;
            }
            case PAD_RECON_CENTER -> {
                viewCenterX = targetX;
                viewCenterZ = targetZ;
                if (live3DMode) {
                    requestLive3DUpdate(true);
                } else {
                    LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
                    LiveTacticalMapRenderer.markDirty();
                    if (LiveTacticalMapRenderer.needsServerFallback()) requestMapTileForCurrentZoom(false);
                }
                playDeskSound(TssSounds.scanLock(), 0.5f, 1.6f);
                return true;
            }
            case PAD_LIVE_3D_REFRESH -> {
                live3DMode = !live3DMode;
                if (live3DMode) {
                    requestLive3DUpdate(true);
                } else {
                    LiveTacticalMapRenderer.markDirty();
                    LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
                }
                playDeskSound(TssSounds.scanLock(), 0.55f, live3DMode ? 1.45f : 1.15f);
                return true;
            }
            case PAD_ZOOM_OUT -> {
                adjustViewportZoom(-1);
                return true;
            }
            case PAD_ZOOM_IN -> {
                adjustViewportZoom(1);
                return true;
            }
            case PAD_SAT_CAM -> {
                pushStateToServer();
                suppressExitGlideOnClose = true;
                playDeskSound(TssSounds.scanLock(), 0.6f, 1.5f);
                ClientSatelliteCamera.requestEnter(
                        consolePos, (int) Math.round(viewCenterX), targetY, (int) Math.round(viewCenterZ),
                        autoSurfaceY, true, SatCamPipRenderer.getTargetZoom());
                return true;
            }
            case PAD_SAVE_WP -> {
                openModal(ModalMode.SAVE_WP, "Target " + targetX + "," + targetZ);
                return true;
            }
            case RESET_TUNING -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null) {
                    Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sk.index());
                    if (rimuSkill != null) {
                        SkillTuning.reset(rimuSkill);
                        SkillColors.reset(rimuSkill);
                        SkillTuning.flush();
                    }
                    power = sk.powerInitial();
                    speed = sk.speedInitial();
                    beamWidth = sk.widthInitial();
                    float[] steps = sk.damageSteps();
                    if (steps != null && steps.length > 0) {
                        damage = steps[Math.min(1, steps.length - 1)];
                    }
                    eraseAll = false;
                    color = ClientRimulibIntegration.resolveSkillColor(sk.index(), sk.color());
                    pushStateToServer();
                    ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.tuning_reset", sk.title()));
                    playDeskSound(TssSounds.uiClick(), 0.55f, 1.35f);
                }
                return true;
            }
            case RANGE_VALUE_INPUT -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && sk.powerSliders()) {
                    openModal(ModalMode.EDIT_POWER, String.format(Locale.ROOT, "%.2f", power));
                }
                return true;
            }
            case RANGE_MINUS -> {
                adjustRangeStep(-1);
                return true;
            }
            case RANGE_PLUS -> {
                adjustRangeStep(1);
                return true;
            }
            case TOGGLE_BREAK_BLOCKS -> {
                breakBlocks = !breakBlocks;
                pushStateToServer();
                playDeskSound(TssSounds.switchToggle(), 0.55f, breakBlocks ? 1.2f : 0.85f);
                return true;
            }
            case TOGGLE_ERASE_ALL -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.erasureAllowed()) {
                    ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.erasure_disabled"));
                    playDeskSound(TssSounds.error(), 0.5f, 0.65f);
                    return true;
                }
                eraseAll = !eraseAll;
                pushStateToServer();
                playDeskSound(TssSounds.error(), 0.6f, eraseAll ? 1.4f : 0.9f);
                return true;
            }
            case TOGGLE_FILMS_ALL -> {
                filmsForAll = !filmsForAll;
                CutsceneDirector.setEveryone(filmsForAll);
                pushStateToServer();
                ClientConsoleState.showFeedback(true, Component.translatable(
                        filmsForAll ? "message.control_your_star.films_all_on" : "message.control_your_star.films_all_self"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, filmsForAll ? 1.3f : 0.95f);
                return true;
            }
            case TOGGLE_CUTSCENE -> {
                boolean next = !ClientRimulibIntegration.isConsoleCutscenesEnabled();
                ClientRimulibIntegration.setConsoleCutscenesEnabled(next);
                ClientConsoleState.showFeedback(true, Component.translatable(
                        next ? "message.control_your_star.cutscene_on" : "message.control_your_star.cutscene_off"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, next ? 1.3f : 0.9f);
                return true;
            }
            case TOGGLE_PHOTOSENSITIVE -> {
                boolean next = !ClientRimulibIntegration.isPhotosensitiveMode();
                ClientRimulibIntegration.setPhotosensitiveMode(next);
                ClientConsoleState.showFeedback(true, Component.translatable(
                        next ? "message.control_your_star.photosensitive_on" : "message.control_your_star.photosensitive_off"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, next ? 1.3f : 0.9f);
                return true;
            }
            case TOGGLE_LOCK_ACTIVE -> {
                boolean next = !ClientConsoleState.isPolicyBlockWhileStrikeActive();
                ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                        ClientConsoleState.getPolicyCooldownSeconds(),
                        ClientConsoleState.isPolicyPerSkillScope(),
                        next,
                        ClientConsoleState.isPolicyApplyInCreative(),
                        false
                ));
                playDeskSound(TssSounds.switchToggle(), 0.55f, next ? 1.35f : 0.9f);
                return true;
            }
            case TOGGLE_COOLDOWN -> {
                if (button == 1 || (minecraft != null && minecraft.hasShiftDown())) {
                    ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            ClientConsoleState.isPolicyPerSkillScope(),
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            ClientConsoleState.isPolicyApplyInCreative(),
                            true
                    ));
                    playDeskSound(TssSounds.confirm(), 0.55f, 1.35f);
                } else {
                    openModal(ModalMode.EDIT_COOLDOWN, Integer.toString(ClientConsoleState.getPolicyCooldownSeconds()));
                }
                return true;
            }
            case TOGGLE_CD_SCOPE -> {
                if (button == 1) {
                    boolean nextCreative = !ClientConsoleState.isPolicyApplyInCreative();
                    ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            ClientConsoleState.isPolicyPerSkillScope(),
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            nextCreative,
                            false
                    ));
                    playDeskSound(TssSounds.switchToggle(), 0.55f, nextCreative ? 1.3f : 0.95f);
                } else {
                    boolean nextPerSkill = !ClientConsoleState.isPolicyPerSkillScope();
                    ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            nextPerSkill,
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            ClientConsoleState.isPolicyApplyInCreative(),
                            false
                    ));
                    playDeskSound(TssSounds.switchToggle(), 0.55f, nextPerSkill ? 1.25f : 1.0f);
                }
                return true;
            }
            case COLOR_SWATCH -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && sk.colorPicker() && hoverSwatchIdx >= 0 && hoverSwatchIdx < SkillColors.PRESETS.length) {
                    int rgb = SkillColors.PRESETS[hoverSwatchIdx] & 0x00FFFFFF;
                    color = 0xFF000000 | rgb;
                    Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sk.index());
                    if (rimuSkill != null) {
                        MenuApi.setColor(rimuSkill, rgb);
                    }
                    pushStateToServer();
                    playDeskSound(TssSounds.uiClick(), 0.5f, 1.3f);
                }
                return true;
            }
            case COLOR_HEX_INPUT -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && sk.colorPicker()) {
                    openModal(ModalMode.EDIT_COLOR_HEX, String.format(Locale.ROOT, "#%06X", color & 0x00FFFFFF));
                }
                return true;
            }
            case SLIDER_POWER -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.powerSliders()) {
                    return true;
                }
                if (button == 1) {
                    if (sk != null) {
                        power = sk.powerInitial();
                        syncTuningToRimulib(sk);
                        pushStateToServer();
                        playDeskSound(TssSounds.uiClick(), 0.5f, 1.35f);
                    }
                } else {
                    activeSlider = 0;
                    applySliderAt(0, hoverLx);
                    pushStateToServer();
                }
                return true;
            }
            case SLIDER_DAMAGE -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.powerSliders()) {
                    return true;
                }
                activeSlider = 1;
                applySliderAt(1, hoverLx);
                pushStateToServer();
                return true;
            }
            case SLIDER_SPEED -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.speedSlider()) {
                    return true;
                }
                activeSlider = 2;
                applySliderAt(2, hoverLx);
                pushStateToServer();
                return true;
            }
            case SLIDER_WIDTH -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk == null || !sk.hasWidth()) {
                    return true;
                }
                activeSlider = 3;
                applySliderAt(3, hoverLx);
                pushStateToServer();
                return true;
            }
            case TARGET_SELECT -> {
                selectTargetRow(hoverTargetRow);
                return true;
            }
            case TARGET_DELETE -> {
                deleteTargetRow(hoverTargetRow);
                return true;
            }
            case PLASMA_CORE -> {
                SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.CHARGE_PLASMA, 14);
                long now = System.currentTimeMillis();
                if (omegaAuth.isAwaitingPlasma(now)) {
                    OmegaAuthProtocol.StepResult res = omegaAuth.triggerPlasmaOvercharge(now);
                    if (res == OmegaAuthProtocol.StepResult.ADVANCED_TO_JOG) {
                        SupercomputerAnimState.spawnGravitiaBurst(consolePos);
                        playDeskSound(TssSounds.omegaPlasma(), 0.92f, 1.0f);
                        playDeskSound(TssSounds.gravitiaHatch(), 0.55f, 1.12f);
                        ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_jog"));
                    }
                    return true;
                }
                boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(getDockedRemoteStack());
                String key = armed
                        ? "message.control_your_star.plasma_overdrive"
                        : (hasRemote ? "message.control_your_star.plasma_online" : "message.control_your_star.plasma_standby");
                ClientConsoleState.showFeedback(true, Component.translatable(key));
                playDeskSound(TssSounds.switchToggle(), 0.55f, armed ? 1.45f : 1.05f);
                return true;
            }
            case REMOTE_DOCK -> {
                handleRemoteDockClick(button == 1 || (minecraft != null && minecraft.hasShiftDown()));
                return true;
            }
            case SAFETY_COVER -> {
                armed = !armed;
                omegaAuth.reset();
                pushStateToServer();
                SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.FLIP_SAFETY, 14);
                playDeskSound(TssSounds.safetyArm(), 0.8f, armed ? 1.1f : 0.85f);
                return true;
            }
            case KEYPAD_BTN -> {
                SupercomputerAnimState.triggerKeypadPress(consolePos);
                if (button == 1) {
                    targetX = consolePos.getX();
                    targetZ = consolePos.getZ();
                    autoSurfaceY = true;
                    viewCenterX = targetX;
                    viewCenterZ = targetZ;
                    targetLocked = true;
                    lockedLabel = "Console Origin";
                    lockFlashUntilMs = System.currentTimeMillis() + 500L;
                    pushStateToServer();
                    if (!live3DMode) {
                        LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
                        LiveTacticalMapRenderer.markDirty();
                    }
                    ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.target_reset"));
                    playDeskSound(TssSounds.scanLock(), 0.55f, 1.45f);
                } else {
                    openModal(ModalMode.EDIT_X, Integer.toString(targetX));
                    playDeskSound(TssSounds.uiClick(), 0.55f, 1.25f);
                }
                return true;
            }
            case LAUNCH_BTN -> {
                boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(getDockedRemoteStack());
                TssBridge.SkillMetadata selSkill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                boolean isSelGrav = selSkill != null && selSkill.isGravitia();
                // Gravitia NEVER auto-arms: player must manually flip the physical Safety Interlock Lever first
                if (hasRemote && !armed && !isSelGrav) {
                    armed = true;
                    omegaAuth.reset();
                    pushStateToServer();
                    SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.FLIP_SAFETY, 14);
                    playDeskSound(TssSounds.safetyArm(), 0.8f, 1.1f);
                    return true;
                }
                triggerLaunch();
                return true;
            }
            case GRAVITIA_BTN -> {
                triggerGravitiaLaunch();
                return true;
            }
            case JOG_WHEEL -> {
                long now = System.currentTimeMillis();
                if (omegaAuth.isAwaitingJog(now)) {
                    completeOmegaJogStep(now);
                    return true;
                }
                if (omegaAuth.isAwaitingPlasma(now)) {
                    playDeskSound(TssSounds.error(), 0.65f, 0.78f);
                    ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.omega_step_plasma"));
                    return true;
                }
                SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.TURN_JOG, 14);
                openModal(ModalMode.EDIT_POWER, Float.toString(power));
                playDeskSound(TssSounds.uiClick(), 0.55f, 1.3f);
                return true;
            }
            case ABORT_BTN -> {
                ClientRimulibIntegration.stopActiveCutscene();
                ModNetwork.sendToServer(new C2SAbortStrikesPacket(consolePos));
                SupercomputerAnimState.triggerAbortPress(consolePos);
                SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.PRESS_ABORT, 14);
                playDeskSound(TssSounds.abort(), 0.7f, 0.8f);
                return true;
            }
            case REAR_MODE_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(0);
                SupercomputerAnimState.triggerRearSwitchPress(consolePos, uv[0], uv[1]);
                live3DMode = !live3DMode;
                if (live3DMode) {
                    requestLive3DUpdate(true);
                } else {
                    LiveTacticalMapRenderer.markDirty();
                    LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
                }
                playDeskSound(TssSounds.scanLock(), 0.55f, live3DMode ? 1.45f : 1.15f);
                return true;
            }
            case REAR_BREAK_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(1);
                SupercomputerAnimState.triggerRearSwitchPress(consolePos, uv[0], uv[1]);
                breakBlocks = !breakBlocks;
                pushStateToServer();
                playDeskSound(TssSounds.switchToggle(), 0.65f, breakBlocks ? 1.2f : 0.8f);
                return true;
            }
            case REAR_ERASE_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(2);
                SupercomputerAnimState.triggerRearSwitchPress(consolePos, uv[0], uv[1]);
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.erasureAllowed()) {
                    ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.erasure_disabled"));
                    playDeskSound(TssSounds.error(), 0.5f, 0.65f);
                    return true;
                }
                eraseAll = !eraseAll;
                pushStateToServer();
                playDeskSound(TssSounds.error(), 0.65f, eraseAll ? 1.4f : 0.9f);
                return true;
            }
            case REAR_FILMS_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(3);
                SupercomputerAnimState.triggerRearSwitchPress(consolePos, uv[0], uv[1]);
                filmsForAll = !filmsForAll;
                CutsceneDirector.setEveryone(filmsForAll);
                pushStateToServer();
                ClientConsoleState.showFeedback(true, Component.translatable(
                        filmsForAll ? "message.control_your_star.films_all_on" : "message.control_your_star.films_all_self"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, filmsForAll ? 1.3f : 0.95f);
                return true;
            }
            case REAR_CINEMA_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(4);
                SupercomputerAnimState.triggerRearSwitchPress(consolePos, uv[0], uv[1]);
                boolean next = !ClientRimulibIntegration.isConsoleCutscenesEnabled();
                ClientRimulibIntegration.setConsoleCutscenesEnabled(next);
                ClientConsoleState.showFeedback(true, Component.translatable(
                        next ? "message.control_your_star.cutscene_on" : "message.control_your_star.cutscene_off"));
                playDeskSound(TssSounds.switchToggle(), 0.72f, next ? 1.08f : 0.90f);
                return true;
            }
            case REAR_SATCAM_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(5);
                SupercomputerAnimState.triggerRearSwitchPress(consolePos, uv[0], uv[1]);
                if (button == 1) {
                    playDeskSound(TssSounds.uiClick(), 0.5f, 1.2f);
                    suppressExitGlideOnClose = true;
                    onClose();
                    MenuApi.open();
                } else {
                    pushStateToServer();
                    suppressExitGlideOnClose = true;
                    playDeskSound(TssSounds.scanLock(), 0.6f, 1.5f);
                    ClientSatelliteCamera.requestEnter(
                            consolePos, (int) Math.round(viewCenterX), targetY, (int) Math.round(viewCenterZ),
                            autoSurfaceY, true, SatCamPipRenderer.getTargetZoom());
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        if (inventoryDrawerOpen && isInsideDrawer(mouseX, mouseY)) {
            return super.mouseDragged(event, dragX, dragY);
        }
        if (!hasProjectionMatrix || basis == null) {
            return false;
        }
        Vec3[] ray = ConsoleRayMath.screenToWorldRay(mouseX, mouseY, width, height, renderCamPos, INV_VIEW_PROJ_MATRIX);
        if (ray == null) {
            return false;
        }

        if (panningViewport && button == 1) {
            PanelPlane centerPlane = ConsoleHubLayout.centerPanel(basis);
            Vec3 hit = ConsoleRayMath.intersectPlane(ray[0], ray[1], centerPlane.center(), centerPlane.normal());
            if (hit != null) {
                Vec3 rel = hit.subtract(centerPlane.center());
                double lx = WhiteSpaceLayout.panelToLogicalX(centerPlane, rel.dot(centerPlane.rightAxis()), WhiteSpaceLayout.CENTER_W);
                double ly = WhiteSpaceLayout.panelToLogicalY(centerPlane, rel.dot(centerPlane.upAxis()), WhiteSpaceLayout.CENTER_H);
                double dlx = lx - panStartLx;
                double dly = ly - panStartLy;

                if (!live3DMode) {
                    double newCx = panStartCenterX - (dlx / WhiteSpaceLayout.VIEWPORT_W) * LiveTacticalMapRenderer.worldSpanX();
                    double newCz = panStartCenterZ - (dly / WhiteSpaceLayout.VIEWPORT_H) * LiveTacticalMapRenderer.worldSpanZ();
                    if (Math.hypot(newCx - viewCenterX, newCz - viewCenterZ) > 1.0e-4) {
                        viewCenterX = newCx;
                        viewCenterZ = newCz;
                        LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
                        long now = System.currentTimeMillis();
                        if (LiveTacticalMapRenderer.needsServerFallback() && now - lastPanRequestMs > 1200L) {
                            lastPanRequestMs = now;
                            requestMapTileForCurrentZoom(false);
                        }
                    }
                } else {
                    double spanWorld = 32.0;
                    double newCx = panStartCenterX - (dlx / WhiteSpaceLayout.VIEWPORT_W) * spanWorld;
                    double newCz = panStartCenterZ - (dly / WhiteSpaceLayout.VIEWPORT_H) * spanWorld;
                    if (Math.hypot(newCx - viewCenterX, newCz - viewCenterZ) > 1.0e-4) {
                        viewCenterX = newCx;
                        viewCenterZ = newCz;
                        requestLive3DUpdate(false);
                    }
                }
            }
            return true;
        }

        if (activeSlider >= 0 && button == 0) {
            PanelPlane rightWing = ConsoleHubLayout.rightWingPanel(basis);
            Vec3 hit = ConsoleRayMath.intersectPlane(ray[0], ray[1], rightWing.center(), rightWing.normal());
            if (hit != null) {
                double px = hit.subtract(rightWing.center()).dot(rightWing.rightAxis());
                double lx = WhiteSpaceLayout.panelToLogicalX(rightWing, px, WhiteSpaceLayout.RIGHT_W);
                applySliderAt(activeSlider, lx);
                long now = System.currentTimeMillis();
                if (now - lastSliderPushMs > 100L) {
                    lastSliderPushMs = now;
                    pushStateToServer();
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int button = event.button();
        if (panningViewport && button == 1) {
            panningViewport = false;
            if (!live3DMode) {
                if (LiveTacticalMapRenderer.needsServerFallback()) {
                    requestMapTileForCurrentZoom(false);
                }
            } else {
                requestLive3DUpdate(true);
            }
            return true;
        }
        if (activeSlider >= 0 && button == 0) {
            activeSlider = -1;
            syncTuningToRimulib(ClientConsoleState.findSkillByIndex(selectedSkillIndex));
            pushStateToServer();
            return true;
        }
        return inventoryDrawerOpen && super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double delta) {
        if (delta == 0.0 || modalMode != ModalMode.NONE) {
            return false;
        }
        update3DHover(mouseX, mouseY);
        if (hoverZone == HoverZone.SKILL_KEY || hoverZone == HoverZone.LEFT_WING_BG) {
            int maxOff = Math.max(0, ClientConsoleState.getSkills().size() - 6);
            skillScrollOffset = Mth.clamp(skillScrollOffset + (delta < 0 ? 1 : -1), 0, maxOff);
            return true;
        }
        if (hoverZone == HoverZone.VIEWPORT) {
            adjustViewportZoom(delta > 0 ? 1 : -1);
            return true;
        }
        if (hoverZone == HoverZone.JOG_WHEEL && omegaAuth.isAwaitingJog(System.currentTimeMillis())) {
            completeOmegaJogStep(System.currentTimeMillis());
            return true;
        }
        if (hoverZone == HoverZone.SLIDER_POWER || hoverZone == HoverZone.JOG_WHEEL
                || hoverZone == HoverZone.SLIDER_DAMAGE
                || hoverZone == HoverZone.SLIDER_SPEED || hoverZone == HoverZone.SLIDER_WIDTH) {
            TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
            if (skill == null) return true;
            int dir = delta > 0 ? 1 : -1;
            if ((hoverZone == HoverZone.SLIDER_POWER || hoverZone == HoverZone.JOG_WHEEL) && skill.powerSliders()) {
                power = skill.stepPower(power, dir);
                playDeskSound(TssSounds.dialTick(), 0.30f, delta > 0 ? 1.35f : 1.10f);
            } else if (hoverZone == HoverZone.SLIDER_DAMAGE && skill.powerSliders()) {
                float[] steps = skill.damageSteps();
                if (steps != null && steps.length > 0) {
                    int best = bestDamageStepIndex(skill, damage);
                    damage = steps[Mth.clamp(best + dir, 0, steps.length - 1)];
                }
            } else if (hoverZone == HoverZone.SLIDER_SPEED && skill.speedSlider()) {
                float step = (skill.speedMax() - skill.speedMin()) * 0.05f;
                speed = Mth.clamp(speed + dir * step, skill.speedMin(), skill.speedMax());
            } else if (hoverZone == HoverZone.SLIDER_WIDTH && skill.hasWidth()) {
                float step = (skill.widthMax() - skill.widthMin()) * 0.05f;
                beamWidth = Mth.clamp(beamWidth + dir * step, skill.widthMin(), skill.widthMax());
            }
            syncTuningToRimulib(skill);
            pushStateToServer();
            return true;
        }
        if (hoverZone == HoverZone.TARGET_SELECT || hoverZone == HoverZone.TARGET_DELETE || hoverZone == HoverZone.RIGHT_WING_BG) {
            int total = WhiteSpaceHubPanels.buildTargetDirectory(consolePos, getBlockEntity()).size();
            int maxOff = Math.max(0, total - WhiteSpaceLayout.TARGET_VISIBLE_ROWS);
            targetScrollOffset = Mth.clamp(targetScrollOffset + (delta < 0 ? 1 : -1), 0, maxOff);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, delta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (modalMode != ModalMode.NONE) {
            if (keyCode == InputConstants.KEY_ESCAPE) {
                modalMode = ModalMode.NONE;
                playDeskSound(TssSounds.uiClick(), 0.45f, 0.85f);
                return true;
            }
            if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
                commitModal();
                return true;
            }
            if (keyCode == InputConstants.KEY_BACKSPACE && !modalBuffer.isEmpty()) {
                modalBuffer = modalBuffer.substring(0, modalBuffer.length() - 1);
                return true;
            }
            return true;
        }
        if (keyCode == InputConstants.KEY_SPACE && !inventoryDrawerOpen && !isWalkUpApproaching()) {
            if (omegaAuth.isUnsealed(System.currentTimeMillis())) {
                selectGravitiaSkill();
                ConsoleHandRig.triggerGesture(consolePos, ConsoleHandRig.GestureKind.SLAM_LAUNCH,
                        ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, ConsoleHubLayout.DECK_Y + 0.05, false);
                triggerGravitiaLaunch();
            } else {
                ConsoleHandRig.triggerGesture(consolePos, ConsoleHandRig.GestureKind.SLAM_LAUNCH,
                        ConsoleHubLayout.LAUNCH_U, ConsoleHubLayout.LAUNCH_V, ConsoleHubLayout.DECK_Y + 0.05, false);
                triggerLaunch();
            }
            return true;
        }
        if (keyCode == InputConstants.KEY_V) {
            cyclePovPreset();
            return true;
        }
        if (keyCode == InputConstants.KEY_ESCAPE) {
            if (omegaAuth.stage() != OmegaAuthProtocol.STAGE_IDLE) {
                omegaAuth.reset();
                playDeskSound(TssSounds.tableExit(), 0.60f, 0.90f);
                ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.omega_cancelled"));
            } else if (inventoryDrawerOpen) {
                inventoryDrawerOpen = false;
                playDeskSound(TssSounds.uiClick(), 0.45f, 0.95f);
            } else {
                onClose();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        char codePoint = (char) event.codepoint();
        if (modalMode != ModalMode.NONE) {
            if (modalMode == ModalMode.SAVE_WP) {
                if (codePoint >= 32 && codePoint < 127 && modalBuffer.length() < SavedWaypoint.MAX_NAME_LENGTH) {
                    modalBuffer += codePoint;
                }
            } else if (modalMode == ModalMode.EDIT_COLOR_HEX) {
                boolean isHex = (codePoint >= '0' && codePoint <= '9')
                        || (codePoint >= 'a' && codePoint <= 'f')
                        || (codePoint >= 'A' && codePoint <= 'F');
                if ((isHex || (codePoint == '#' && modalBuffer.isEmpty())) && modalBuffer.length() < 7) {
                    modalBuffer += Character.toUpperCase(codePoint);
                }
            } else if (modalMode == ModalMode.EDIT_COOLDOWN) {
                if (Character.isDigit(codePoint) && modalBuffer.length() < 4) {
                    modalBuffer += codePoint;
                }
            } else if (modalMode == ModalMode.EDIT_POWER) {
                if ((Character.isDigit(codePoint) || (codePoint == '.' && !modalBuffer.contains(".")))
                        && modalBuffer.length() < 12) {
                    modalBuffer += codePoint;
                }
            } else if ((Character.isDigit(codePoint) || (codePoint == '-' && modalBuffer.isEmpty()))
                    && modalBuffer.length() < 9) {
                modalBuffer += codePoint;
            }
            return true;
        }
        return super.charTyped(event);
    }

    private void lockAtViewportHover() {
        int nextX = hoverWorldX;
        int nextY = hoverWorldY;
        int nextZ = hoverWorldZ;
        boolean nextAutoY = autoSurfaceY && !hoverIsReal;
        String label = nextX + ", " + nextY + ", " + nextZ;

        if (!live3DMode) {
            double bestDist = 0.045;
            for (var eb : LiveTacticalMapRenderer.collectVisibleEntities(16)) {
                double[] uv = LiveTacticalMapRenderer.projectWorldToViewport(eb.x(), eb.z());
                double d = Math.hypot(uv[0] - hoverNormU, uv[1] - hoverNormV);
                if (d < bestDist) {
                    bestDist = d;
                    nextX = Mth.floor(eb.x());
                    nextY = Mth.floor(eb.y());
                    nextZ = Mth.floor(eb.z());
                    nextAutoY = false;
                    label = eb.shortName() + " (" + nextX + ", " + nextZ + ")";
                }
            }
        } else {
            List<S2CLive3DPacket.EntityEntry> ents = Console3DFeedRenderer.getEntities();
            double bestDist = 0.045;
            for (var eb : ents) {
                double[] uv = Console3DFeedRenderer.projectWorldToViewport(eb.x(), eb.y() + 1.0, eb.z());
                if (uv != null) {
                    double d = Math.hypot(uv[0] - hoverNormU, uv[1] - hoverNormV);
                    if (d < bestDist) {
                        bestDist = d;
                        nextX = Mth.floor(eb.x());
                        nextY = Mth.floor(eb.y());
                        nextZ = Mth.floor(eb.z());
                        nextAutoY = false;
                        label = eb.shortName() + " (" + nextX + ", " + nextZ + ")";
                    }
                }
            }
        }

        targetX = nextX;
        targetY = nextY;
        targetZ = nextZ;
        autoSurfaceY = nextAutoY;
        targetLocked = true;
        lockedLabel = label;
        lockFlashUntilMs = System.currentTimeMillis() + 900L;
        pushStateToServer();
        if (!live3DMode) LiveTacticalMapRenderer.markDirty();
        playDeskSound(TssSounds.confirm(), 0.55f, 1.55f);
    }

    private void adjustViewportZoom(int dir) {
        if (live3DMode) {
            Console3DFeedRenderer.adjustZoom(dir > 0 ? 0.25f : -0.25f);
        } else {
            LiveTacticalMapRenderer.adjustZoomFactor(dir > 0 ? 1.25f : 0.80f);
        }
        playDeskSound(TssSounds.dialTick(), 0.45f, dir > 0 ? 1.35f : 0.9f);
    }

    private void adjustRangeStep(int dir) {
        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (skill == null || !skill.powerSliders()) return;
        power = skill.stepPower(power, dir);
        syncTuningToRimulib(skill);
        pushStateToServer();
        playDeskSound(TssSounds.dialTick(), 0.45f, dir > 0 ? 1.3f : 0.95f);
    }

    private void applySliderAt(int sliderIdx, double lx) {
        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (skill == null) return;
        float t = WhiteSpaceLayout.sliderNormFromLogicalX(lx);
        switch (sliderIdx) {
            case 0 -> {
                if (skill.powerSliders()) {
                    power = skill.powerFromPosition(t);
                }
            }
            case 1 -> {
                float[] steps = skill.damageSteps();
                if (skill.powerSliders() && steps != null && steps.length > 0) {
                    damage = steps[Mth.clamp(Math.round(t * (steps.length - 1)), 0, steps.length - 1)];
                }
            }
            case 2 -> {
                if (skill.speedSlider()) {
                    speed = skill.speedMin() + t * (skill.speedMax() - skill.speedMin());
                }
            }
            case 3 -> {
                if (skill.hasWidth()) {
                    beamWidth = skill.widthMin() + t * (skill.widthMax() - skill.widthMin());
                }
            }
            default -> {
            }
        }
        syncTuningToRimulib(skill);
    }

    private int bestDamageStepIndex(TssBridge.SkillMetadata skill, float dmgValue) {
        float[] steps = skill.damageSteps();
        if (steps == null || steps.length == 0) {
            return 0;
        }
        int best = 0;
        for (int i = 0; i < steps.length; i++) {
            if (Math.abs(steps[i] - dmgValue) < Math.abs(steps[best] - dmgValue)) {
                best = i;
            }
        }
        return best;
    }

    private void syncTuningToRimulib(TssBridge.SkillMetadata skill) {
        if (skill == null) {
            return;
        }
        Skill rimu = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, skill.index());
        if (rimu == null) {
            return;
        }
        SkillTuning.setPower(rimu, power);
        SkillTuning.setSpeed(rimu, speed);
        if (skill.hasWidth()) {
            SkillTuning.setWidth(rimu, beamWidth);
        }
        SkillTuning.setDamageStep(rimu, bestDamageStepIndex(skill, damage));
        SkillTuning.flush();
    }

    private String resolveSkillHoverHint() {
        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        int absIdx = skillScrollOffset + hoverSkillSlot;
        if (hoverSkillSlot < 0 || absIdx < 0 || absIdx >= skills.size()) {
            return null;
        }
        TssBridge.SkillMetadata sm = skills.get(absIdx);
        Skill rimu = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sm.index());
        if (rimu != null && ClientSkills.locked(rimu)) {
            Component reason = ClientSkills.lockReason(rimu);
            return reason != null
                    ? Component.translatable("tooltip.control_your_star.skill_locked_reason", reason.getString()).getString()
                    : Component.translatable("tooltip.control_your_star.skill_locked", sm.title()).getString();
        }
        if (sm.isGravitia() && !ClientConsoleState.isAllowGravitia()) {
            return Component.translatable("tooltip.control_your_star.gravitia_disabled").getString();
        }
        int cd = ClientConsoleState.getRemainingCooldownTicks(sm.index());
        if (cd > 0 && minecraft != null && minecraft.player != null
                && (minecraft.player.isCreative() || minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))) {
            return Component.translatable("tooltip.control_your_star.skill_cooldown_clear", sm.title(), (cd + 19) / 20).getString();
        }
        if (sm.selectWarning() != null && !sm.selectWarning().isBlank()) {
            return sm.title() + " — " + Component.translatable(sm.selectWarning()).getString();
        }
        return null;
    }

    private int clampTargetOffset(int totalEntries) {
        int maxOff = Math.max(0, totalEntries - WhiteSpaceLayout.TARGET_VISIBLE_ROWS);
        targetScrollOffset = Mth.clamp(targetScrollOffset, 0, maxOff);
        return targetScrollOffset;
    }

    private void selectTargetRow(int visibleRow) {
        List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(consolePos, getBlockEntity());
        int idx = clampTargetOffset(entries.size()) + visibleRow;
        if (idx < 0 || idx >= entries.size()) return;
        TargetEntry entry = entries.get(idx);
        targetX = entry.x();
        targetY = entry.y();
        targetZ = entry.z();
        autoSurfaceY = entry.autoY();
        viewCenterX = entry.x();
        viewCenterZ = entry.z();
        targetLocked = true;
        lockedLabel = entry.name() + " (" + entry.x() + ", " + entry.z() + ")";
        lockFlashUntilMs = System.currentTimeMillis() + 900L;
        if (entry.waypoint() != null) {
            ModNetwork.sendToServer(new C2SManageWaypointPacket(consolePos, C2SManageWaypointPacket.Action.SELECT, entry.waypoint()));
        } else {
            pushStateToServer();
        }
        if (live3DMode) {
            requestLive3DUpdate(true);
        } else {
            LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
            LiveTacticalMapRenderer.markDirty();
        }
        playDeskSound(TssSounds.confirm(), 0.55f, 1.35f);
    }

    private void deleteTargetRow(int visibleRow) {
        List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(consolePos, getBlockEntity());
        int idx = clampTargetOffset(entries.size()) + visibleRow;
        if (idx < 0 || idx >= entries.size()) return;
        TargetEntry entry = entries.get(idx);
        if (entry.deletable()) {
            ModNetwork.sendToServer(new C2SManageWaypointPacket(consolePos, C2SManageWaypointPacket.Action.REMOVE, entry.waypoint()));
            playDeskSound(TssSounds.error(), 0.5f, 0.75f);
        }
    }

    private void openModal(ModalMode mode, String initial) {
        modalMode = mode;
        modalBuffer = initial != null ? initial : "";
        playDeskSound(TssSounds.uiClick(), 0.5f, 1.15f);
    }

    private int minBuildY() {
        return (minecraft != null && minecraft.level != null) ? minecraft.level.getMinY() : -64;
    }

    private int maxBuildY() {
        return (minecraft != null && minecraft.level != null) ? minecraft.level.getMaxY() : 320;
    }

    private String currentDimensionId() {
        return (minecraft != null && minecraft.level != null)
                ? minecraft.level.dimension().identifier().toString()
                : "minecraft:overworld";
    }

    private void commitModal() {
        try {
            switch (modalMode) {
                case EDIT_X -> {
                    targetX = Integer.parseInt(modalBuffer.trim());
                    viewCenterX = targetX;
                    pushStateToServer();
                }
                case EDIT_Y -> {
                    targetY = Mth.clamp(Integer.parseInt(modalBuffer.trim()), minBuildY(), maxBuildY());
                    autoSurfaceY = false;
                    pushStateToServer();
                }
                case EDIT_Z -> {
                    targetZ = Integer.parseInt(modalBuffer.trim());
                    viewCenterZ = targetZ;
                    pushStateToServer();
                }
                case SAVE_WP -> {
                    String clean = SavedWaypoint.sanitizeName(modalBuffer);
                    ModNetwork.sendToServer(new C2SManageWaypointPacket(
                            consolePos, C2SManageWaypointPacket.Action.ADD,
                            new SavedWaypoint(clean, targetX, targetY, targetZ, autoSurfaceY, currentDimensionId())));
                }
                case EDIT_POWER -> {
                    TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                    if (sk != null) {
                        float parsed = Float.parseFloat(modalBuffer.trim());
                        float maxP = sk.powerEndless() ? Math.max(sk.powerMax(), 100000.0f) : sk.powerMax();
                        power = Mth.clamp(parsed, sk.powerMin(), maxP);
                        syncTuningToRimulib(sk);
                        pushStateToServer();
                    }
                }
                case EDIT_COLOR_HEX -> {
                    String raw = modalBuffer.trim();
                    if (raw.startsWith("#")) {
                        raw = raw.substring(1);
                    }
                    if (raw.length() == 6) {
                        int rgb = Integer.parseInt(raw, 16) & 0x00FFFFFF;
                        color = 0xFF000000 | rgb;
                        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                        if (sk != null) {
                            Skill rimu = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sk.index());
                            if (rimu != null) {
                                MenuApi.setColor(rimu, rgb);
                            }
                        }
                        pushStateToServer();
                    }
                }
                case EDIT_COOLDOWN -> {
                    int secs = ModConfig.clampCooldownSeconds(Integer.parseInt(modalBuffer.trim()));
                    ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            secs,
                            ClientConsoleState.isPolicyPerSkillScope(),
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            ClientConsoleState.isPolicyApplyInCreative(),
                            false
                    ));
                }
                default -> {
                }
            }
            if (modalMode == ModalMode.EDIT_X || modalMode == ModalMode.EDIT_Z) {
                if (live3DMode) {
                    requestLive3DUpdate(true);
                } else {
                    LiveTacticalMapRenderer.requestUpdate(consolePos, viewCenterX, viewCenterZ);
                    LiveTacticalMapRenderer.markDirty();
                }
            }
            playDeskSound(TssSounds.confirm(), 0.5f, 1.4f);
        } catch (NumberFormatException ignored) {
            playDeskSound(TssSounds.error(), 0.4f, 0.6f);
        }
        modalMode = ModalMode.NONE;
    }

    private void handleRemoteDockClick(boolean removeIfPresent) {
        if (minecraft == null || minecraft.gameMode == null || minecraft.player == null) {
            return;
        }
        ItemStack docked = menu.getSlot(OrbitalConsoleMenu.REMOTE_SLOT).getItem();
        if (docked.isEmpty()) {
            for (int i = 1; i < menu.slots.size(); i++) {
                if (TssBridge.isStellarRemote(menu.getSlot(i).getItem())) {
                    minecraft.gameMode.handleContainerInput(
                            menu.containerId, i, 0, ContainerInput.QUICK_MOVE, minecraft.player);
                    playDeskSound(TssSounds.dockInsert(), 0.75f, 1.15f);
                    return;
                }
            }
            inventoryDrawerOpen = true;
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.missing_remote"));
            playDeskSound(TssSounds.error(), 0.5f, 0.75f);
        } else if (removeIfPresent) {
            minecraft.gameMode.handleContainerInput(
                    menu.containerId, OrbitalConsoleMenu.REMOTE_SLOT, 0, ContainerInput.QUICK_MOVE, minecraft.player);
            playDeskSound(TssSounds.dockEject(), 0.75f, 0.95f);
        } else {
            inventoryDrawerOpen = !inventoryDrawerOpen;
            playDeskSound(TssSounds.uiClick(), 0.5f, 1.1f);
        }
    }

    private void triggerLaunch() {
        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(getDockedRemoteStack());
        if (!hasRemote) {
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.missing_remote"));
            playDeskSound(TssSounds.error(), 0.5f, 0.65f);
            return;
        }
        if (skill == null) {
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.invalid_skill"));
            playDeskSound(TssSounds.error(), 0.5f, 0.65f);
            return;
        }
        if (!armed) {
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.not_armed"));
            playDeskSound(TssSounds.error(), 0.5f, 0.65f);
            return;
        }

        boolean confirmGrav = false;
        if (skill.isGravitia()) {
            if (!ClientConsoleState.isAllowGravitia()) {
                ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.gravitia_locked"));
                playDeskSound(TssSounds.error(), 0.55f, 0.7f);
                return;
            }
            long now = System.currentTimeMillis();
            if (!omegaAuth.isUnsealed(now)) {
                beginOrRemindOmegaAuth(now);
                return;
            }
            confirmGrav = true;
            omegaAuth.reset();
        } else {
            omegaAuth.reset();
        }

        SupercomputerAnimState.setActiveLaunchIsGravitia(skill.isGravitia());
        launchPressAnim = 1.0;
        SupercomputerAnimState.triggerHandAction(consolePos,
                skill.isGravitia() ? SupercomputerAnimState.HandAction.PRESS_GRAVITIA : SupercomputerAnimState.HandAction.PRESS_LAUNCH, 18);
        kickAtMs = System.currentTimeMillis();
        flashAtMs = kickAtMs;
        boolean cutscenesOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
        if (!cutscenesOn) {
            SupercomputerAnimState.triggerLaunchShockwave(consolePos, skill.isGravitia());
            SupercomputerAnimState.triggerPostLaunchCooldown(consolePos);
            ClientLaunchCutscene.armSilentLaunchSuppression(OmegaAuthProtocol.silentSuppressionDurationMs(skill.isGravitia()));
            CutsceneDirector.setEnabled(false);
            playDeskSound(TssSounds.launchPress(), 0.8f, 1.25f);
        } else {
            suppressExitGlideOnClose = true;
        }
        pushStateToServer();
        ModNetwork.sendToServer(new C2SFireStrikePacket(consolePos, confirmGrav, true, cutscenesOn, false));
    }

    private void selectGravitiaSkill() {
        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        for (int i = 0; i < skills.size(); i++) {
            TssBridge.SkillMetadata sm = skills.get(i);
            if (!sm.isGravitia()) {
                continue;
            }
            if (i < skillScrollOffset) {
                skillScrollOffset = i;
            } else if (i >= skillScrollOffset + 6) {
                skillScrollOffset = Math.max(0, i - 5);
            }
            if (selectedSkillIndex == sm.index()) {
                return;
            }
            Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sm.index());
            if (rimuSkill != null) {
                ClientSkills.select(rimuSkill);
            }
            selectedSkillIndex = sm.index();
            Tuning saved = rimuSkill != null ? SkillTuning.of(rimuSkill) : null;
            if (saved != null) {
                float maxP = sm.powerEndless() ? Math.max(sm.powerMax(), saved.power()) : sm.powerMax();
                power = Mth.clamp(saved.power(), sm.powerMin(), maxP);
                speed = Mth.clamp(saved.speed(), sm.speedMin(), sm.speedMax());
                beamWidth = sm.hasWidth() ? Mth.clamp(saved.width(), sm.widthMin(), sm.widthMax()) : sm.widthInitial();
                float[] steps = sm.damageSteps();
                if (steps != null && steps.length > 0) {
                    damage = steps[bestDamageStepIndex(sm, saved.damage())];
                }
            } else {
                power = sm.powerInitial();
                speed = sm.speedInitial();
                beamWidth = sm.widthInitial();
                float[] steps = sm.damageSteps();
                if (steps != null && steps.length > 0) {
                    damage = steps[Math.min(1, steps.length - 1)];
                }
            }
            if (!sm.erasureAllowed()) {
                eraseAll = false;
            }
            color = ClientRimulibIntegration.resolveSkillColor(sm.index(), sm.color());
            pushStateToServer();
            return;
        }
    }

    private void beginOrRemindOmegaAuth(long now) {
        selectGravitiaSkill();
        if (!omegaAuth.isActive(now)) {
            omegaAuth.startSequence(now);
            SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.OPEN_GRAVITIA, 14);
            playDeskSound(TssSounds.omegaInit(), 0.92f, 1.0f);
            ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_plasma"));
        } else if (omegaAuth.isAwaitingPlasma(now)) {
            playDeskSound(TssSounds.uiClick(), 0.65f, 1.05f);
            ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_plasma"));
        } else if (omegaAuth.isAwaitingJog(now)) {
            playDeskSound(TssSounds.uiClick(), 0.65f, 1.15f);
            ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_jog"));
        }
    }

    private void completeOmegaJogStep(long now) {
        OmegaAuthProtocol.StepResult res = omegaAuth.triggerJogCalibrate(now);
        if (res == OmegaAuthProtocol.StepResult.UNSEALED) {
            selectGravitiaSkill();
            SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.TURN_JOG, 16);
            SupercomputerAnimState.spawnGravitiaBurst(consolePos);
            playDeskSound(TssSounds.omegaUnseal(), 0.95f, 1.0f);
            playDeskSound(TssSounds.omegaAssemble(), 0.82f, 1.04f);
            ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_unsealed"));
        }
    }

    private void triggerGravitiaLaunch() {
        boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(getDockedRemoteStack());
        if (!hasRemote) {
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.missing_remote"));
            playDeskSound(TssSounds.error(), 0.5f, 0.65f);
            return;
        }
        if (!ClientConsoleState.isAllowGravitia()) {
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.gravitia_locked"));
            playDeskSound(TssSounds.error(), 0.5f, 0.65f);
            return;
        }
        if (!armed) {
            // Strict Step 1: NEVER auto-arm Gravitia — player must flip the physical Safety Interlock Lever first
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.not_armed"));
            playDeskSound(TssSounds.error(), 0.72f, 0.70f);
            return;
        }
        long now = System.currentTimeMillis();
        if (!omegaAuth.isUnsealed(now)) {
            beginOrRemindOmegaAuth(now);
            return;
        }
        selectGravitiaSkill();
        omegaAuth.reset();
        SupercomputerAnimState.setActiveLaunchIsGravitia(true);
        launchPressAnim = 1.0;
        SupercomputerAnimState.triggerHandAction(consolePos, SupercomputerAnimState.HandAction.PRESS_GRAVITIA, 18);
        kickAtMs = now;
        flashAtMs = now;
        boolean cutscenesOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
        if (!cutscenesOn) {
            SupercomputerAnimState.triggerLaunchShockwave(consolePos, true);
            SupercomputerAnimState.triggerPostLaunchCooldown(consolePos);
            ClientLaunchCutscene.armSilentLaunchSuppression(OmegaAuthProtocol.SILENT_GRAVITIA_SUPPRESS_MS);
            CutsceneDirector.setEnabled(false);
            playDeskSound(TssSounds.omegaIgnite(), 0.95f, 1.0f);
        } else {
            suppressExitGlideOnClose = true;
            playDeskSound(TssSounds.omegaIgnite(), 0.72f, 1.05f);
        }
        pushStateToServer();
        ModNetwork.sendToServer(new C2SFireStrikePacket(consolePos, true, true, cutscenesOn, true));
    }
}

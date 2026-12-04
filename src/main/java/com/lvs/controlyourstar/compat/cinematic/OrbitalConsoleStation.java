package com.lvs.controlyourstar.compat.cinematic;

import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.ClientConsoleState;
import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.render.Console3DFeedRenderer;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelHit;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelPlane;
import com.lvs.controlyourstar.client.render.HubRenderHelper;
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
import com.mojang.blaze3d.vertex.PoseStack;
import cyou.rimuru.rimulib.mc1201.api.SkillApi;
import cyou.rimuru.rimulib.mc1201.client.api.MenuApi;
import cyou.rimuru.rimulib.mc1201.client.api.UiApi;
import cyou.rimuru.rimulib.mc1201.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.mc1201.client.magic.ClientSkills;
import cyou.rimuru.rimulib.mc1201.client.magic.SkillColors;
import cyou.rimuru.rimulib.mc1201.client.magic.SkillTuning;
import cyou.rimuru.rimulib.mc1201.client.ui.SaoUi;
import cyou.rimuru.rimulib.mc1201.skill.Skill;
import cyou.rimuru.rimulib.mc1201.skill.Tuning;
import dev.dyslexic.cinematic.api.client.AddonMenuStation;
import dev.dyslexic.cinematic.client.CameraRig;
import dev.dyslexic.cinematic.client.ItemPlacer;
import dev.dyslexic.cinematic.client.Picking;
import dev.dyslexic.cinematic.client.Scene;
import dev.dyslexic.cinematic.client.SceneScreen;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Locale;

/**
 * First-person 3D interactive Orbital Command Console scene powered by Cinematic Interactions
 * and Rimulib's native {@link SaoUi} / {@link UiApi} Retina WhiteSpace FBO Hub:
 * - Upper curved 3-Wing 3D WhiteSpace Hub rendered cleanly in Retina resolution
 * - Tactile, label-free machined Lower Deck (Remote Cradle, Safety Lever, Crystal-Rimmed Cover, Launch Mushroom)
 */
public final class OrbitalConsoleStation extends AddonMenuStation<OrbitalConsoleMenu> {

    private static BlockPos preferLive3DPos = null;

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

    private final ConsoleBasis basis;

    private HoverZone hoverZone = HoverZone.NONE;
    private int hoverSkillSlot = -1;
    private int hoverTargetRow = -1;
    private int hoverSwatchIdx = -1;
    private double hoverLx;
    private double hoverLy;
    private boolean hoverViewportValid = false;
    private int hoverWorldX;
    private int hoverWorldY;
    private int hoverWorldZ;
    private boolean hoverIsReal = false;

    // Local view state synced from BlockEntity
    private boolean initializedFromBe = false;
    private int targetX;
    private int targetY = 64;
    private int targetZ;
    private boolean autoSurfaceY = true;
    private int selectedSkillIndex = 0;
    private float power = 1.0f;
    private float damage = 100.0f;
    private float speed = 1.0f;
    private float beamWidth = 1.0f;
    private int color = 0xFF38BDF8;
    private boolean filmsForAll = false;
    private boolean armed = false;
    private boolean breakBlocks = true;
    private boolean eraseAll = false;

    // Viewport & Target Directory state (defaults to 60 FPS 2D Tactical Map; toggleable to 3D LIVE)
    private boolean live3DMode = false;
    private double viewCenterX;
    private double viewCenterZ;
    private int mapScale = 2;
    private boolean panningViewport = false;
    private double panStartLx;
    private double panStartLy;
    private double panStartCenterX;
    private double panStartCenterZ;
    private int activeSlider = -1;
    private int targetScrollOffset = 0;
    private int skillScrollOffset = 0;

    // Animations
    private final float[] cardHoverSprings = new float[6];
    private double armAnim = 0.0;
    private double launchPressAnim = 0.0;
    private int handLaunchTick = 0;
    private double kickAt = -10.0;
    private double flashAt = -10.0;
    private int flashArgb = 0xFFFFFFFF;
    private boolean gravitiaConfirmPending = false;
    private long gravitiaConfirmUntilMs = 0L;

    private int tickCounter = 0;
    private long lastPanRequestMs = 0L;
    private int lastMapReqX = Integer.MIN_VALUE;
    private int lastMapReqZ = Integer.MIN_VALUE;
    private int lastMapReqScale = -1;
    private long lastMapReqMs = 0L;
    private int lastSyncVersion = -1;
    private long ignoreSyncUntilMs = 0L;
    private long lastSliderPushMs = 0L;
    private boolean targetLocked = false;
    private long lockFlashUntilMs = 0L;
    private String lockedLabel = "";
    private double hoverNormU = 0.5;
    private double hoverNormV = 0.5;
    private double cursorSteerX = 0.0;
    private double cursorSteerY = 0.0;

    public static void preferLive3DOnNextOpen(BlockPos pos) {
        preferLive3DPos = pos != null ? pos.immutable() : null;
    }

    public OrbitalConsoleStation(BlockPos pos, BlockState state, LocalPlayer player, Direction side) {
        super(pos, side, OrbitalConsoleMenu.class, 1);
        ClientRimulibIntegration.closeExternalWhiteSpace();
        this.basis = ConsoleHubLayout.computeBasis(pos, side);
        this.targetX = pos.getX() + 128;
        this.targetY = pos.getY();
        this.targetZ = pos.getZ();
        this.viewCenterX = this.targetX;
        this.viewCenterZ = this.targetZ;

        pullFromBlockEntity();
        ModNetwork.sendToServer(new C2SRequestConsoleSyncPacket(pos));
        if (preferLive3DPos != null && preferLive3DPos.equals(pos)) {
            preferLive3DPos = null;
            this.live3DMode = true;
            requestLive3DSnapshot((int) Math.round(this.viewCenterX), (int) Math.round(this.viewCenterZ));
        } else {
            this.live3DMode = ClientRimulibIntegration.isDefaultLive3D();
            if (this.live3DMode) {
                requestLive3DSnapshot((int) Math.round(this.viewCenterX), (int) Math.round(this.viewCenterZ));
            } else {
                LiveTacticalMapRenderer.requestUpdate(pos, this.viewCenterX, this.viewCenterZ);
            }
        }
    }

    private void pullFromBlockEntity() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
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
            this.armAnim = this.armed ? 1.0 : 0.0;
            if (!initializedFromBe) {
                this.viewCenterX = this.targetX;
                this.viewCenterZ = this.targetZ;
                this.targetLocked = true;
                this.lockedLabel = this.targetX + ", " + (this.autoSurfaceY ? "AUTO" : this.targetY) + ", " + this.targetZ;
                this.initializedFromBe = true;
            }
        }
    }

    private OrbitalConsoleBlockEntity getBlockEntity() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
            return console;
        }
        return null;
    }

    private void pushStateToServer() {
        this.ignoreSyncUntilMs = System.currentTimeMillis() + 300L;
        ModNetwork.sendToServer(new C2SUpdateConsoleStatePacket(
                pos, targetX, targetY, targetZ, autoSurfaceY,
                selectedSkillIndex, power, damage, speed, beamWidth, color, filmsForAll, armed,
                breakBlocks, eraseAll
        ));
    }

    private void requestMapTile(int cx, int cz, int scale, boolean liveRecon) {
        ModNetwork.sendToServer(new C2SRequestMapTilePacket(pos, cx, cz, MapMath.clampScale(scale), liveRecon));
    }

    private void requestLive3DSnapshot(int cx, int cz) {
        Console3DFeedRenderer.requestUpdate(pos, cx, cz);
        Minecraft mc = Minecraft.getInstance();
        boolean chunkLoaded = mc.level != null && mc.level.hasChunk(cx >> 4, cz >> 4);
        if (!chunkLoaded || Console3DFeedRenderer.needsServerFallback()) {
            ModNetwork.sendToServer(new C2SRequestLive3DPacket(pos, cx, cz));
        }
    }

    @Override
    public Vec3 center() {
        return basis.worldPoint(0.0, 0.0, ConsoleHubLayout.DECK_Y);
    }

    @Override
    public List<Vec3> approach(LocalPlayer player) {
        Vec3 stand = basis.worldPoint(0.0, -1.28, 0.0);
        return List.of(new Vec3(stand.x, player.getY(), stand.z));
    }

    @Override
    public CameraRig.Pose lean() {
        double lp = handLaunchTick > 0 ? Mth.clamp(handLaunchTick / 10.0, 0.0, 1.0) : 0.0;
        Minecraft mc = Minecraft.getInstance();
        if (!panningViewport && activeSlider < 0 && mc != null && mc.getWindow() != null) {
            double sw = Math.max(1.0, mc.getWindow().getScreenWidth());
            double sh = Math.max(1.0, mc.getWindow().getScreenHeight());
            double rx = Mth.clamp((mc.mouseHandler.xpos() / sw - 0.5) * 2.0, -1.0, 1.0);
            double ry = Mth.clamp((mc.mouseHandler.ypos() / sh - 0.5) * 2.0, -1.0, 1.0);
            double sx = Math.signum(rx) * Math.pow(Math.abs(rx), 1.35);
            double sy = Math.signum(ry) * Math.pow(Math.abs(ry), 1.35);
            cursorSteerX += (sx - cursorSteerX) * 0.14;
            cursorSteerY += (sy - cursorSteerY) * 0.14;
        }
        Vec3 camPos = basis.worldPoint(
                ConsoleHubLayout.SEATED_EYE_U + 0.08 * lp + cursorSteerX * 0.10,
                ConsoleHubLayout.SEATED_EYE_V + 0.24 + 0.08 * lp,
                ConsoleHubLayout.SEATED_EYE_Y + 0.27 - 0.08 * lp
        );
        float pitch = (float) Mth.lerp(lp, ConsoleHubLayout.SEATED_PITCH_DEG + 7.2 + cursorSteerY * 5.5, 21.0);
        float yaw = side.getOpposite().toYRot() + (float) (cursorSteerX * 7.5 + 5.0 * lp);
        return new CameraRig.Pose(camPos, yaw, pitch, 0.0f);
    }

    @Override
    public double leanFov() {
        if (handLaunchTick > 0) {
            double t = Mth.clamp(handLaunchTick / 12.0, 0.0, 1.0);
            return 60.0 - 7.0 * t;
        }
        return 60.0;
    }

    @Override
    public double handsStiffness() {
        return handLaunchTick > 0 ? 44.0 : super.handsStiffness();
    }

    @Override
    public Vec3[] handsOverride() {
        if (handLaunchTick <= 0) {
            return null;
        }
        double h;
        if (handLaunchTick <= 7) {
            double t = handLaunchTick / 7.0;
            h = 0.08 + 0.11 * Math.sin(t * Math.PI * 0.5);
        } else if (handLaunchTick <= 13) {
            double t = (handLaunchTick - 7) / 6.0;
            h = 0.19 - 0.165 * (t * t);
        } else {
            h = 0.025;
        }
        double targetU = SupercomputerAnimState.isActiveLaunchGravitia() ? ConsoleHubLayout.GRAV_U : ConsoleHubLayout.LAUNCH_U;
        double targetV = SupercomputerAnimState.isActiveLaunchGravitia() ? ConsoleHubLayout.GRAV_V : ConsoleHubLayout.LAUNCH_V;
        Vec3 rightHand = basis.worldPoint(targetU, targetV, ConsoleHubLayout.DECK_Y + h);
        Vec3 leftHand = basis.worldPoint(-0.34, -0.44, ConsoleHubLayout.DECK_Y + 0.03);
        return new Vec3[]{rightHand, leftHand};
    }

    public void startFirstPersonHandLaunch() {
        this.handLaunchTick = 1;
        this.armAnim = 1.0;
        this.launchPressAnim = 0.0;
    }

    @Override
    public Vec3 rest(boolean rightHand) {
        return basis.worldPoint(rightHand ? 0.34 : -0.34, -0.52, ConsoleHubLayout.DECK_Y + 0.025);
    }

    @Override
    public Vec3 handTarget(Vec3 aim, Vec3 shoulder, boolean hasItem, double swing) {
        if (aim.y > pos.getY() + 1.02) {
            Vec3 toAim = aim.subtract(shoulder);
            if (toAim.lengthSqr() > 1.0e-6) {
                return shoulder.add(toAim.normalize().scale(0.32)).add(0.0, -0.14, 0.0);
            }
        }
        Vec3 flat = new Vec3(aim.x - shoulder.x, 0.0, aim.z - shoulder.z);
        if (flat.lengthSqr() < 1e-6) {
            flat = forward();
        } else {
            flat = flat.normalize();
        }
        return aim.add(0.0, 0.055, 0.0).subtract(flat.scale(hasItem ? 0.07 : 0.04));
    }

    @Override
    public Vec3 heldItemPoint(Vec3 aim, Vec3 shoulder) {
        Vec3 flat = new Vec3(aim.x - shoulder.x, 0.0, aim.z - shoulder.z);
        if (flat.lengthSqr() < 1e-6) {
            flat = forward();
        } else {
            flat = flat.normalize();
        }
        return aim.add(flat.scale(0.07)).add(0.0, -0.04, 0.0);
    }

    @Override
    protected Vec3 restPoint(int slotIndex) {
        return basis.worldPoint(
                ConsoleHubLayout.DOCK_U,
                ConsoleHubLayout.DOCK_V,
                ConsoleHubLayout.DECK_Y + 0.016
        );
    }

    @Override
    protected boolean accepts(int slotIndex, ItemStack stack) {
        return slotIndex == 0 && TssBridge.isStellarRemote(stack);
    }

    @Override
    protected int slotFor(ItemStack stack, int preferred) {
        return TssBridge.isStellarRemote(stack) ? 0 : -1;
    }

    @Override
    public boolean showsInventory() {
        return true;
    }

    @Override
    public SoundEvent touchSound() {
        return TssSounds.uiClick();
    }

    @Override
    public Component hint() {
        return Component.translatable("cinematic.control_your_star.hint");
    }

    @Override
    public void clearCursor() {
        this.aim = null;
        this.hoverZone = HoverZone.NONE;
        this.hoverSkillSlot = -1;
        this.hoverTargetRow = -1;
        this.hoverSwatchIdx = -1;
        this.hoverViewportValid = false;
    }

    @Override
    public void updateCursor(boolean overPanel) {
        clearCursor();
        if (overPanel || SceneScreen.editing() != null || menu() == null || moving()) {
            return;
        }
        Vec3[] ray = Picking.cursorRay();
        if (ray == null || ray.length < 2) {
            return;
        }
        PanelHit hit = ConsoleHubLayout.raycast(ray[0], ray[1], basis);
        if (hit == null) {
            return;
        }

        this.aim = hit.worldHit();

        if (panningViewport) {
            PanelPlane centerPlane = ConsoleHubLayout.centerPanel(basis);
            this.hoverLx = WhiteSpaceLayout.panelToLogicalX(centerPlane, hit.px(), WhiteSpaceLayout.CENTER_W);
            this.hoverLy = WhiteSpaceLayout.panelToLogicalY(centerPlane, hit.py(), WhiteSpaceLayout.CENTER_H);
            this.hoverZone = HoverZone.VIEWPORT;
            return;
        }
        if (activeSlider >= 0) {
            PanelPlane rightWing = ConsoleHubLayout.rightWingPanel(basis);
            this.hoverLx = WhiteSpaceLayout.panelToLogicalX(rightWing, hit.px(), WhiteSpaceLayout.RIGHT_W);
            this.hoverLy = WhiteSpaceLayout.panelToLogicalY(rightWing, hit.py(), WhiteSpaceLayout.RIGHT_H);
            this.hoverZone = switch (activeSlider) {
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
                this.hoverLx = WhiteSpaceLayout.panelToLogicalX(centerPlane, hit.px(), WhiteSpaceLayout.CENTER_W);
                this.hoverLy = WhiteSpaceLayout.panelToLogicalY(centerPlane, hit.py(), WhiteSpaceLayout.CENTER_H);
                updateCenterHubCursor(hoverLx, hoverLy);
            }
            case LEFT_WING -> {
                PanelPlane leftWing = ConsoleHubLayout.leftWingPanel(basis);
                this.hoverLx = WhiteSpaceLayout.panelToLogicalX(leftWing, hit.px(), WhiteSpaceLayout.LEFT_W);
                this.hoverLy = WhiteSpaceLayout.panelToLogicalY(leftWing, hit.py(), WhiteSpaceLayout.LEFT_H);
                int totalSkills = ClientConsoleState.getSkills().size();
                this.skillScrollOffset = Mth.clamp(this.skillScrollOffset, 0, Math.max(0, totalSkills - 6));
                int absIdx = WhiteSpaceLayout.hitLeftWing(hoverLx, hoverLy, totalSkills, this.skillScrollOffset);
                if (absIdx >= 0) {
                    this.hoverZone = HoverZone.SKILL_KEY;
                    this.hoverSkillSlot = Mth.clamp(absIdx - this.skillScrollOffset, 0, 5);
                } else {
                    this.hoverZone = HoverZone.LEFT_WING_BG;
                }
            }
            case RIGHT_WING -> {
                PanelPlane rightWing = ConsoleHubLayout.rightWingPanel(basis);
                this.hoverLx = WhiteSpaceLayout.panelToLogicalX(rightWing, hit.px(), WhiteSpaceLayout.RIGHT_W);
                this.hoverLy = WhiteSpaceLayout.panelToLogicalY(rightWing, hit.py(), WhiteSpaceLayout.RIGHT_H);
                updateRightWingCursor(hoverLx, hoverLy);
            }
            case DESK_LEFT -> updateDeskLeftCursor(hit.px(), hit.py());
            case DESK_CENTER -> updateDeskCenterCursor(hit.px(), hit.py());
            case DESK_RIGHT -> updateDeskRightCursor(hit.px(), hit.py());
        }
    }

    private void updateCenterHubCursor(double lx, double ly) {
        CenterHitKind ck = WhiteSpaceLayout.hitCenterHub(lx, ly);
        this.hoverZone = switch (ck) {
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
        List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(pos, getBlockEntity());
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
        this.hoverZone = switch (rh.kind()) {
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
                this.hoverSwatchIdx = rh.index();
                yield HoverZone.COLOR_SWATCH;
            }
            case COLOR_HEX_INPUT -> HoverZone.COLOR_HEX_INPUT;
            case SLIDER_POWER -> HoverZone.SLIDER_POWER;
            case SLIDER_DAMAGE -> HoverZone.SLIDER_DAMAGE;
            case SLIDER_SPEED -> HoverZone.SLIDER_SPEED;
            case SLIDER_WIDTH -> HoverZone.SLIDER_WIDTH;
            case SAVE_WP -> HoverZone.PAD_SAVE_WP;
            case TARGET_SELECT -> {
                this.hoverTargetRow = rh.index();
                yield HoverZone.TARGET_SELECT;
            }
            case TARGET_DELETE -> {
                this.hoverTargetRow = rh.index();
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
                this.hoverZone = HoverZone.PLASMA_CORE;
                return;
            }
            if (lx > splitX && lx <= ConsoleHubLayout.Z1_DOCK_X1 + 0.04) {
                this.hoverZone = HoverZone.REMOTE_DOCK;
                return;
            }
        }
        if (ly > splitY && ly <= ConsoleHubLayout.Z1_REAR_Y1 + 0.045) {
            double split1 = (ConsoleHubLayout.Z1_MODE_X1 + ConsoleHubLayout.Z1_SATCAM_X0) * 0.5;
            double split2 = (ConsoleHubLayout.Z1_SATCAM_X1 + ConsoleHubLayout.Z1_FILMS_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z1_MODE_X0 - 0.035 && lx <= split1) {
                this.hoverZone = HoverZone.REAR_MODE_BTN;
            } else if (lx > split1 && lx <= split2) {
                this.hoverZone = HoverZone.REAR_SATCAM_BTN;
            } else if (lx > split2 && lx <= ConsoleHubLayout.Z1_FILMS_X1 + 0.035) {
                this.hoverZone = HoverZone.REAR_FILMS_BTN;
            }
        }
    }

    private void updateDeskCenterCursor(double lx, double ly) {
        double abortSplitY = (ConsoleHubLayout.Z2_ABORT_Y1 + ConsoleHubLayout.Z2_MID_Y0) * 0.5;
        double rearSplitY = (ConsoleHubLayout.Z2_MID_Y1 + ConsoleHubLayout.Z2_REAR_Y0) * 0.5;
        if (ly >= ConsoleHubLayout.Z2_ABORT_Y0 - 0.045 && ly < abortSplitY
                && lx >= ConsoleHubLayout.Z2_ABORT_X0 - 0.045 && lx <= ConsoleHubLayout.Z2_ABORT_X1 + 0.045) {
            this.hoverZone = HoverZone.ABORT_BTN;
            return;
        }
        if (ly >= abortSplitY && ly < rearSplitY) {
            double split1 = (ConsoleHubLayout.Z2_SAFE_X1 + ConsoleHubLayout.Z2_LAUNCH_X0) * 0.5;
            double split2 = (ConsoleHubLayout.Z2_LAUNCH_X1 + ConsoleHubLayout.Z2_JOG_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z2_SAFE_X0 - 0.04 && lx <= split1) {
                this.hoverZone = HoverZone.SAFETY_COVER;
                return;
            }
            if (lx > split1 && lx <= split2) {
                this.hoverZone = HoverZone.LAUNCH_BTN;
                return;
            }
            if (lx > split2 && lx <= ConsoleHubLayout.Z2_JOG_X1 + 0.04) {
                this.hoverZone = HoverZone.JOG_WHEEL;
                return;
            }
        }
        if (ly >= rearSplitY && ly <= ConsoleHubLayout.Z2_REAR_Y1 + 0.05) {
            double split1 = (ConsoleHubLayout.Z2_BREAK_X1 + ConsoleHubLayout.Z2_ERASE_X0) * 0.5;
            double split2 = (ConsoleHubLayout.Z2_ERASE_X1 + ConsoleHubLayout.Z2_CINEMA_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z2_BREAK_X0 - 0.035 && lx <= split1) {
                this.hoverZone = HoverZone.REAR_BREAK_BTN;
            } else if (lx > split1 && lx <= split2) {
                this.hoverZone = HoverZone.REAR_ERASE_BTN;
            } else if (lx > split2 && lx <= ConsoleHubLayout.Z2_CINEMA_X1 + 0.035) {
                this.hoverZone = HoverZone.REAR_CINEMA_BTN;
            }
        }
    }

    private void updateDeskRightCursor(double lx, double ly) {
        if (ly >= ConsoleHubLayout.Z3_MAIN_Y0 - 0.045 && ly <= ConsoleHubLayout.Z3_MAIN_Y1 + 0.06) {
            double splitX = (ConsoleHubLayout.Z3_KEYPAD_X1 + ConsoleHubLayout.Z3_GRAV_X0) * 0.5;
            if (lx >= ConsoleHubLayout.Z3_KEYPAD_X0 - 0.04 && lx <= splitX) {
                this.hoverZone = HoverZone.KEYPAD_BTN;
                return;
            }
            if (lx > splitX && lx <= ConsoleHubLayout.Z3_GRAV_X1 + 0.04) {
                this.hoverZone = HoverZone.GRAVITIA_BTN;
            }
        }
    }

    private void updateViewportHover(double uNorm, double vNorm) {
        this.hoverNormU = uNorm;
        this.hoverNormV = vNorm;
        if (!live3DMode) {
            int[] hitBlock = LiveTacticalMapRenderer.pickWorldBlock(uNorm, vNorm, targetY);
            this.hoverWorldX = hitBlock[0];
            this.hoverWorldY = hitBlock[1];
            this.hoverWorldZ = hitBlock[2];
            this.hoverIsReal = hitBlock[3] != 0;
            this.hoverViewportValid = true;
            return;
        }
        if (Console3DFeedRenderer.hasSnapshotFor(pos)) {
            int[] hitBlock = Console3DFeedRenderer.pickWorldBlock(uNorm, vNorm);
            if (hitBlock != null) {
                this.hoverWorldX = hitBlock[0];
                this.hoverWorldY = hitBlock[1];
                this.hoverWorldZ = hitBlock[2];
                this.hoverIsReal = true;
                this.hoverViewportValid = true;
                return;
            }
        }
        this.hoverWorldX = (int) Math.round(viewCenterX + (uNorm - 0.5) * 32.0);
        this.hoverWorldZ = (int) Math.round(viewCenterZ + (vNorm - 0.5) * 32.0);
        this.hoverWorldY = targetY;
        this.hoverIsReal = false;
        this.hoverViewportValid = true;
    }

    private ItemStack carriedItem() {
        OrbitalConsoleMenu m = menu();
        return m != null ? m.getCarried() : ItemStack.EMPTY;
    }

    @Override
    protected void act(int button, boolean shift) {
        if (hoverZone == HoverZone.NONE || hoverZone == HoverZone.LEFT_WING_BG || hoverZone == HoverZone.RIGHT_WING_BG) {
            return;
        }

        if (hoverZone == HoverZone.REMOTE_DOCK) {
            ItemStack carried = carriedItem();
            if (carried.isEmpty() || TssBridge.isStellarRemote(carried)) {
                slotClick(0, button, shift);
                playDeskSound(TssSounds.dockInsert(), 0.7f, 1.1f);
            } else {
                deny();
            }
            return;
        }

        if (!carriedItem().isEmpty()) {
            deny();
            return;
        }

        switch (hoverZone) {
            case VIEWPORT -> {
                if (button == 0 && hoverViewportValid) {
                    int nextX = hoverWorldX;
                    int nextY = hoverWorldY;
                    int nextZ = hoverWorldZ;
                    boolean nextAutoY = autoSurfaceY && !hoverIsReal;
                    String label = nextX + ", " + nextY + ", " + nextZ;

                    if (!live3DMode) {
                        List<S2CLive3DPacket.EntityEntry> ents = LiveTacticalMapRenderer.collectVisibleEntities(16);
                        double bestDist = 0.045;
                        for (var eb : ents) {
                            double[] uv = LiveTacticalMapRenderer.projectWorldToViewport(eb.x(), eb.z());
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

                    this.targetX = nextX;
                    this.targetY = nextY;
                    this.targetZ = nextZ;
                    this.autoSurfaceY = nextAutoY;
                    this.targetLocked = true;
                    this.lockedLabel = label;
                    this.lockFlashUntilMs = System.currentTimeMillis() + 900L;
                    pushStateToServer();
                    if (!live3DMode) {
                        LiveTacticalMapRenderer.markDirty();
                    }
                    playDeskSound(TssSounds.confirm(), 0.55f, 1.55f);
                } else if (button == 1) {
                    this.panningViewport = true;
                    this.panStartLx = hoverLx;
                    this.panStartLy = hoverLy;
                    this.panStartCenterX = viewCenterX;
                    this.panStartCenterZ = viewCenterZ;
                }
            }
            case SKILL_KEY -> {
                List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
                int absIdx = this.skillScrollOffset + hoverSkillSlot;
                if (hoverSkillSlot >= 0 && absIdx >= 0 && absIdx < skills.size()) {
                    TssBridge.SkillMetadata sm = skills.get(absIdx);
                    Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sm.index());
                    Minecraft mc = Minecraft.getInstance();
                    if (shift && ClientConsoleState.getRemainingCooldownTicks(sm.index()) > 0
                            && mc != null && mc.player != null
                            && (mc.player.isCreative() || mc.player.hasPermissions(2))) {
                        ModNetwork.sendToServer(new C2SClearCooldownsPacket(pos));
                        playDeskSound(TssSounds.confirm(), 0.55f, 1.4f);
                        return;
                    }
                    if (rimuSkill != null && ClientSkills.locked(rimuSkill)) {
                        Component reason = ClientSkills.lockReason(rimuSkill);
                        ClientConsoleState.showFeedback(false, reason != null
                                ? reason
                                : Component.translatable("message.control_your_star.skill_locked", sm.title()));
                        deny();
                        return;
                    }
                    if (rimuSkill != null) {
                        ClientSkills.select(rimuSkill);
                    }
                    this.selectedSkillIndex = sm.index();
                    Tuning saved = rimuSkill != null ? SkillTuning.of(rimuSkill) : null;
                    if (saved != null) {
                        float maxP = sm.powerEndless() ? Math.max(sm.powerMax(), saved.power()) : sm.powerMax();
                        this.power = Mth.clamp(saved.power(), sm.powerMin(), maxP);
                        this.speed = Mth.clamp(saved.speed(), sm.speedMin(), sm.speedMax());
                        this.beamWidth = sm.hasWidth() ? Mth.clamp(saved.width(), sm.widthMin(), sm.widthMax()) : sm.widthInitial();
                        float[] steps = sm.damageSteps();
                        if (steps != null && steps.length > 0) {
                            this.damage = steps[bestDamageStepIndex(sm, saved.damage())];
                        }
                    } else {
                        this.power = sm.powerInitial();
                        this.speed = sm.speedInitial();
                        this.beamWidth = sm.widthInitial();
                        float[] steps = sm.damageSteps();
                        if (steps != null && steps.length > 0) {
                            this.damage = steps[Math.min(1, steps.length - 1)];
                        }
                    }
                    if (!sm.erasureAllowed()) {
                        this.eraseAll = false;
                    }
                    this.color = ClientRimulibIntegration.resolveSkillColor(sm.index(), sm.color());
                    this.gravitiaConfirmPending = false;
                    if (sm.selectWarning() != null && !sm.selectWarning().isBlank()) {
                        ClientConsoleState.showFeedback(false, Component.translatable(sm.selectWarning()));
                    }
                    pushStateToServer();
                    playDeskSound(TssSounds.error(), 0.6f, 1.25f);
                }
            }
            case PAD_X -> SceneScreen.edit(Integer.toString(targetX), 10, val -> {
                try {
                    this.targetX = Integer.parseInt(val.trim());
                    this.viewCenterX = this.targetX;
                    pushStateToServer();
                    requestActiveFeed(true);
                } catch (NumberFormatException ignored) {
                    deny();
                }
            });
            case PAD_Y -> {
                if (button == 1 || shift) {
                    this.autoSurfaceY = !this.autoSurfaceY;
                    pushStateToServer();
                    playDeskSound(TssSounds.uiClick(), 0.5f, 1.3f);
                } else {
                    SceneScreen.edit(Integer.toString(targetY), 6, val -> {
                        try {
                            this.targetY = Mth.clamp(Integer.parseInt(val.trim()), minBuildY(), maxBuildY());
                            this.autoSurfaceY = false;
                            pushStateToServer();
                        } catch (NumberFormatException ignored) {
                            deny();
                        }
                    });
                }
            }
            case PAD_Z -> SceneScreen.edit(Integer.toString(targetZ), 10, val -> {
                try {
                    this.targetZ = Integer.parseInt(val.trim());
                    this.viewCenterZ = this.targetZ;
                    pushStateToServer();
                    requestActiveFeed(true);
                } catch (NumberFormatException ignored) {
                    deny();
                }
            });
            case PAD_RECON_CENTER -> {
                this.viewCenterX = this.targetX;
                this.viewCenterZ = this.targetZ;
                if (live3DMode) {
                    requestActiveFeed(true);
                } else {
                    LiveTacticalMapRenderer.requestUpdate(pos, viewCenterX, viewCenterZ);
                    LiveTacticalMapRenderer.markDirty();
                    if (LiveTacticalMapRenderer.needsServerFallback()) {
                        requestMapTileForCurrentZoom(false);
                    }
                }
                playDeskSound(TssSounds.scanLock(), 0.5f, 1.6f);
            }
            case PAD_LIVE_3D_REFRESH -> {
                this.live3DMode = !this.live3DMode;
                if (this.live3DMode) {
                    requestLive3DSnapshot((int) Math.round(viewCenterX), (int) Math.round(viewCenterZ));
                } else {
                    LiveTacticalMapRenderer.markDirty();
                    LiveTacticalMapRenderer.requestUpdate(pos, viewCenterX, viewCenterZ);
                }
                playDeskSound(TssSounds.scanLock(), 0.55f, this.live3DMode ? 1.45f : 1.15f);
            }
            case PAD_ZOOM_OUT -> {
                if (live3DMode) {
                    SatCamPipRenderer.adjustZoom(-0.25f);
                    Console3DFeedRenderer.adjustZoom(-0.25f);
                } else {
                    LiveTacticalMapRenderer.adjustZoomFactor(0.75f);
                }
                playDeskSound(TssSounds.uiClick(), 0.45f, 0.9f);
            }
            case PAD_ZOOM_IN -> {
                if (live3DMode) {
                    SatCamPipRenderer.adjustZoom(0.25f);
                    Console3DFeedRenderer.adjustZoom(0.25f);
                } else {
                    LiveTacticalMapRenderer.adjustZoomFactor(1.3333f);
                }
                playDeskSound(TssSounds.uiClick(), 0.45f, 1.35f);
            }
            case PAD_SAT_CAM -> {
                pushStateToServer();
                playDeskSound(TssSounds.scanLock(), 0.6f, 1.5f);
                ClientSatelliteCamera.requestEnter(
                        pos, (int) Math.round(viewCenterX), targetY, (int) Math.round(viewCenterZ),
                        autoSurfaceY, true, SatCamPipRenderer.getTargetZoom());
            }
            case PAD_SAVE_WP -> SceneScreen.edit("Target " + targetX + "," + targetZ, SavedWaypoint.MAX_NAME_LENGTH, name -> {
                String clean = SavedWaypoint.sanitizeName(name);
                ModNetwork.sendToServer(new C2SManageWaypointPacket(
                        pos,
                        C2SManageWaypointPacket.Action.ADD,
                        new SavedWaypoint(clean, targetX, targetY, targetZ, autoSurfaceY, currentDimensionId())
                ));
                playDeskSound(TssSounds.confirm(), 0.5f, 1.4f);
            });
            case RESET_TUNING -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null) {
                    Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sk.index());
                    if (rimuSkill != null) {
                        SkillTuning.reset(rimuSkill);
                        SkillColors.reset(rimuSkill);
                        SkillTuning.flush();
                    }
                    this.power = sk.powerInitial();
                    this.speed = sk.speedInitial();
                    this.beamWidth = sk.widthInitial();
                    float[] steps = sk.damageSteps();
                    if (steps != null && steps.length > 0) {
                        this.damage = steps[Math.min(1, steps.length - 1)];
                    }
                    this.eraseAll = false;
                    this.color = ClientRimulibIntegration.resolveSkillColor(sk.index(), sk.color());
                    pushStateToServer();
                    ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.tuning_reset", sk.title()));
                    playDeskSound(TssSounds.uiClick(), 0.55f, 1.35f);
                }
            }
            case RANGE_VALUE_INPUT -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && sk.powerSliders()) {
                    SceneScreen.edit(String.format(Locale.ROOT, "%.2f", power), 12, val -> {
                        try {
                            float parsed = Float.parseFloat(val.trim());
                            float maxP = sk.powerEndless() ? Math.max(sk.powerMax(), 100000.0f) : sk.powerMax();
                            this.power = Mth.clamp(parsed, sk.powerMin(), maxP);
                            syncTuningToRimulib(sk);
                            pushStateToServer();
                            playDeskSound(TssSounds.confirm(), 0.5f, 1.4f);
                        } catch (NumberFormatException ignored) {
                            deny();
                        }
                    });
                }
            }
            case RANGE_MINUS -> adjustRangeStep(-1);
            case RANGE_PLUS -> adjustRangeStep(1);
            case TOGGLE_BREAK_BLOCKS -> {
                this.breakBlocks = !this.breakBlocks;
                pushStateToServer();
                playDeskSound(TssSounds.switchToggle(), 0.55f, breakBlocks ? 1.2f : 0.85f);
            }
            case TOGGLE_ERASE_ALL -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.erasureAllowed()) {
                    ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.erasure_disabled"));
                    deny();
                    return;
                }
                this.eraseAll = !this.eraseAll;
                pushStateToServer();
                playDeskSound(TssSounds.error(), 0.6f, eraseAll ? 1.4f : 0.9f);
            }
            case TOGGLE_FILMS_ALL -> {
                this.filmsForAll = !this.filmsForAll;
                CutsceneDirector.setEveryone(this.filmsForAll);
                pushStateToServer();
                ClientConsoleState.showFeedback(true, Component.translatable(
                        this.filmsForAll ? "message.control_your_star.films_all_on" : "message.control_your_star.films_all_self"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, this.filmsForAll ? 1.3f : 0.95f);
            }
            case TOGGLE_CUTSCENE -> {
                boolean next = !ClientRimulibIntegration.isConsoleCutscenesEnabled();
                ClientRimulibIntegration.setConsoleCutscenesEnabled(next);
                ClientConsoleState.showFeedback(true, Component.translatable(
                        next ? "message.control_your_star.cutscene_on" : "message.control_your_star.cutscene_off"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, next ? 1.3f : 0.9f);
            }
            case TOGGLE_PHOTOSENSITIVE -> {
                boolean next = !ClientRimulibIntegration.isPhotosensitiveMode();
                ClientRimulibIntegration.setPhotosensitiveMode(next);
                ClientConsoleState.showFeedback(true, Component.translatable(
                        next ? "message.control_your_star.photosensitive_on" : "message.control_your_star.photosensitive_off"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, next ? 1.3f : 0.9f);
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
            }
            case TOGGLE_COOLDOWN -> {
                if (button == 1 || shift) {
                    ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            ClientConsoleState.isPolicyPerSkillScope(),
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            ClientConsoleState.isPolicyApplyInCreative(),
                            true
                    ));
                    playDeskSound(TssSounds.confirm(), 0.55f, 1.35f);
                } else {
                    SceneScreen.edit(Integer.toString(ClientConsoleState.getPolicyCooldownSeconds()), 5, val -> {
                        try {
                            int secs = ModConfig.clampCooldownSeconds(Integer.parseInt(val.trim()));
                            ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                                    secs,
                                    ClientConsoleState.isPolicyPerSkillScope(),
                                    ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                                    ClientConsoleState.isPolicyApplyInCreative(),
                                    false
                            ));
                            playDeskSound(TssSounds.confirm(), 0.5f, 1.4f);
                        } catch (NumberFormatException ignored) {
                            deny();
                        }
                    });
                }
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
            }
            case COLOR_SWATCH -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && sk.colorPicker() && hoverSwatchIdx >= 0 && hoverSwatchIdx < SkillColors.PRESETS.length) {
                    int rgb = SkillColors.PRESETS[hoverSwatchIdx] & 0x00FFFFFF;
                    this.color = 0xFF000000 | rgb;
                    Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sk.index());
                    if (rimuSkill != null) {
                        MenuApi.setColor(rimuSkill, rgb);
                    }
                    pushStateToServer();
                    playDeskSound(TssSounds.uiClick(), 0.5f, 1.3f);
                }
            }
            case COLOR_HEX_INPUT -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && sk.colorPicker()) {
                    SceneScreen.edit(String.format(Locale.ROOT, "#%06X", color & 0x00FFFFFF), 7, val -> {
                        try {
                            String raw = val.trim();
                            if (raw.startsWith("#")) {
                                raw = raw.substring(1);
                            }
                            if (raw.length() == 6) {
                                int rgb = Integer.parseInt(raw, 16) & 0x00FFFFFF;
                                this.color = 0xFF000000 | rgb;
                                Skill rimu = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sk.index());
                                if (rimu != null) {
                                    MenuApi.setColor(rimu, rgb);
                                }
                                pushStateToServer();
                                playDeskSound(TssSounds.confirm(), 0.5f, 1.4f);
                            } else {
                                deny();
                            }
                        } catch (NumberFormatException ignored) {
                            deny();
                        }
                    });
                }
            }
            case SLIDER_POWER -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.powerSliders()) {
                    return;
                }
                if (button == 1) {
                    if (sk != null) {
                        this.power = sk.powerInitial();
                        syncTuningToRimulib(sk);
                        pushStateToServer();
                        playDeskSound(TssSounds.uiClick(), 0.5f, 1.35f);
                    }
                } else {
                    this.activeSlider = 0;
                    applySliderAt(0, hoverLx);
                    pushStateToServer();
                }
            }
            case SLIDER_DAMAGE -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.powerSliders()) {
                    return;
                }
                this.activeSlider = 1;
                applySliderAt(1, hoverLx);
                pushStateToServer();
            }
            case SLIDER_SPEED -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.speedSlider()) {
                    return;
                }
                this.activeSlider = 2;
                applySliderAt(2, hoverLx);
                pushStateToServer();
            }
            case SLIDER_WIDTH -> {
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk == null || !sk.hasWidth()) {
                    return;
                }
                this.activeSlider = 3;
                applySliderAt(3, hoverLx);
                pushStateToServer();
            }
            case TARGET_SELECT -> selectTargetRow(hoverTargetRow);
            case TARGET_DELETE -> deleteTargetRow(hoverTargetRow);
            case PLASMA_CORE -> {
                boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(dockedRemoteStack());
                String key = armed
                        ? "message.control_your_star.plasma_overdrive"
                        : (hasRemote ? "message.control_your_star.plasma_online" : "message.control_your_star.plasma_standby");
                ClientConsoleState.showFeedback(true, Component.translatable(key));
                playDeskSound(TssSounds.switchToggle(), 0.55f, armed ? 1.45f : 1.05f);
            }
            case KEYPAD_BTN -> {
                SupercomputerAnimState.triggerKeypadPress(pos);
                if (button == 1) {
                    this.targetX = pos.getX();
                    this.targetZ = pos.getZ();
                    this.autoSurfaceY = true;
                    this.viewCenterX = this.targetX;
                    this.viewCenterZ = this.targetZ;
                    this.targetLocked = true;
                    this.lockedLabel = "Console Origin";
                    this.lockFlashUntilMs = System.currentTimeMillis() + 500L;
                    pushStateToServer();
                    if (!live3DMode) {
                        LiveTacticalMapRenderer.requestUpdate(pos, viewCenterX, viewCenterZ);
                        LiveTacticalMapRenderer.markDirty();
                    }
                    ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.target_reset"));
                    playDeskSound(TssSounds.scanLock(), 0.55f, 1.45f);
                } else {
                    SceneScreen.edit(Integer.toString(targetX), 10, val -> {
                        try {
                            this.targetX = Integer.parseInt(val.trim());
                            this.viewCenterX = this.targetX;
                            pushStateToServer();
                            requestActiveFeed(true);
                        } catch (NumberFormatException ignored) {
                            deny();
                        }
                    });
                    playDeskSound(TssSounds.uiClick(), 0.55f, 1.25f);
                }
            }
            case SAFETY_COVER -> {
                this.armed = !this.armed;
                this.gravitiaConfirmPending = false;
                pushStateToServer();
                SupercomputerAnimState.triggerHandAction(pos, SupercomputerAnimState.HandAction.FLIP_SAFETY, 14);
                playDeskSound(TssSounds.safetyArm(), 0.8f, armed ? 1.1f : 0.85f);
            }
            case LAUNCH_BTN -> {
                boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(dockedRemoteStack());
                if (hasRemote && !armed) {
                    this.armed = true;
                    this.gravitiaConfirmPending = false;
                    pushStateToServer();
                    SupercomputerAnimState.triggerHandAction(pos, SupercomputerAnimState.HandAction.FLIP_SAFETY, 14);
                    playDeskSound(TssSounds.safetyArm(), 0.8f, 1.1f);
                    return;
                }
                triggerLaunch();
            }
            case GRAVITIA_BTN -> triggerGravitiaLaunch();
            case JOG_WHEEL -> {
                adjustRangeStep(button == 1 ? -1 : 1);
                playDeskSound(TssSounds.uiClick(), 0.45f, button == 1 ? 1.0f : 1.3f);
            }
            case ABORT_BTN -> {
                ClientRimulibIntegration.stopActiveCutscene();
                ModNetwork.sendToServer(new C2SAbortStrikesPacket(pos));
                this.launchPressAnim = 1.0;
                SupercomputerAnimState.triggerAbortPress(pos);
                SupercomputerAnimState.triggerHandAction(pos, SupercomputerAnimState.HandAction.PRESS_ABORT, 14);
                playDeskSound(TssSounds.abort(), 0.7f, 0.8f);
            }
            case REAR_MODE_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(0);
                SupercomputerAnimState.triggerRearSwitchPress(pos, uv[0], uv[1]);
                this.live3DMode = !this.live3DMode;
                if (this.live3DMode) {
                    requestLive3DSnapshot((int) Math.round(viewCenterX), (int) Math.round(viewCenterZ));
                } else {
                    LiveTacticalMapRenderer.markDirty();
                    LiveTacticalMapRenderer.requestUpdate(pos, viewCenterX, viewCenterZ);
                }
                playDeskSound(TssSounds.scanLock(), 0.55f, this.live3DMode ? 1.45f : 1.15f);
            }
            case REAR_BREAK_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(1);
                SupercomputerAnimState.triggerRearSwitchPress(pos, uv[0], uv[1]);
                this.breakBlocks = !this.breakBlocks;
                pushStateToServer();
                playDeskSound(TssSounds.switchToggle(), 0.65f, breakBlocks ? 1.2f : 0.8f);
            }
            case REAR_ERASE_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(2);
                SupercomputerAnimState.triggerRearSwitchPress(pos, uv[0], uv[1]);
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
                if (sk != null && !sk.erasureAllowed()) {
                    ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.erasure_disabled"));
                    deny();
                    return;
                }
                this.eraseAll = !this.eraseAll;
                pushStateToServer();
                playDeskSound(TssSounds.error(), 0.65f, eraseAll ? 1.4f : 0.9f);
            }
            case REAR_FILMS_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(3);
                SupercomputerAnimState.triggerRearSwitchPress(pos, uv[0], uv[1]);
                this.filmsForAll = !this.filmsForAll;
                CutsceneDirector.setEveryone(this.filmsForAll);
                pushStateToServer();
                ClientConsoleState.showFeedback(true, Component.translatable(
                        this.filmsForAll ? "message.control_your_star.films_all_on" : "message.control_your_star.films_all_self"));
                playDeskSound(TssSounds.switchToggle(), 0.55f, this.filmsForAll ? 1.3f : 0.95f);
            }
            case REAR_CINEMA_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(4);
                SupercomputerAnimState.triggerRearSwitchPress(pos, uv[0], uv[1]);
                boolean next = !ClientRimulibIntegration.isConsoleCutscenesEnabled();
                ClientRimulibIntegration.setConsoleCutscenesEnabled(next);
                ClientConsoleState.showFeedback(true, Component.translatable(
                        next ? "message.control_your_star.cutscene_on" : "message.control_your_star.cutscene_off"));
                playDeskSound(TssSounds.switchToggle(), 0.72f, next ? 1.08f : 0.90f);
            }
            case REAR_SATCAM_BTN -> {
                double[] uv = ConsoleHubLayout.rearSwitchWorldUV(5);
                SupercomputerAnimState.triggerRearSwitchPress(pos, uv[0], uv[1]);
                if (button == 1) {
                    playDeskSound(TssSounds.uiClick(), 0.5f, 1.2f);
                    CinematicCompat.dropActiveScene();
                    MenuApi.open();
                } else {
                    pushStateToServer();
                    playDeskSound(TssSounds.scanLock(), 0.6f, 1.5f);
                    ClientSatelliteCamera.requestEnter(
                            pos, (int) Math.round(viewCenterX), targetY, (int) Math.round(viewCenterZ),
                            autoSurfaceY, true, SatCamPipRenderer.getTargetZoom());
                }
            }
            default -> {
            }
        }
    }

    private void selectTargetRow(int visibleRow) {
        List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(pos, getBlockEntity());
        int idx = clampTargetOffset(entries.size()) + visibleRow;
        if (idx < 0 || idx >= entries.size()) return;
        TargetEntry entry = entries.get(idx);
        this.targetX = entry.x();
        this.targetY = entry.y();
        this.targetZ = entry.z();
        this.autoSurfaceY = entry.autoY();
        this.viewCenterX = entry.x();
        this.viewCenterZ = entry.z();
        this.targetLocked = true;
        this.lockedLabel = entry.name() + " (" + entry.x() + ", " + entry.z() + ")";
        this.lockFlashUntilMs = System.currentTimeMillis() + 900L;
        if (entry.waypoint() != null) {
            ModNetwork.sendToServer(new C2SManageWaypointPacket(pos, C2SManageWaypointPacket.Action.SELECT, entry.waypoint()));
        } else {
            pushStateToServer();
        }
        requestActiveFeed(true);
        playDeskSound(TssSounds.confirm(), 0.55f, 1.35f);
    }

    private void deleteTargetRow(int visibleRow) {
        List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(pos, getBlockEntity());
        int idx = clampTargetOffset(entries.size()) + visibleRow;
        if (idx < 0 || idx >= entries.size()) return;
        TargetEntry entry = entries.get(idx);
        if (entry.deletable()) {
            ModNetwork.sendToServer(new C2SManageWaypointPacket(pos, C2SManageWaypointPacket.Action.REMOVE, entry.waypoint()));
            playDeskSound(TssSounds.error(), 0.5f, 0.75f);
        }
    }

    private int clampTargetOffset(int totalEntries) {
        int maxOff = Math.max(0, totalEntries - WhiteSpaceLayout.TARGET_VISIBLE_ROWS);
        targetScrollOffset = Mth.clamp(targetScrollOffset, 0, maxOff);
        return targetScrollOffset;
    }

    private int minBuildY() {
        Minecraft mc = Minecraft.getInstance();
        return (mc != null && mc.level != null) ? mc.level.getMinBuildHeight() : -64;
    }

    private int maxBuildY() {
        Minecraft mc = Minecraft.getInstance();
        return (mc != null && mc.level != null) ? (mc.level.getMaxBuildHeight() - 1) : 320;
    }

    private String currentDimensionId() {
        Minecraft mc = Minecraft.getInstance();
        return (mc != null && mc.level != null)
                ? mc.level.dimension().location().toString()
                : "minecraft:overworld";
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

    private void requestActiveFeed(boolean liveRecon) {
        if (live3DMode) {
            requestLive3DSnapshot((int) Math.round(viewCenterX), (int) Math.round(viewCenterZ));
        } else {
            LiveTacticalMapRenderer.requestUpdate(pos, viewCenterX, viewCenterZ);
            if (LiveTacticalMapRenderer.needsServerFallback()) {
                requestMapTileForCurrentZoom(liveRecon);
            }
        }
    }

    private void requestMapTileForCurrentZoom(boolean liveRecon) {
        int scale = MapMath.clampScale(Mth.clamp((int) Math.round(LiveTacticalMapRenderer.worldSpanX() / MapMath.TILE_SIZE), 1, 8));
        int cx = (int) Math.round(viewCenterX);
        int cz = (int) Math.round(viewCenterZ);
        this.lastMapReqX = cx;
        this.lastMapReqZ = cz;
        this.lastMapReqScale = scale;
        this.lastMapReqMs = System.currentTimeMillis();
        requestMapTile(cx, cz, scale, liveRecon);
    }

    private void adjustRangeStep(int dir) {
        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (skill == null || !skill.powerSliders()) {
            return;
        }
        this.power = skill.stepPower(this.power, dir);
        syncTuningToRimulib(skill);
        pushStateToServer();
        playDeskSound(TssSounds.dialTick(), 0.45f, dir > 0 ? 1.3f : 0.95f);
    }

    private void triggerLaunch() {
        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(dockedRemoteStack());
        if (!hasRemote) {
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.missing_remote"));
            deny();
            return;
        }
        if (skill == null || !armed) {
            deny();
            return;
        }

        boolean confirmGrav = false;
        if (skill.isGravitia()) {
            if (!ClientConsoleState.isAllowGravitia()) {
                deny();
                return;
            }
            long now = System.currentTimeMillis();
            if (!gravitiaConfirmPending || now > gravitiaConfirmUntilMs) {
                gravitiaConfirmPending = true;
                gravitiaConfirmUntilMs = now + 5000L;
                playDeskSound(TssSounds.gravitiaHatch(), 0.8f, 0.7f);
                return;
            }
            confirmGrav = true;
            gravitiaConfirmPending = false;
        }

        SupercomputerAnimState.setActiveLaunchIsGravitia(skill.isGravitia());
        SupercomputerAnimState.triggerHandAction(pos,
                skill.isGravitia() ? SupercomputerAnimState.HandAction.PRESS_GRAVITIA : SupercomputerAnimState.HandAction.PRESS_LAUNCH, 18);
        boolean cutscenesOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
        if (!cutscenesOn) {
            SupercomputerAnimState.triggerLaunchShockwave(pos, skill.isGravitia());
            SupercomputerAnimState.triggerPostLaunchCooldown(pos);
            ClientLaunchCutscene.armSilentLaunchSuppression(12_000L);
            CutsceneDirector.setEnabled(false);
            playDeskSound(TssSounds.safetyArm(), 0.65f, 1.35f);
        }
        pushStateToServer();
        ModNetwork.sendToServer(new C2SFireStrikePacket(pos, confirmGrav, true, cutscenesOn, false));
    }

    private void triggerGravitiaLaunch() {
        boolean hasRemote = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(dockedRemoteStack());
        if (!hasRemote) {
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.missing_remote"));
            deny();
            return;
        }
        if (!ClientConsoleState.isAllowGravitia()) {
            deny();
            return;
        }
        long now = System.currentTimeMillis();
        if (!armed) {
            this.armed = true;
            this.gravitiaConfirmPending = true;
            this.gravitiaConfirmUntilMs = now + 5000L;
            pushStateToServer();
            SupercomputerAnimState.triggerHandAction(pos, SupercomputerAnimState.HandAction.OPEN_GRAVITIA, 16);
            SupercomputerAnimState.spawnGravitiaBurst(pos);
            playDeskSound(TssSounds.gravitiaHatch(), 0.8f, 0.85f);
            return;
        }
        if (!gravitiaConfirmPending || now > gravitiaConfirmUntilMs) {
            gravitiaConfirmPending = true;
            gravitiaConfirmUntilMs = now + 5000L;
            SupercomputerAnimState.triggerHandAction(pos, SupercomputerAnimState.HandAction.OPEN_GRAVITIA, 14);
            SupercomputerAnimState.spawnGravitiaBurst(pos);
            playDeskSound(TssSounds.gravitiaHatch(), 0.85f, 1.05f);
            return;
        }
        gravitiaConfirmPending = false;
        SupercomputerAnimState.setActiveLaunchIsGravitia(true);
        SupercomputerAnimState.triggerHandAction(pos, SupercomputerAnimState.HandAction.PRESS_GRAVITIA, 18);
        boolean cutscenesOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
        if (!cutscenesOn) {
            SupercomputerAnimState.triggerLaunchShockwave(pos, true);
            SupercomputerAnimState.triggerPostLaunchCooldown(pos);
            ClientLaunchCutscene.armSilentLaunchSuppression(12_000L);
            CutsceneDirector.setEnabled(false);
            playDeskSound(TssSounds.safetyArm(), 0.75f, 1.4f);
        }
        pushStateToServer();
        ModNetwork.sendToServer(new C2SFireStrikePacket(pos, true, true, cutscenesOn, true));
    }

    private void applySliderAt(int sliderIdx, double lx) {
        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (skill == null) return;
        float t = WhiteSpaceLayout.sliderNormFromLogicalX(lx);
        switch (sliderIdx) {
            case 0 -> {
                if (skill.powerSliders()) {
                    this.power = skill.powerFromPosition(t);
                }
            }
            case 1 -> {
                float[] steps = skill.damageSteps();
                if (skill.powerSliders() && steps != null && steps.length > 0) {
                    int idx = Mth.clamp(Math.round(t * (steps.length - 1)), 0, steps.length - 1);
                    this.damage = steps[idx];
                }
            }
            case 2 -> {
                if (skill.speedSlider()) {
                    this.speed = skill.speedMin() + t * (skill.speedMax() - skill.speedMin());
                }
            }
            case 3 -> {
                if (skill.hasWidth()) {
                    this.beamWidth = skill.widthMin() + t * (skill.widthMax() - skill.widthMin());
                }
            }
            default -> {
            }
        }
        syncTuningToRimulib(skill);
    }

    @Override
    public void drag(int button) {
        if (panningViewport && button == 1) {
            PanelPlane centerPlane = ConsoleHubLayout.centerPanel(basis);
            Vec3 hit = Picking.cursorOnPlane(centerPlane.center(), centerPlane.normal());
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
                        LiveTacticalMapRenderer.requestUpdate(pos, viewCenterX, viewCenterZ);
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
                        long now = System.currentTimeMillis();
                        if (now - lastPanRequestMs > 160L) {
                            lastPanRequestMs = now;
                            requestActiveFeed(false);
                        }
                    }
                }
            }
        } else if (activeSlider >= 0 && button == 0) {
            PanelPlane rightWing = ConsoleHubLayout.rightWingPanel(basis);
            Vec3 hit = Picking.cursorOnPlane(rightWing.center(), rightWing.normal());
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
        }
    }

    @Override
    public void release(int button) {
        if (panningViewport && button == 1) {
            panningViewport = false;
            if (!live3DMode) {
                if (LiveTacticalMapRenderer.needsServerFallback()) {
                    requestMapTileForCurrentZoom(false);
                }
            } else {
                requestActiveFeed(true);
            }
        }
        if (activeSlider >= 0 && button == 0) {
            activeSlider = -1;
            syncTuningToRimulib(ClientConsoleState.findSkillByIndex(selectedSkillIndex));
            pushStateToServer();
        }
    }

    @Override
    public void scroll(double delta) {
        if (delta == 0.0) return;
        if (hoverZone == HoverZone.SKILL_KEY || hoverZone == HoverZone.LEFT_WING_BG) {
            int maxOff = Math.max(0, ClientConsoleState.getSkills().size() - 6);
            skillScrollOffset = Mth.clamp(skillScrollOffset + (delta < 0 ? 1 : -1), 0, maxOff);
        } else if (hoverZone == HoverZone.VIEWPORT) {
            if (live3DMode) {
                SatCamPipRenderer.adjustZoom(delta > 0 ? 0.22f : -0.22f);
                Console3DFeedRenderer.adjustZoom(delta > 0 ? 0.22f : -0.22f);
            } else {
                LiveTacticalMapRenderer.adjustZoomFactor(delta > 0 ? 1.22f : 0.82f);
            }
            playDeskSound(TssSounds.dialTick(), 0.4f, delta > 0 ? 1.3f : 0.9f);
        } else if (hoverZone == HoverZone.SLIDER_POWER || hoverZone == HoverZone.JOG_WHEEL
                || hoverZone == HoverZone.SLIDER_DAMAGE
                || hoverZone == HoverZone.SLIDER_SPEED || hoverZone == HoverZone.SLIDER_WIDTH) {
            TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
            if (skill == null) return;
            int dir = delta > 0 ? 1 : -1;
            if ((hoverZone == HoverZone.SLIDER_POWER || hoverZone == HoverZone.JOG_WHEEL) && skill.powerSliders()) {
                this.power = skill.stepPower(this.power, dir);
            } else if (hoverZone == HoverZone.SLIDER_DAMAGE && skill.powerSliders()) {
                float[] steps = skill.damageSteps();
                if (steps != null && steps.length > 0) {
                    int best = bestDamageStepIndex(skill, this.damage);
                    this.damage = steps[Mth.clamp(best + dir, 0, steps.length - 1)];
                }
            } else if (hoverZone == HoverZone.SLIDER_SPEED && skill.speedSlider()) {
                float step = (skill.speedMax() - skill.speedMin()) * 0.05f;
                this.speed = Mth.clamp(this.speed + dir * step, skill.speedMin(), skill.speedMax());
            } else if (hoverZone == HoverZone.SLIDER_WIDTH && skill.hasWidth()) {
                float step = (skill.widthMax() - skill.widthMin()) * 0.05f;
                this.beamWidth = Mth.clamp(this.beamWidth + dir * step, skill.widthMin(), skill.widthMax());
            }
            syncTuningToRimulib(skill);
            pushStateToServer();
        } else if (hoverZone == HoverZone.TARGET_SELECT || hoverZone == HoverZone.TARGET_DELETE || hoverZone == HoverZone.RIGHT_WING_BG) {
            int total = WhiteSpaceHubPanels.buildTargetDirectory(pos, getBlockEntity()).size();
            int maxOff = Math.max(0, total - WhiteSpaceLayout.TARGET_VISIBLE_ROWS);
            targetScrollOffset = Mth.clamp(targetScrollOffset + (delta < 0 ? 1 : -1), 0, maxOff);
        }
    }

    private void playDeskSound(SoundEvent sound, float vol, float pitch) {
        if (sound == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            mc.level.playLocalSound(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, sound, SoundSource.BLOCKS, vol, pitch, false);
        }
    }


    @Override
    public void tick() {
        super.tick();
        tickCounter++;
        int sv = ClientConsoleState.getSyncVersion();
        if (sv != lastSyncVersion && !panningViewport && activeSlider < 0 && System.currentTimeMillis() >= ignoreSyncUntilMs) {
            lastSyncVersion = sv;
            pullFromBlockEntity();
        }

        for (int i = 0; i < cardHoverSprings.length; i++) {
            float targetSpring = (hoverZone == HoverZone.SKILL_KEY && hoverSkillSlot == i) ? 1.0f : 0.0f;
            cardHoverSprings[i] += (targetSpring - cardHoverSprings[i]) * 0.35f;
        }

        double targetArm = armed ? 1.0 : 0.0;
        armAnim += (targetArm - armAnim) * 0.3;

        if (handLaunchTick > 0) {
            handLaunchTick++;
            if (handLaunchTick >= 8 && handLaunchTick <= 13) {
                launchPressAnim = Mth.clamp((handLaunchTick - 7) / 6.0, 0.0, 1.0);
            } else if (handLaunchTick > 13) {
                launchPressAnim = 1.0;
            }
            if (handLaunchTick == 12) {
                this.kickAt = Scene.clock();
                this.flashAt = Scene.clock();
                this.flashArgb = 0xFFEF4444;
                playDeskSound(TssSounds.launchPress(), 0.85f, 1.25f);
                playDeskSound(TssSounds.scanLock(), 0.7f, 1.7f);
            }
        } else {
            launchPressAnim = Math.max(0.0, launchPressAnim - 0.12);
        }

        if (gravitiaConfirmPending && System.currentTimeMillis() > gravitiaConfirmUntilMs) {
            gravitiaConfirmPending = false;
        }

        if (live3DMode) {
            int cx = (int) Math.round(viewCenterX);
            int cz = (int) Math.round(viewCenterZ);
            Console3DFeedRenderer.requestUpdate(pos, cx, cz);
            if (tickCounter % 10 == 0 && !panningViewport && Console3DFeedRenderer.needsServerFallback()) {
                ModNetwork.sendToServer(new C2SRequestLive3DPacket(pos, cx, cz));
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
            ModNetwork.sendToServer(new C2SRequestConsoleSyncPacket(pos));
        }
    }

    @Override
    public double cameraKick() {
        double dt = Scene.clock() - kickAt;
        if (dt < 0 || dt > 0.35) return 0.0;
        return Math.sin((dt / 0.35) * Math.PI) * 0.55;
    }

    @Override
    public double flash() {
        double dt = Scene.clock() - flashAt;
        if (dt < 0 || dt > 0.25) return 0.0;
        return 1.0 - (dt / 0.25);
    }

    @Override
    public int flashColor() {
        return flashArgb;
    }

    private ItemStack dockedRemoteStack() {
        ItemStack s = slot(0);
        if (!s.isEmpty()) {
            return s;
        }
        OrbitalConsoleBlockEntity be = getBlockEntity();
        return be != null ? be.getRemoteInventory().getStackInSlot(0) : ItemStack.EMPTY;
    }

    private int getHoveredRearIndex() {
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

    @Override
    public void renderScene(PoseStack poseStack, MultiBufferSource buffer, Camera camera, int light) {
        Vec3 camPos = camera.getPosition();

        ItemStack docked = dockedRemoteStack();
        boolean remoteOk = TssBridge.isStellarRemote(docked);
        SupercomputerAnimState.observeRemoteState(pos, remoteOk, true);
        SupercomputerAnimState.observeConsoleContext(
                pos, armed, ClientConsoleState.isAllowGravitia(),
                hoverZone == HoverZone.REMOTE_DOCK, hoverZone == HoverZone.GRAVITIA_BTN,
                gravitiaConfirmPending, docked
        );
        SupercomputerAnimState.Entry anim = SupercomputerAnimState.getOrCreate(pos);
        float pt = Minecraft.getInstance().getFrameTime();
        float uplinkIntensity = ClientLaunchCutscene.getUplinkBeamIntensity(pos, pt);
        float dockAnim = SupercomputerAnimState.lerpDockAnim(anim, pt);
        float dockBayOpen = SupercomputerAnimState.lerpDockBayOpen(anim, pt);
        float dockInsertProg = SupercomputerAnimState.getDockInsertProgress(anim, pt);
        float gravHatchAnim = SupercomputerAnimState.lerpGravHatchAnim(anim, pt);
        float abortPressAnim = SupercomputerAnimState.lerpAbortPressAnim(anim, pt);
        float keypadPressAnim = SupercomputerAnimState.lerpKeypadPressAnim(anim, pt);
        float rearPressAnim = SupercomputerAnimState.lerpRearPressAnim(anim, pt);
        float bootSweep = SupercomputerAnimState.lerpBootSweep(anim, pt);
        float coreAngle = SupercomputerAnimState.lerpCoreAngle(anim, pt);
        float ventOpen = SupercomputerAnimState.lerpVentOpen(anim, pt);
        float shockwaveProg = SupercomputerAnimState.lerpShockwaveProg(anim, pt);

        if (!docked.isEmpty()) {
            Vec3 dockPt = restPoint(0);
            ItemPlacer.render(poseStack, buffer, camPos, docked, dockPt, side, pos.asLong(), 0.85f, 0.0f, light);
        }

        HubRenderHelper.drawSupercomputerCoreAndVents(
                poseStack, buffer, camPos, basis,
                remoteOk, armed, dockAnim, coreAngle, ventOpen, uplinkIntensity
        );

        boolean launchIsGrav = SupercomputerAnimState.isActiveLaunchGravitia();
        double timeSec = Scene.clock();
        boolean hasActiveStrikes = !ClientConsoleState.getActiveStrikes().isEmpty();
        TssBridge.SkillMetadata activeSk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        float jogNorm = activeSk != null ? activeSk.powerPosition(power) : 0.5f;
        double jogAngle = (jogNorm - 0.5f) * Math.PI * 1.65;
        HubRenderHelper.DeckAnimParams deckParams = new HubRenderHelper.DeckAnimParams(
                remoteOk, armed, ClientConsoleState.isAllowGravitia(),
                hoverZone == HoverZone.REMOTE_DOCK, hoverZone == HoverZone.SAFETY_COVER,
                hoverZone == HoverZone.LAUNCH_BTN, hoverZone == HoverZone.ABORT_BTN,
                hoverZone == HoverZone.GRAVITIA_BTN, hoverZone == HoverZone.KEYPAD_BTN,
                hoverZone == HoverZone.PLASMA_CORE, hoverZone == HoverZone.JOG_WHEEL,
                gravitiaConfirmPending, hasActiveStrikes,
                armAnim, launchIsGrav ? 0.0 : launchPressAnim, launchIsGrav ? launchPressAnim : 0.0,
                jogAngle,
                dockAnim, dockBayOpen, dockInsertProg,
                gravHatchAnim, abortPressAnim, keypadPressAnim,
                shockwaveProg, anim.shockwaveIsGravitia, timeSec, false
        );
        HubRenderHelper.drawPhysicalDeckHardware(poseStack, buffer, camPos, basis, deckParams);
        HubRenderHelper.drawRearSwitchboardHardware(poseStack, buffer, camPos, basis,
                new HubRenderHelper.RearSwitchState(
                        live3DMode,
                        breakBlocks,
                        eraseAll,
                        activeSk == null || activeSk.erasureAllowed(),
                        filmsForAll,
                        ClientRimulibIntegration.isConsoleCutscenesEnabled(),
                        getHoveredRearIndex(),
                        rearPressAnim,
                        anim.rearPressU,
                        anim.rearPressV,
                        timeSec
                ));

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

        if (live3DMode) {
            Console3DFeedRenderer.requestUpdate(pos, (int) Math.round(viewCenterX), (int) Math.round(viewCenterZ));
        } else {
            LiveTacticalMapRenderer.requestUpdate(pos, viewCenterX, viewCenterZ);
        }

        WhiteSpaceHubPanels.requestUpdate(new WhiteSpaceHubPanels.PanelStateSnapshot(
                pos,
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
                mapScale,
                hoverViewportValid,
                hoverWorldX,
                hoverWorldY,
                hoverWorldZ,
                hoverIsReal,
                hoverZone == HoverZone.SKILL_KEY ? hoverSkillSlot : -1,
                ck,
                rh,
                targetScrollOffset,
                timeSec,
                targetLocked,
                lockedLabel,
                Mth.clamp((lockFlashUntilMs - System.currentTimeMillis()) / 900.0f, 0.0f, 1.0f),
                beamWidth,
                color,
                filmsForAll,
                ClientRimulibIntegration.isConsoleCutscenesEnabled(),
                skillScrollOffset
        ));

        HubRenderHelper.drawHubPanelsFromFbo(
                poseStack, buffer, camPos, basis,
                ClientConsoleState.getSkills(), selectedSkillIndex,
                hoverZone == HoverZone.SKILL_KEY ? hoverSkillSlot : -1,
                cardHoverSprings, armed, bootSweep, remoteOk, skillScrollOffset, false
        );

        HubRenderHelper.drawPhysicalDeckOverlayGlass(
                poseStack, buffer, camPos, basis, armAnim, hoverZone == HoverZone.LAUNCH_BTN
        );
    }

    @Override
    public void renderWorld(PoseStack poseStack, MultiBufferSource buffer, Vec3 cameraPos, int light) {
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
        Minecraft mc = Minecraft.getInstance();
        if (cd > 0 && mc != null && mc.player != null
                && (mc.player.isCreative() || mc.player.hasPermissions(2))) {
            return Component.translatable("tooltip.control_your_star.skill_cooldown_clear", sm.title(), (cd + 19) / 20).getString();
        }
        if (sm.selectWarning() != null && !sm.selectWarning().isBlank()) {
            return sm.title() + " — " + Component.translatable(sm.selectWarning()).getString();
        }
        return null;
    }

    @Override
    public void renderScreen(GuiGraphics graphics, Font font, float presence) {
        if (presence <= 0.05f || CutsceneDirector.active() || ClientLaunchCutscene.isActive()) {
            return;
        }

        int sw = graphics.guiWidth();
        int sh = graphics.guiHeight();

        // Physical switch contextual hover pill only (all 3-wing typography lives inside the 3D FBOs!)
        boolean remoteReady = !ClientConsoleState.isRequireRemote() || TssBridge.isStellarRemote(dockedRemoteStack());
        String physicalHint = switch (hoverZone) {
            case PLASMA_CORE -> Component.translatable(
                    armed ? "tooltip.control_your_star.plasma_armed"
                            : (remoteReady ? "tooltip.control_your_star.plasma_online" : "tooltip.control_your_star.plasma_standby")
            ).getString();
            case REMOTE_DOCK -> Component.translatable(TssBridge.isStellarRemote(dockedRemoteStack())
                    ? "tooltip.control_your_star.remote_dock_remove"
                    : "tooltip.control_your_star.remote_dock_insert").getString();
            case SAFETY_COVER -> Component.translatable(armed
                    ? "tooltip.control_your_star.safety_armed"
                    : "tooltip.control_your_star.safety_safe").getString();
            case KEYPAD_BTN -> Component.translatable("tooltip.control_your_star.keypad").getString();
            case LAUNCH_BTN -> {
                if (!remoteReady) {
                    yield Component.translatable("tooltip.control_your_star.launch_no_remote").getString();
                }
                if (!armed) {
                    yield Component.translatable("tooltip.control_your_star.launch_locked").getString();
                }
                if (ClientConsoleState.isStrikeActiveLocked()) {
                    yield Component.translatable("tooltip.control_your_star.launch_strike_active").getString();
                }
                int cd = ClientConsoleState.getRemainingCooldownTicks(selectedSkillIndex);
                if (cd > 0) {
                    yield Component.translatable("tooltip.control_your_star.launch_cooldown", (cd + 19) / 20).getString();
                }
                yield Component.translatable(gravitiaConfirmPending
                        ? "tooltip.control_your_star.launch_gravitia_warn"
                        : "tooltip.control_your_star.launch_ready").getString();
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
                yield Component.translatable(gravitiaConfirmPending
                        ? "tooltip.control_your_star.gravitia_confirm"
                        : "tooltip.control_your_star.gravitia_ready").getString();
            }
            case ABORT_BTN -> Component.translatable("tooltip.control_your_star.abort").getString();
            case JOG_WHEEL -> {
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

        if (physicalHint != null) {
            drawSaoHudPill(graphics, physicalHint, sw / 2, sh - 46, presence,
                    hoverZone == HoverZone.LAUNCH_BTN && armed ? SaoUi.CLASH : SaoUi.GLASS);
        }

        Component feedback = ClientConsoleState.getFeedbackMessage();
        if (!feedback.getString().isEmpty()) {
            drawSaoHudPill(graphics, feedback.getString(), sw / 2, 34, presence,
                    ClientConsoleState.isFeedbackSuccess() ? SaoUi.READY : SaoUi.CLASH);
        }
    }

    private static void drawSaoHudPill(GuiGraphics g, String text, int centerX, int centerY, float alpha, int tintRgb) {
        float w = UiApi.measure(g, UiApi.Font.LABEL, text, 0.88f);
        int pw = Math.max(110, Math.round(w) + 28);
        int ph = 20;
        int x = centerX - pw / 2;
        int y = centerY - ph / 2;
        SaoUi.shadow(g, x, y + 1, pw, ph, SaoUi.SHADOW, 0.16f * alpha, SaoUi.PILL, false);
        SaoUi.plate(g, x, y, pw, ph, tintRgb == SaoUi.GLASS ? SaoUi.GLASS : tintRgb, 0.92f * alpha, SaoUi.PILL, true);
        int txtCol = (tintRgb == SaoUi.GLASS) ? 0xFF2B303A : 0xFFFFFFFF;
        UiApi.text(g, UiApi.Font.LABEL, text, centerX, y + 13.0f, 0.5f, 0.88f, txtCol);
        g.flush();
    }
}

package com.lvs.controlyourstar.client.gui;

import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.ClientConsoleState;
import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.render.WeaponFootprintRenderer;
import com.lvs.controlyourstar.client.render.WhiteSpaceHubPanels;
import com.lvs.controlyourstar.client.render.WhiteSpaceHubPanels.TargetEntry;
import com.lvs.controlyourstar.compat.cinematic.CinematicCompat;
import com.lvs.controlyourstar.cutscene.OmegaAuthProtocol;
import com.lvs.controlyourstar.data.SavedWaypoint;
import com.lvs.controlyourstar.network.C2SAbortStrikesPacket;
import com.lvs.controlyourstar.network.C2SFireStrikePacket;
import com.lvs.controlyourstar.network.C2SManageWaypointPacket;
import com.lvs.controlyourstar.network.C2SUpdateConsoleStatePacket;
import com.lvs.controlyourstar.network.C2SUpdateLaunchPolicyPacket;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CMapTilePacket;
import com.lvs.controlyourstar.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import cyou.rimuru.rimulib.api.SkillApi;
import cyou.rimuru.rimulib.bulwark.WardInfo;
import cyou.rimuru.rimulib.client.api.UiApi;
import cyou.rimuru.rimulib.client.bulwark.BulwarkView;
import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.client.magic.AddonSkills;
import cyou.rimuru.rimulib.client.magic.ClientSkills;
import cyou.rimuru.rimulib.client.ui.SaoUi;
import cyou.rimuru.rimulib.skill.Skill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Full-screen TSS-styled cyber-holographic Satellite Optical Command Screen.
 * Features left ARSENAL rail with 64x32 TSS weapon cards, right TUNING & TARGETS rail,
 * concentric orbital radar targeting, live entity tracking, and bottom quick dock.
 */
public class SatelliteCameraScreen extends Screen {
    private static final int TOP_BAR_Y = 8;
    private static final int TOP_BAR_H = 24;
    private static final int TOP_SAFE_COLLAPSED_H = 58;
    private static final int TOP_SAFE_RAILS_H = 38;
    private static final int BOTTOM_SAFE_H = 44;
    private static final int PILL_H = 22;
    private static final int TACTICAL_STRIP_Y = 35;
    private static final int TACTICAL_STRIP_H = 18;
    private static final int LEFT_RAIL_W = 158;
    private static final int RIGHT_RAIL_W = 168;

    private final BlockPos consolePos;
    private int targetX;
    private int targetY = 64;
    private int targetZ;
    private boolean autoY = true;
    private int selectedSkillIndex = 0;
    private float power = 1.0f;
    private float damage = 100.0f;
    private float speed = 1.0f;
    private float beamWidth = 1.0f;
    private int color = 0x38BDF8;
    private boolean filmsForAll = false;
    private boolean armed = false;
    private boolean breakBlocks = true;
    private boolean eraseAll = false;

    private boolean hudExpanded = true;
    private boolean leftRailOpen = true;
    private boolean rightRailOpen = true;
    private boolean railsInitialized = false;
    private int activeRightSlider = -1;
    private int rightRailTab = 0; // 0 = TUNE, 1 = CTRL & WP (used when viewport height < 385)
    private int skillScrollOffset = 0;
    private int targetScrollOffset = 0;
    private int lastSyncVersion = -1;
    private final OmegaAuthProtocol omegaAuth = new OmegaAuthProtocol();
    private long ignoreSyncUntilMs = 0L;
    private long lastSliderPushMs = 0L;
    private long lockFlashUntilMs = 0L;
    private boolean lmbDownInViewport = false;
    private boolean lmbDraggedMap = false;
    private double lmbPressX = 0.0;
    private double lmbPressY = 0.0;
    private double dragPlaneY = 64.0;
    private boolean rmbDragging = false;
    private boolean mmbDragging = false;
    private int targetSyncTick = 0;

    public record TopBarLayout(
            int viewX, int viewW,
            int nvX, int nvW,
            int hudX, int hudW,
            int maxSummaryW
    ) {
    }

    public static TopBarLayout computeTopBarLayout(int guiWidth) {
        boolean compact = guiWidth < 500;
        int gap = compact ? 3 : 4;
        int hudW = compact ? 50 : 56;
        int nvW = compact ? 44 : 50;
        int viewW = compact ? 40 : 48;

        int hudX = guiWidth - 10 - hudW;
        int nvX = hudX - gap - nvW;
        int viewX = nvX - gap - viewW;
        int maxSummaryW = Math.max(110, viewX - 16);
        return new TopBarLayout(viewX, viewW, nvX, nvW, hudX, hudW, maxSummaryW);
    }

    public static int resolveNonOverlappingTagY(
            int desiredY, int tx, int tw, int tagH,
            int minY, int maxY, List<int[]> placed
    ) {
        int hi = Math.max(minY, maxY - tagH);
        int y = Mth.clamp(desiredY, minY, hi);
        for (int pass = 0; pass < 12; pass++) {
            boolean shifted = false;
            for (int[] p : placed) {
                if (tx < p[2] + 3 && tx + tw + 3 > p[0] && y < p[3] + 2 && y + tagH + 2 > p[1]) {
                    int above = p[1] - tagH - 2;
                    if (above >= minY) {
                        y = above;
                    } else {
                        y = Math.min(hi, p[3] + 2);
                    }
                    shifted = true;
                    break;
                }
            }
            if (!shifted) {
                break;
            }
        }
        y = Mth.clamp(y, minY, hi);
        placed.add(new int[]{tx, y, tx + tw, y + tagH});
        return y;
    }

    private final List<RenderedEntityHitbox> entityHitboxes = new ArrayList<>();

    public record BarLayout(
            int prevX, int prevW,
            int skillBtnX, int skillBtnW,
            int nextX, int nextW,
            int centerX, int centerW,
            int armX, int armW,
            int launchX, int launchW,
            int abortX, int abortW,
            int exitX, int exitW
    ) {
        public int leftClusterRight() {
            return nextX + nextW;
        }

        public int rightClusterLeft() {
            return centerX;
        }
    }

    public static BarLayout computeBarLayout(int guiWidth) {
        boolean wide = guiWidth >= 560;
        boolean compact = guiWidth < 440;
        int margin = compact ? 8 : 10;
        int gap = compact ? 3 : 4;

        int prevX = margin;
        int prevW = compact ? 18 : 20;
        int skillX = prevX + prevW + gap;
        int skillW = wide ? 116 : (compact ? 64 : 78);
        int nextX = skillX + skillW + gap;
        int nextW = compact ? 18 : 20;

        int exitW = compact ? 42 : 46;
        int abortW = compact ? 44 : 48;
        int launchW = compact ? 50 : 58;
        int armW = compact ? 46 : 50;
        int centerW = compact ? 44 : 52;

        int exitX = guiWidth - margin - exitW;
        int abortX = exitX - gap - abortW;
        int launchX = abortX - gap - launchW;
        int armX = launchX - gap - armW;
        int centerX = armX - gap - centerW;

        return new BarLayout(
                prevX, prevW,
                skillX, skillW,
                nextX, nextW,
                centerX, centerW,
                armX, armW,
                launchX, launchW,
                abortX, abortW,
                exitX, exitW
        );
    }

    private record RenderedEntityHitbox(int entityId, String name, float sx, float sy, float halfBox, boolean moving, float speedMs) {
    }

    private enum DockAction {
        NONE, PREV_SKILL, CYCLE_SKILL, NEXT_SKILL, CENTER_CAM, TOGGLE_ARM, LAUNCH, ABORT, EXIT,
        RANGE_MINUS, RANGE_PLUS, ZOOM_OUT, ZOOM_IN, TOGGLE_BREAK_BLOCKS, TOGGLE_ERASE_ALL,
        TOGGLE_FILMS_ALL, TOGGLE_CUTSCENE, TOGGLE_COOLDOWN, SAVE_WP, LAUNCH_GRAVITIA, TOGGLE_HUD
    }

    private record RightRailMetrics(
            int rx, int ry, int rw, int rh,
            boolean tabbed, boolean hasWidth,
            int resetX, int resetY, int resetW, int resetH,
            int tabY, int tabH,
            int sliderY0, int sliderPitch, int trackX0, int trackX1,
            int togY0, int togPitch, int togH,
            int zoomY, int zoomH,
            int gravX, int gravY, int gravW, int gravH,
            int saveX, int saveY, int saveW, int saveH,
            int rowY0, int rowPitch, int rowH, int visibleRows, int delX
    ) {
    }

    public SatelliteCameraScreen(BlockPos consolePos) {
        super(Component.translatable("gui.control_your_star.sat_cam.title"));
        this.consolePos = consolePos;
        pullFromConsole();
    }

    public int getTargetX() {
        return targetX;
    }

    public int getResolvedTargetY() {
        if (autoY && minecraft != null && minecraft.level != null) {
            return minecraft.level.getHeightmapPos(
                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                    new BlockPos(targetX, targetY, targetZ)
            ).getY();
        }
        return targetY;
    }

    public int getTargetZ() {
        return targetZ;
    }

    public int getSelectedSkillIndex() {
        return selectedSkillIndex;
    }

    public float getPower() {
        return power;
    }

    public boolean isArmed() {
        return armed;
    }

    private int leftRailW() {
        return width < 480 ? 106 : LEFT_RAIL_W;
    }

    private int rightRailW() {
        return width < 480 ? 124 : (RIGHT_RAIL_W + 4);
    }

    private boolean showRails() {
        return hudExpanded && width >= 300 && height >= 190;
    }

    private boolean isLeftRailVisible() {
        return showRails() && leftRailOpen;
    }

    private boolean isRightRailVisible() {
        return showRails() && rightRailOpen;
    }

    private int edgeTabY() {
        return TOP_SAFE_RAILS_H + Math.max(8, (leftRailHeight() - 38) / 2);
    }

    private int topSafeHeight() {
        return showRails() ? TOP_SAFE_RAILS_H : TOP_SAFE_COLLAPSED_H;
    }

    private int leftRailHeight() {
        return Math.min(390, Math.max(146, height - 86));
    }

    private RightRailMetrics computeRightRail() {
        int rw = rightRailW();
        int rx = width - rw - 10;
        int ry = TOP_SAFE_RAILS_H;
        int rh = Math.min(410, Math.max(146, height - 86));
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        boolean hasWidth = sk != null && sk.hasWidth();
        boolean tabbed = rh < 305;

        int resetW = rw < 145 ? 32 : 40;
        int resetH = 14;
        int resetX = rx + rw - resetW - 22;
        int resetY = ry + 4;

        int tabY = ry + 22;
        int tabH = 15;
        int trackX0 = rx + 7;
        int trackX1 = rx + rw - 7;

        int sliderY0 = tabbed ? (tabY + tabH + 4) : (ry + 24);
        int sliderCount = hasWidth ? 4 : 3;
        int sliderPitch = tabbed ? (hasWidth ? 23 : 27) : (hasWidth ? 26 : 28);

        int togH = tabbed ? 15 : 16;
        int togPitch = togH + 2;
        int togY0 = tabbed ? (tabY + tabH + 4) : (sliderY0 + sliderCount * sliderPitch + 2);

        int zoomH = 15;
        int zoomY = tabbed ? (ry + rh - zoomH - 5) : (togY0 + 4 * togPitch + 2);

        int gravH = 16;
        int gravY = tabbed ? (togY0 + 4 * togPitch + 2) : zoomY;
        int gravX = tabbed ? (rx + 6) : (rx + 6 + 44);
        int gravW = tabbed ? (rw - 12 - 48) : (rw - 12 - 44);

        int saveH = 16;
        int saveW = tabbed ? 45 : 58;
        int saveX = rx + rw - saveW - 6;
        int saveY = tabbed ? gravY : (gravY + gravH + 4);

        int rowY0 = tabbed ? (gravY + gravH + 4) : (saveY + saveH + 4);
        int rowH = tabbed ? 24 : 27;
        int rowPitch = rowH + 3;
        int avail = Math.max(0, (ry + rh - 5) - rowY0);
        int visibleRows = Mth.clamp(avail / rowPitch, 0, 4);
        int delX = rx + rw - 22;
        return new RightRailMetrics(rx, ry, rw, rh, tabbed, hasWidth,
                resetX, resetY, resetW, resetH, tabY, tabH,
                sliderY0, sliderPitch, trackX0, trackX1,
                togY0, togPitch, togH, zoomY, zoomH,
                gravX, gravY, gravW, gravH, saveX, saveY, saveW, saveH,
                rowY0, rowPitch, rowH, visibleRows, delX);
    }

    private void pullFromConsole() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(consolePos) instanceof OrbitalConsoleBlockEntity console) {
            this.targetX = console.getTargetX();
            this.targetY = console.getTargetY();
            this.targetZ = console.getTargetZ();
            this.autoY = console.isAutoSurfaceY();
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
        }
        this.lastSyncVersion = ClientConsoleState.getSyncVersion();
    }

    private OrbitalConsoleBlockEntity getBlockEntity() {
        if (minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(consolePos) instanceof OrbitalConsoleBlockEntity console) {
            return console;
        }
        return null;
    }

    @Override
    protected void init() {
        super.init();
        if (!railsInitialized) {
            railsInitialized = true;
            boolean compactScreen = width < 480;
            this.leftRailOpen = !compactScreen;
            this.rightRailOpen = !compactScreen;
        }
    }

    private void cycleSkill(int delta) {
        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        if (skills.isEmpty()) {
            return;
        }
        int curPos = 0;
        for (int i = 0; i < skills.size(); i++) {
            if (skills.get(i).index() == selectedSkillIndex) {
                curPos = i;
                break;
            }
        }
        int nextPos = Math.floorMod(curPos + delta, skills.size());
        selectSkill(skills.get(nextPos).index());
    }

    private String currentSkillButtonLabel(boolean includeName) {
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (sk == null) {
            return "SS-01";
        }
        String code = TssBridge.shortProtocolLabel(sk);
        int cd = ClientConsoleState.getRemainingCooldownTicks(sk.index());
        if (cd > 0) {
            return code + " · " + ((cd + 19) / 20) + "s";
        }
        if (includeName && width >= 560) {
            return sk.title();
        }
        return code;
    }

    private void selectSkill(int skillIndex) {
        this.selectedSkillIndex = skillIndex;
        this.omegaAuth.reset();
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(skillIndex);
        if (sk != null) {
            this.power = sk.powerInitial();
            this.speed = sk.speedInitial();
            this.beamWidth = sk.widthInitial();
            this.color = ClientRimulibIntegration.resolveSkillColor(skillIndex, sk.color());
            if (sk.damageSteps().length > 0) {
                this.damage = sk.damageSteps()[Math.min(1, sk.damageSteps().length - 1)];
            }
        }
        pushConsoleState();
    }

    private void syncLockedEntityTarget() {
        if (ClientSatelliteCamera.getLockedEntityId() >= 0 && minecraft != null && minecraft.level != null) {
            Entity locked = minecraft.level.getEntity(ClientSatelliteCamera.getLockedEntityId());
            if (locked != null && locked.isAlive()) {
                targetX = locked.getBlockX();
                targetY = locked.getBlockY();
                targetZ = locked.getBlockZ();
                autoY = false;
                pushConsoleState();
            }
        }
    }

    private void adjustRange(int dir) {
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (sk == null) {
            return;
        }
        this.power = sk.stepPower(this.power, dir);
        pushConsoleState();
    }

    private void applyRightSlider(int sliderIdx, double mouseX) {
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (sk == null) {
            return;
        }
        RightRailMetrics m = computeRightRail();
        float t = (float) Mth.clamp((mouseX - m.trackX0()) / Math.max(1.0, m.trackX1() - m.trackX0()), 0.0, 1.0);
        switch (sliderIdx) {
            case 0 -> this.power = sk.powerFromPosition(t);
            case 1 -> {
                float[] steps = sk.damageSteps();
                if (steps != null && steps.length > 0) {
                    int idx = Mth.clamp(Math.round(t * (steps.length - 1)), 0, steps.length - 1);
                    this.damage = steps[idx];
                }
            }
            case 2 -> this.speed = sk.speedMin() + t * (sk.speedMax() - sk.speedMin());
            case 3 -> this.beamWidth = sk.widthMin() + t * (sk.widthMax() - sk.widthMin());
            default -> {
            }
        }
    }

    private void resetCurrentTuning() {
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        if (sk != null) {
            this.power = sk.powerInitial();
            if (sk.damageSteps().length > 0) {
                this.damage = sk.damageSteps()[Math.min(1, sk.damageSteps().length - 1)];
            }
            this.speed = sk.speedInitial();
            this.beamWidth = sk.widthInitial();
            this.color = ClientRimulibIntegration.resolveSkillColor(selectedSkillIndex, sk.color());
        }
        this.breakBlocks = true;
        this.eraseAll = false;
        pushConsoleState();
        ClientConsoleState.showFeedback(true, Component.literal("Weapon tuning reset to defaults"));
    }

    private void cycleCooldownSeconds() {
        int cur = ClientConsoleState.getPolicyCooldownSeconds();
        int[] presets = {0, 2, 5, 10, 15, 30};
        int next = presets[0];
        for (int p : presets) {
            if (p > cur) {
                next = p;
                break;
            }
        }
        ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                next,
                ClientConsoleState.isPolicyPerSkillScope(),
                ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                ClientConsoleState.isPolicyApplyInCreative(),
                false
        ));
    }

    private void saveCurrentWaypoint() {
        String wpName = SavedWaypoint.sanitizeName("SAT " + targetX + "," + targetZ);
        String dimId = (minecraft != null && minecraft.level != null)
                ? minecraft.level.dimension().identifier().toString()
                : "minecraft:overworld";
        ModNetwork.sendToServer(new C2SManageWaypointPacket(
                consolePos,
                C2SManageWaypointPacket.Action.ADD,
                new SavedWaypoint(wpName, targetX, targetY, targetZ, autoY, dimId)
        ));
    }

    private boolean hasRequiredRemote() {
        if (!ClientConsoleState.isRequireRemote()) {
            return true;
        }
        OrbitalConsoleBlockEntity console = getBlockEntity();
        return console != null && console.hasRemoteInSlot();
    }

    private void onLaunchPressed() {
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        boolean confirm = false;
        boolean isGrav = sk != null && sk.isGravitia();
        boolean remoteOk = hasRequiredRemote();
        if (!remoteOk) {
            playSfx(TssSounds.error(), 0.85f, 1.0f);
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.missing_remote"));
            return;
        }
        if (!armed) {
            playSfx(TssSounds.error(), 0.85f, 1.0f);
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.not_armed"));
            return;
        }
        if (isGrav) {
            if (!ClientConsoleState.isAllowGravitia()) {
                playSfx(TssSounds.error(), 0.85f, 1.0f);
                ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.gravitia_locked"));
                return;
            }
            long now = System.currentTimeMillis();
            if (!omegaAuth.isUnsealed(now)) {
                beginOrRemindOmegaAuth(now);
                return;
            }
            confirm = true;
            omegaAuth.reset();
        } else {
            omegaAuth.reset();
        }
        syncLockedEntityTarget();
        pushConsoleState();
        boolean cutscenesOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
        if (!cutscenesOn) {
            ClientLaunchCutscene.armSilentLaunchSuppression(OmegaAuthProtocol.silentSuppressionDurationMs(isGrav));
            CutsceneDirector.setEnabled(false);
        }
        playSfx(TssSounds.launchPress(), 0.9f, isGrav ? 0.92f : 1.0f);
        ModNetwork.sendToServer(new C2SFireStrikePacket(
                consolePos, confirm, CinematicCompat.isLoaded(), cutscenesOn, false));
    }

    private void onGravitiaPressed() {
        if (!hasRequiredRemote()) {
            playSfx(TssSounds.error(), 0.85f, 1.0f);
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.missing_remote"));
            return;
        }
        if (!ClientConsoleState.isAllowGravitia()) {
            playSfx(TssSounds.error(), 0.85f, 1.0f);
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.gravitia_locked"));
            return;
        }
        if (!armed) {
            playSfx(TssSounds.error(), 0.85f, 1.0f);
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.not_armed"));
            return;
        }
        long now = System.currentTimeMillis();
        if (!omegaAuth.isUnsealed(now)) {
            beginOrRemindOmegaAuth(now);
            return;
        }
        omegaAuth.reset();
        syncLockedEntityTarget();
        pushConsoleState();
        boolean cutscenesOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
        if (!cutscenesOn) {
            ClientLaunchCutscene.armSilentLaunchSuppression(OmegaAuthProtocol.SILENT_GRAVITIA_SUPPRESS_MS);
            CutsceneDirector.setEnabled(false);
        }
        playSfx(TssSounds.launchPress(), 0.95f, 0.90f);
        ModNetwork.sendToServer(new C2SFireStrikePacket(
                consolePos, true, CinematicCompat.isLoaded(), cutscenesOn, true));
    }

    private void beginOrRemindOmegaAuth(long now) {
        if (!omegaAuth.isActive(now)) {
            omegaAuth.startSequence(now);
            playSfx(TssSounds.omegaInit(), 0.92f, 1.0f);
            ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_plasma"));
        } else if (omegaAuth.isAwaitingPlasma(now)) {
            playUiClick();
            ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_plasma"));
        } else if (omegaAuth.isAwaitingJog(now)) {
            playUiClick();
            ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_jog"));
        }
    }

    private void pushConsoleState() {
        ignoreSyncUntilMs = System.currentTimeMillis() + 300L;
        ModNetwork.sendToServer(new C2SUpdateConsoleStatePacket(
                consolePos,
                targetX,
                targetY,
                targetZ,
                autoY,
                selectedSkillIndex,
                power,
                damage,
                speed,
                beamWidth,
                color,
                filmsForAll,
                armed,
                breakBlocks,
                eraseAll
        ));
    }

    @Override
    public void tick() {
        super.tick();
        if (!ClientSatelliteCamera.isActive()) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        if (omegaAuth.tickExpire(nowMs)) {
            playSfx(TssSounds.error(), 0.55f, 0.78f);
        }
        if (!armed && omegaAuth.stage() != OmegaAuthProtocol.STAGE_IDLE) {
            omegaAuth.reset();
        }
        int sv = ClientConsoleState.getSyncVersion();
        if (sv != lastSyncVersion && activeRightSlider < 0 && ClientSatelliteCamera.getLockedEntityId() < 0
                && System.currentTimeMillis() >= ignoreSyncUntilMs) {
            pullFromConsole();
        }

        if (minecraft != null) {
            Window win = minecraft.getWindow();
            double panUp = 0.0;
            double panRight = 0.0;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_W) || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_UP)) panUp += 1.0;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_S) || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_DOWN)) panUp -= 1.0;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_D) || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_RIGHT)) panRight += 1.0;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_A) || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_LEFT)) panRight -= 1.0;
            if (panUp != 0.0 || panRight != 0.0) {
                boolean turbo = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_LEFT_SHIFT)
                        || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_RIGHT_SHIFT);
                boolean precision = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_LEFT_CONTROL)
                        || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_RIGHT_CONTROL);
                double panSpeed = ClientSatelliteCamera.computePanSpeed(
                        ClientSatelliteCamera.getCamY() - getResolvedTargetY(),
                        ClientSatelliteCamera.getZoom(),
                        turbo,
                        precision
                );
                ClientSatelliteCamera.acceleratePan(panRight, panUp, panSpeed);
            }

            boolean rotSlow = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_LEFT_CONTROL)
                    || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_RIGHT_CONTROL);
            float yawStep = rotSlow ? 1.8f : 4.5f;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_E)) {
                ClientSatelliteCamera.rotateYaw(yawStep);
            }
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_Q)) {
                ClientSatelliteCamera.rotateYaw(-yawStep);
            }
        }

        int lockedId = ClientSatelliteCamera.getLockedEntityId();
        if (lockedId >= 0 && minecraft != null && minecraft.level != null) {
            Entity locked = minecraft.level.getEntity(lockedId);
            if (locked != null && locked.isAlive()) {
                int ex = locked.getBlockX();
                int ey = locked.getBlockY();
                int ez = locked.getBlockZ();
                if (ex != targetX || ez != targetZ || Math.abs(ey - targetY) > 1) {
                    targetX = ex;
                    targetY = ey;
                    targetZ = ez;
                    autoY = false;
                    targetSyncTick++;
                    if (targetSyncTick % 4 == 0) {
                        pushConsoleState();
                    }
                }
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Show the live 3D Minecraft terrain feed directly unobstructed
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        entityHitboxes.clear();

        if (hudExpanded) {
            renderOpticalFrame(graphics);
            renderLiveEntities(graphics, mouseX, mouseY);
        }
        renderProjectedTargetAndBlast(graphics);

        if (hudExpanded && showRails()) {
            if (leftRailOpen) {
                renderLeftArsenalRail(graphics, mouseX, mouseY);
            } else {
                renderCollapsedEdgeTab(graphics, true, mouseX, mouseY);
            }
            if (rightRailOpen) {
                renderRightTuningRail(graphics, mouseX, mouseY);
            } else {
                renderCollapsedEdgeTab(graphics, false, mouseX, mouseY);
            }
        }

        renderTopTelemetryBar(graphics, mouseX, mouseY);
        if (omegaAuth.stage() != OmegaAuthProtocol.STAGE_IDLE) {
            renderOmegaAuthOverlay(graphics, mouseX, mouseY);
        }
        if (hudExpanded) {
            renderHoverAimPill(graphics, mouseX, mouseY);
            renderBottomSaoDock(graphics, mouseX, mouseY);
        } else {
            renderMinimalExitDock(graphics, mouseX, mouseY);
        }
    }

    private int[] omegaKeypadBounds() {
        int bw = Math.min(312, width - 24);
        int bh = 46;
        int bx = (width - bw) / 2;
        int by = topSafeHeight() + 8;
        return new int[]{bx, by, bw, bh};
    }

    private void renderOmegaAuthOverlay(GuiGraphics g, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        if (omegaAuth.tickExpire(now)) {
            return;
        }
        int[] b = omegaKeypadBounds();
        int bx = b[0], by = b[1], bw = b[2], bh = b[3];
        int stage = omegaAuth.stage();
        int secs = omegaAuth.remainingSeconds(now);
        boolean unsealed = stage == OmegaAuthProtocol.STAGE_UNSEALED;
        float pulse = 0.5f + 0.5f * Mth.sin((now % 900L) / 900.0f * Mth.TWO_PI);
        int rim = unsealed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_VIOLET;

        SaoUi.shadow(g, bx, by + 2, bw, bh, 0x010409, 0.72f, SaoUi.C8, false);
        WhiteSpaceHubPanels.drawRoundedPlate(g, bx, by, bw, bh,
                unsealed ? 0x260A14 : 0x130B24, 0.94f, rim, 0.75f + 0.25f * pulse, SaoUi.C8);

        String header = switch (stage) {
            case OmegaAuthProtocol.STAGE_PLASMA_OVERCHARGE -> "OMEGA [1/2] · ENGAGE PLASMA OVERCHARGE (" + secs + "s)";
            case OmegaAuthProtocol.STAGE_JOG_CALIBRATE -> "OMEGA [2/2] · CALIBRATE GRAVITY DIAL (" + secs + "s)";
            default -> "OMEGA UNSEALED · CLICK IGNITE (" + secs + "s)";
        };
        UiApi.text(g, UiApi.Font.LABEL, header, bx + bw * 0.5f, by + 12.0f, 0.5f, 0.68f,
                unsealed ? 0xFFFCA5A5 : 0xFFE9D5FF);

        // 3 tactile hardware sequence buttons: [1. PLASMA] -> [2. JOG DIAL] -> [3. IGNITE]
        String[] labels = {"1. PLASMA CORE", "2. JOG DIAL", "3. IGNITE"};
        int gap = 6;
        int btnW = (bw - 18 - gap * 2) / 3;
        int kx0 = bx + 9;
        int ky = by + 20;
        for (int i = 0; i < 3; i++) {
            int kx = kx0 + i * (btnW + gap);
            boolean done = (i == 0 && stage >= OmegaAuthProtocol.STAGE_JOG_CALIBRATE)
                    || (i == 1 && stage >= OmegaAuthProtocol.STAGE_UNSEALED);
            boolean active = (i == 0 && stage == OmegaAuthProtocol.STAGE_PLASMA_OVERCHARGE)
                    || (i == 1 && stage == OmegaAuthProtocol.STAGE_JOG_CALIBRATE)
                    || (i == 2 && stage == OmegaAuthProtocol.STAGE_UNSEALED);
            boolean hot = active && mouseX >= kx && mouseX <= kx + btnW && mouseY >= ky && mouseY <= ky + 18;
            int bg = done ? 0x064E3B : (active ? (hot ? 0x6D28D9 : (i == 2 ? 0x7F1D1D : 0x3B0764)) : 0x0B1324);
            int brd = done ? WhiteSpaceHubPanels.CYBER_EMERALD
                    : (active ? (i == 2 ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_AMBER)
                            : WhiteSpaceHubPanels.CYBER_VIOLET);
            WhiteSpaceHubPanels.drawRoundedPlate(g, kx, ky, btnW, 18, bg, 0.94f, brd,
                    done || active ? 1.0f : 0.45f, SaoUi.C4);
            UiApi.text(g, UiApi.Font.LABEL, done ? (labels[i] + " OK") : labels[i],
                    kx + btnW * 0.5f, ky + 12.0f, 0.5f, 0.62f,
                    done ? 0xFF6EE7B7 : (active ? 0xFFFFFFFF : 0xFF94A3B8));
        }
    }

    private boolean handleOmegaOverlayClick(double mouseX, double mouseY) {
        long now = System.currentTimeMillis();
        if (!omegaAuth.isActive(now)) {
            return false;
        }
        int[] b = omegaKeypadBounds();
        int bx = b[0], by = b[1], bw = b[2];
        int gap = 6;
        int btnW = (bw - 18 - gap * 2) / 3;
        int kx0 = bx + 9;
        int ky = by + 20;
        if (mouseY < ky || mouseY > ky + 18) {
            return false;
        }
        for (int i = 0; i < 3; i++) {
            int kx = kx0 + i * (btnW + gap);
            if (mouseX >= kx && mouseX <= kx + btnW) {
                if (i == 0 && omegaAuth.isAwaitingPlasma(now)) {
                    if (omegaAuth.triggerPlasmaOvercharge(now) == OmegaAuthProtocol.StepResult.ADVANCED_TO_JOG) {
                        playSfx(TssSounds.omegaPlasma(), 0.92f, 1.0f);
                        playSfx(TssSounds.gravitiaHatch(), 0.55f, 1.12f);
                        ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_step_jog"));
                    }
                    return true;
                }
                if (i == 1 && omegaAuth.isAwaitingJog(now)) {
                    if (omegaAuth.triggerJogCalibrate(now) == OmegaAuthProtocol.StepResult.UNSEALED) {
                        playSfx(TssSounds.omegaUnseal(), 0.95f, 1.0f);
                        playSfx(TssSounds.omegaAssemble(), 0.82f, 1.04f);
                        ClientConsoleState.showFeedback(true, Component.translatable("message.control_your_star.omega_unsealed"));
                    }
                    return true;
                }
                if (i == 2 && omegaAuth.isUnsealed(now)) {
                    onGravitiaPressed();
                    return true;
                }
                playSfx(TssSounds.error(), 0.65f, 0.78f);
                ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.omega_wrong_step"));
                return true;
            }
        }
        return false;
    }

    private void renderCollapsedEdgeTab(GuiGraphics graphics, boolean isLeft, int mouseX, int mouseY) {
        int tw = 16;
        int th = 38;
        int tx = isLeft ? 4 : (width - tw - 4);
        int ty = edgeTabY();
        boolean hot = inRect(mouseX, tx, tw) && mouseY >= ty && mouseY <= ty + th;
        WhiteSpaceHubPanels.drawRoundedPlate(graphics, tx, ty, tw, th,
                hot ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_BG,
                0.90f,
                hot ? WhiteSpaceHubPanels.CYBER_GLOW : (armed ? WhiteSpaceHubPanels.CYBER_AMBER : WhiteSpaceHubPanels.CYBER_CYAN),
                hot ? 1.0f : 0.78f, SaoUi.C4);
        UiApi.text(graphics, UiApi.Font.LABEL, isLeft ? ">" : "<",
                tx + tw * 0.5f, ty + th * 0.5f + 3.2f, 0.5f, 0.90f,
                hot ? 0xFFFFFFFF : (0xFF000000 | WhiteSpaceHubPanels.CYBER_GLOW));
    }

    private void renderOpticalFrame(GuiGraphics graphics) {
        int c = armed ? 0xCCF59E0B : 0xAA38BDF8;
        int m = isLeftRailVisible() ? (leftRailW() + 16) : 24;
        int mRight = isRightRailVisible() ? (rightRailW() + 16) : 24;
        int len = 18;
        int ty = topSafeHeight() + 4;
        int by = height - BOTTOM_SAFE_H - 4;
        if (width - mRight - m > 80) {
            graphics.fill(m, ty, m + len, ty + 1, c);
            graphics.fill(m, ty, m + 1, ty + len, c);
            graphics.fill(width - mRight - len, ty, width - mRight, ty + 1, c);
            graphics.fill(width - mRight - 1, ty, width - mRight, ty + len, c);
            graphics.fill(m, by - 1, m + len, by, c);
            graphics.fill(m, by - len, m + 1, by, c);
            graphics.fill(width - mRight - len, by - 1, width - mRight, by, c);
            graphics.fill(width - mRight - 1, by - len, width - mRight, by, c);
        }
        WhiteSpaceHubPanels.drawCenterAimCrosshair(graphics, width / 2, height / 2,
                armed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_CYAN);
    }

    private void renderLeftArsenalRail(GuiGraphics graphics, int mouseX, int mouseY) {
        int lx = 10;
        int ly = TOP_SAFE_RAILS_H;
        int lw = leftRailW();
        int lh = leftRailHeight();
        WhiteSpaceHubPanels.drawCyberPanelShell(graphics, lx, ly, lw, lh,
                armed ? WhiteSpaceHubPanels.CYBER_AMBER : WhiteSpaceHubPanels.CYBER_CYAN);

        UiApi.text(graphics, UiApi.Font.DISPLAY, "ARSENAL", lx + 8f, ly + 15f, 0f, lw < 130 ? 0.72f : 0.86f,
                0xFF000000 | WhiteSpaceHubPanels.CYBER_INK);
        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        int visibleSlots = Math.min(6, Math.max(4, (lh - 26) / 24));
        int offset = Mth.clamp(skillScrollOffset, 0, Math.max(0, skills.size() - visibleSlots));
        int count = Math.min(visibleSlots, Math.max(0, skills.size() - offset));
        String unitTxt = skills.size() > visibleSlots
                ? String.format(Locale.ROOT, "%d-%d/%d", offset + 1, offset + count, skills.size())
                : (count + "U");
        UiApi.text(graphics, UiApi.Font.MONO, unitTxt, lx + lw - 24f, ly + 15f, 1f, 0.64f,
                0xFF000000 | WhiteSpaceHubPanels.CYBER_CYAN);
        int hideX = lx + lw - 20;
        int hideY = ly + 4;
        boolean hideHot = inRect(mouseX, hideX, 14) && mouseY >= hideY && mouseY <= hideY + 14;
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, hideX, hideY, 14, 14,
                "<", hideHot ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                hideHot ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, hideHot);
        SaoUi.rule(graphics, lx + 7, ly + 20, lw - 14, WhiteSpaceHubPanels.CYBER_CYAN, 0.45f, 1.0f);

        int cardsTop = ly + 24;
        int cardPitch = Math.max(22, (lh - 28) / Math.max(1, visibleSlots));
        int cardH = Math.max(20, cardPitch - 3);
        int cw = lw - 12;
        int cx = lx + 6;

        boolean busyLocked = ClientConsoleState.isStrikeActiveLocked();
        for (int i = 0; i < count; i++) {
            TssBridge.SkillMetadata sm = skills.get(offset + i);
            int cy = cardsTop + i * cardPitch;
            boolean selected = sm.index() == selectedSkillIndex;
            boolean hovered = inRect(mouseX, cx, cw) && mouseY >= cy && mouseY <= cy + cardH;
            Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sm.index());
            boolean rimuLocked = rimuSkill != null && ClientSkills.locked(rimuSkill);
            boolean locked = (sm.isGravitia() && !ClientConsoleState.isAllowGravitia()) || rimuLocked;
            boolean isAddon = rimuSkill != null && AddonSkills.unofficial(rimuSkill);
            int cd = ClientConsoleState.getRemainingCooldownTicks(sm.index());
            if (lw < 130) {
                drawCompactSatSkillRow(graphics, cx, cy, cw, cardH, sm, selected, hovered, locked, cd, busyLocked);
            } else {
                WhiteSpaceHubPanels.drawTssWeaponCard(graphics, cx, cy, cw, cardH, sm, offset + i, selected, hovered, locked, cd, isAddon, busyLocked);
            }
        }
    }

    private void drawCompactSatSkillRow(
            GuiGraphics g, int x, int y, int w, int h,
            TssBridge.SkillMetadata sm, boolean selected, boolean hovered, boolean locked, int cd, boolean busy
    ) {
        int accent = ClientRimulibIntegration.resolveSkillColor(sm.index(), sm.color()) & 0x00FFFFFF;
        if (accent == 0) accent = WhiteSpaceHubPanels.CYBER_CYAN;
        int fill = selected ? WhiteSpaceHubPanels.CYBER_CARD_SEL : (hovered ? WhiteSpaceHubPanels.CYBER_CARD_HOT : WhiteSpaceHubPanels.CYBER_CARD);
        int rim = selected ? WhiteSpaceHubPanels.CYBER_GLOW : (locked ? WhiteSpaceHubPanels.CYBER_CRIMSON : accent);
        WhiteSpaceHubPanels.drawRoundedPlate(g, x, y, w, h, fill, 0.94f, rim, selected ? 1.0f : 0.72f, SaoUi.C4);
        SaoUi.plate(g, x + 3, y + 4, 2, h - 8, accent, 1.0f, SaoUi.C2, false);
        String name = sm.title();
        float avail = w - 16f;
        float nw = UiApi.measure(g, UiApi.Font.LABEL, name, 1.0f);
        float sc = nw > avail && nw > 1f ? Math.max(0.56f, (avail / nw) * 0.94f) : 0.74f;
        UiApi.text(g, UiApi.Font.LABEL, name, x + 9f, y + h * 0.5f + 2.6f, 0f, sc,
                locked ? (0xFF000000 | WhiteSpaceHubPanels.CYBER_CRIMSON) : (selected ? 0xFFFFFFFF : (0xFF000000 | WhiteSpaceHubPanels.CYBER_INK)));
        if (cd > 0 || busy) {
            String st = cd > 0 ? (((cd + 19) / 20) + "s") : "BUSY";
            UiApi.text(g, UiApi.Font.MONO, st, x + w - 5f, y + h - 4f, 1f, 0.58f, 0xFFFDE68A);
        }
    }

    private void renderRightTuningRail(GuiGraphics graphics, int mouseX, int mouseY) {
        RightRailMetrics m = computeRightRail();
        WhiteSpaceHubPanels.drawCyberPanelShell(graphics, m.rx(), m.ry(), m.rw(), m.rh(),
                armed ? WhiteSpaceHubPanels.CYBER_AMBER : WhiteSpaceHubPanels.CYBER_CYAN);

        boolean remoteLinked = hasRequiredRemote();
        SaoUi.disc(graphics, m.rx() + 7, m.ry() + 8, 6,
                remoteLinked ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_AMBER, 1.0f, SaoUi.FACE);
        UiApi.text(graphics, UiApi.Font.LABEL, remoteLinked ? "LINKED" : "NO LINK",
                m.rx() + 16f, m.ry() + 14.0f, 0f, 0.68f,
                0xFF000000 | (remoteLinked ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_AMBER));
        boolean resetHot = inRect(mouseX, m.resetX(), m.resetW()) && mouseY >= m.resetY() && mouseY <= m.resetY() + m.resetH();
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, m.resetX(), m.resetY(), m.resetW(), m.resetH(),
                "RST", resetHot ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                resetHot ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, resetHot);
        int rHideX = m.rx() + m.rw() - 19;
        int rHideY = m.ry() + 4;
        boolean rHideHot = inRect(mouseX, rHideX, 14) && mouseY >= rHideY && mouseY <= rHideY + 14;
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, rHideX, rHideY, 14, 14,
                ">", rHideHot ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                rHideHot ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, rHideHot);
        SaoUi.rule(graphics, m.rx() + 6, m.ry() + 20, m.rw() - 12, WhiteSpaceHubPanels.CYBER_CYAN, 0.45f, 1.0f);

        if (m.tabbed()) {
            int halfW = (m.rw() - 16) / 2;
            int t0X = m.rx() + 6;
            int t1X = t0X + halfW + 4;
            boolean t0Hot = inRect(mouseX, t0X, halfW) && mouseY >= m.tabY() && mouseY <= m.tabY() + m.tabH();
            boolean t1Hot = inRect(mouseX, t1X, halfW) && mouseY >= m.tabY() && mouseY <= m.tabY() + m.tabH();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, t0X, m.tabY(), halfW, m.tabH(),
                    "TUNE", rightRailTab == 0 ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                    rightRailTab == 0 ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, rightRailTab == 0 ? 0xFFFFFFFF : 0xFF94A3B8, t0Hot);
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, t1X, m.tabY(), halfW, m.tabH(),
                    "CTRL / WP", rightRailTab == 1 ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                    rightRailTab == 1 ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, rightRailTab == 1 ? 0xFFFFFFFF : 0xFF94A3B8, t1Hot);
        }

        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        boolean showTune = !m.tabbed() || rightRailTab == 0;
        boolean showCtrl = !m.tabbed() || rightRailTab == 1;

        if (showTune) {
            float pNorm = skill == null ? 0.5f : skill.powerPosition(power);
            float dNorm = 0.5f;
            if (eraseAll) {
                dNorm = 1.0f;
            } else if (skill != null && skill.damageSteps().length > 1) {
                int best = 0;
                for (int i = 0; i < skill.damageSteps().length; i++) {
                    if (Math.abs(skill.damageSteps()[i] - damage) < Math.abs(skill.damageSteps()[best] - damage)) {
                        best = i;
                    }
                }
                dNorm = best / (float) (skill.damageSteps().length - 1);
            }
            float sNorm = skill == null ? 0.25f : Mth.clamp((speed - skill.speedMin()) / Math.max(0.001f, skill.speedMax() - skill.speedMin()), 0f, 1f);

            int minusX = m.rx() + 6;
            int plusX = m.rx() + m.rw() - 24;
            boolean slider0Hot = activeRightSlider == 0 || (inRect(mouseX, m.trackX0(), m.trackX1() - m.trackX0())
                    && mouseY >= m.sliderY0() + 14 && mouseY <= m.sliderY0() + m.sliderPitch());
            boolean minusHot = inRect(mouseX, minusX, 18) && mouseY >= m.sliderY0() && mouseY <= m.sliderY0() + 15;
            boolean plusHot = inRect(mouseX, plusX, 18) && mouseY >= m.sliderY0() && mouseY <= m.sliderY0() + 15;
            WhiteSpaceHubPanels.drawRangeSliderRow(graphics,
                    m.rx() + 6, m.sliderY0(), m.rw() - 12, m.trackX0(), m.trackX1(),
                    minusX, plusX, m.sliderY0(),
                    WhiteSpaceHubPanels.formatRangeLabel(skill, power), pNorm,
                    slider0Hot, minusHot, plusHot);

            int y1 = m.sliderY0() + m.sliderPitch();
            boolean slider1Hot = activeRightSlider == 1 || (inRect(mouseX, m.trackX0(), m.trackX1() - m.trackX0())
                    && mouseY >= y1 && mouseY <= y1 + m.sliderPitch());
            String dmgVal = (eraseAll || damage < 0 || damage >= 100000f)
                    ? "ERASE ALL"
                    : String.format(Locale.ROOT, "%.0f", damage);
            WhiteSpaceHubPanels.drawCyberSliderRow(graphics, m.rx() + 6, y1, m.rw() - 12, m.trackX0(), m.trackX1(),
                    "DAMAGE", dmgVal, dNorm, WhiteSpaceHubPanels.CYBER_CRIMSON, slider1Hot);

            int y2 = m.sliderY0() + 2 * m.sliderPitch();
            boolean slider2Hot = activeRightSlider == 2 || (inRect(mouseX, m.trackX0(), m.trackX1() - m.trackX0())
                    && mouseY >= y2 && mouseY <= y2 + m.sliderPitch());
            WhiteSpaceHubPanels.drawCyberSliderRow(graphics, m.rx() + 6, y2, m.rw() - 12, m.trackX0(), m.trackX1(),
                    "SPEED", String.format(Locale.ROOT, "%.2fx", speed), sNorm, WhiteSpaceHubPanels.CYBER_CYAN, slider2Hot);

            if (m.hasWidth() && skill != null) {
                int y3 = m.sliderY0() + 3 * m.sliderPitch();
                float wNorm = Mth.clamp((beamWidth - skill.widthMin()) / Math.max(0.001f, skill.widthMax() - skill.widthMin()), 0f, 1f);
                boolean slider3Hot = activeRightSlider == 3 || (inRect(mouseX, m.trackX0(), m.trackX1() - m.trackX0())
                        && mouseY >= y3 && mouseY <= y3 + m.sliderPitch());
                WhiteSpaceHubPanels.drawCyberSliderRow(graphics, m.rx() + 6, y3, m.rw() - 12, m.trackX0(), m.trackX1(),
                        "WIDTH", String.format(Locale.ROOT, "%.2fx", beamWidth), wNorm, WhiteSpaceHubPanels.CYBER_VIOLET, slider3Hot);
            }

            // Zoom - / + quick strip on Tune tab (and left of Gravitia when un-tabbed)
            int zMinusX = m.rx() + 6;
            int zPlusX = zMinusX + 21;
            boolean zmHot = inRect(mouseX, zMinusX, 19) && mouseY >= m.zoomY() && mouseY <= m.zoomY() + m.zoomH();
            boolean zpHot = inRect(mouseX, zPlusX, 19) && mouseY >= m.zoomY() && mouseY <= m.zoomY() + m.zoomH();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, zMinusX, m.zoomY(), 19, m.zoomH(),
                    "Z-", zmHot ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                    WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, zmHot);
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, zPlusX, m.zoomY(), 19, m.zoomH(),
                    "Z+", zpHot ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                    WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, zpHot);
            if (m.tabbed()) {
                int qx = zPlusX + 22;
                int qw = (m.rx() + m.rw() - 6 - qx - 3) / 2;
                boolean bHot = inRect(mouseX, qx, qw) && mouseY >= m.zoomY() && mouseY <= m.zoomY() + m.zoomH();
                boolean eHot = inRect(mouseX, qx + qw + 3, qw) && mouseY >= m.zoomY() && mouseY <= m.zoomY() + m.zoomH();
                WhiteSpaceHubPanels.drawCyberTogglePill(graphics, qx, m.zoomY(), qw, m.zoomH(),
                        breakBlocks ? "BRK" : "NO-B", breakBlocks ? WhiteSpaceHubPanels.CYBER_CARD : 0x0C3A4E,
                        WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, bHot);
                WhiteSpaceHubPanels.drawCyberTogglePill(graphics, qx + qw + 3, m.zoomY(), qw, m.zoomH(),
                        eraseAll ? "ERS" : "NORM", eraseAll ? 0x5C1219 : WhiteSpaceHubPanels.CYBER_CARD,
                        eraseAll ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, eHot);
            }
        }

        if (showCtrl) {
            int colW = (m.rw() - 16) / 2;
            int col0X = m.rx() + 6;
            int col1X = col0X + colW + 4;
            int th = m.togH();

            // Row 1: BREAK | ERASE
            int r0y = m.togY0();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col0X, r0y, colW, th,
                    breakBlocks ? "BRK:ON" : "BRK:OFF",
                    breakBlocks ? WhiteSpaceHubPanels.CYBER_CARD : 0x0C3A4E,
                    breakBlocks ? WhiteSpaceHubPanels.CYBER_CYAN : WhiteSpaceHubPanels.CYBER_GLOW,
                    -1, 0xFFFFFFFF, inRect(mouseX, col0X, colW) && mouseY >= r0y && mouseY <= r0y + th);
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col1X, r0y, colW, th,
                    eraseAll ? "ERASE:ALL" : "ERASE:OFF",
                    eraseAll ? 0x5C1219 : WhiteSpaceHubPanels.CYBER_CARD,
                    eraseAll ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, 0xFFFFFFFF, inRect(mouseX, col1X, colW) && mouseY >= r0y && mouseY <= r0y + th);

            // Row 2: FILMS | CINEMA
            int r1y = m.togY0() + m.togPitch();
            boolean cinOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col0X, r1y, colW, th,
                    filmsForAll ? "FILMS:ALL" : "FILMS:1P",
                    filmsForAll ? 0x102E3E : WhiteSpaceHubPanels.CYBER_CARD,
                    filmsForAll ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, 0xFFFFFFFF, inRect(mouseX, col0X, colW) && mouseY >= r1y && mouseY <= r1y + th);
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col1X, r1y, colW, th,
                    cinOn ? "CINE:ON" : "CINE:OFF",
                    cinOn ? WhiteSpaceHubPanels.CYBER_CARD : 0x1E1622,
                    cinOn ? WhiteSpaceHubPanels.CYBER_CYAN : WhiteSpaceHubPanels.CYBER_AMBER,
                    -1, cinOn ? 0xFFFFFFFF : 0xFFFDE68A, inRect(mouseX, col1X, colW) && mouseY >= r1y && mouseY <= r1y + th);

            // Row 3: SAFE FX | LOCK
            int r2y = m.togY0() + 2 * m.togPitch();
            boolean photoOn = ClientRimulibIntegration.isPhotosensitiveMode();
            boolean lockOn = ClientConsoleState.isPolicyBlockWhileStrikeActive();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col0X, r2y, colW, th,
                    photoOn ? "SAFE:ON" : "SAFE:OFF",
                    photoOn ? 0x0D3328 : WhiteSpaceHubPanels.CYBER_CARD,
                    photoOn ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, 0xFFFFFFFF, inRect(mouseX, col0X, colW) && mouseY >= r2y && mouseY <= r2y + th);
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col1X, r2y, colW, th,
                    lockOn ? "LOCK:ON" : "LOCK:OFF",
                    lockOn ? 0x4A1D12 : WhiteSpaceHubPanels.CYBER_CARD,
                    lockOn ? WhiteSpaceHubPanels.CYBER_AMBER : WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, lockOn ? 0xFFFDE68A : 0xFFFFFFFF, inRect(mouseX, col1X, colW) && mouseY >= r2y && mouseY <= r2y + th);

            // Row 4: CD:OFF/Xs | CD:1X/ALL
            int r3y = m.togY0() + 3 * m.togPitch();
            int cdSec = ClientConsoleState.getPolicyCooldownSeconds();
            boolean perSkill = ClientConsoleState.isPolicyPerSkillScope();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col0X, r3y, colW, th,
                    cdSec > 0 ? ("CD:" + cdSec + "s") : "CD:OFF",
                    cdSec > 0 ? 0x0C3A4E : WhiteSpaceHubPanels.CYBER_CARD,
                    cdSec > 0 ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, 0xFFFFFFFF, inRect(mouseX, col0X, colW) && mouseY >= r3y && mouseY <= r3y + th);
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, col1X, r3y, colW, th,
                    perSkill ? "CD:1X" : "CD:ALL",
                    cdSec > 0 ? 0x102E3E : WhiteSpaceHubPanels.CYBER_CARD,
                    WhiteSpaceHubPanels.CYBER_CYAN,
                    -1, 0xFFFFFFFF, inRect(mouseX, col1X, colW) && mouseY >= r3y && mouseY <= r3y + th);

            // Dedicated GRAVITIA Trigger
            long nowMs = System.currentTimeMillis();
            boolean gravUnsealed = omegaAuth.isUnsealed(nowMs);
            boolean gravPrepping = omegaAuth.isActive(nowMs) && !gravUnsealed;
            boolean gravHot = inRect(mouseX, m.gravX(), m.gravW()) && mouseY >= m.gravY() && mouseY <= m.gravY() + m.gravH();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, m.gravX(), m.gravY(), m.gravW(), m.gravH(),
                    gravUnsealed ? "IGNITE!" : (gravPrepping ? ("STEP " + (omegaAuth.completedPrepSteps() + 1) + "/2") : "GRAVITIA"),
                    gravUnsealed ? 0x7F1D1D : (gravPrepping ? 0x3B0764 : 0x24103B),
                    gravUnsealed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_AMBER,
                    -1, 0xFFFFFFFF, gravHot);

            // Targets Header + Save WP
            if (!m.tabbed()) {
                UiApi.text(graphics, UiApi.Font.LABEL, "TARGETS", m.rx() + 8f, m.saveY() + 11.0f, 0f, 0.76f,
                        0xFF000000 | WhiteSpaceHubPanels.CYBER_INK);
            }
            boolean saveHot = inRect(mouseX, m.saveX(), m.saveW()) && mouseY >= m.saveY() && mouseY <= m.saveY() + m.saveH();
            WhiteSpaceHubPanels.drawCyberTogglePill(graphics, m.saveX(), m.saveY(), m.saveW(), m.saveH(),
                    m.tabbed() ? "+ WP" : "+ SAVE WP", saveHot ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                    WhiteSpaceHubPanels.CYBER_CYAN, -1,
                    saveHot ? (0xFF000000 | WhiteSpaceHubPanels.CYBER_GLOW) : (0xFF000000 | WhiteSpaceHubPanels.CYBER_INK),
                    saveHot);

            // Target Rows
            if (m.visibleRows() > 0) {
                List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(consolePos, getBlockEntity());
                int offset = Mth.clamp(targetScrollOffset, 0, Math.max(0, entries.size() - m.visibleRows()));
                for (int r = 0; r < m.visibleRows() && (offset + r) < entries.size(); r++) {
                    TargetEntry entry = entries.get(offset + r);
                    int ry = m.rowY0() + r * m.rowPitch();
                    int rw = m.rw() - 12;
                    int rowX = m.rx() + 6;
                    boolean isCurrent = entry.x() == targetX && entry.z() == targetZ;
                    boolean rowHot = inRect(mouseX, rowX, rw) && mouseY >= ry && mouseY <= ry + m.rowH();
                    boolean delHot = entry.deletable() && rowHot && mouseX >= m.delX();
                    WhiteSpaceHubPanels.drawTargetDirectoryRow(graphics, rowX, ry, rw, m.rowH(), m.delX(), entry, isCurrent, rowHot, delHot);
                }
            }
        }
    }

    private void renderMinimalExitDock(GuiGraphics graphics, int mouseX, int mouseY) {
        BarLayout bar = computeBarLayout(width);
        int by = height - 31;
        boolean exitHot = inRect(mouseX, bar.exitX(), bar.exitW()) && mouseY >= by && mouseY <= by + PILL_H;
        drawDockPill(graphics, bar.exitX(), by, bar.exitW(), PILL_H, "EXIT",
                WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF, exitHot, -1);
    }

    private void renderTopTelemetryBar(GuiGraphics graphics, int mouseX, int mouseY) {
        TopBarLayout tb = computeTopBarLayout(width);
        int py = TOP_BAR_Y;
        int ph = TOP_BAR_H;

        if (hudExpanded) {
            TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
            String skillText = sk != null ? sk.title() : "Orbital Link";
            boolean isGrav = sk != null && sk.isGravitia();
            String rangeDesc = isGrav ? "WORLD" : String.format(Locale.ROOT, "R=%.0fm", sk != null ? sk.estimateBlastRadius(power) : 0f);
            String lockStatus = ClientSatelliteCamera.getLockedEntityId() >= 0 ? "AUTO-TRACK" : "MANUAL";
            boolean warded = ClientRimulibIntegration.isPointWardProtected(targetX, getResolvedTargetY(), targetZ);

            String summary = String.format(Locale.ROOT,
                    "SAT CAM  |  %s  |  CAM %d,%d %.1fx  |  TGT %d, %s, %d  ·  %s  ·  %s%s",
                    skillText,
                    Mth.floor(ClientSatelliteCamera.getCamX()),
                    Mth.floor(ClientSatelliteCamera.getCamZ()),
                    ClientSatelliteCamera.getZoom(),
                    targetX,
                    autoY ? "AUTO" : Integer.toString(targetY),
                    targetZ,
                    rangeDesc,
                    lockStatus,
                    warded ? "  ·  [WARD!]" : "");

            int maxPillW = tb.maxSummaryW();
            float rawW = UiApi.measure(graphics, UiApi.Font.MONO, summary, 1.0f);
            float textScale = Math.min(0.76f, Math.max(0.46f, (maxPillW - 40f) / Math.max(1f, rawW)));
            int pw = Math.min(maxPillW, Math.max(110, Math.round(rawW * textScale) + 36));
            int px = 10;
            WhiteSpaceHubPanels.drawRoundedPlate(graphics, px, py, pw, ph,
                    WhiteSpaceHubPanels.CYBER_BG, 0.88f,
                    armed ? WhiteSpaceHubPanels.CYBER_AMBER : WhiteSpaceHubPanels.CYBER_CYAN,
                    armed ? 0.80f : 0.68f, SaoUi.PILL);
            SaoUi.disc(graphics, px + 8, py + 8, 8, armed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_EMERALD, 1.0f, SaoUi.FACE);
            UiApi.text(graphics, UiApi.Font.MONO, summary, px + 22f, py + 15.2f, 0f, textScale,
                    armed ? 0xFFFCA5A5 : (0xFF000000 | WhiteSpaceHubPanels.CYBER_INK));
        }

        boolean oblique = ClientSatelliteCamera.isObliqueMode();
        boolean viewHot = hitTopViewToggle(mouseX, mouseY);
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, tb.viewX(), py + 2, tb.viewW(), ph - 4,
                oblique ? "3/4" : "TOP",
                oblique ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                oblique ? WhiteSpaceHubPanels.CYBER_AMBER : WhiteSpaceHubPanels.CYBER_CYAN,
                -1, oblique ? 0xFFFDE68A : 0xFFFFFFFF, viewHot);

        boolean nvOn = ClientSatelliteCamera.isNightVisionEnabled();
        boolean nvHot = hitTopNvToggle(mouseX, mouseY);
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, tb.nvX(), py + 2, tb.nvW(), ph - 4,
                nvOn ? "NV:ON" : "NV:OFF",
                nvOn ? 0x0B2E26 : WhiteSpaceHubPanels.CYBER_CARD,
                nvOn ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_CYAN,
                -1, nvOn ? 0xFFA7F3D0 : 0xFFFFFFFF, nvHot);

        boolean hudHot = hitTopHudToggle(mouseX, mouseY);
        WhiteSpaceHubPanels.drawCyberTogglePill(graphics, tb.hudX(), py + 2, tb.hudW(), ph - 4,
                hudExpanded ? "HUD:ON" : "HUD:OFF",
                hudExpanded ? WhiteSpaceHubPanels.CYBER_CARD_SEL : WhiteSpaceHubPanels.CYBER_CARD,
                WhiteSpaceHubPanels.CYBER_CYAN, -1, 0xFFFFFFFF, hudHot);

        if (hudExpanded && !showRails()) {
            renderTopTacticalStrip(graphics, mouseX, mouseY);
        }

        Component feedback = ClientConsoleState.getFeedbackMessage();
        String feedbackStr = feedback.getString();
        if (!feedbackStr.isEmpty()) {
            float scale = 0.78f;
            int maxFw = Math.min(width - 24, 380);
            int maxTextW = Math.max(90, maxFw - 24);
            List<String> lines = OrbitalConsoleScreen.wrapUiTextPublic(graphics, feedbackStr, scale, maxTextW, 3);
            if (!lines.isEmpty()) {
                int maxLineW = 0;
                for (String line : lines) {
                    maxLineW = Math.max(maxLineW, Math.round(UiApi.measure(graphics, UiApi.Font.LABEL, line, scale)));
                }
                int fw = Math.min(maxFw, Math.max(120, maxLineW + 24));
                boolean single = lines.size() == 1;
                int fh = single ? 20 : (lines.size() * 11 + 10);
                int fx = showRails() ? (width - fw) / 2 : (width - 10 - fw);
                int fy = (hudExpanded && !showRails()) ? (width >= 480 ? TACTICAL_STRIP_Y : (TACTICAL_STRIP_Y + TACTICAL_STRIP_H + 4)) : (TOP_SAFE_RAILS_H + 4);
                int fbRgb = ClientConsoleState.isFeedbackSuccess() ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_CRIMSON;
                WhiteSpaceHubPanels.drawRoundedPlate(graphics, fx, fy, fw, fh, fbRgb, 0.90f, 0xFFFFFF, 0.92f, single ? SaoUi.PILL : SaoUi.C8);
                for (int i = 0; i < lines.size(); i++) {
                    float ty = single ? (fy + 13.0f) : (fy + 12.2f + i * 11.0f);
                    UiApi.text(graphics, UiApi.Font.LABEL, lines.get(i), fx + fw * 0.5f, ty, 0.5f, scale, 0xFFFFFFFF);
                }
            }
        }
    }

    private boolean hitTopViewToggle(double mouseX, double mouseY) {
        TopBarLayout tb = computeTopBarLayout(width);
        return mouseX >= tb.viewX() && mouseX <= tb.viewX() + tb.viewW() && mouseY >= TOP_BAR_Y + 2 && mouseY <= TOP_BAR_Y + TOP_BAR_H - 2;
    }

    private boolean hitTopNvToggle(double mouseX, double mouseY) {
        TopBarLayout tb = computeTopBarLayout(width);
        return mouseX >= tb.nvX() && mouseX <= tb.nvX() + tb.nvW() && mouseY >= TOP_BAR_Y + 2 && mouseY <= TOP_BAR_Y + TOP_BAR_H - 2;
    }

    private boolean hitTopHudToggle(double mouseX, double mouseY) {
        TopBarLayout tb = computeTopBarLayout(width);
        return mouseX >= tb.hudX() && mouseX <= tb.hudX() + tb.hudW() && mouseY >= TOP_BAR_Y + 2 && mouseY <= TOP_BAR_Y + TOP_BAR_H - 2;
    }

    private void renderTopTacticalStrip(GuiGraphics graphics, int mouseX, int mouseY) {
        DockAction hovered = hitTopTacticalStrip(mouseX, mouseY);
        int y = TACTICAL_STRIP_Y;
        int h = TACTICAL_STRIP_H;
        int x = 10;

        drawDockPill(graphics, x, y, 22, h, "R-", WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.RANGE_MINUS, -1);
        x += 25;
        drawDockPill(graphics, x, y, 22, h, "R+", WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.RANGE_PLUS, -1);
        x += 25;
        drawDockPill(graphics, x, y, 22, h, "Z-", WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.ZOOM_OUT, -1);
        x += 25;
        drawDockPill(graphics, x, y, 22, h, "Z+", WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.ZOOM_IN, -1);
        x += 25;
        drawDockPill(graphics, x, y, 48, h, breakBlocks ? "BRK:ON" : "BRK:OFF",
                breakBlocks ? WhiteSpaceHubPanels.CYBER_CARD : 0x0C3A4E, 0xFFFFFFFF,
                hovered == DockAction.TOGGLE_BREAK_BLOCKS, -1);
        x += 51;
        drawDockPill(graphics, x, y, 56, h, eraseAll ? "ERS:ALL" : "ERS:OFF",
                eraseAll ? 0x5C1219 : WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.TOGGLE_ERASE_ALL, -1);
        x += 59;
        drawDockPill(graphics, x, y, 46, h, filmsForAll ? "FLM:ALL" : "FLM:1P",
                filmsForAll ? 0x102E3E : WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.TOGGLE_FILMS_ALL, -1);
        x += 49;
        boolean cinOn = ClientRimulibIntegration.isConsoleCutscenesEnabled();
        drawDockPill(graphics, x, y, 44, h, cinOn ? "CIN:ON" : "CIN:OFF",
                cinOn ? WhiteSpaceHubPanels.CYBER_CARD : 0x1E1622, 0xFFFFFFFF,
                hovered == DockAction.TOGGLE_CUTSCENE, -1);
        x += 47;
        int cdSec = ClientConsoleState.getPolicyCooldownSeconds();
        drawDockPill(graphics, x, y, 40, h, cdSec > 0 ? ("CD:" + cdSec) : "CD:0",
                cdSec > 0 ? 0x0C3A4E : WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.TOGGLE_COOLDOWN, -1);
        x += 43;
        drawDockPill(graphics, x, y, 36, h, "+WP", WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF,
                hovered == DockAction.SAVE_WP, -1);
        x += 39;
        long nowMs = System.currentTimeMillis();
        boolean gravUnsealed = omegaAuth.isUnsealed(nowMs);
        boolean gravPrepping = omegaAuth.isActive(nowMs) && !gravUnsealed;
        drawDockPill(graphics, x, y, 44, h, gravUnsealed ? "FIRE!" : (gravPrepping ? "OMEGA" : "GRAV"),
                gravUnsealed ? WhiteSpaceHubPanels.CYBER_CRIMSON : (gravPrepping ? 0x4C1D95 : 0x24103B), 0xFFFFFFFF,
                hovered == DockAction.LAUNCH_GRAVITIA, -1);
    }

    private DockAction hitTopTacticalStrip(double mouseX, double mouseY) {
        if (mouseY < TACTICAL_STRIP_Y || mouseY > TACTICAL_STRIP_Y + TACTICAL_STRIP_H) {
            return DockAction.NONE;
        }
        int x = 10;
        if (inRect(mouseX, x, 22)) return DockAction.RANGE_MINUS;
        x += 25;
        if (inRect(mouseX, x, 22)) return DockAction.RANGE_PLUS;
        x += 25;
        if (inRect(mouseX, x, 22)) return DockAction.ZOOM_OUT;
        x += 25;
        if (inRect(mouseX, x, 22)) return DockAction.ZOOM_IN;
        x += 25;
        if (inRect(mouseX, x, 48)) return DockAction.TOGGLE_BREAK_BLOCKS;
        x += 51;
        if (inRect(mouseX, x, 56)) return DockAction.TOGGLE_ERASE_ALL;
        x += 59;
        if (inRect(mouseX, x, 46)) return DockAction.TOGGLE_FILMS_ALL;
        x += 49;
        if (inRect(mouseX, x, 44)) return DockAction.TOGGLE_CUTSCENE;
        x += 47;
        if (inRect(mouseX, x, 40)) return DockAction.TOGGLE_COOLDOWN;
        x += 43;
        if (inRect(mouseX, x, 36)) return DockAction.SAVE_WP;
        x += 39;
        if (inRect(mouseX, x, 44)) return DockAction.LAUNCH_GRAVITIA;
        return DockAction.NONE;
    }

    private void renderHoverAimPill(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!isInWorldViewport(mouseX, mouseY)) {
            return;
        }
        BlockHitResult hoverHit = ClientSatelliteCamera.pickBlockAtScreen(mouseX, mouseY, width, height);
        if (hoverHit == null) {
            return;
        }
        BlockPos hp = hoverHit.getBlockPos();
        String hint = String.format(Locale.ROOT, "AIM %d, %d, %d  ·  LMB Lock  ·  RMB/WASD Pan  ·  Q/E Rotate  ·  Scroll Zoom",
                hp.getX(), hp.getY(), hp.getZ());
        int usedL = isLeftRailVisible() ? (leftRailW() + 18) : 22;
        int usedR = isRightRailVisible() ? (rightRailW() + 18) : 22;
        int maxW = Math.max(120, width - usedL - usedR - 8);
        int pw = Math.min(maxW, Math.max(120, Math.round(UiApi.measure(graphics, UiApi.Font.MONO, hint, 0.70f)) + 20));
        int px = (width - pw) / 2;
        int py = height - BOTTOM_SAFE_H - 20;
        WhiteSpaceHubPanels.drawRoundedPlate(graphics, px, py, pw, 16,
                WhiteSpaceHubPanels.CYBER_BG, 0.86f, WhiteSpaceHubPanels.CYBER_CYAN, 0.48f, SaoUi.PILL);
        float rw = UiApi.measure(graphics, UiApi.Font.MONO, hint, 1.0f);
        float sc = rw > (pw - 14f) && rw > 1f ? Math.max(0.50f, (pw - 14f) / rw) : 0.70f;
        UiApi.text(graphics, UiApi.Font.MONO, hint, px + pw * 0.5f, py + 11.2f, 0.5f, sc, 0xFFBAE6FD);
    }

    private void renderBottomSaoDock(GuiGraphics graphics, int mouseX, int mouseY) {
        int by = height - 31;
        BarLayout bar = computeBarLayout(width);
        DockAction hovered = hitBottomDock(mouseX, mouseY);

        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        int rawSkillColor = sk != null
                ? ClientRimulibIntegration.resolveSkillColor(sk.index(), sk.color())
                : WhiteSpaceHubPanels.CYBER_CYAN;
        int skillAccent = (rawSkillColor & 0x00FFFFFF) != 0 ? (rawSkillColor & 0x00FFFFFF) : WhiteSpaceHubPanels.CYBER_CYAN;

        drawDockPill(graphics, bar.prevX(), by, bar.prevW(), PILL_H, "<",
                WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF, hovered == DockAction.PREV_SKILL, -1);

        drawDockPill(graphics, bar.skillBtnX(), by, bar.skillBtnW(), PILL_H, currentSkillButtonLabel(true),
                WhiteSpaceHubPanels.CYBER_CARD_SEL, 0xFFFFFFFF, hovered == DockAction.CYCLE_SKILL, skillAccent);

        drawDockPill(graphics, bar.nextX(), by, bar.nextW(), PILL_H, ">",
                WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF, hovered == DockAction.NEXT_SKILL, -1);

        drawDockPill(graphics, bar.centerX(), by, bar.centerW(), PILL_H, "CENTER",
                WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF, hovered == DockAction.CENTER_CAM, -1);

        drawDockPill(graphics, bar.armX(), by, bar.armW(), PILL_H, armed ? "ARMED" : "SAFE",
                armed ? 0x104A34 : WhiteSpaceHubPanels.CYBER_CARD,
                armed ? 0xFF6EE7B7 : 0xFFCBD5E1,
                hovered == DockAction.TOGGLE_ARM,
                armed ? WhiteSpaceHubPanels.CYBER_EMERALD : WhiteSpaceHubPanels.CYBER_CRIMSON);

        boolean busy = ClientConsoleState.isStrikeActiveLocked();
        int cdTicks = ClientConsoleState.getRemainingCooldownTicks(selectedSkillIndex);
        String launchText = busy ? "BUSY" : (cdTicks > 0 ? ("CD " + ((cdTicks + 19) / 20) + "s") : "LAUNCH");
        int launchRgb = (busy || cdTicks > 0) ? 0x3A240A : (armed ? 0x991B1B : WhiteSpaceHubPanels.CYBER_CARD);
        int launchTxt = (busy || cdTicks > 0) ? 0xFFFCD34D : (armed ? 0xFFFFFFFF : 0xFF64748B);
        drawDockPill(graphics, bar.launchX(), by, bar.launchW(), PILL_H, launchText,
                launchRgb, launchTxt, hovered == DockAction.LAUNCH, -1);

        drawDockPill(graphics, bar.abortX(), by, bar.abortW(), PILL_H, "ABORT",
                0x3B2908, 0xFFFDE68A, hovered == DockAction.ABORT, WhiteSpaceHubPanels.CYBER_AMBER);

        drawDockPill(graphics, bar.exitX(), by, bar.exitW(), PILL_H, "EXIT",
                WhiteSpaceHubPanels.CYBER_CARD, 0xFFFFFFFF, hovered == DockAction.EXIT, -1);
    }

    private void drawDockPill(
            GuiGraphics g,
            int x, int y, int w, int h,
            String text,
            int baseRgb,
            int textArgb,
            boolean hovered,
            int dotRgb
    ) {
        int fill = hovered ? SaoUi.mix(baseRgb, WhiteSpaceHubPanels.CYBER_CYAN, 0.30f) : baseRgb;
        SaoUi.shadow(g, x, y + 1, w, h, 0x02060B, hovered ? 0.45f : 0.25f, SaoUi.PILL, false);
        WhiteSpaceHubPanels.drawRoundedPlate(g, x, y, w, h,
                fill, 0.92f,
                hovered ? WhiteSpaceHubPanels.CYBER_GLOW : WhiteSpaceHubPanels.CYBER_CYAN,
                hovered ? 0.96f : 0.56f, SaoUi.PILL);

        float textCenterX = x + w * 0.5f;
        if (dotRgb >= 0 && w >= 48) {
            SaoUi.disc(g, x + 7, y + (h - 6) / 2, 6, dotRgb, 1.0f, SaoUi.FACE);
            textCenterX += 4f;
        }
        float availW = w - (dotRgb >= 0 ? 18f : 10f);
        float tw = UiApi.measure(g, UiApi.Font.LABEL, text, 1.0f);
        float sc = tw > availW && tw > 1f ? Math.max(0.60f, (availW / tw) * 0.90f) : 0.82f;
        UiApi.text(g, UiApi.Font.LABEL, text, textCenterX, y + h * 0.5f + 3.0f, 0.5f, sc, textArgb);
    }

    private DockAction hitBottomDock(double mouseX, double mouseY) {
        int by = height - 31;
        if (mouseY < by || mouseY > by + PILL_H) {
            return DockAction.NONE;
        }
        BarLayout bar = computeBarLayout(width);
        if (inRect(mouseX, bar.prevX(), bar.prevW())) return DockAction.PREV_SKILL;
        if (inRect(mouseX, bar.skillBtnX(), bar.skillBtnW())) return DockAction.CYCLE_SKILL;
        if (inRect(mouseX, bar.nextX(), bar.nextW())) return DockAction.NEXT_SKILL;
        if (inRect(mouseX, bar.centerX(), bar.centerW())) return DockAction.CENTER_CAM;
        if (inRect(mouseX, bar.armX(), bar.armW())) return DockAction.TOGGLE_ARM;
        if (inRect(mouseX, bar.launchX(), bar.launchW())) return DockAction.LAUNCH;
        if (inRect(mouseX, bar.abortX(), bar.abortW())) return DockAction.ABORT;
        if (inRect(mouseX, bar.exitX(), bar.exitW())) return DockAction.EXIT;
        return DockAction.NONE;
    }

    private static boolean inRect(double mx, int x, int w) {
        return mx >= x && mx <= x + w;
    }

    private boolean isInWorldViewport(double mx, double my) {
        if (!hudExpanded) {
            TopBarLayout tb = computeTopBarLayout(width);
            if (mx >= tb.viewX() && mx <= width - 10 && my >= TOP_BAR_Y && my <= TOP_BAR_Y + TOP_BAR_H) {
                return false;
            }
            BarLayout bar = computeBarLayout(width);
            int by = height - 31;
            if (inRect(mx, bar.exitX(), bar.exitW()) && my >= by && my <= by + PILL_H) {
                return false;
            }
            return true;
        }
        if (my <= topSafeHeight() || my >= height - BOTTOM_SAFE_H) {
            return false;
        }
        if (showRails()) {
            if (leftRailOpen) {
                if (mx >= 10 && mx <= 10 + leftRailW() && my >= TOP_SAFE_RAILS_H && my <= TOP_SAFE_RAILS_H + leftRailHeight()) {
                    return false;
                }
            } else if (mx >= 4 && mx <= 20 && my >= edgeTabY() && my <= edgeTabY() + 38) {
                return false;
            }
            if (rightRailOpen) {
                RightRailMetrics rm = computeRightRail();
                if (mx >= rm.rx() && mx <= rm.rx() + rm.rw() && my >= rm.ry() && my <= rm.ry() + rm.rh()) {
                    return false;
                }
            } else if (mx >= width - 20 && mx <= width - 4 && my >= edgeTabY() && my <= edgeTabY() + 38) {
                return false;
            }
        }
        return true;
    }

    private record CandidateEntity(
            Entity entity, float sx, float sy, float halfBox,
            boolean moving, float speedMs, double dx, double dz, Vec3 dm,
            boolean isLocked, boolean hovered, boolean isPlayer, boolean isHostile,
            int priority, double mouseDistSq
    ) {
    }

    private void renderLiveEntities(GuiGraphics graphics, int mouseX, int mouseY) {
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        int lockedId = ClientSatelliteCamera.getLockedEntityId();
        Vec3 camPos = new Vec3(ClientSatelliteCamera.getCamX(), ClientSatelliteCamera.getCamY(), ClientSatelliteCamera.getCamZ());
        int minY = topSafeHeight() + 4;
        int maxY = height - BOTTOM_SAFE_H - 4;

        List<CandidateEntity> candidates = new ArrayList<>();
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            if (entity.distanceToSqr(camPos) > 260.0 * 260.0) {
                continue;
            }
            ClientSatelliteCamera.ScreenPoint sp = ClientSatelliteCamera.projectWorldToScreen(
                    entity.getX(),
                    entity.getY() + entity.getBbHeight() * 0.55,
                    entity.getZ(),
                    width,
                    height
            );
            if (sp == null || sp.y() < minY || sp.y() > maxY) {
                continue;
            }

            double dx = entity.getX() - entity.xOld;
            double dz = entity.getZ() - entity.zOld;
            double stepSpeed = (entity.tickCount < 2 || Math.abs(dx) > 4.0 || Math.abs(dz) > 4.0)
                    ? 0.0
                    : Math.hypot(dx, dz) * 20.0;
            Vec3 dm = entity.getDeltaMovement();
            double velSpeed = Math.hypot(dm.x, dm.z) * 20.0;
            float speedMs = (float) Math.min(80.0, Math.max(stepSpeed, velSpeed));
            boolean moving = speedMs > 0.35f;

            boolean isLocked = entity.getId() == lockedId;
            boolean isPlayer = entity instanceof Player;
            boolean isHostile = entity instanceof Enemy;

            float halfBox = Mth.clamp(380.0f / Math.max(12.0f, sp.depth()), 6.0f, 15.0f);
            double mdx = mouseX - sp.x();
            double mdy = mouseY - sp.y();
            double mouseDistSq = mdx * mdx + mdy * mdy;
            boolean hovered = Math.abs(mdx) <= Math.max(14.0f, halfBox + 4)
                    && Math.abs(mdy) <= Math.max(14.0f, halfBox + 4);

            if (!isLocked && !hovered && !isPlayer && !moving && !isHostile) {
                continue;
            }

            int priority = isLocked ? 4 : (hovered ? 3 : (isPlayer ? 2 : (moving ? 1 : 0)));
            candidates.add(new CandidateEntity(
                    entity, sp.x(), sp.y(), halfBox,
                    moving, speedMs, dx, dz, dm,
                    isLocked, hovered, isPlayer, isHostile,
                    priority, mouseDistSq
            ));
        }

        candidates.sort(Comparator.comparingInt(CandidateEntity::priority).reversed()
                .thenComparingDouble(CandidateEntity::mouseDistSq));

        int maxShown = Math.min(8, candidates.size());
        List<int[]> placedTags = new ArrayList<>();
        for (int i = 0; i < maxShown; i++) {
            CandidateEntity c = candidates.get(i);
            Entity entity = c.entity();

            int bx0 = Math.round(c.sx() - c.halfBox());
            int by0 = Math.round(c.sy() - c.halfBox());
            int bx1 = Math.round(c.sx() + c.halfBox());
            int by1 = Math.round(c.sy() + c.halfBox());

            int col;
            if (c.isLocked()) col = 0xFFEF4444;
            else if (c.isPlayer()) col = entity == minecraft.player ? 0xFF22C55E : 0xFFFB923C;
            else if (c.moving()) col = c.isHostile() ? 0xFFFF5722 : 0xFFFACC15;
            else col = 0xFFEA580C;
            if (c.hovered()) col = 0xFFFFFFFF;

            drawCornerBrackets(graphics, bx0, by0, bx1, by1, c.isLocked() ? 5 : 3, col);

            String name = entity.getDisplayName().getString();
            if (name.length() > 16) {
                name = name.substring(0, 15) + ".";
            }

            if (c.isLocked() || c.hovered() || c.moving() || c.isPlayer()) {
                String motionBadge = c.moving()
                        ? String.format(Locale.ROOT, "%.1fm/s", c.speedMs())
                        : "STATIC";
                String tag = c.isLocked()
                        ? "LOCK · " + name + " · " + motionBadge
                        : name + " · " + motionBadge;
                int pw = Math.max(54, Math.round(UiApi.measure(graphics, UiApi.Font.LABEL, tag, 0.72f)) + 14);
                int tx = Mth.clamp(Math.round(c.sx() - pw * 0.5f), 8, Math.max(8, width - pw - 8));
                int ty = resolveNonOverlappingTagY(by0 - 16, tx, pw, 14, minY, maxY, placedTags);
                if (ty < by0 - 18 || ty > by0 - 12) {
                    int cx = Math.round(c.sx());
                    graphics.fill(cx, Math.min(ty + 14, by0), cx + 1, Math.max(ty + 14, by0), (col & 0x00FFFFFF) | 0x88000000);
                }
                WhiteSpaceHubPanels.drawRoundedPlate(graphics, tx, ty, pw, 14,
                        0x091624, 0.86f, col & 0x00FFFFFF, 0.92f, SaoUi.PILL);
                UiApi.text(graphics, UiApi.Font.LABEL, tag, tx + pw * 0.5f, ty + 9.5f, 0.5f, 0.72f, col);
            }

            if (c.moving() && (Math.abs(c.dx()) > 1.0e-3 || Math.abs(c.dz()) > 1.0e-3
                    || Math.abs(c.dm().x) > 1.0e-3 || Math.abs(c.dm().z) > 1.0e-3)) {
                double vx = Math.abs(c.dx()) >= Math.abs(c.dm().x) ? c.dx() : c.dm().x;
                double vz = Math.abs(c.dz()) >= Math.abs(c.dm().z) ? c.dz() : c.dm().z;
                double len = Math.hypot(vx, vz);
                if (len > 1.0e-4) {
                    ClientSatelliteCamera.ScreenPoint ahead = ClientSatelliteCamera.projectWorldToScreen(
                            entity.getX() + (vx / len) * Math.min(8.0, c.speedMs() * 0.8),
                            entity.getY() + entity.getBbHeight() * 0.55,
                            entity.getZ() + (vz / len) * Math.min(8.0, c.speedMs() * 0.8),
                            width,
                            height
                    );
                    if (ahead != null) {
                        drawScreenLine(graphics, Math.round(c.sx()), Math.round(c.sy()),
                                Math.round(ahead.x()), Math.round(ahead.y()), col);
                    }
                }
            }

            entityHitboxes.add(new RenderedEntityHitbox(
                    entity.getId(), name, c.sx(), c.sy(), c.halfBox(), c.moving(), c.speedMs()));
        }
    }

    private void renderProjectedTargetAndBlast(GuiGraphics graphics) {
        int refY = autoY ? Math.max(targetY, 64) : targetY;
        if (minecraft != null && minecraft.level != null && autoY) {
            BlockPos top = minecraft.level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                    new BlockPos(targetX, targetY, targetZ));
            refY = top.getY();
        }

        ClientSatelliteCamera.ScreenPoint center = ClientSatelliteCamera.projectWorldToScreen(
                targetX + 0.5, refY + 0.2, targetZ + 0.5, width, height);
        TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(selectedSkillIndex);
        boolean isGrav = sk != null && sk.isGravitia();
        float blastR = sk != null ? WeaponFootprintRenderer.previewRadius(sk, power) : 0.0f;
        int skillAccent = sk != null
                ? ClientRimulibIntegration.resolveSkillColor(sk.index(), sk.color())
                : WhiteSpaceHubPanels.CYBER_CYAN;
        int accentRgb = (skillAccent & 0x00FFFFFF) != 0 ? (skillAccent & 0x00FFFFFF) : WhiteSpaceHubPanels.CYBER_CYAN;
        if (center != null) {
            int px = Math.round(center.x());
            int py = Math.round(center.y());
            int lockCol = armed ? WhiteSpaceHubPanels.CYBER_CRIMSON : WhiteSpaceHubPanels.CYBER_EMERALD;
            SaoUi.reticle(graphics, px, py, lockCol, 1.0f, 1.0f);
            float flash = Mth.clamp((lockFlashUntilMs - System.currentTimeMillis()) / 900.0f, 0.0f, 1.0f);
            int half = Math.round(14 + flash * 8f);
            int brkCol = flash > 0.05f ? 0xFFFFFFFF : (0xFF000000 | lockCol);
            drawCornerBrackets(graphics, px - half, py - half, px + half, py + half, 6, brkCol);
            String lockTag = flash > 0.1f
                    ? "LOCKED!"
                    : (isGrav ? "LOCKED · WORLDWIDE" : (blastR > 1.0f ? String.format(Locale.ROOT, "LOCKED · R=%.0fm", blastR) : "LOCKED"));
            int ltw = Math.max(60, Math.round(UiApi.measure(graphics, UiApi.Font.MONO, lockTag, 0.70f)) + 12);
            WhiteSpaceHubPanels.drawRoundedPlate(graphics, px - ltw / 2, py + half + 4, ltw, 14,
                    0x07121E, 0.88f, brkCol & 0x00FFFFFF, 0.92f, SaoUi.PILL);
            UiApi.text(graphics, UiApi.Font.MONO, lockTag, px, py + half + 13.5f, 0.5f, 0.68f, brkCol);
        }

        if (blastR > 1.0f) {
            int primaryCol = armed ? 0xCCEF4444 : (isGrav ? 0xDDC084FC : (0xCC000000 | accentRgb));
            int secondaryCol = armed ? 0xAAFCA5A5 : (isGrav ? 0xAAEF4444 : 0xAA7DD3FC);
            WeaponFootprintRenderer.drawFootprint(
                    graphics,
                    sk,
                    power,
                    targetX + 0.5, refY + 0.25, targetZ + 0.5,
                    0, 0, width, height,
                    primaryCol,
                    secondaryCol,
                    (wx, wy, wz) -> {
                        ClientSatelliteCamera.ScreenPoint pt = ClientSatelliteCamera.projectWorldToScreen(wx, wy, wz, width, height);
                        return pt != null ? new double[]{pt.x(), pt.y()} : null;
                    }
            );
        }

        for (WardInfo w : BulwarkView.wards()) {
            if (w.radius() > 1.0f) {
                drawProjectedCircleRing(graphics, w.x(), w.y() + 0.3, w.z(), w.radius(), 0xCCA855F7);
            }
        }
        for (S2CMapTilePacket.WardBlip wb : ClientConsoleState.mapCache().getWardBlips()) {
            if (wb.radius() > 1.0f) {
                drawProjectedCircleRing(graphics, wb.x() + 0.5, wb.y() + 0.3, wb.z() + 0.5, wb.radius(),
                        wb.holding() ? 0xCCA855F7 : 0x8838BDF8);
            }
        }
    }

    private void drawProjectedCircleRing(GuiGraphics graphics, double cx, double cy, double cz, float radius, int ringCol) {
        int segs = 28;
        ClientSatelliteCamera.ScreenPoint prev = null;
        ClientSatelliteCamera.ScreenPoint first = null;
        for (int i = 0; i < segs; i++) {
            double ang = (Math.PI * 2.0 * i) / segs;
            double rx = cx + Math.cos(ang) * radius;
            double rz = cz + Math.sin(ang) * radius;
            ClientSatelliteCamera.ScreenPoint pt = ClientSatelliteCamera.projectWorldToScreen(rx, cy, rz, width, height);
            if (pt != null && prev != null) {
                drawScreenLine(graphics, Math.round(prev.x()), Math.round(prev.y()),
                        Math.round(pt.x()), Math.round(pt.y()), ringCol);
            }
            if (i == 0) first = pt;
            prev = pt;
        }
        if (prev != null && first != null) {
            drawScreenLine(graphics, Math.round(prev.x()), Math.round(prev.y()),
                    Math.round(first.x()), Math.round(first.y()), ringCol);
        }
    }

    private static void drawCornerBrackets(GuiGraphics g, int x0, int y0, int x1, int y1, int len, int color) {
        g.fill(x0, y0, x0 + len, y0 + 1, color);
        g.fill(x0, y0, x0 + 1, y0 + len, color);
        g.fill(x1 - len + 1, y0, x1 + 1, y0 + 1, color);
        g.fill(x1, y0, x1 + 1, y0 + len, color);
        g.fill(x0, y1, x0 + len, y1 + 1, color);
        g.fill(x0, y1 - len + 1, x0 + 1, y1 + 1, color);
        g.fill(x1 - len + 1, y1, x1 + 1, y1 + 1, color);
        g.fill(x1, y1 - len + 1, x1 + 1, y1 + 1, color);
    }

    private static void drawScreenLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        Minecraft mc = Minecraft.getInstance();
        int maxW = mc != null && mc.screen != null ? mc.screen.width : 1920;
        int maxH = mc != null && mc.screen != null ? mc.screen.height : 1080;
        WhiteSpaceHubPanels.drawClippedLine(g, x0, y0, x1, y1, 0, 0, maxW, maxH, color);
    }

    private void playUiClick() {
        playSfx(TssSounds.uiClick(), 0.72f, 1.0f);
    }

    private void playSfx(net.minecraft.sounds.SoundEvent sound, float vol, float pitch) {
        if (sound != null) {
            com.lvs.controlyourstar.client.ClientTssAudio.playDeskSmart(consolePos, sound, vol, pitch);
        }
    }

    private boolean handleLeftRailClick(double mouseX, double mouseY) {
        if (!leftRailOpen) {
            if (inRect(mouseX, 4, 16) && mouseY >= edgeTabY() && mouseY <= edgeTabY() + 38) {
                playUiClick();
                leftRailOpen = true;
                return true;
            }
            return false;
        }
        int lx = 10;
        int ly = TOP_SAFE_RAILS_H;
        int lw = leftRailW();
        int lh = leftRailHeight();
        if (!inRect(mouseX, lx, lw) || mouseY < ly || mouseY > ly + lh) {
            return false;
        }
        if (inRect(mouseX, lx + lw - 20, 14) && mouseY >= ly + 4 && mouseY <= ly + 18) {
            playUiClick();
            leftRailOpen = false;
            return true;
        }
        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        int visibleSlots = Math.min(6, Math.max(4, (lh - 26) / 24));
        int offset = Mth.clamp(skillScrollOffset, 0, Math.max(0, skills.size() - visibleSlots));
        int count = Math.min(visibleSlots, Math.max(0, skills.size() - offset));
        int cardsTop = ly + 24;
        int cardPitch = Math.max(22, (lh - 28) / Math.max(1, visibleSlots));
        int cardH = Math.max(20, cardPitch - 3);
        int cw = lw - 12;
        int cx = lx + 6;
        for (int i = 0; i < count; i++) {
            int cy = cardsTop + i * cardPitch;
            if (inRect(mouseX, cx, cw) && mouseY >= cy && mouseY <= cy + cardH) {
                playUiClick();
                selectSkill(skills.get(offset + i).index());
                return true;
            }
        }
        return true;
    }

    private boolean handleRightRailClick(double mouseX, double mouseY) {
        if (!rightRailOpen) {
            if (inRect(mouseX, width - 20, 16) && mouseY >= edgeTabY() && mouseY <= edgeTabY() + 38) {
                playUiClick();
                rightRailOpen = true;
                return true;
            }
            return false;
        }
        RightRailMetrics m = computeRightRail();
        if (!inRect(mouseX, m.rx(), m.rw()) || mouseY < m.ry() || mouseY > m.ry() + m.rh()) {
            return false;
        }
        playUiClick();

        if (inRect(mouseX, m.rx() + m.rw() - 19, 14) && mouseY >= m.ry() + 4 && mouseY <= m.ry() + 18) {
            rightRailOpen = false;
            activeRightSlider = -1;
            return true;
        }

        if (inRect(mouseX, m.resetX(), m.resetW()) && mouseY >= m.resetY() && mouseY <= m.resetY() + m.resetH()) {
            resetCurrentTuning();
            return true;
        }

        if (m.tabbed() && mouseY >= m.tabY() && mouseY <= m.tabY() + m.tabH()) {
            int halfW = (m.rw() - 16) / 2;
            int t0X = m.rx() + 6;
            int t1X = t0X + halfW + 4;
            if (inRect(mouseX, t0X, halfW)) {
                rightRailTab = 0;
                return true;
            }
            if (inRect(mouseX, t1X, halfW)) {
                rightRailTab = 1;
                return true;
            }
        }

        boolean showTune = !m.tabbed() || rightRailTab == 0;
        boolean showCtrl = !m.tabbed() || rightRailTab == 1;

        if (showTune) {
            int minusX = m.rx() + 6;
            int plusX = m.rx() + m.rw() - 24;
            if (mouseY >= m.sliderY0() && mouseY <= m.sliderY0() + 15) {
                if (inRect(mouseX, minusX, 18)) {
                    adjustRange(-1);
                    return true;
                }
                if (inRect(mouseX, plusX, 18)) {
                    adjustRange(1);
                    return true;
                }
            }

            int sliderCount = m.hasWidth() ? 4 : 3;
            for (int i = 0; i < sliderCount; i++) {
                int sy = m.sliderY0() + i * m.sliderPitch();
                int hitTop = i == 0 ? (sy + 14) : sy;
                if (inRect(mouseX, m.trackX0(), m.trackX1() - m.trackX0()) && mouseY >= hitTop && mouseY <= sy + m.sliderPitch()) {
                    activeRightSlider = i;
                    applyRightSlider(i, mouseX);
                    pushConsoleState();
                    return true;
                }
            }

            if (mouseY >= m.zoomY() && mouseY <= m.zoomY() + m.zoomH()) {
                int zMinusX = m.rx() + 6;
                int zPlusX = zMinusX + 21;
                if (inRect(mouseX, zMinusX, 19)) {
                    ClientSatelliteCamera.adjustAltitude(14.0, -0.15f);
                    return true;
                }
                if (inRect(mouseX, zPlusX, 19)) {
                    ClientSatelliteCamera.adjustAltitude(-14.0, 0.15f);
                    return true;
                }
                if (m.tabbed()) {
                    int qx = zPlusX + 22;
                    int qw = (m.rx() + m.rw() - 6 - qx - 3) / 2;
                    if (inRect(mouseX, qx, qw)) {
                        breakBlocks = !breakBlocks;
                        playSfx(TssSounds.switchToggle(), 0.75f, breakBlocks ? 1.05f : 0.90f);
                        pushConsoleState();
                        return true;
                    }
                    if (inRect(mouseX, qx + qw + 3, qw)) {
                        eraseAll = !eraseAll;
                        playSfx(TssSounds.switchToggle(), 0.80f, eraseAll ? 1.12f : 0.88f);
                        pushConsoleState();
                        return true;
                    }
                }
            }
        }

        if (showCtrl) {
            int colW = (m.rw() - 16) / 2;
            int col0X = m.rx() + 6;
            int col1X = col0X + colW + 4;
            int th = m.togH();

            int r0y = m.togY0();
            if (mouseY >= r0y && mouseY <= r0y + th) {
                if (inRect(mouseX, col0X, colW)) {
                    breakBlocks = !breakBlocks;
                    playSfx(TssSounds.switchToggle(), 0.75f, breakBlocks ? 1.05f : 0.90f);
                    pushConsoleState();
                    return true;
                }
                if (inRect(mouseX, col1X, colW)) {
                    eraseAll = !eraseAll;
                    playSfx(TssSounds.switchToggle(), 0.80f, eraseAll ? 1.12f : 0.88f);
                    pushConsoleState();
                    return true;
                }
            }

            int r1y = m.togY0() + m.togPitch();
            if (mouseY >= r1y && mouseY <= r1y + th) {
                if (inRect(mouseX, col0X, colW)) {
                    filmsForAll = !filmsForAll;
                    CutsceneDirector.setEveryone(filmsForAll);
                    pushConsoleState();
                    ClientConsoleState.showFeedback(true, Component.translatable(
                            filmsForAll ? "message.control_your_star.films_all_on" : "message.control_your_star.films_all_self"));
                    return true;
                }
                if (inRect(mouseX, col1X, colW)) {
                    boolean next = !ClientRimulibIntegration.isConsoleCutscenesEnabled();
                    ClientRimulibIntegration.setConsoleCutscenesEnabled(next);
                    ClientConsoleState.showFeedback(true, Component.translatable(
                            next ? "message.control_your_star.cutscene_on" : "message.control_your_star.cutscene_off"));
                    return true;
                }
            }

            int r2y = m.togY0() + 2 * m.togPitch();
            if (mouseY >= r2y && mouseY <= r2y + th) {
                if (inRect(mouseX, col0X, colW)) {
                    boolean next = !ClientRimulibIntegration.isPhotosensitiveMode();
                    ClientRimulibIntegration.setPhotosensitiveMode(next);
                    ClientConsoleState.showFeedback(true, Component.translatable(
                            next ? "message.control_your_star.photosensitive_on" : "message.control_your_star.photosensitive_off"));
                    return true;
                }
                if (inRect(mouseX, col1X, colW)) {
                    boolean next = !ClientConsoleState.isPolicyBlockWhileStrikeActive();
                    ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            ClientConsoleState.isPolicyPerSkillScope(),
                            next,
                            ClientConsoleState.isPolicyApplyInCreative(),
                            false
                    ));
                    return true;
                }
            }

            int r3y = m.togY0() + 3 * m.togPitch();
            if (mouseY >= r3y && mouseY <= r3y + th) {
                if (inRect(mouseX, col0X, colW)) {
                    cycleCooldownSeconds();
                    return true;
                }
                if (inRect(mouseX, col1X, colW)) {
                    boolean nextPerSkill = !ClientConsoleState.isPolicyPerSkillScope();
                    ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            nextPerSkill,
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            ClientConsoleState.isPolicyApplyInCreative(),
                            false
                    ));
                    return true;
                }
            }

            if (inRect(mouseX, m.gravX(), m.gravW()) && mouseY >= m.gravY() && mouseY <= m.gravY() + m.gravH()) {
                onGravitiaPressed();
                return true;
            }

            if (inRect(mouseX, m.saveX(), m.saveW()) && mouseY >= m.saveY() && mouseY <= m.saveY() + m.saveH()) {
                saveCurrentWaypoint();
                return true;
            }

            if (m.visibleRows() > 0) {
                List<TargetEntry> entries = WhiteSpaceHubPanels.buildTargetDirectory(consolePos, getBlockEntity());
                int offset = Mth.clamp(targetScrollOffset, 0, Math.max(0, entries.size() - m.visibleRows()));
                for (int r = 0; r < m.visibleRows() && (offset + r) < entries.size(); r++) {
                    int ry = m.rowY0() + r * m.rowPitch();
                    if (inRect(mouseX, m.rx() + 6, m.rw() - 12) && mouseY >= ry && mouseY <= ry + m.rowH()) {
                        TargetEntry entry = entries.get(offset + r);
                        if (entry.deletable() && mouseX >= m.delX()) {
                            ModNetwork.sendToServer(new C2SManageWaypointPacket(
                                    consolePos, C2SManageWaypointPacket.Action.REMOVE, entry.waypoint()));
                            return true;
                        }
                        this.targetX = entry.x();
                        this.targetY = entry.y();
                        this.targetZ = entry.z();
                        this.autoY = entry.autoY();
                        ClientSatelliteCamera.unlockEntity();
                        ClientSatelliteCamera.jumpCameraTo(targetX + 0.5, targetZ + 0.5);
                        if (entry.waypoint() != null) {
                            ModNetwork.sendToServer(new C2SManageWaypointPacket(
                                    consolePos, C2SManageWaypointPacket.Action.SELECT, entry.waypoint()));
                        } else {
                            pushConsoleState();
                        }
                        return true;
                    }
                }
            }
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (handleOmegaOverlayClick(mouseX, mouseY)) {
                return true;
            }
            if (hitTopViewToggle(mouseX, mouseY)) {
                playUiClick();
                ClientSatelliteCamera.toggleObliqueMode();
                return true;
            }
            if (hitTopNvToggle(mouseX, mouseY)) {
                playSfx(TssSounds.scanLock(), 0.7f, 1.05f);
                ClientSatelliteCamera.toggleNightVision();
                return true;
            }
            if (hitTopHudToggle(mouseX, mouseY)) {
                playUiClick();
                hudExpanded = !hudExpanded;
                return true;
            }
            if (!hudExpanded) {
                BarLayout bar = computeBarLayout(width);
                int by = height - 31;
                if (inRect(mouseX, bar.exitX(), bar.exitW()) && mouseY >= by && mouseY <= by + PILL_H) {
                    playUiClick();
                    onClose();
                    return true;
                }
            }
            DockAction dock = hudExpanded ? hitBottomDock(mouseX, mouseY) : DockAction.NONE;
            if (hudExpanded && dock == DockAction.NONE && !showRails()) {
                dock = hitTopTacticalStrip(mouseX, mouseY);
            }
            if (dock != DockAction.NONE) {
                playUiClick();
                switch (dock) {
                    case PREV_SKILL -> cycleSkill(-1);
                    case CYCLE_SKILL, NEXT_SKILL -> cycleSkill(1);
                    case CENTER_CAM -> ClientSatelliteCamera.jumpCameraTo(targetX + 0.5, targetZ + 0.5);
                    case TOGGLE_ARM -> {
                        armed = !armed;
                        omegaAuth.reset();
                        playSfx(TssSounds.safetyArm(), 0.85f, armed ? 1.05f : 0.85f);
                        pushConsoleState();
                    }
                    case LAUNCH -> onLaunchPressed();
                    case ABORT -> {
                        ClientRimulibIntegration.stopActiveCutscene();
                        playSfx(TssSounds.abort(), 0.90f, 1.0f);
                        ModNetwork.sendToServer(new C2SAbortStrikesPacket(consolePos));
                    }
                    case EXIT -> onClose();
                    case RANGE_MINUS -> adjustRange(-1);
                    case RANGE_PLUS -> adjustRange(1);
                    case ZOOM_OUT -> ClientSatelliteCamera.adjustAltitude(14.0, -0.15f);
                    case ZOOM_IN -> ClientSatelliteCamera.adjustAltitude(-14.0, 0.15f);
                    case TOGGLE_BREAK_BLOCKS -> {
                        breakBlocks = !breakBlocks;
                        playSfx(TssSounds.switchToggle(), 0.75f, breakBlocks ? 1.05f : 0.90f);
                        pushConsoleState();
                    }
                    case TOGGLE_ERASE_ALL -> {
                        eraseAll = !eraseAll;
                        playSfx(TssSounds.switchToggle(), 0.80f, eraseAll ? 1.12f : 0.88f);
                        pushConsoleState();
                    }
                    case TOGGLE_FILMS_ALL -> {
                        filmsForAll = !filmsForAll;
                        CutsceneDirector.setEveryone(filmsForAll);
                        pushConsoleState();
                    }
                    case TOGGLE_CUTSCENE -> ClientRimulibIntegration.setConsoleCutscenesEnabled(!ClientRimulibIntegration.isConsoleCutscenesEnabled());
                    case TOGGLE_COOLDOWN -> cycleCooldownSeconds();
                    case SAVE_WP -> saveCurrentWaypoint();
                    case LAUNCH_GRAVITIA -> onGravitiaPressed();
                    default -> {
                    }
                }
                return true;
            }

            if (showRails()) {
                if (handleLeftRailClick(mouseX, mouseY) || handleRightRailClick(mouseX, mouseY)) {
                    return true;
                }
            }
        }

        if (!isInWorldViewport(mouseX, mouseY)) {
            return false;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            lmbDownInViewport = true;
            lmbDraggedMap = false;
            lmbPressX = mouseX;
            lmbPressY = mouseY;
            dragPlaneY = getResolvedTargetY();
            return true;
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            rmbDragging = true;
            dragPlaneY = getResolvedTargetY();
            return true;
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            mmbDragging = true;
            return true;
        }
        return false;
    }

    private void lockTargetAtScreen(double mouseX, double mouseY) {
        RenderedEntityHitbox best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (RenderedEntityHitbox hb : entityHitboxes) {
            double r = Math.max(12.0, hb.halfBox() + 4.0);
            double ddx = mouseX - hb.sx();
            double ddy = mouseY - hb.sy();
            double dsq = ddx * ddx + ddy * ddy;
            if (Math.abs(ddx) <= r && Math.abs(ddy) <= r && dsq < bestDistSq) {
                bestDistSq = dsq;
                best = hb;
            }
        }
        if (best != null && minecraft != null && minecraft.level != null) {
            Entity e = minecraft.level.getEntity(best.entityId());
            if (e != null) {
                this.targetX = e.getBlockX();
                this.targetY = e.getBlockY();
                this.targetZ = e.getBlockZ();
                this.autoY = false;
                ClientSatelliteCamera.lockEntity(best.entityId());
                this.lockFlashUntilMs = System.currentTimeMillis() + 900L;
                pushConsoleState();
                return;
            }
        }

        BlockHitResult hit = ClientSatelliteCamera.pickBlockAtScreen(mouseX, mouseY, width, height);
        if (hit != null) {
            BlockPos bp = hit.getBlockPos();
            this.targetX = bp.getX();
            this.targetY = bp.getY();
            this.targetZ = bp.getZ();
            this.autoY = false;
            ClientSatelliteCamera.unlockEntity();
            this.lockFlashUntilMs = System.currentTimeMillis() + 900L;
            pushConsoleState();
        }
    }

    private void dragMapByScreenDelta(double mouseX, double mouseY, double dragX, double dragY) {
        Vec3 prevPt = ClientSatelliteCamera.pickGroundPointAtScreen(mouseX - dragX, mouseY - dragY, width, height, dragPlaneY);
        Vec3 curPt = ClientSatelliteCamera.pickGroundPointAtScreen(mouseX, mouseY, width, height, dragPlaneY);
        if (prevPt != null && curPt != null && prevPt.distanceToSqr(curPt) < 120.0 * 120.0) {
            ClientSatelliteCamera.applyWorldDragDelta(prevPt.x - curPt.x, prevPt.z - curPt.z);
            return;
        }
        double alt = Math.max(16.0, Math.abs(ClientSatelliteCamera.getCamY() - dragPlaneY));
        double scale = (alt * 1.15) / (Math.max(200.0, height) * Math.max(0.55, ClientSatelliteCamera.getZoom()));
        ClientSatelliteCamera.panScreen(-dragX * scale, dragY * scale);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (activeRightSlider >= 0) {
                activeRightSlider = -1;
                pushConsoleState();
            }
            if (lmbDownInViewport) {
                boolean wasDrag = lmbDraggedMap;
                lmbDownInViewport = false;
                lmbDraggedMap = false;
                if (!wasDrag) {
                    lockTargetAtScreen(mouseX, mouseY);
                }
            }
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            rmbDragging = false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            mmbDragging = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && activeRightSlider >= 0) {
            applyRightSlider(activeRightSlider, mouseX);
            long now = System.currentTimeMillis();
            if (now - lastSliderPushMs > 100L) {
                lastSliderPushMs = now;
                pushConsoleState();
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && lmbDownInViewport) {
            if (!lmbDraggedMap && Math.hypot(mouseX - lmbPressX, mouseY - lmbPressY) >= 5.0) {
                lmbDraggedMap = true;
            }
            if (lmbDraggedMap) {
                dragMapByScreenDelta(mouseX, mouseY, dragX, dragY);
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && rmbDragging) {
            dragMapByScreenDelta(mouseX, mouseY, dragX, dragY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && mmbDragging) {
            ClientSatelliteCamera.rotateYaw((float) (dragX * 0.45));
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double delta) {
        if (showRails()) {
            int lh = leftRailHeight();
            if (leftRailOpen && inRect(mouseX, 10, leftRailW()) && mouseY >= TOP_SAFE_RAILS_H && mouseY <= TOP_SAFE_RAILS_H + lh) {
                int totalSkills = ClientConsoleState.getSkills().size();
                int visibleSlots = Math.min(6, Math.max(4, (lh - 26) / 24));
                int maxOff = Math.max(0, totalSkills - visibleSlots);
                skillScrollOffset = Mth.clamp(skillScrollOffset + (delta < 0 ? 1 : -1), 0, maxOff);
                return true;
            }
            RightRailMetrics rm = computeRightRail();
            if (rightRailOpen && inRect(mouseX, rm.rx(), rm.rw()) && mouseY >= rm.ry() && mouseY <= rm.ry() + rm.rh() && rm.visibleRows() > 0) {
                int total = WhiteSpaceHubPanels.buildTargetDirectory(consolePos, getBlockEntity()).size();
                int maxOff = Math.max(0, total - rm.visibleRows());
                targetScrollOffset = Mth.clamp(targetScrollOffset + (delta < 0 ? 1 : -1), 0, maxOff);
                return true;
            }
        }
        ClientSatelliteCamera.adjustAltitudeTowardCursor(
                -delta * 14.0,
                (float) (delta * 0.14),
                mouseX,
                mouseY,
                width,
                height,
                getResolvedTargetY()
        );
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_6) {
            int slot = keyCode - GLFW.GLFW_KEY_1;
            List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
            if (slot < skills.size()) {
                selectSkill(skills.get(slot).index());
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (omegaAuth.stage() != OmegaAuthProtocol.STAGE_IDLE) {
                omegaAuth.reset();
                playUiClick();
                ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.omega_cancelled"));
                return true;
            }
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_C) {
            playUiClick();
            ClientSatelliteCamera.jumpCameraTo(targetX + 0.5, targetZ + 0.5);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_H) {
            playUiClick();
            ClientSatelliteCamera.jumpCameraTo(consolePos.getX() + 0.5, consolePos.getZ() + 0.5);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_EQUAL || keyCode == GLFW.GLFW_KEY_KP_ADD) {
            ClientSatelliteCamera.adjustAltitude(-14.0, 0.15f);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_MINUS || keyCode == GLFW.GLFW_KEY_KP_SUBTRACT) {
            ClientSatelliteCamera.adjustAltitude(14.0, -0.15f);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_V) {
            playUiClick();
            ClientSatelliteCamera.toggleObliqueMode();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_N) {
            playUiClick();
            ClientSatelliteCamera.toggleNightVision();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_R) {
            playUiClick();
            ClientSatelliteCamera.resetGimbal();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE) {
            onLaunchPressed();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        ClientSatelliteCamera.requestExit();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

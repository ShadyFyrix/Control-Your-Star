package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.ClientConsoleState;
import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.CenterHitKind;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHit;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHitKind;
import com.lvs.controlyourstar.data.SavedWaypoint;
import com.lvs.controlyourstar.network.S2CConsoleSyncPacket;
import com.lvs.controlyourstar.network.S2CMapTilePacket;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import org.joml.Matrix4fStack;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import cyou.rimuru.rimulib.mc1211.api.SkillApi;
import cyou.rimuru.rimulib.mc1211.bulwark.WardInfo;
import cyou.rimuru.rimulib.mc1211.client.api.UiApi;
import cyou.rimuru.rimulib.mc1211.client.bulwark.BulwarkView;
import cyou.rimuru.rimulib.mc1211.client.magic.AddonSkills;
import cyou.rimuru.rimulib.mc1211.client.magic.ClientSkills;
import cyou.rimuru.rimulib.mc1211.client.magic.SkillColors;
import cyou.rimuru.rimulib.mc1211.client.ui.SaoUi;
import cyou.rimuru.rimulib.mc1211.skill.Skill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Renders the dark translucent cyber-holographic 3-Wing FBO Hub (Left Arsenal, Center 3D Live Screen,
 * Right Calibration & Targets) at 2x Retina resolution using Rimulib {@link SaoUi} and {@link UiApi},
 * and exposes shared cyber-holographic widget helpers for {@link com.lvs.controlyourstar.client.gui.SatelliteCameraScreen}.
 */
public final class WhiteSpaceHubPanels {
    public static final ResourceLocation LEFT_TEX = ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "hub_left_panel");
    public static final ResourceLocation CENTER_TEX = ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "hub_center_panel");
    public static final ResourceLocation RIGHT_TEX = ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "hub_right_panel");

    public static final int CYBER_BG = 0x091624;
    public static final int CYBER_CARD = 0x0E2034;
    public static final int CYBER_CARD_HOT = 0x132D48;
    public static final int CYBER_CARD_SEL = 0x10354A;
    public static final int CYBER_CYAN = 0x38BDF8;
    public static final int CYBER_GLOW = 0x7DD3FC;
    public static final int CYBER_EMERALD = 0x10B981;
    public static final int CYBER_AMBER = 0xF59E0B;
    public static final int CYBER_CRIMSON = 0xEF4444;
    public static final int CYBER_VIOLET = 0xA855F7;
    public static final int CYBER_INK = 0xF1F5F9;
    public static final int CYBER_INK_DIM = 0x94A3B8;

    public enum TargetEntryKind {
        CONSOLE_ORIGIN,
        WAYPOINT,
        PLAYER
    }

    public record TargetEntry(
            TargetEntryKind kind,
            String name,
            int x,
            int y,
            int z,
            boolean autoY,
            SavedWaypoint waypoint
    ) {
        public boolean deletable() {
            return kind == TargetEntryKind.WAYPOINT && waypoint != null;
        }
    }

    public record PanelStateSnapshot(
            BlockPos consolePos,
            OrbitalConsoleBlockEntity be,
            int targetX,
            int targetY,
            int targetZ,
            boolean autoSurfaceY,
            int selectedSkillIndex,
            float power,
            float damage,
            float speed,
            boolean remoteLinked,
            boolean armed,
            boolean breakBlocks,
            boolean eraseAll,
            boolean allowGravitia,
            boolean live3DMode,
            int viewCenterX,
            int viewCenterZ,
            int mapScale,
            boolean hoverViewportValid,
            int hoverWorldX,
            int hoverWorldY,
            int hoverWorldZ,
            boolean hoverIsReal,
            int hoveredSkillSlot,
            CenterHitKind hoveredCenter,
            RightHit hoveredRight,
            int targetScrollOffset,
            double clockSec,
            boolean targetLocked,
            String lockedLabel,
            float lockFlash,
            float beamWidth,
            int beamColor,
            boolean filmsForAll,
            boolean cutscenesEnabled,
            int skillScrollOffset
    ) {
    }

    private static final ByteBufferBuilder PANEL_BUFFER = new ByteBufferBuilder(65536);
    private static final MultiBufferSource.BufferSource PANEL_BUFFER_SOURCE =
            MultiBufferSource.immediate(PANEL_BUFFER);

    private static TextureTarget leftFbo;
    private static TextureTarget centerFbo;
    private static TextureTarget rightFbo;
    private static boolean texturesRegistered = false;
    private static boolean ready = false;
    private static PanelStateSnapshot activeSnapshot;
    private static long activeSnapshotExpiresMs = 0L;
    private static boolean activeSnapshotFromScreen = false;
    private static double activeSnapshotDistSq = Double.MAX_VALUE;

    private static List<TargetEntry> cachedTargetDir = List.of();
    private static long cachedTargetDirMs = 0L;
    private static BlockPos cachedTargetDirPos = null;
    private static int cachedTargetDirCacheVer = -1;
    private static int cachedTargetDirWpCount = -1;

    private static long lastLeftHash = Long.MIN_VALUE;
    private static long lastRightHash = Long.MIN_VALUE;
    private static long lastCenterHash = Long.MIN_VALUE;
    private static long lastCenterRenderMs = 0L;
    private static Object lastLevelIdentity = null;

    private WhiteSpaceHubPanels() {
    }

    public static void requestUpdate(PanelStateSnapshot snapshot) {
        requestUpdate(snapshot, com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen.isScreenOpen(), 0.0);
    }

    public static void requestUpdate(PanelStateSnapshot snapshot, boolean fromActiveScreen, double distSq) {
        if (snapshot == null) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean expired = now > activeSnapshotExpiresMs;
        if (!expired && activeSnapshotFromScreen && !fromActiveScreen) {
            return;
        }
        if (!expired && !fromActiveScreen && !activeSnapshotFromScreen && distSq > activeSnapshotDistSq + 1.0) {
            return;
        }
        activeSnapshot = snapshot;
        activeSnapshotFromScreen = fromActiveScreen;
        activeSnapshotDistSq = distSq;
        activeSnapshotExpiresMs = now + 500L;
    }

    public static boolean isReady() {
        return ready && leftFbo != null && centerFbo != null && rightFbo != null;
    }

    public static List<TargetEntry> buildTargetDirectory(BlockPos consolePos, OrbitalConsoleBlockEntity be) {
        List<TargetEntry> entries = new ArrayList<>();
        Set<String> seenPlayers = new HashSet<>();
        if (consolePos != null) {
            entries.add(new TargetEntry(
                    TargetEntryKind.CONSOLE_ORIGIN,
                    "Console Origin",
                    consolePos.getX(),
                    consolePos.getY(),
                    consolePos.getZ(),
                    true,
                    null
            ));
        }
        if (be != null) {
            for (SavedWaypoint wp : be.getWaypoints()) {
                entries.add(new TargetEntry(
                        TargetEntryKind.WAYPOINT,
                        wp.name(),
                        wp.x(),
                        wp.y(),
                        wp.z(),
                        wp.autoY(),
                        wp
                ));
            }
        }
        for (S2CMapTilePacket.PlayerBlip blip : ClientConsoleState.mapCache().getPlayerBlips()) {
            if (seenPlayers.add(blip.name().toLowerCase(Locale.ROOT))) {
                entries.add(new TargetEntry(
                        TargetEntryKind.PLAYER,
                        blip.name(),
                        blip.x(),
                        blip.y(),
                        blip.z(),
                        false,
                        null
                ));
            }
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.level != null) {
            for (Player p : mc.level.players()) {
                String pname = p.getGameProfile().getName();
                if (seenPlayers.add(pname.toLowerCase(Locale.ROOT))) {
                    entries.add(new TargetEntry(
                            TargetEntryKind.PLAYER,
                            pname,
                            p.getBlockX(),
                            p.getBlockY(),
                            p.getBlockZ(),
                            false,
                            null
                    ));
                }
            }
        }
        return entries;
    }

    private static List<TargetEntry> getCachedTargetDirectory(PanelStateSnapshot snap, long nowMs, boolean screenOpen) {
        int cacheVer = ClientConsoleState.mapCache().getUpdateVersion();
        int wpCount = snap.be != null ? snap.be.getWaypoints().size() : -1;
        long refreshMs = screenOpen ? 250L : 1000L;
        boolean samePos = snap.consolePos != null ? snap.consolePos.equals(cachedTargetDirPos) : cachedTargetDirPos == null;
        if (!samePos || cacheVer != cachedTargetDirCacheVer || wpCount != cachedTargetDirWpCount
                || (nowMs - cachedTargetDirMs) >= refreshMs) {
            cachedTargetDir = buildTargetDirectory(snap.consolePos, snap.be);
            cachedTargetDirMs = nowMs;
            cachedTargetDirPos = snap.consolePos != null ? snap.consolePos.immutable() : null;
            cachedTargetDirCacheVer = cacheVer;
            cachedTargetDirWpCount = wpCount;
        }
        return cachedTargetDir;
    }

    public static void onRenderTickStart(float partialTick) {
        PanelStateSnapshot snap = activeSnapshot;
        if (snap == null) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        if (nowMs > activeSnapshotExpiresMs) {
            activeSnapshot = null;
            activeSnapshotFromScreen = false;
            activeSnapshotDistSq = Double.MAX_VALUE;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.noRender) {
            return;
        }
        if (mc.level != lastLevelIdentity) {
            lastLevelIdentity = mc.level;
            invalidateHashes();
            cachedTargetDir = List.of();
            cachedTargetDirMs = 0L;
        }
        ensureFbos(mc);

        boolean screenOpen = com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen.isScreenOpen();
        long leftHash = computeLeftHash(snap);
        List<TargetEntry> targetEntries = getCachedTargetDirectory(snap, nowMs, screenOpen);
        long rightHash = computeRightHash(snap, targetEntries);
        long centerHash = computeCenterHash(snap);
        long centerIntervalMs = screenOpen ? 50L : 400L;

        boolean drawLeft = !ready || leftHash != lastLeftHash;
        boolean drawRight = !ready || rightHash != lastRightHash;
        boolean drawCenter = !ready || centerHash != lastCenterHash || (nowMs - lastCenterRenderMs) >= centerIntervalMs;
        if (!drawLeft && !drawCenter && !drawRight) {
            return;
        }

        RenderSystem.backupProjectionMatrix();
        Matrix4fStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushMatrix();
        try {
            mvStack.identity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            SaoUi.resolution(3.0f);

            if (drawLeft) {
                renderLeftWingFbo(mc, snap);
                lastLeftHash = leftHash;
            }
            if (drawCenter) {
                renderCenterHubFbo(mc, snap);
                lastCenterHash = centerHash;
                lastCenterRenderMs = nowMs;
            }
            if (drawRight) {
                renderRightWingFbo(mc, snap, targetEntries);
                lastRightHash = rightHash;
            }
            ready = true;
        } finally {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            mvStack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private static void invalidateHashes() {
        lastLeftHash = Long.MIN_VALUE;
        lastRightHash = Long.MIN_VALUE;
        lastCenterHash = Long.MIN_VALUE;
        lastCenterRenderMs = 0L;
    }

    private static long mixHash(long h, long val) {
        h ^= val;
        return h * 0x9E3779B97F4A7C15L;
    }

    private static long computeLeftHash(PanelStateSnapshot snap) {
        long h = 0x1A2B3C4D5E6F7788L;
        h = mixHash(h, snap.armed ? 1L : 0L);
        h = mixHash(h, snap.selectedSkillIndex);
        h = mixHash(h, snap.hoveredSkillSlot);
        h = mixHash(h, snap.allowGravitia ? 1L : 0L);
        h = mixHash(h, snap.skillScrollOffset);
        h = mixHash(h, ClientConsoleState.isStrikeActiveLocked() ? 1L : 0L);
        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        int offset = Mth.clamp(snap.skillScrollOffset, 0, Math.max(0, skills.size() - 6));
        int count = Math.min(6, Math.max(0, skills.size() - offset));
        h = mixHash(h, skills.size());
        h = mixHash(h, count);
        for (int i = 0; i < count; i++) {
            TssBridge.SkillMetadata sm = skills.get(offset + i);
            h = mixHash(h, sm.index());
            int cdSec = (ClientConsoleState.getRemainingCooldownTicks(sm.index()) + 19) / 20;
            h = mixHash(h, cdSec);
            Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sm.index());
            h = mixHash(h, rimuSkill != null && ClientSkills.locked(rimuSkill) ? 1L : 0L);
            h = mixHash(h, rimuSkill != null && AddonSkills.unofficial(rimuSkill) ? 1L : 0L);
            h = mixHash(h, sm.selectWarning() != null ? sm.selectWarning().hashCode() : 0);
        }
        return h;
    }

    private static long computeRightHash(PanelStateSnapshot snap, List<TargetEntry> entries) {
        long h = 0x2B3C4D5E6F778899L;
        h = mixHash(h, snap.armed ? 1L : 0L);
        h = mixHash(h, snap.remoteLinked ? 1L : 0L);
        h = mixHash(h, snap.selectedSkillIndex);
        h = mixHash(h, Float.floatToIntBits(snap.power));
        h = mixHash(h, Float.floatToIntBits(snap.damage));
        h = mixHash(h, Float.floatToIntBits(snap.speed));
        h = mixHash(h, Float.floatToIntBits(snap.beamWidth));
        h = mixHash(h, snap.beamColor);
        h = mixHash(h, snap.filmsForAll ? 1L : 0L);
        h = mixHash(h, snap.cutscenesEnabled ? 1L : 0L);
        h = mixHash(h, ClientRimulibIntegration.isPhotosensitiveMode() ? 1L : 0L);
        h = mixHash(h, ClientConsoleState.isPolicyBlockWhileStrikeActive() ? 1L : 0L);
        h = mixHash(h, ClientConsoleState.getPolicyCooldownSeconds());
        h = mixHash(h, ClientConsoleState.isPolicyPerSkillScope() ? 1L : 0L);
        h = mixHash(h, ClientConsoleState.isPolicyApplyInCreative() ? 1L : 0L);
        h = mixHash(h, snap.breakBlocks ? 1L : 0L);
        h = mixHash(h, snap.eraseAll ? 1L : 0L);
        h = mixHash(h, snap.hoveredRight.kind().ordinal());
        h = mixHash(h, snap.hoveredRight.index());
        h = mixHash(h, snap.targetScrollOffset);
        h = mixHash(h, snap.targetX);
        h = mixHash(h, snap.targetZ);
        TssBridge.SkillMetadata activeSm = ClientConsoleState.findSkillByIndex(snap.selectedSkillIndex);
        if (activeSm != null) {
            h = mixHash(h, activeSm.hasWidth() ? 1L : 0L);
            h = mixHash(h, activeSm.colorPicker() ? 1L : 0L);
            h = mixHash(h, activeSm.powerSliders() ? 1L : 0L);
            h = mixHash(h, activeSm.speedSlider() ? 1L : 0L);
            h = mixHash(h, activeSm.erasureAllowed() ? 1L : 0L);
        }
        h = mixHash(h, entries.size());
        int offset = Mth.clamp(snap.targetScrollOffset, 0, Math.max(0, entries.size() - WhiteSpaceLayout.TARGET_VISIBLE_ROWS));
        for (int r = 0; r < WhiteSpaceLayout.TARGET_VISIBLE_ROWS && (offset + r) < entries.size(); r++) {
            TargetEntry e = entries.get(offset + r);
            h = mixHash(h, e.kind.ordinal());
            h = mixHash(h, e.x);
            h = mixHash(h, e.z);
            h = mixHash(h, e.name != null ? e.name.hashCode() : 0);
        }
        return h;
    }

    private static long computeCenterHash(PanelStateSnapshot snap) {
        long h = 0x3C4D5E6F778899AAL;
        h = mixHash(h, snap.consolePos != null ? snap.consolePos.asLong() : 0L);
        h = mixHash(h, snap.targetX);
        h = mixHash(h, snap.targetY);
        h = mixHash(h, snap.targetZ);
        h = mixHash(h, snap.autoSurfaceY ? 1L : 0L);
        h = mixHash(h, snap.selectedSkillIndex);
        h = mixHash(h, Float.floatToIntBits(snap.power));
        h = mixHash(h, Float.floatToIntBits(snap.beamWidth));
        h = mixHash(h, snap.beamColor);
        h = mixHash(h, snap.remoteLinked ? 1L : 0L);
        h = mixHash(h, snap.armed ? 1L : 0L);
        h = mixHash(h, snap.live3DMode ? 1L : 0L);
        h = mixHash(h, snap.viewCenterX);
        h = mixHash(h, snap.viewCenterZ);
        h = mixHash(h, snap.hoverViewportValid ? 1L : 0L);
        h = mixHash(h, snap.hoverWorldX);
        h = mixHash(h, snap.hoverWorldY);
        h = mixHash(h, snap.hoverWorldZ);
        h = mixHash(h, snap.hoveredCenter.ordinal());
        h = mixHash(h, snap.targetLocked ? 1L : 0L);
        h = mixHash(h, snap.lockedLabel != null ? snap.lockedLabel.hashCode() : 0);
        h = mixHash(h, snap.lockFlash > 0.01f ? 1L : 0L);
        h = mixHash(h, Float.floatToIntBits(snap.live3DMode ? Console3DFeedRenderer.getZoom() : LiveTacticalMapRenderer.getZoom()));
        h = mixHash(h, Console3DFeedRenderer.hasSnapshotFor(snap.consolePos) ? 1L : 0L);
        h = mixHash(h, snap.live3DMode ? Console3DFeedRenderer.getRenderVersion() : 0L);
        h = mixHash(h, LiveTacticalMapRenderer.isReady() ? 1L : 0L);
        h = mixHash(h, LiveTacticalMapRenderer.getCachedCoveragePercent());
        List<WardInfo> wards = BulwarkView.wards();
        h = mixHash(h, wards.size());
        for (int i = 0; i < Math.min(4, wards.size()); i++) {
            WardInfo wInfo = wards.get(i);
            h = mixHash(h, wInfo.id());
            h = mixHash(h, (wInfo.ticks() + 19) / 20);
        }
        List<S2CConsoleSyncPacket.ActiveStrikeDto> active = ClientConsoleState.getActiveStrikes();
        h = mixHash(h, active.size());
        if (!active.isEmpty()) {
            h = mixHash(h, (active.get(0).remainingTicks() + 19) / 20);
        }
        return h;
    }

    private static void renderLeftWingFbo(Minecraft mc, PanelStateSnapshot snap) {
        beginPanelFbo(leftFbo, WhiteSpaceLayout.LEFT_W, WhiteSpaceLayout.LEFT_H);
        GuiGraphics g = new GuiGraphics(mc, PANEL_BUFFER_SOURCE);

        int w = WhiteSpaceLayout.LEFT_W;
        int h = WhiteSpaceLayout.LEFT_H;
        drawCyberPanelShell(g, 6, 6, w - 12, h - 12, snap.armed ? CYBER_AMBER : CYBER_CYAN);

        UiApi.text(g, UiApi.Font.DISPLAY, "ARSENAL", 14f, 28f, 0f, 1.56f, 0xFFFFFFFF);
        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        int offset = Mth.clamp(snap.skillScrollOffset, 0, Math.max(0, skills.size() - 6));
        int count = Math.min(6, Math.max(0, skills.size() - offset));
        String unitBadge = skills.size() > 6
                ? String.format(Locale.ROOT, "ZONE A · %d-%d/%d", offset + 1, offset + count, skills.size())
                : ("ZONE A · " + count + " UNITS");
        UiApi.text(g, UiApi.Font.MONO, unitBadge, w - 14f, 27f, 1f, 1.18f,
                skills.size() > 6 ? argbOpaque(CYBER_GLOW) : argbOpaque(CYBER_CYAN));
        g.flush();
        SaoUi.rule(g, 12, 34, w - 24, CYBER_CYAN, 0.45f, 1.0f);

        String selectedWarning = "";
        for (int i = 0; i < count; i++) {
            TssBridge.SkillMetadata sm = skills.get(offset + i);
            int cx = WhiteSpaceLayout.LEFT_CARD_X;
            int cy = WhiteSpaceLayout.LEFT_CARD_Y0 + i * WhiteSpaceLayout.LEFT_CARD_PITCH;
            int cw = WhiteSpaceLayout.LEFT_CARD_W;
            int ch = WhiteSpaceLayout.LEFT_CARD_H;

            boolean selected = sm.index() == snap.selectedSkillIndex;
            if (selected && sm.selectWarning() != null && !sm.selectWarning().isBlank()) {
                selectedWarning = Component.translatable(sm.selectWarning()).getString();
            }
            boolean hovered = snap.hoveredSkillSlot == i;
            Skill rimuSkill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, sm.index());
            boolean rimuLocked = rimuSkill != null && ClientSkills.locked(rimuSkill);
            boolean locked = (sm.isGravitia() && !snap.allowGravitia) || rimuLocked;
            boolean addon = rimuSkill != null && AddonSkills.unofficial(rimuSkill);
            int cd = ClientConsoleState.getRemainingCooldownTicks(sm.index());
            boolean busyLocked = ClientConsoleState.isStrikeActiveLocked();

            drawTssWeaponCard(g, cx, cy, cw, ch, sm, offset + i, selected, hovered, locked, cd, addon, busyLocked);
        }

        if (!selectedWarning.isBlank()) {
            int wy = h - 21;
            drawRoundedPlate(g, 18, wy, w - 36, 15, 0x362008, 0.94f, 0xF59E0B, 0.85f, SaoUi.PILL);
            String warnText = "! " + (selectedWarning.length() > 30 ? selectedWarning.substring(0, 29) + "..." : selectedWarning);
            UiApi.text(g, UiApi.Font.MONO, warnText, w * 0.5f, wy + 10.6f, 0.5f, 0.72f, 0xFFFDE68A);
        }
        g.flush();
    }

    public static void drawTssWeaponCard(
            GuiGraphics g,
            int cx, int cy, int cw, int ch,
            TssBridge.SkillMetadata sm,
            int slotIdx,
            boolean selected,
            boolean hovered,
            boolean locked,
            int cdTicks
    ) {
        drawTssWeaponCard(g, cx, cy, cw, ch, sm, slotIdx, selected, hovered, locked, cdTicks, false);
    }

    public static void drawTssWeaponCard(
            GuiGraphics g,
            int cx, int cy, int cw, int ch,
            TssBridge.SkillMetadata sm,
            int slotIdx,
            boolean selected,
            boolean hovered,
            boolean locked,
            int cdTicks,
            boolean isAddon
    ) {
        drawTssWeaponCard(g, cx, cy, cw, ch, sm, slotIdx, selected, hovered, locked, cdTicks, isAddon, false);
    }

    public static void drawTssWeaponCard(
            GuiGraphics g,
            int cx, int cy, int cw, int ch,
            TssBridge.SkillMetadata sm,
            int slotIdx,
            boolean selected,
            boolean hovered,
            boolean locked,
            int cdTicks,
            boolean isAddon,
            boolean busyLocked
    ) {
        int resolvedColor = ClientRimulibIntegration.resolveSkillColor(sm.index(), sm.color());
        int accentRgb = resolvedColor != 0 ? (resolvedColor & 0x00FFFFFF) : CYBER_CYAN;
        if (selected) accentRgb = CYBER_CYAN;
        else if (locked) accentRgb = CYBER_CRIMSON;
        else if (cdTicks > 0 || busyLocked) accentRgb = CYBER_AMBER;

        int fillRgb = selected ? CYBER_CARD_SEL : (hovered ? CYBER_CARD_HOT : CYBER_CARD);
        if (locked) {
            fillRgb = 0x1A1018;
        }
        SaoUi.shadow(g, cx, cy + 2, cw, ch, 0x02060B, selected ? 0.50f : 0.30f, SaoUi.C4, false);
        int rimRgb = selected ? CYBER_GLOW : (hovered ? CYBER_CYAN : (locked ? CYBER_CRIMSON : 0x1E4B6E));
        float rimAlpha = selected ? 1.0f : (hovered ? 0.85f : (locked ? 0.75f : 0.65f));
        drawRoundedPlate(g, cx, cy, cw, ch, fillRgb, selected ? 0.96f : 0.92f, rimRgb, rimAlpha, SaoUi.C4);

        // Left luminous edge bar
        SaoUi.plate(g, cx + 5, cy + 7, 3, ch - 14, accentRgb, 1.0f, SaoUi.C2, false);

        // Official 64x32 TSS skill banner texture (enlarged to fill card cleanly)
        int artW = Math.min(84, Math.max(44, (int) (cw * 0.28f)));
        int artH = Math.max(22, Math.min(ch - 12, artW / 2));
        int artX = cx + 11;
        int artY = cy + (ch - artH) / 2;
        drawRoundedPlate(g, artX - 1, artY - 1, artW + 2, artH + 2, 0x06101A, 0.95f,
                selected ? CYBER_GLOW : 0x26547C, selected ? 0.95f : 0.70f, SaoUi.C2);
        g.flush();

        ResourceLocation artTex = ConsoleHubLayout.skillArtTexture(sm.id());
        if (HubRenderHelper.hasTextureResource(artTex)) {
            RenderSystem.setShaderColor(locked ? 0.45f : (cdTicks > 0 ? 0.72f : 1.0f),
                    locked ? 0.45f : (cdTicks > 0 ? 0.72f : 1.0f),
                    locked ? 0.50f : (cdTicks > 0 ? 0.78f : 1.0f), 1.0f);
            g.blit(artTex, artX, artY, artW, artH, 0f, 0f, 64, 32, 64, 32);
            g.flush();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        } else {
            SaoUi.plate(g, artX, artY, artW, artH, accentRgb, 0.85f, SaoUi.C2, false);
        }

        // Compute Status Pill first so title & subtitle never collide with it
        String badge = locked ? "LOCKED"
                : (cdTicks > 0 ? (((cdTicks + 19) / 20) + "s CD")
                : (busyLocked ? "BUSY" : (selected ? "SELECTED" : "READY")));
        int badgeRgb = locked ? CYBER_CRIMSON : ((cdTicks > 0 || busyLocked) ? CYBER_AMBER : (selected ? CYBER_CYAN : CYBER_EMERALD));
        float textX = artX + artW + 8f;
        float fullTextW = (cx + cw - 8f) - textX;
        int badgeW = Math.min((int) fullTextW - 14, Math.max(64, Math.round(UiApi.measure(g, UiApi.Font.MONO, badge, 1.02f)) + 16));
        int badgeH = 22;
        int bx = cx + cw - badgeW - 7;

        // Title & Subtitle (enlarged crisp high-contrast typography filling card cleanly)
        float maxTitleW = Math.max(52f, (bx - 7f) - textX);
        float titleW = UiApi.measure(g, UiApi.Font.LABEL, sm.title(), 1.0f);
        float titleScale = titleW > maxTitleW && titleW > 1f
                ? Math.max(0.90f, Math.min(1.34f, (maxTitleW / titleW) * 0.96f))
                : 1.34f;
        int titleColor = locked ? argbOpaque(CYBER_CRIMSON) : 0xFFFFFFFF;
        float titleY = ch >= 52 ? (cy + 27f) : (cy + 16f);
        UiApi.text(g, UiApi.Font.LABEL, sm.title(), textX, titleY, 0f, titleScale, titleColor);

        String tierPart = (sm.tier() != null && !sm.tier().isBlank()) ? sm.tier() : ("SS-0" + (slotIdx + 1));
        float addonReserve = isAddon ? 42f : 0f;
        float maxTierW = Math.max(40f, (bx - 7f - addonReserve) - textX);
        float rawTierW = UiApi.measure(g, UiApi.Font.MONO, tierPart, 1.0f);
        float tierScale = rawTierW * 1.08f > maxTierW && rawTierW > 1f
                ? Math.max(0.78f, Math.min(1.08f, (maxTierW / rawTierW) * 0.96f))
                : 1.08f;
        UiApi.text(g, UiApi.Font.MONO, tierPart, textX, titleY + 23f, 0f, tierScale, 0xFFF1F5F9);
        if (isAddon) {
            float tierEnd = textX + UiApi.measure(g, UiApi.Font.MONO, tierPart, tierScale) + 4f;
            int tagX = Math.min(bx - 39, Math.round(tierEnd));
            int tagY = Math.round(titleY + 11.5f);
            drawRoundedPlate(g, tagX, tagY, 37, 15, 0x24143A, 0.94f, CYBER_VIOLET, 0.90f, SaoUi.PILL);
            UiApi.text(g, UiApi.Font.MONO, "ADDON", tagX + 18.5f, tagY + 10.6f, 0.5f, 0.78f, 0xFFF3E8FF);
        }

        int by = cy + (ch - badgeH) / 2;
        drawRoundedPlate(g, bx, by, badgeW, badgeH,
                selected ? badgeRgb : SaoUi.mix(CYBER_BG, badgeRgb, 0.38f),
                selected ? 0.98f : 0.94f,
                badgeRgb, selected ? 1.0f : 0.92f, SaoUi.PILL);
        UiApi.text(g, UiApi.Font.MONO, badge, bx + badgeW * 0.5f, by + 14.6f, 0.5f, 1.00f,
                selected ? 0xFF04101B : 0xFFFFFFFF);
        g.flush();
    }

    private static void renderCenterHubFbo(Minecraft mc, PanelStateSnapshot snap) {
        beginPanelFbo(centerFbo, WhiteSpaceLayout.CENTER_W, WhiteSpaceLayout.CENTER_H);
        GuiGraphics g = new GuiGraphics(mc, PANEL_BUFFER_SOURCE);

        int w = WhiteSpaceLayout.CENTER_W;
        int h = WhiteSpaceLayout.CENTER_H;
        drawCyberPanelShell(g, 6, 6, w - 12, h - 12, snap.armed ? CYBER_AMBER : CYBER_CYAN);

        int by = WhiteSpaceLayout.TOP_BAR_Y;
        int bh = WhiteSpaceLayout.TOP_BAR_H;
        float barBaseY = by + bh * 0.5f + 4.0f;

        // 1. Dark Cyber Coordinate Capsule [X · Y/AUTO · Z | CTR (reticle)]
        int cx = WhiteSpaceLayout.COORD_CAPSULE_X;
        int cw = WhiteSpaceLayout.COORD_CAPSULE_W;
        drawRoundedPlate(g, cx, by, cw, bh, CYBER_CARD, 0.92f, CYBER_CYAN, 0.82f, SaoUi.PILL);

        if (snap.hoveredCenter == CenterHitKind.COORD_X) {
            SaoUi.plate(g, cx + 3, by + 3, WhiteSpaceLayout.COORD_X_END - cx - 4, bh - 6, CYBER_CARD_HOT, 0.95f, SaoUi.PILL, false);
        } else if (snap.hoveredCenter == CenterHitKind.COORD_Y) {
            SaoUi.plate(g, WhiteSpaceLayout.COORD_X_END + 2, by + 3, WhiteSpaceLayout.COORD_Y_END - WhiteSpaceLayout.COORD_X_END - 4, bh - 6, CYBER_CARD_HOT, 0.95f, SaoUi.PILL, false);
        } else if (snap.hoveredCenter == CenterHitKind.COORD_Z) {
            SaoUi.plate(g, WhiteSpaceLayout.COORD_Y_END + 2, by + 3, WhiteSpaceLayout.COORD_Z_END - WhiteSpaceLayout.COORD_Y_END - 4, bh - 6, CYBER_CARD_HOT, 0.95f, SaoUi.PILL, false);
        }

        UiApi.text(g, UiApi.Font.MONO, "X " + snap.targetX, (cx + WhiteSpaceLayout.COORD_X_END) * 0.5f, barBaseY + 1.0f, 0.5f, 1.24f, 0xFFFFFFFF);
        String yStr = snap.autoSurfaceY ? "Y AUTO" : ("Y " + snap.targetY);
        UiApi.text(g, UiApi.Font.MONO, yStr, (WhiteSpaceLayout.COORD_X_END + WhiteSpaceLayout.COORD_Y_END) * 0.5f, barBaseY + 1.0f, 0.5f, 1.24f,
                snap.autoSurfaceY ? argbOpaque(CYBER_GLOW) : 0xFFFFFFFF);
        UiApi.text(g, UiApi.Font.MONO, "Z " + snap.targetZ, (WhiteSpaceLayout.COORD_Y_END + WhiteSpaceLayout.COORD_Z_END) * 0.5f, barBaseY + 1.0f, 0.5f, 1.24f, 0xFFFFFFFF);

        boolean reconHot = snap.hoveredCenter == CenterHitKind.RECON_CENTER;
        int ctrX = WhiteSpaceLayout.COORD_Z_END + 1;
        int ctrW = (cx + cw - 3) - ctrX;
        drawRoundedPlate(g, ctrX, by + 4, ctrW, bh - 8,
                reconHot ? CYBER_CYAN : CYBER_CARD_HOT, 0.95f,
                reconHot ? CYBER_GLOW : CYBER_CYAN, reconHot ? 1.0f : 0.85f, SaoUi.PILL);
        SaoUi.reticle(g, ctrX + 9, by + bh / 2, reconHot ? 0x04101B : CYBER_GLOW, 0.65f, 0.60f);
        UiApi.text(g, UiApi.Font.MONO, "CTR", ctrX + ctrW - 4f, barBaseY + 0.8f, 1.0f, 1.06f,
                reconHot ? 0xFF04101B : 0xFFFFFFFF);
        g.flush();

        // 2. Viewport Mode Toggle Pill [2D MAP] / [3D LIVE]
        int mx = WhiteSpaceLayout.MODE_PILL_X;
        int mw = WhiteSpaceLayout.MODE_PILL_W;
        boolean liveHot = snap.hoveredCenter == CenterHitKind.LIVE_3D_REFRESH;
        int modeAccent = snap.live3DMode ? CYBER_CYAN : CYBER_EMERALD;
        drawRoundedPlate(g, mx, by, mw, bh,
                liveHot ? CYBER_CARD_SEL : CYBER_CARD, 0.94f,
                liveHot ? CYBER_GLOW : modeAccent, liveHot ? 1.0f : 0.88f, SaoUi.PILL);
        SaoUi.disc(g, mx + 9, by + bh / 2 - 3, 7, modeAccent, 1.0f, SaoUi.FACE);
        UiApi.text(g, UiApi.Font.LABEL, snap.live3DMode ? "3D LIVE" : "2D MAP",
                mx + mw * 0.5f + 6f, barBaseY + 1.0f, 0.5f, 1.22f, 0xFFFFFFFF);

        // 2.5. Clickable Zoom Strip [-  0.50x  +]
        float activeZoom = !snap.live3DMode
                ? LiveTacticalMapRenderer.getZoom()
                : Console3DFeedRenderer.getZoom();
        String zoomLabel = activeZoom < 1.0f
                ? String.format(Locale.ROOT, "%.2fx", activeZoom)
                : String.format(Locale.ROOT, "%.1fx", activeZoom);
        boolean zoomOutHot = snap.hoveredCenter == CenterHitKind.ZOOM_OUT;
        boolean zoomInHot = snap.hoveredCenter == CenterHitKind.ZOOM_IN;
        drawRoundedPlate(g, WhiteSpaceLayout.ZOOM_OUT_X, by, WhiteSpaceLayout.ZOOM_BTN_W, bh,
                zoomOutHot ? CYBER_CARD_SEL : CYBER_CARD, 0.94f,
                zoomOutHot ? CYBER_GLOW : CYBER_CYAN, zoomOutHot ? 1.0f : 0.84f, SaoUi.C4);
        UiApi.text(g, UiApi.Font.LABEL, "-", WhiteSpaceLayout.ZOOM_OUT_X + WhiteSpaceLayout.ZOOM_BTN_W * 0.5f, barBaseY + 1.2f, 0.5f, 1.34f, 0xFFFFFFFF);

        drawRoundedPlate(g, WhiteSpaceLayout.ZOOM_READOUT_X, by, WhiteSpaceLayout.ZOOM_READOUT_W, bh,
                0x07121E, 0.94f, CYBER_CYAN, 0.65f, SaoUi.C4);
        UiApi.text(g, UiApi.Font.MONO, zoomLabel,
                WhiteSpaceLayout.ZOOM_READOUT_X + WhiteSpaceLayout.ZOOM_READOUT_W * 0.5f, barBaseY + 0.8f, 0.5f, 1.08f, argbOpaque(CYBER_GLOW));

        drawRoundedPlate(g, WhiteSpaceLayout.ZOOM_IN_X, by, WhiteSpaceLayout.ZOOM_BTN_W, bh,
                zoomInHot ? CYBER_CARD_SEL : CYBER_CARD, 0.94f,
                zoomInHot ? CYBER_GLOW : CYBER_CYAN, zoomInHot ? 1.0f : 0.84f, SaoUi.C4);
        UiApi.text(g, UiApi.Font.LABEL, "+", WhiteSpaceLayout.ZOOM_IN_X + WhiteSpaceLayout.ZOOM_BTN_W * 0.5f, barBaseY + 1.2f, 0.5f, 1.34f, 0xFFFFFFFF);

        // 3. Fullscreen Expand Pill [SAT CAM]
        int sx = WhiteSpaceLayout.SAT_PILL_X;
        int sw = WhiteSpaceLayout.SAT_PILL_W;
        boolean satHot = snap.hoveredCenter == CenterHitKind.SAT_CAM;
        drawRoundedPlate(g, sx, by, sw, bh,
                satHot ? 0x16805C : CYBER_EMERALD, 0.96f,
                satHot ? 0xFFFFFF : CYBER_GLOW, 1.0f, SaoUi.PILL);
        UiApi.text(g, UiApi.Font.LABEL, "SAT CAM", sx + sw * 0.5f, barBaseY + 1.0f, 0.5f, 1.28f, 0xFFFFFFFF);
        g.flush();

        // 4. Enlarged Full-Bleed 3D Live Viewport (656 x 436)
        int vx = WhiteSpaceLayout.VIEWPORT_X;
        int vy = WhiteSpaceLayout.VIEWPORT_Y;
        int vw = WhiteSpaceLayout.VIEWPORT_W;
        int vh = WhiteSpaceLayout.VIEWPORT_H;
        drawRoundedPlate(g, vx, vy, vw, vh, 0x06101B, 0.95f,
                snap.armed ? CYBER_AMBER : CYBER_CYAN, 0.72f, SaoUi.C4);
        g.flush();

        TssBridge.SkillMetadata activeSkill = ClientConsoleState.findSkillByIndex(snap.selectedSkillIndex);
        int customCol = activeSkill != null
                ? ClientRimulibIntegration.resolveSkillColor(activeSkill.index(), activeSkill.color())
                : CYBER_CYAN;
        int baseAccentRgb = (customCol & 0x00FFFFFF) != 0 ? (customCol & 0x00FFFFFF) : CYBER_CYAN;
        int lockRgb = snap.armed ? CYBER_CRIMSON : (snap.targetLocked ? CYBER_EMERALD : baseAccentRgb);
        boolean isGravSkill = activeSkill != null && activeSkill.isGravitia();
        float blastR = activeSkill != null ? WeaponFootprintRenderer.previewRadius(activeSkill, snap.power) : 0.0f;

        int visibleEntities = 0;
        boolean blastOverflow = false;
        boolean hasLive3D = snap.live3DMode && Console3DFeedRenderer.hasSnapshotFor(snap.consolePos);

        if (!snap.live3DMode) {
            if (LiveTacticalMapRenderer.isReady()) {
                blitRawTexture(LiveTacticalMapRenderer.TEXTURE_ID,
                        vx + 1, vy + 1, vx + vw - 1, vy + vh - 1,
                        0f, 0f, 1f, 1f);
            } else {
                UiApi.text(g, UiApi.Font.LABEL, "BUILDING 2D HEIGHTMAP CACHE...",
                        vx + vw * 0.5f, vy + vh * 0.5f + 3f, 0.5f, 0.88f, argbOpaque(CYBER_GLOW));
                g.flush();
            }

            // Bulwark wards (Dome, Bowl, Wall, Everywhere) projected onto 2D tactical plane
            for (WardInfo wInfo : BulwarkView.wards()) {
                int wardCol = (wInfo.argb() & 0x00FFFFFF) != 0
                        ? (0xCC000000 | (wInfo.argb() & 0x00FFFFFF))
                        : 0xCCA855F7;
                switch (wInfo.kind()) {
                    case WardInfo.DOME, WardInfo.BOWL -> {
                        if (wInfo.radius() > 1.0f) {
                            draw2DWardRing(g, wInfo.x(), wInfo.z(), wInfo.radius(), vx, vy, vw, vh, wardCol);
                        }
                    }
                    case WardInfo.WALL -> {
                        double half = Math.max(2.0, wInfo.radius());
                        double tx = -wInfo.nz();
                        double tz = wInfo.nx();
                        double len = Math.hypot(tx, tz);
                        if (len < 1.0e-4) {
                            tx = 1.0;
                            tz = 0.0;
                        } else {
                            tx /= len;
                            tz /= len;
                        }
                        double[] uv0 = LiveTacticalMapRenderer.projectWorldToViewport(
                                wInfo.x() - tx * half, wInfo.z() - tz * half);
                        double[] uv1 = LiveTacticalMapRenderer.projectWorldToViewport(
                                wInfo.x() + tx * half, wInfo.z() + tz * half);
                        drawClippedLine(g,
                                vx + uv0[0] * vw, vy + uv0[1] * vh,
                                vx + uv1[0] * vw, vy + uv1[1] * vh,
                                vx + 2.0, vy + 2.0, vx + vw - 2.0, vy + vh - 2.0, wardCol);
                    }
                    case WardInfo.EVERYWHERE -> {
                        g.renderOutline(vx + 3, vy + 3, vw - 6, vh - 6, wardCol);
                        g.renderOutline(vx + 4, vy + 4, vw - 8, vh - 8, wardCol);
                    }
                    default -> {
                    }
                }
            }
            for (S2CMapTilePacket.WardBlip wb : ClientConsoleState.mapCache().getWardBlips()) {
                if (wb.radius() > 1.0f) {
                    draw2DWardRing(g, wb.x() + 0.5, wb.z() + 0.5, wb.radius(), vx, vy, vw, vh,
                            wb.holding() ? 0xCCA855F7 : 0x8838BDF8);
                }
            }

            // Exact TSS blast perimeter R (no decorative clutter)
            if (blastR > 1.0f) {
                int primaryCol = snap.armed ? 0xEEFF4D4D : (isGravSkill ? 0xEEC084FC : (0xEE000000 | baseAccentRgb));
                int secondaryCol = snap.armed ? 0xBBFCA5A5 : (isGravSkill ? 0xAAEF4444 : 0xAA7DD3FC);
                blastOverflow = WeaponFootprintRenderer.drawFootprint(
                        g,
                        activeSkill,
                        snap.power,
                        snap.targetX + 0.5, 64.0, snap.targetZ + 0.5,
                        vx + 2.0, vy + 2.0, vx + vw - 2.0, vy + vh - 2.0,
                        primaryCol,
                        secondaryCol,
                        (wx, wy, wz) -> {
                            double[] uv = LiveTacticalMapRenderer.projectWorldToViewport(wx, wz);
                            return new double[]{vx + uv[0] * vw, vy + uv[1] * vh};
                        }
                );
            }

            double[] proj = LiveTacticalMapRenderer.projectWorldToViewport(snap.targetX + 0.5, snap.targetZ + 0.5);
            if (proj[0] >= 0.0 && proj[0] <= 1.0 && proj[1] >= 0.0 && proj[1] <= 1.0) {
                int rx = Mth.clamp((int) Math.round(vx + proj[0] * vw), vx + 16, vx + vw - 16);
                int ry = Mth.clamp((int) Math.round(vy + proj[1] * vh), vy + 16, vy + vh - 16);
                drawOrbitalRadarReticle(g, rx, ry, 54, lockRgb, snap.armed);
                if (snap.targetLocked) {
                    int brkArgb = snap.lockFlash > 0.05f ? 0xFFFFFFFF : (0xFF000000 | lockRgb);
                    int bHalf = Math.round(14 + snap.lockFlash * 9f);
                    drawTargetCornerBrackets(g, rx - bHalf, ry - bHalf, rx + bHalf, ry + bHalf, 7, brkArgb);
                    String lockTag = snap.lockFlash > 0.1f
                            ? "LOCKED!"
                            : (isGravSkill
                                    ? "LOCKED · WORLDWIDE"
                                    : (blastR > 1.0f ? String.format(Locale.ROOT, "LOCKED · R=%.0fm", blastR) : "LOCKED"));
                    int ltw = Math.max(76, Math.round(UiApi.measure(g, UiApi.Font.MONO, lockTag, 0.92f)) + 18);
                    int ltx = Mth.clamp(rx - ltw / 2, vx + 8, vx + vw - ltw - 8);
                    int lty = Math.min(vy + vh - 26, ry + bHalf + 6);
                    drawRoundedPlate(g, ltx, lty, ltw, 19, 0x06101B, 0.94f, brkArgb & 0x00FFFFFF, 0.98f, SaoUi.PILL);
                    UiApi.text(g, UiApi.Font.MONO, lockTag, ltx + ltw * 0.5f, lty + 13.0f, 0.5f, 0.92f, brkArgb);
                }
            }

            if (snap.hoverViewportValid) {
                double[] hoverUv = LiveTacticalMapRenderer.projectWorldToViewport(snap.hoverWorldX + 0.5, snap.hoverWorldZ + 0.5);
                if (hoverUv[0] >= 0.0 && hoverUv[0] <= 1.0 && hoverUv[1] >= 0.0 && hoverUv[1] <= 1.0) {
                    int hx = (int) Math.round(vx + hoverUv[0] * vw);
                    int hy = (int) Math.round(vy + hoverUv[1] * vh);
                    g.fill(hx - 9, hy, hx - 3, hy + 1, 0xDD7DD3FC);
                    g.fill(hx + 4, hy, hx + 10, hy + 1, 0xDD7DD3FC);
                    g.fill(hx, hy - 9, hx + 1, hy - 3, 0xDD7DD3FC);
                    g.fill(hx, hy + 4, hx + 1, hy + 10, 0xDD7DD3FC);
                }
            }

            List<com.lvs.controlyourstar.network.S2CLive3DPacket.EntityEntry> ents =
                    LiveTacticalMapRenderer.collectVisibleEntities(8);
            visibleEntities = ents.size();
            int labels = 0;
            for (var eb : ents) {
                if (!eb.moving() && !eb.player() && !eb.hostile()) continue;
                double[] uv = LiveTacticalMapRenderer.projectWorldToViewport(eb.x(), eb.z());
                int px = (int) Math.round(vx + uv[0] * vw);
                int py = (int) Math.round(vy + uv[1] * vh);
                if (px < vx + 28 || px > vx + vw - 28 || py < vy + 28 || py > vy + vh - 24) continue;
                int pillRgb = eb.player() ? CYBER_EMERALD : (eb.hostile() ? CYBER_CRIMSON : CYBER_AMBER);
                SaoUi.disc(g, px - 4, py - 4, 8, pillRgb, 0.98f, SaoUi.FACE);
                int pw = Math.max(60, Math.round(UiApi.measure(g, UiApi.Font.LABEL, eb.shortName(), 1.04f)) + 16);
                drawRoundedPlate(g, px - pw / 2, py - 28, pw, 21, 0x091624, 0.94f, pillRgb, 0.90f, SaoUi.PILL);
                UiApi.text(g, UiApi.Font.LABEL, eb.shortName(), px, py - 13.8f, 0.5f, 1.04f, 0xFFFFFFFF);
                g.flush();
                if (++labels >= 6) break;
            }
        } else if (hasLive3D) {
            blitRawTexture(Console3DFeedRenderer.TEXTURE_ID, vx + 1, vy + 1, vx + vw - 1, vy + vh - 1, 0f, 1f, 1f, 0f);

            int refSurfaceY = snap.targetY;
            int rx = vx + vw / 2;
            int ry = vy + vh / 2;
            boolean targetVisible = false;
            double[] proj = Console3DFeedRenderer.projectWorldToViewport(snap.targetX + 0.5, snap.targetY + 0.5, snap.targetZ + 0.5);
            if (proj != null && proj[0] >= 0.0 && proj[0] <= 1.0 && proj[1] >= 0.0 && proj[1] <= 1.0) {
                rx = Mth.clamp((int) Math.round(vx + proj[0] * vw), vx + 16, vx + vw - 16);
                ry = Mth.clamp((int) Math.round(vy + proj[1] * vh), vy + 16, vy + vh - 16);
                targetVisible = true;
            }

            // Projected Real Weapon Impact Footprint (distinct shape per TSS skill, live updates on RANGE)
            if (blastR > 1.0f) {
                int primaryCol = snap.armed ? 0xEEFF4D4D : (isGravSkill ? 0xEEC084FC : (0xEE000000 | baseAccentRgb));
                int secondaryCol = snap.armed ? 0xBBFCA5A5 : (isGravSkill ? 0xAAEF4444 : 0xAA7DD3FC);
                blastOverflow = WeaponFootprintRenderer.drawFootprint(
                        g,
                        activeSkill,
                        snap.power,
                        snap.targetX + 0.5, refSurfaceY + 0.25, snap.targetZ + 0.5,
                        vx + 2.0, vy + 2.0, vx + vw - 2.0, vy + vh - 2.0,
                        primaryCol,
                        secondaryCol,
                        (wx, wy, wz) -> {
                            double[] uv = Console3DFeedRenderer.projectWorldToViewport(wx, wy, wz);
                            if (uv == null) return null;
                            return new double[]{vx + uv[0] * vw, vy + uv[1] * vh};
                        }
                );
            }

            // Locked Target Reticle + pulsing Corner Lock Brackets + Lock Flash
            if (targetVisible) {
                drawOrbitalRadarReticle(g, rx, ry, 54, lockRgb, snap.armed);
                if (snap.targetLocked) {
                    int brkArgb = snap.lockFlash > 0.05f ? 0xFFFFFFFF : (0xFF000000 | lockRgb);
                    int bHalf = Math.round(16 + snap.lockFlash * 10f);
                    drawTargetCornerBrackets(g, rx - bHalf, ry - bHalf, rx + bHalf, ry + bHalf, 7, brkArgb);
                    String lockTag = snap.lockFlash > 0.1f
                            ? "LOCKED!"
                            : (isGravSkill
                                    ? "LOCKED · WORLDWIDE"
                                    : (blastR > 1.0f ? String.format(Locale.ROOT, "LOCKED · R=%.0fm", blastR) : "LOCKED"));
                    int ltw = Math.max(76, Math.round(UiApi.measure(g, UiApi.Font.MONO, lockTag, 0.92f)) + 18);
                    int ltx = Mth.clamp(rx - ltw / 2, vx + 8, vx + vw - ltw - 8);
                    int lty = Math.min(vy + vh - 26, ry + bHalf + 6);
                    drawRoundedPlate(g, ltx, lty, ltw, 19, 0x06101B, 0.94f, brkArgb & 0x00FFFFFF, 0.98f, SaoUi.PILL);
                    UiApi.text(g, UiApi.Font.MONO, lockTag, ltx + ltw * 0.5f, lty + 13.0f, 0.5f, 0.92f, brkArgb);
                }
            }

            // Separate Hover Aim Crosshair so user clearly sees cursor vs locked target
            if (snap.hoverViewportValid) {
                double[] hoverUv = Console3DFeedRenderer.projectWorldToViewport(snap.hoverWorldX + 0.5, snap.hoverWorldY + 0.5, snap.hoverWorldZ + 0.5);
                if (hoverUv != null && hoverUv[0] >= 0.0 && hoverUv[0] <= 1.0 && hoverUv[1] >= 0.0 && hoverUv[1] <= 1.0) {
                    int hx = (int) Math.round(vx + hoverUv[0] * vw);
                    int hy = (int) Math.round(vy + hoverUv[1] * vh);
                    g.fill(hx - 9, hy, hx - 3, hy + 1, 0xDD7DD3FC);
                    g.fill(hx + 4, hy, hx + 10, hy + 1, 0xDD7DD3FC);
                    g.fill(hx, hy - 9, hx + 1, hy - 3, 0xDD7DD3FC);
                    g.fill(hx, hy + 4, hx + 1, hy + 10, 0xDD7DD3FC);
                }
            }

            List<com.lvs.controlyourstar.network.S2CLive3DPacket.EntityEntry> ents = Console3DFeedRenderer.getEntities();
            visibleEntities = ents.size();
            int labels = 0;
            for (var eb : ents) {
                if (!eb.moving() && !eb.player() && !eb.hostile()) continue;
                double[] uv = Console3DFeedRenderer.projectWorldToViewport(eb.x(), eb.y() + 2.6, eb.z());
                if (uv != null) {
                    int px = (int) Math.round(vx + uv[0] * vw);
                    int py = (int) Math.round(vy + uv[1] * vh);
                    if (px < vx + 28 || px > vx + vw - 28 || py < vy + 28 || py > vy + vh - 24) continue;
                    int pillRgb = eb.player() ? CYBER_EMERALD : (eb.hostile() ? CYBER_CRIMSON : CYBER_AMBER);
                    int pw = Math.max(60, Math.round(UiApi.measure(g, UiApi.Font.LABEL, eb.shortName(), 1.04f)) + 16);
                    drawRoundedPlate(g, px - pw / 2, py - 22, pw, 21, 0x091624, 0.94f, pillRgb, 0.90f, SaoUi.PILL);
                    UiApi.text(g, UiApi.Font.LABEL, eb.shortName(), px, py - 7.8f, 0.5f, 1.04f, 0xFFFFFFFF);
                    g.flush();
                    if (++labels >= 6) break;
                }
            }
        } else {
            drawOrbitalRadarReticle(g, vx + vw / 2, vy + vh / 2, 92, CYBER_CYAN, snap.armed);
            UiApi.text(g, UiApi.Font.LABEL, "ACQUIRING 3D ORBITAL FEED...",
                    vx + vw * 0.5f, vy + vh * 0.5f + 3f, 0.5f, 0.92f, argbOpaque(CYBER_GLOW));
            g.flush();
        }

        // Top-left Lock Status Banner
        String lockBanner;
        if (snap.targetLocked) {
            String lbl = (snap.lockedLabel != null && !snap.lockedLabel.isBlank())
                    ? snap.lockedLabel
                    : (snap.targetX + ", " + (snap.autoSurfaceY ? "AUTO" : snap.targetY) + ", " + snap.targetZ);
            lockBanner = "LOCKED · " + lbl + (isGravSkill
                    ? " · WORLDWIDE"
                    : (blastR > 1.0f ? String.format(Locale.ROOT, " · R=%.0fm", blastR) : ""));
        } else {
            lockBanner = "STANDBY · CLICK MAP TO LOCK TARGET";
        }
        int lbCol = snap.targetLocked ? (snap.armed ? CYBER_CRIMSON : CYBER_EMERALD) : CYBER_AMBER;
        int lbW = Math.min(vw - 240, Math.max(210, Math.round(UiApi.measure(g, UiApi.Font.MONO, lockBanner, 1.14f)) + 34));
        drawRoundedPlate(g, vx + 10, vy + 10, lbW, 32, 0x07121E, 0.94f,
                snap.lockFlash > 0.1f ? 0xFFFFFF : lbCol, 0.94f, SaoUi.PILL);
        SaoUi.disc(g, vx + 18, vy + 22, 8, lbCol, 1.0f, SaoUi.FACE);
        UiApi.text(g, UiApi.Font.MONO, lockBanner, vx + 32f, vy + 30.2f, 0f, 1.12f,
                snap.targetLocked ? 0xFFFFFFFF : argbOpaque(CYBER_AMBER));

        // Top-right 2D/3D telemetry chip
        String zoomBadge;
        if (!snap.live3DMode) {
            float zVal = LiveTacticalMapRenderer.getZoom();
            zoomBadge = String.format(Locale.ROOT,
                    zVal < 1.0f ? "2D MAP · %.2fx · %d%% LIVE" : "2D MAP · %.1fx · %d%% LIVE",
                    zVal, LiveTacticalMapRenderer.getCachedCoveragePercent());
        } else {
            zoomBadge = String.format(Locale.ROOT, "3D LIVE · %.1fx · %d ENT",
                    Console3DFeedRenderer.getZoom(), Console3DFeedRenderer.getEntityCount());
        }
        int zw = Math.max(178, Math.round(UiApi.measure(g, UiApi.Font.MONO, zoomBadge, 1.10f)) + 26);
        drawRoundedPlate(g, vx + vw - zw - 10, vy + 10, zw, 32, 0x07121E, 0.94f, CYBER_CYAN, 0.80f, SaoUi.PILL);
        UiApi.text(g, UiApi.Font.MONO, zoomBadge, vx + vw - zw * 0.5f - 10f, vy + 30.2f, 0.5f, 1.10f, 0xFFFFFFFF);

        // Top-left stacked critical alerts only (bottom viewport stays 100% open & clean)
        int alertY = vy + 46;
        List<S2CConsoleSyncPacket.ActiveStrikeDto> active = ClientConsoleState.getActiveStrikes();
        if (!active.isEmpty()) {
            S2CConsoleSyncPacket.ActiveStrikeDto first = active.get(0);
            int sec = (first.remainingTicks() + 19) / 20;
            String strikeChip = String.format(Locale.ROOT, "ACTIVE · %s · %ds", first.skillTitle(), sec);
            int swChip = Math.max(176, Math.round(UiApi.measure(g, UiApi.Font.MONO, strikeChip, 1.08f)) + 24);
            drawRoundedPlate(g, vx + 10, alertY, swChip, 28, 0x381515, 0.94f, CYBER_CRIMSON, 0.92f, SaoUi.PILL);
            UiApi.text(g, UiApi.Font.MONO, strikeChip, vx + 10f + swChip * 0.5f, alertY + 18.2f, 0.5f, 1.06f, 0xFFFEE2E2);
            alertY += 32;
        }
        if (ClientRimulibIntegration.isPointWardProtected(snap.targetX, snap.targetY, snap.targetZ)) {
            WardInfo activeWard = null;
            for (WardInfo wInfo : BulwarkView.wards()) {
                if (wInfo.shelters(snap.targetX + 0.5, snap.targetY + 0.5, snap.targetZ + 0.5)) {
                    activeWard = wInfo;
                    break;
                }
            }
            String wardChip = "WARD DETECTED";
            int wardRim = 0xA855F7;
            if (activeWard != null) {
                String owner = activeWard.owner() != null && !activeWard.owner().isBlank() ? activeWard.owner() : "BULWARK";
                if (owner.length() > 10) {
                    owner = owner.substring(0, 10);
                }
                int sec = activeWard.ticks() > 0 ? (activeWard.ticks() + 19) / 20 : 0;
                wardChip = sec > 0
                        ? String.format(Locale.ROOT, "WARD · %s · %ds", owner, sec)
                        : String.format(Locale.ROOT, "WARD · %s", owner);
                if ((activeWard.argb() & 0x00FFFFFF) != 0) {
                    wardRim = activeWard.argb() & 0x00FFFFFF;
                }
            }
            int ww = Math.min(250, Math.max(162, Math.round(UiApi.measure(g, UiApi.Font.MONO, wardChip, 1.06f)) + 22));
            drawRoundedPlate(g, vx + 10, alertY, ww, 28, 0x2E1045, 0.94f, wardRim, 0.92f, SaoUi.PILL);
            UiApi.text(g, UiApi.Font.MONO, wardChip, vx + 10f + ww * 0.5f, alertY + 18.2f, 0.5f, 1.06f, 0xFFF3E8FF);
        } else if (blastOverflow && !isGravSkill) {
            String wideChip = String.format(Locale.ROOT, "BLAST R=%.0fm [-]", blastR);
            int wcw = Math.min(230, Math.max(162, Math.round(UiApi.measure(g, UiApi.Font.MONO, wideChip, 1.06f)) + 22));
            drawRoundedPlate(g, vx + 10, alertY, wcw, 28, 0x261214, 0.94f,
                    snap.armed ? CYBER_CRIMSON : CYBER_CYAN, 0.90f, SaoUi.PILL);
            UiApi.text(g, UiApi.Font.MONO, wideChip, vx + 10f + wcw * 0.5f, alertY + 18.2f, 0.5f, 1.06f,
                    snap.armed ? 0xFFFEE2E2 : 0xFFFFFFFF);
        }

        g.flush();
    }

    private static void renderRightWingFbo(Minecraft mc, PanelStateSnapshot snap, List<TargetEntry> entries) {
        beginPanelFbo(rightFbo, WhiteSpaceLayout.RIGHT_W, WhiteSpaceLayout.RIGHT_H);
        GuiGraphics g = new GuiGraphics(mc, PANEL_BUFFER_SOURCE);

        int w = WhiteSpaceLayout.RIGHT_W;
        int h = WhiteSpaceLayout.RIGHT_H;
        drawCyberPanelShell(g, 6, 6, w - 12, h - 12, snap.armed ? CYBER_AMBER : CYBER_CYAN);

        // 1. Header Status (REMOTE LINKED + [RESET] + ARMED/SAFE)
        SaoUi.disc(g, 11, 16, 9, snap.remoteLinked ? CYBER_EMERALD : CYBER_AMBER, 1.0f, SaoUi.FACE);
        UiApi.text(g, UiApi.Font.LABEL, snap.remoteLinked ? "LINKED" : "NO LINK", 24f, 26f, 0f, 1.18f,
                snap.remoteLinked ? argbOpaque(CYBER_EMERALD) : argbOpaque(CYBER_AMBER));
        boolean resetHot = snap.hoveredRight.kind() == RightHitKind.RESET_TUNING;
        drawCyberTogglePill(g, WhiteSpaceLayout.RESET_BTN_X, WhiteSpaceLayout.RESET_BTN_Y,
                WhiteSpaceLayout.RESET_BTN_W, WhiteSpaceLayout.RESET_BTN_H,
                "RESET", resetHot ? CYBER_CARD_SEL : CYBER_CARD, resetHot ? CYBER_GLOW : CYBER_CYAN,
                -1, 0xFFFFFFFF, resetHot);
        UiApi.text(g, UiApi.Font.MONO, snap.armed ? "ARMED" : "SAFE", w - 12f, 26f, 1f, 1.16f,
                snap.armed ? argbOpaque(CYBER_CRIMSON) : 0xFFFFFFFF);
        g.flush();
        SaoUi.rule(g, 12, 34, w - 24, CYBER_CYAN, 0.45f, 1.0f);

        // 2. Dynamic Sliders (Range with -/+ & value edit, Damage, Speed, optional Width)
        TssBridge.SkillMetadata skill = ClientConsoleState.findSkillByIndex(snap.selectedSkillIndex);
        boolean hasWidth = skill != null && skill.hasWidth();
        boolean hasColor = skill != null && skill.colorPicker();
        boolean powerEnabled = skill == null || skill.powerSliders();
        boolean speedEnabled = skill == null || skill.speedSlider();
        boolean eraseAllowed = skill == null || skill.erasureAllowed();
        boolean powerWarn = skill != null && skill.warnAbove() > 0f && snap.power > skill.warnAbove();
        boolean widthWarn = hasWidth && skill.warnWidthAbove() > 0f && snap.beamWidth > skill.warnWidthAbove();

        float pNorm = skill == null ? 0.5f : skill.powerPosition(snap.power);
        float dNorm = 0.5f;
        if (snap.eraseAll) {
            dNorm = 1.0f;
        } else if (skill != null && skill.damageSteps().length > 1) {
            int best = 0;
            for (int i = 0; i < skill.damageSteps().length; i++) {
                if (Math.abs(skill.damageSteps()[i] - snap.damage) < Math.abs(skill.damageSteps()[best] - snap.damage)) {
                    best = i;
                }
            }
            dNorm = best / (float) (skill.damageSteps().length - 1);
        }
        float sNorm = skill == null ? 0.25f : Mth.clamp((snap.speed - skill.speedMin()) / Math.max(0.001f, skill.speedMax() - skill.speedMin()), 0f, 1f);

        String rangeStr = powerEnabled ? formatRangeLabel(skill, snap.power) : "FIXED";
        if (powerWarn && powerEnabled) {
            rangeStr = "! " + rangeStr;
        }
        int rangeAccent = !powerEnabled ? 0x475569 : (powerWarn ? CYBER_AMBER : CYBER_CYAN);
        drawRangeSliderRow(g,
                WhiteSpaceLayout.RIGHT_SLIDER_X, WhiteSpaceLayout.RIGHT_SLIDER_Y0, WhiteSpaceLayout.RIGHT_SLIDER_W,
                WhiteSpaceLayout.RIGHT_TRACK_X0, WhiteSpaceLayout.RIGHT_TRACK_X1,
                WhiteSpaceLayout.RANGE_MINUS_X, WhiteSpaceLayout.RANGE_PLUS_X, WhiteSpaceLayout.RANGE_STEP_Y,
                rangeStr, pNorm, rangeAccent,
                snap.hoveredRight.kind() == RightHitKind.SLIDER_POWER,
                snap.hoveredRight.kind() == RightHitKind.RANGE_MINUS,
                snap.hoveredRight.kind() == RightHitKind.RANGE_PLUS,
                snap.hoveredRight.kind() == RightHitKind.RANGE_VALUE_INPUT);

        String dmgVal = !powerEnabled ? "FIXED"
                : ((snap.eraseAll || snap.damage < 0 || snap.damage >= 100000f)
                        ? "ERASE ALL"
                        : String.format(Locale.ROOT, "%.0f", snap.damage));
        drawCyberSliderRow(g, WhiteSpaceLayout.RIGHT_SLIDER_X,
                WhiteSpaceLayout.RIGHT_SLIDER_Y0 + WhiteSpaceLayout.RIGHT_SLIDER_PITCH,
                WhiteSpaceLayout.RIGHT_SLIDER_W, WhiteSpaceLayout.RIGHT_TRACK_X0, WhiteSpaceLayout.RIGHT_TRACK_X1,
                "DAMAGE", dmgVal, dNorm, powerEnabled ? CYBER_CRIMSON : 0x475569,
                powerEnabled && snap.hoveredRight.kind() == RightHitKind.SLIDER_DAMAGE);
        drawCyberSliderRow(g, WhiteSpaceLayout.RIGHT_SLIDER_X,
                WhiteSpaceLayout.RIGHT_SLIDER_Y0 + 2 * WhiteSpaceLayout.RIGHT_SLIDER_PITCH,
                WhiteSpaceLayout.RIGHT_SLIDER_W, WhiteSpaceLayout.RIGHT_TRACK_X0, WhiteSpaceLayout.RIGHT_TRACK_X1,
                "SPEED", speedEnabled ? String.format(Locale.ROOT, "%.2fx", snap.speed) : "FIXED", sNorm,
                speedEnabled ? CYBER_CYAN : 0x475569,
                speedEnabled && snap.hoveredRight.kind() == RightHitKind.SLIDER_SPEED);
        if (hasWidth) {
            float wNorm = Mth.clamp((snap.beamWidth - skill.widthMin()) / Math.max(0.001f, skill.widthMax() - skill.widthMin()), 0f, 1f);
            String wLabel = String.format(Locale.ROOT, "%.2fx", snap.beamWidth);
            if (widthWarn) {
                wLabel = "! " + wLabel;
            }
            drawCyberSliderRow(g, WhiteSpaceLayout.RIGHT_SLIDER_X,
                    WhiteSpaceLayout.RIGHT_SLIDER_Y0 + 3 * WhiteSpaceLayout.RIGHT_SLIDER_PITCH,
                    WhiteSpaceLayout.RIGHT_SLIDER_W, WhiteSpaceLayout.RIGHT_TRACK_X0, WhiteSpaceLayout.RIGHT_TRACK_X1,
                    "WIDTH", wLabel, wNorm, widthWarn ? CYBER_AMBER : CYBER_VIOLET,
                    snap.hoveredRight.kind() == RightHitKind.SLIDER_WIDTH);
        }
        g.flush();

        // 2.5. Tactical Mode Toggles Row 1: [BREAK: ON/OFF]  [ERASE: ALL/OFF/LOCK]
        int ty1 = WhiteSpaceLayout.toggleRow1Y(hasWidth);
        int th = WhiteSpaceLayout.TOGGLE_ROW_H;
        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_BREAK_X, ty1, WhiteSpaceLayout.TOGGLE_BREAK_W, th,
                snap.breakBlocks ? "BREAK: ON" : "BREAK: OFF",
                snap.breakBlocks ? CYBER_CARD : 0x0C3A4E,
                snap.breakBlocks ? CYBER_CYAN : CYBER_GLOW,
                snap.breakBlocks ? CYBER_EMERALD : CYBER_CYAN,
                snap.breakBlocks ? argbOpaque(CYBER_INK) : argbOpaque(CYBER_GLOW),
                snap.hoveredRight.kind() == RightHitKind.TOGGLE_BREAK_BLOCKS);

        String eraseLabel = !eraseAllowed ? "ERASE: LOCK" : (snap.eraseAll ? "ERASE: ALL" : "ERASE: OFF");
        int eraseFill = !eraseAllowed ? 0x1A1018 : (snap.eraseAll ? 0x5C1219 : CYBER_CARD);
        int eraseRim = !eraseAllowed ? 0x64748B : (snap.eraseAll ? CYBER_CRIMSON : CYBER_CYAN);
        int eraseDot = !eraseAllowed ? CYBER_CRIMSON : (snap.eraseAll ? 0xFFFFFF : CYBER_INK_DIM);
        int eraseTxt = !eraseAllowed ? 0xFF94A3B8 : (snap.eraseAll ? 0xFFFFFFFF : argbOpaque(CYBER_INK_DIM));
        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_ERASE_X, ty1, WhiteSpaceLayout.TOGGLE_ERASE_W, th,
                eraseLabel, eraseFill, eraseRim, eraseDot, eraseTxt,
                eraseAllowed && snap.hoveredRight.kind() == RightHitKind.TOGGLE_ERASE_ALL);

        // 2.6. Cinema Toggles Row 2: [FILMS: ALL/SELF]  [CINEMA: ON/OFF]
        int ty2 = WhiteSpaceLayout.toggleRow2Y(hasWidth);
        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_FILMS_X, ty2, WhiteSpaceLayout.TOGGLE_FILMS_W, th,
                snap.filmsForAll ? "FILMS: ALL" : "FILMS: SELF",
                snap.filmsForAll ? 0x102E3E : CYBER_CARD,
                snap.filmsForAll ? CYBER_GLOW : CYBER_CYAN,
                snap.filmsForAll ? CYBER_CYAN : CYBER_INK_DIM,
                snap.filmsForAll ? 0xFFFFFFFF : argbOpaque(CYBER_INK_DIM),
                snap.hoveredRight.kind() == RightHitKind.TOGGLE_FILMS_ALL);

        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_CUTSCENE_X, ty2, WhiteSpaceLayout.TOGGLE_CUTSCENE_W, th,
                snap.cutscenesEnabled ? "CINEMA: ON" : "CINEMA: OFF",
                snap.cutscenesEnabled ? CYBER_CARD : 0x1E1622,
                snap.cutscenesEnabled ? CYBER_CYAN : CYBER_AMBER,
                snap.cutscenesEnabled ? CYBER_EMERALD : CYBER_AMBER,
                snap.cutscenesEnabled ? argbOpaque(CYBER_INK) : 0xFFFDE68A,
                snap.hoveredRight.kind() == RightHitKind.TOGGLE_CUTSCENE);

        // 2.65. Rimulib Accessibility & Active Lock Row 3: [SAFE FX: ON/OFF]  [LOCK: ON/OFF]
        int ty3 = WhiteSpaceLayout.toggleRow3Y(hasWidth);
        boolean photoOn = ClientRimulibIntegration.isPhotosensitiveMode();
        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_PHOTO_X, ty3, WhiteSpaceLayout.TOGGLE_PHOTO_W, th,
                photoOn ? "SAFE FX: ON" : "SAFE FX: OFF",
                photoOn ? 0x0D3328 : CYBER_CARD,
                photoOn ? CYBER_EMERALD : CYBER_CYAN,
                photoOn ? CYBER_EMERALD : CYBER_INK_DIM,
                photoOn ? 0xFFFFFFFF : argbOpaque(CYBER_INK_DIM),
                snap.hoveredRight.kind() == RightHitKind.TOGGLE_PHOTOSENSITIVE);

        boolean lockActive = ClientConsoleState.isPolicyBlockWhileStrikeActive();
        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_LOCK_ACTIVE_X, ty3, WhiteSpaceLayout.TOGGLE_LOCK_ACTIVE_W, th,
                lockActive ? "LOCK: ON" : "LOCK: OFF",
                lockActive ? 0x4A1D12 : CYBER_CARD,
                lockActive ? CYBER_AMBER : CYBER_CYAN,
                lockActive ? CYBER_AMBER : CYBER_INK_DIM,
                lockActive ? 0xFFFDE68A : argbOpaque(CYBER_INK_DIM),
                snap.hoveredRight.kind() == RightHitKind.TOGGLE_LOCK_ACTIVE);

        // 2.68. Launch Countdown Row 4: [CD: OFF / Xs]  [CD: ALL / 1X]
        int ty4 = WhiteSpaceLayout.toggleRow4Y(hasWidth);
        int cdSecs = ClientConsoleState.getPolicyCooldownSeconds();
        boolean cdActive = cdSecs > 0;
        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_COOLDOWN_X, ty4, WhiteSpaceLayout.TOGGLE_COOLDOWN_W, th,
                cdActive ? ("CD: " + cdSecs + "s") : "CD: OFF",
                cdActive ? 0x0C3A4E : CYBER_CARD,
                cdActive ? CYBER_GLOW : CYBER_CYAN,
                cdActive ? CYBER_AMBER : CYBER_INK_DIM,
                cdActive ? 0xFFFFFFFF : argbOpaque(CYBER_INK_DIM),
                snap.hoveredRight.kind() == RightHitKind.TOGGLE_COOLDOWN);

        boolean perSkill = ClientConsoleState.isPolicyPerSkillScope();
        drawCyberTogglePill(g, WhiteSpaceLayout.TOGGLE_CD_SCOPE_X, ty4, WhiteSpaceLayout.TOGGLE_CD_SCOPE_W, th,
                perSkill ? "CD: 1X" : "CD: ALL",
                cdActive ? (perSkill ? 0x102E3E : 0x0D3328) : CYBER_CARD,
                cdActive ? CYBER_CYAN : 0x64748B,
                perSkill ? CYBER_CYAN : CYBER_EMERALD,
                cdActive ? 0xFFFFFFFF : argbOpaque(CYBER_INK_DIM),
                snap.hoveredRight.kind() == RightHitKind.TOGGLE_CD_SCOPE);
        g.flush();

        // 2.7. Optional Beam Color Picker Swatches + [#HEX]
        if (hasColor) {
            int cyColor = WhiteSpaceLayout.colorRowY(hasWidth);
            int[] presets = SkillColors.PRESETS;
            int swCount = Math.min(WhiteSpaceLayout.COLOR_MAX_SWATCHES, presets.length);
            int activeRgb = snap.beamColor & 0x00FFFFFF;
            for (int i = 0; i < swCount; i++) {
                int sx = WhiteSpaceLayout.COLOR_SWATCH_X0 + i * (WhiteSpaceLayout.COLOR_SWATCH_SIZE + WhiteSpaceLayout.COLOR_SWATCH_GAP);
                int swRgb = presets[i] & 0x00FFFFFF;
                boolean isSel = swRgb == activeRgb;
                boolean isHot = snap.hoveredRight.kind() == RightHitKind.COLOR_SWATCH && snap.hoveredRight.index() == i;
                drawRoundedPlate(g, sx, cyColor, WhiteSpaceLayout.COLOR_SWATCH_SIZE, WhiteSpaceLayout.COLOR_ROW_H,
                        swRgb, 0.96f, isSel ? 0xFFFFFF : (isHot ? CYBER_GLOW : 0x0B1624),
                        isSel || isHot ? 1.0f : 0.70f, SaoUi.C4);
                if (isSel) {
                    SaoUi.disc(g, sx + WhiteSpaceLayout.COLOR_SWATCH_SIZE / 2 - 3, cyColor + WhiteSpaceLayout.COLOR_ROW_H / 2 - 3,
                            6, 0xFFFFFF, 0.95f, SaoUi.FACE);
                }
            }
            boolean hexHot = snap.hoveredRight.kind() == RightHitKind.COLOR_HEX_INPUT;
            drawCyberTogglePill(g, WhiteSpaceLayout.COLOR_HEX_X, cyColor, WhiteSpaceLayout.COLOR_HEX_W, WhiteSpaceLayout.COLOR_ROW_H,
                    "#HEX", hexHot ? CYBER_CARD_SEL : CYBER_CARD, hexHot ? CYBER_GLOW : CYBER_CYAN,
                    activeRgb != 0 ? activeRgb : CYBER_CYAN,
                    hexHot ? 0xFFFFFFFF : argbOpaque(CYBER_INK), hexHot);
            g.flush();
        }

        int ruleY = WhiteSpaceLayout.rightRuleY(hasWidth, hasColor);
        SaoUi.rule(g, 14, ruleY, w - 28, CYBER_CYAN, 0.45f, 1.0f);

        // 3. Quick Target Directory (+ SAVE WP pill + 4 scrollable target rows)
        int saveY = WhiteSpaceLayout.saveWpY(hasWidth, hasColor);
        UiApi.text(g, UiApi.Font.LABEL, "TARGETS", 14f, saveY + 16.5f, 0f, 1.24f, 0xFFFFFFFF);
        boolean saveHot = snap.hoveredRight.kind() == RightHitKind.SAVE_WP;
        drawCyberTogglePill(g, WhiteSpaceLayout.SAVE_WP_X, saveY, WhiteSpaceLayout.SAVE_WP_W, WhiteSpaceLayout.SAVE_WP_H,
                "+ SAVE WP", saveHot ? CYBER_CARD_SEL : CYBER_CARD, CYBER_CYAN, -1,
                0xFFFFFFFF, saveHot);

        int ty0 = WhiteSpaceLayout.targetRowY0(hasWidth, hasColor);
        int offset = Mth.clamp(snap.targetScrollOffset, 0, Math.max(0, entries.size() - WhiteSpaceLayout.TARGET_VISIBLE_ROWS));
        for (int r = 0; r < WhiteSpaceLayout.TARGET_VISIBLE_ROWS; r++) {
            int rx = WhiteSpaceLayout.TARGET_ROW_X;
            int ry = ty0 + r * WhiteSpaceLayout.TARGET_ROW_PITCH;
            int rw = WhiteSpaceLayout.TARGET_ROW_W;
            int rh = WhiteSpaceLayout.TARGET_ROW_H;
            if ((offset + r) < entries.size()) {
                TargetEntry entry = entries.get(offset + r);
                boolean isCurrent = entry.x == snap.targetX && entry.z == snap.targetZ;
                boolean rowHot = (snap.hoveredRight.kind() == RightHitKind.TARGET_SELECT
                        || snap.hoveredRight.kind() == RightHitKind.TARGET_DELETE) && snap.hoveredRight.index() == r;
                boolean delHot = snap.hoveredRight.kind() == RightHitKind.TARGET_DELETE && snap.hoveredRight.index() == r;
                drawTargetDirectoryRow(g, rx, ry, rw, rh, WhiteSpaceLayout.TARGET_DELETE_X, entry, isCurrent, rowHot, delHot);
            } else {
                drawRoundedPlate(g, rx, ry, rw, rh, 0x0A1726, 0.78f, 0x1E4B6E, 0.65f, SaoUi.C4);
                SaoUi.disc(g, rx + 9, ry + rh / 2 - 3, 6, 0x38BDF8, 0.75f, SaoUi.FACE);
                UiApi.text(g, UiApi.Font.MONO, "EMPTY SLOT · CLICK + SAVE WP",
                        rx + 23f, ry + rh * 0.5f + 4.0f, 0f, 0.96f, 0xFF94A3B8);
            }
        }
        // Fill any remaining bottom area (when WIDTH or COLOR rows are hidden) with live Weapon Telemetry & Policy Status!
        int footerY = ty0 + WhiteSpaceLayout.TARGET_VISIBLE_ROWS * WhiteSpaceLayout.TARGET_ROW_PITCH + 2;
        int footerH = (h - 10) - footerY;
        if (footerH >= 18) {
            int fx = WhiteSpaceLayout.TARGET_ROW_X;
            int fw = WhiteSpaceLayout.TARGET_ROW_W;
            drawRoundedPlate(g, fx, footerY, fw, footerH, 0x07121E, 0.92f,
                    snap.armed ? CYBER_AMBER : CYBER_CYAN, 0.68f, SaoUi.C4);
            String skName = skill != null ? skill.title() : "ORBITAL LINK";
            String line1 = String.format(Locale.ROOT, "%s · %s", skName, rangeStr);
            float l1W = UiApi.measure(g, UiApi.Font.MONO, line1, 1.0f);
            float l1Scale = l1W > (fw - 18f) && l1W > 1f ? Math.max(0.76f, (fw - 18f) / l1W) : 1.00f;
            if (footerH >= 34) {
                UiApi.text(g, UiApi.Font.MONO, line1, fx + 10f, footerY + 14.5f, 0f, l1Scale, argbOpaque(CYBER_GLOW));
                String line2 = String.format(Locale.ROOT, "TGT %d, %s, %d · %s",
                        snap.targetX, snap.autoSurfaceY ? "AUTO" : Integer.toString(snap.targetY), snap.targetZ,
                        snap.armed ? "ARMED" : "SAFE");
                float l2W = UiApi.measure(g, UiApi.Font.MONO, line2, 1.0f);
                float l2Scale = l2W > (fw - 18f) && l2W > 1f ? Math.max(0.76f, (fw - 18f) / l2W) : 0.96f;
                UiApi.text(g, UiApi.Font.MONO, line2, fx + 10f, footerY + 29.5f, 0f, l2Scale, 0xFFFFFFFF);
            } else {
                UiApi.text(g, UiApi.Font.MONO, line1, fx + 10f, footerY + footerH * 0.5f + 3.6f, 0f, l1Scale, argbOpaque(CYBER_GLOW));
            }
        }
        g.flush();
    }

    public static String formatRangeLabel(TssBridge.SkillMetadata skill, float power) {
        if (skill == null) {
            return String.format(Locale.ROOT, "%.1fx", power);
        }
        if (skill.isGravitia()) {
            return String.format(Locale.ROOT, "%.1fx WORLD", power);
        }
        float radius = skill.estimateBlastRadius(power);
        if (!skill.powerFactor() && skill.powerBlocks() > 0.0f) {
            return String.format(Locale.ROOT, "R=%.0fm", radius);
        }
        return String.format(Locale.ROOT, "R=%.0fm (%.1fx)", radius, power);
    }

    public static void drawTargetDirectoryRow(
            GuiGraphics g,
            int rx, int ry, int rw, int rh, int deleteX,
            TargetEntry entry,
            boolean isCurrent,
            boolean rowHot,
            boolean delHot
    ) {
        int rowFill = isCurrent ? CYBER_CARD_SEL : (rowHot ? CYBER_CARD_HOT : CYBER_CARD);
        drawRoundedPlate(g, rx, ry, rw, rh, rowFill, 0.93f,
                isCurrent ? CYBER_GLOW : (rowHot ? CYBER_CYAN : 0x1E4B6E),
                isCurrent ? 1.0f : (rowHot ? 0.85f : 0.60f), SaoUi.C4);

        int dotCol = switch (entry.kind) {
            case CONSOLE_ORIGIN -> CYBER_CYAN;
            case WAYPOINT -> CYBER_AMBER;
            case PLAYER -> CYBER_EMERALD;
        };
        SaoUi.disc(g, rx + 9, ry + rh / 2 - 4, 8, dotCol, 1.0f, SaoUi.FACE);

        float nameMaxW = Math.max(60f, rw - (entry.deletable() ? 58f : 38f));
        float nmW = UiApi.measure(g, UiApi.Font.LABEL, entry.name, 1.0f);
        float nmScale = nmW > nameMaxW && nmW > 1f ? Math.max(0.92f, Math.min(1.18f, (nameMaxW / nmW) * 0.96f)) : 1.18f;
        float topLineY = rh <= 35 ? (ry + 14.5f) : (ry + 16.5f);
        float botLineY = rh <= 35 ? (ry + 29.0f) : (ry + 31.5f);
        UiApi.text(g, UiApi.Font.LABEL, entry.name, rx + 23f, topLineY, 0f, nmScale, 0xFFFFFFFF);

        String kindTag = switch (entry.kind) {
            case CONSOLE_ORIGIN -> "BASE";
            case WAYPOINT -> "WP";
            case PLAYER -> "PLAYER";
        };
        String coordStr = String.format(Locale.ROOT, "%s · %d, %d", kindTag, entry.x, entry.z);
        UiApi.text(g, UiApi.Font.MONO, coordStr, rx + 23f, botLineY, 0f, 1.04f, 0xFFE2E8F0);

        if (entry.deletable() && deleteX > rx) {
            SaoUi.disc(g, deleteX + 2, ry + (rh - 18) / 2, 18,
                    delHot ? CYBER_CRIMSON : CYBER_CARD_HOT, 0.90f, SaoUi.FACE);
            UiApi.centred(g, UiApi.Font.LABEL, "x", deleteX + 11f, ry + rh * 0.5f + 3f,
                    delHot ? 0xFFFFFFFF : argbOpaque(CYBER_INK_DIM));
        }
    }

    public static void drawRangeSliderRow(
            GuiGraphics g,
            int sx, int sy, int sw,
            int trackX0, int trackX1,
            int minusX, int plusX, int stepY,
            String valueStr,
            float norm,
            boolean sliderHovered,
            boolean minusHovered,
            boolean plusHovered
    ) {
        drawRangeSliderRow(g, sx, sy, sw, trackX0, trackX1, minusX, plusX, stepY,
                valueStr, norm, CYBER_CYAN, sliderHovered, minusHovered, plusHovered, false);
    }

    public static void drawRangeSliderRow(
            GuiGraphics g,
            int sx, int sy, int sw,
            int trackX0, int trackX1,
            int minusX, int plusX, int stepY,
            String valueStr,
            float norm,
            int accentRgb,
            boolean sliderHovered,
            boolean minusHovered,
            boolean plusHovered,
            boolean valueHovered
    ) {
        drawRoundedPlate(g, minusX, stepY, 20, 17,
                minusHovered ? CYBER_CARD_SEL : CYBER_CARD, 0.95f,
                minusHovered ? CYBER_GLOW : accentRgb, minusHovered ? 1.0f : 0.85f, SaoUi.C4);
        UiApi.text(g, UiApi.Font.LABEL, "-", minusX + 10f, stepY + 12.6f, 0.5f, 1.24f, 0xFFFFFFFF);

        drawRoundedPlate(g, plusX, stepY, 20, 17,
                plusHovered ? CYBER_CARD_SEL : CYBER_CARD, 0.95f,
                plusHovered ? CYBER_GLOW : accentRgb, plusHovered ? 1.0f : 0.85f, SaoUi.C4);
        UiApi.text(g, UiApi.Font.LABEL, "+", plusX + 10f, stepY + 12.6f, 0.5f, 1.24f, 0xFFFFFFFF);

        UiApi.text(g, UiApi.Font.LABEL, "RANGE", sx + 24f, sy + 13.5f, 0f, 1.18f, 0xFFFFFFFF);
        int valCol = valueHovered
                ? argbOpaque(CYBER_GLOW)
                : (accentRgb == CYBER_AMBER ? 0xFFFDE68A : (sliderHovered ? argbOpaque(CYBER_GLOW) : 0xFFFFFFFF));
        float valW = UiApi.measure(g, UiApi.Font.MONO, valueStr, 1.0f);
        float maxValW = Math.max(70f, sw - 115f);
        float valScale = valW * 1.16f > maxValW && valW > 1f ? Math.max(0.88f, maxValW / valW) : 1.16f;
        UiApi.text(g, UiApi.Font.MONO, valueStr, sx + sw - 24f, sy + 13.5f, 1f, valScale, valCol);

        drawSliderTrackAndKnob(g, trackX0, trackX1, sy + 22, norm, accentRgb, sliderHovered);
    }

    public static void drawCyberSliderRow(
            GuiGraphics g,
            int sx, int sy, int sw,
            int trackX0, int trackX1,
            String label,
            String valueStr,
            float norm,
            int accentRgb,
            boolean hovered
    ) {
        UiApi.text(g, UiApi.Font.LABEL, label, sx, sy + 13.5f, 0f, 1.18f, 0xFFFFFFFF);
        UiApi.text(g, UiApi.Font.MONO, valueStr, sx + sw, sy + 13.5f, 1f, 1.18f,
                hovered ? argbOpaque(CYBER_GLOW) : 0xFFFFFFFF);
        drawSliderTrackAndKnob(g, trackX0, trackX1, sy + 22, norm, accentRgb, hovered);
    }

    private static void drawSliderTrackAndKnob(
            GuiGraphics g,
            int trackX, int trackX1, int trackY,
            float norm, int accentRgb, boolean hovered
    ) {
        int trackW = Math.max(16, trackX1 - trackX);
        drawRoundedPlate(g, trackX, trackY, trackW, 9, 0x06101B, 0.96f, CYBER_CYAN, 0.55f, SaoUi.PILL);
        int fillW = Math.max(8, Math.round(Mth.clamp(norm, 0f, 1f) * trackW));
        SaoUi.plate(g, trackX + 1, trackY + 1, Math.max(6, fillW - 2), 7, accentRgb, 0.98f, SaoUi.PILL, false);

        int knobCx = Mth.clamp(trackX + fillW, trackX + 7, trackX + trackW - 7);
        SaoUi.disc(g, knobCx - 8, trackY - 4, 16, CYBER_CARD, 0.98f, SaoUi.FACE);
        SaoUi.disc(g, knobCx - 8, trackY - 4, 16, hovered ? CYBER_GLOW : accentRgb, 0.98f, SaoUi.RING);
        SaoUi.disc(g, knobCx - 3, trackY + 1, 6, 0xFFFFFF, 1.0f, SaoUi.FACE);
    }

    public static void drawRoundedPlate(
            GuiGraphics g,
            int x, int y, int w, int h,
            int fillRgb, float fillAlpha,
            int borderRgb, float borderAlpha,
            int corner
    ) {
        if (w <= 2 || h <= 2) {
            SaoUi.plate(g, x, y, w, h, fillRgb, fillAlpha, corner, false);
            return;
        }
        SaoUi.plate(g, x, y, w, h, borderRgb, borderAlpha, corner, false);
        SaoUi.plate(g, x + 1, y + 1, w - 2, h - 2, fillRgb, fillAlpha, corner, false);
    }

    public static void drawCyberTogglePill(
            GuiGraphics g,
            int x, int y, int w, int h,
            String text,
            int fillRgb,
            int borderRgb,
            int dotRgb,
            int textArgb,
            boolean hovered
    ) {
        int fill = hovered ? SaoUi.mix(fillRgb, CYBER_CYAN, 0.25f) : fillRgb;
        drawRoundedPlate(g, x, y, w, h, fill, 0.95f, borderRgb, hovered ? 1.0f : 0.90f, SaoUi.PILL);
        boolean hasDot = dotRgb >= 0 && w >= 54;
        float availW = Math.max(24f, w - (hasDot ? 22f : 10f));
        float rawW = UiApi.measure(g, UiApi.Font.LABEL, text, 1.0f);
        float scale = rawW > 1f ? Math.min(1.10f, Math.max(0.84f, (availW / rawW) * 0.96f)) : 1.08f;
        if (hasDot) {
            SaoUi.disc(g, x + 7, y + (h - 7) / 2, 7, dotRgb, 1.0f, SaoUi.FACE);
            UiApi.text(g, UiApi.Font.LABEL, text, x + 17f, y + h * 0.5f + 4.1f, 0f, scale, textArgb);
        } else {
            UiApi.text(g, UiApi.Font.LABEL, text, x + w * 0.5f, y + h * 0.5f + 4.1f, 0.5f, scale, textArgb);
        }
    }

    public static void drawCyberPanelShell(GuiGraphics g, int x, int y, int w, int h, int rimRgb) {
        SaoUi.shadow(g, x, y + 2, w, h, 0x02060B, 0.50f, SaoUi.C8, false);
        drawRoundedPlate(g, x, y, w, h, CYBER_BG, 0.90f, rimRgb, 0.72f, SaoUi.C8);
        int scanCol = 0x1038BDF8;
        for (int sy = y + 8; sy < y + h - 6; sy += 8) {
            g.fill(x + 4, sy, x + w - 4, sy + 1, scanCol);
        }
        SaoUi.plate(g, x + 14, y, w - 28, 2, rimRgb, 0.95f, SaoUi.PILL, false);
        SaoUi.plate(g, x + 22, y + h - 2, w - 44, 2, rimRgb, 0.85f, SaoUi.PILL, false);
    }

    public static void drawOrbitalRadarReticle(GuiGraphics g, int cx, int cy, int outerR, int rgb, boolean armed) {
        int arm = Math.min(18, Math.max(11, outerR / 3));
        int gap = 5;
        int tickCol = 0xDD000000 | (rgb & 0x00FFFFFF);
        g.fill(cx - arm, cy, cx - gap, cy + 1, tickCol);
        g.fill(cx + gap + 1, cy, cx + arm + 1, cy + 1, tickCol);
        g.fill(cx, cy - arm, cx + 1, cy - gap, tickCol);
        g.fill(cx, cy + gap + 1, cx + 1, cy + arm + 1, tickCol);
        SaoUi.disc(g, cx - 2, cy - 2, 4, armed ? CYBER_CRIMSON : 0xFFFFFF, 0.95f, SaoUi.FACE);
    }

    public static void drawCenterAimCrosshair(GuiGraphics g, int cx, int cy, int rgb) {
        int tickCol = 0xCC000000 | (rgb & 0x00FFFFFF);
        g.fill(cx - 10, cy, cx - 4, cy + 1, tickCol);
        g.fill(cx + 5, cy, cx + 11, cy + 1, tickCol);
        g.fill(cx, cy - 10, cx + 1, cy - 4, tickCol);
        g.fill(cx, cy + 5, cx + 1, cy + 11, tickCol);
        SaoUi.disc(g, cx - 1, cy - 1, 2, 0xFFFFFF, 0.90f, SaoUi.FACE);
    }

    private static void draw2DWardRing(
            GuiGraphics g, double cx, double cz, float radius,
            int vx, int vy, int vw, int vh, int argb
    ) {
        int segs = 32;
        double prevX = 0.0;
        double prevY = 0.0;
        double firstX = 0.0;
        double firstY = 0.0;
        for (int i = 0; i < segs; i++) {
            double ang = (Math.PI * 2.0 * i) / segs;
            double[] uv = LiveTacticalMapRenderer.projectWorldToViewport(
                    cx + Math.cos(ang) * radius, cz + Math.sin(ang) * radius);
            double sx = vx + uv[0] * vw;
            double sy = vy + uv[1] * vh;
            if (i == 0) {
                firstX = sx;
                firstY = sy;
            } else {
                drawClippedLine(g, prevX, prevY, sx, sy, vx + 2.0, vy + 2.0, vx + vw - 2.0, vy + vh - 2.0, argb);
            }
            prevX = sx;
            prevY = sy;
        }
        drawClippedLine(g, prevX, prevY, firstX, firstY, vx + 2.0, vy + 2.0, vx + vw - 2.0, vy + vh - 2.0, argb);
    }

    public static void drawTargetCornerBrackets(GuiGraphics g, int x0, int y0, int x1, int y1, int len, int color) {
        g.fill(x0, y0, x0 + len, y0 + 2, color);
        g.fill(x0, y0, x0 + 2, y0 + len, color);
        g.fill(x1 - len, y0, x1, y0 + 2, color);
        g.fill(x1 - 2, y0, x1, y0 + len, color);
        g.fill(x0, y1 - 2, x0 + len, y1, color);
        g.fill(x0, y1 - len, x0 + 2, y1, color);
        g.fill(x1 - len, y1 - 2, x1, y1, color);
        g.fill(x1 - 2, y1 - len, x1, y1, color);
    }

    public static boolean drawClippedLine(
            GuiGraphics g,
            double x0, double y0, double x1, double y1,
            double minX, double minY, double maxX, double maxY,
            int color
    ) {
        // Liang-Barsky clip
        double dx = x1 - x0;
        double dy = y1 - y0;
        double t0 = 0.0;
        double t1 = 1.0;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {x0 - minX, maxX - x0, y0 - minY, maxY - y0};
        for (int k = 0; k < 4; k++) {
            if (Math.abs(p[k]) < 1.0e-6) {
                if (q[k] < 0.0) return false;
            } else {
                double r = q[k] / p[k];
                if (p[k] < 0.0) {
                    if (r > t1) return false;
                    if (r > t0) t0 = r;
                } else {
                    if (r < t0) return false;
                    if (r < t1) t1 = r;
                }
            }
        }
        double cx0 = x0 + t0 * dx;
        double cy0 = y0 + t0 * dy;
        double cx1 = x0 + t1 * dx;
        double cy1 = y0 + t1 * dy;
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(cx1 - cx0, cy1 - cy0) / 2.0));
        steps = Math.min(steps, 180);
        for (int i = 0; i <= steps; i++) {
            int px = (int) Math.round(cx0 + (cx1 - cx0) * (i / (double) steps));
            int py = (int) Math.round(cy0 + (cy1 - cy0) * (i / (double) steps));
            g.fill(px, py, px + 2, py + 2, color);
        }
        return true;
    }

    private static void beginPanelFbo(TextureTarget fbo, int logicalW, int logicalH) {
        fbo.bindWrite(true);
        RenderSystem.clearColor(0.0f, 0.0f, 0.0f, 0.0f);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        Matrix4f ortho = new Matrix4f().setOrtho(0.0f, logicalW, logicalH, 0.0f, -1000.0f, 1000.0f);
        RenderSystem.setProjectionMatrix(ortho, VertexSorting.ORTHOGRAPHIC_Z);
    }

    public static void blitRawTexture(ResourceLocation tex, float x0, float y0, float x1, float y1, float u0, float vTop, float u1, float vBot) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(x0, y1, 0f).setUv(u0, vBot);
        bb.addVertex(x1, y1, 0f).setUv(u1, vBot);
        bb.addVertex(x1, y0, 0f).setUv(u1, vTop);
        bb.addVertex(x0, y0, 0f).setUv(u0, vTop);
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    private static void ensureFbos(Minecraft mc) {
        if (leftFbo == null) {
            leftFbo = createRetinaFbo(WhiteSpaceLayout.LEFT_W, WhiteSpaceLayout.LEFT_H);
            centerFbo = createRetinaFbo(WhiteSpaceLayout.CENTER_W, WhiteSpaceLayout.CENTER_H);
            rightFbo = createRetinaFbo(WhiteSpaceLayout.RIGHT_W, WhiteSpaceLayout.RIGHT_H);
            invalidateHashes();
        }
        if (!texturesRegistered) {
            texturesRegistered = true;
            registerPanelTexture(mc, LEFT_TEX, () -> leftFbo);
            registerPanelTexture(mc, CENTER_TEX, () -> centerFbo);
            registerPanelTexture(mc, RIGHT_TEX, () -> rightFbo);
        }
    }

    private static TextureTarget createRetinaFbo(int logicalW, int logicalH) {
        TextureTarget target = new TextureTarget(
                logicalW * WhiteSpaceLayout.FBO_SCALE,
                logicalH * WhiteSpaceLayout.FBO_SCALE,
                true,
                Minecraft.ON_OSX
        );
        target.setFilterMode(GL11.GL_LINEAR);
        return target;
    }

    private interface FboSupplier {
        TextureTarget get();
    }

    private static void registerPanelTexture(Minecraft mc, ResourceLocation id, FboSupplier sup) {
        mc.getTextureManager().register(id, new AbstractTexture() {
            @Override
            public int getId() {
                TextureTarget t = sup.get();
                return t != null ? t.getColorTextureId() : -1;
            }

            @Override
            public void bind() {
                TextureTarget t = sup.get();
                if (t != null) {
                    t.bindRead();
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

    private static int argbOpaque(int rgb) {
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }
}

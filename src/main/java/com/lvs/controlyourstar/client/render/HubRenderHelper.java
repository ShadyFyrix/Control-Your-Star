package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.PanelPlane;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared 3D rendering primitives for the 2-Tier Orbital Command Console:
 * - Binds the 2x Retina SaoUi + UiApi FBO textures onto the curved 3-Wing 3D Hub
 * - Elevates hovered/selected Left Wing skill cards in true 3D depth along LEFT_WING.normal
 * - Renders the sleek machined dark-titanium lower deck (Remote cradle, brushed-steel toggle,
 *   clear gold-rimmed safety cover, ruby Launch mushroom, and gunmetal Abort rocker)
 */
public final class HubRenderHelper {
    public static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/misc/white.png");
    public static final ResourceLocation TEX_PLASMA =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_plasma.png");
    public static final ResourceLocation TEX_GLASS =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_glass.png");
    public static final ResourceLocation TEX_ARMOR =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_armor.png");
    public static final ResourceLocation TEX_CARBON =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_carbon.png");
    public static final ResourceLocation TEX_COPPER =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_copper.png");
    public static final ResourceLocation TEX_HAZARD =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_hazard.png");
    public static final ResourceLocation TEX_DOCK_CRADLE =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_dock_cradle.png");
    public static final ResourceLocation TEX_SAFETY_PLATE =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_safety_plate.png");
    public static final ResourceLocation TEX_LAUNCH_HOUSING =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_launch_housing.png");
    public static final ResourceLocation TEX_LAUNCH_CAP =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_launch_cap.png");
    public static final ResourceLocation TEX_ABORT_BAR =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_abort_bar.png");
    public static final ResourceLocation TEX_GRAVITIA_VAULT =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_gravitia_vault.png");
    public static final ResourceLocation TEX_ROCKER_MODULE =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_rocker_module.png");
    public static final ResourceLocation TEX_BULKHEAD =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_bulkhead.png");
    public static final ResourceLocation TEX_BRUSHED_METAL =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_brushed_metal.png");
    public static final ResourceLocation TEX_DESK_MATTE =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_desk_matte.png");
    public static final ResourceLocation TEX_JOG_WHEEL =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_jog_wheel.png");
    public static final ResourceLocation TEX_TOWER_PEDESTAL =
            new ResourceLocation(ControlYourStar.MOD_ID, "textures/block/orbital_console_tower_pedestal.png");

    private static final Map<ResourceLocation, Boolean> ART_EXISTS_CACHE = new ConcurrentHashMap<>();

    private HubRenderHelper() {
    }

    /**
     * Translucent non-depth-writing render type compatible with {@link DefaultVertexFormat#NEW_ENTITY},
     * preventing beams, slabs, and glass covers from punching depth holes through behind-console terrain or holograms.
     */
    private static RenderType holoTranslucent(ResourceLocation tex) {
        return RenderType.entityTranslucentEmissive(tex, false);
    }

    public static boolean hasTextureResource(ResourceLocation rl) {
        if (rl == null) {
            return false;
        }
        return ART_EXISTS_CACHE.computeIfAbsent(rl, key -> {
            try {
                Minecraft mc = Minecraft.getInstance();
                return mc != null && mc.getResourceManager().getResource(key).isPresent();
            } catch (Throwable ignored) {
                return false;
            }
        });
    }

    /**
     * Emits the twin rear holographic emitter beams connecting the rear pylons cleanly to the lifted 3-Wing Hub.
     */
    public static void drawProjectorBeams(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            boolean linked,
            boolean armed,
            double timeSec
    ) {
        int rgb = armed ? 0xF4B63F : (linked ? 0x22C55E : 0x38BDF8);
        int aBot = (int) (46 + 14 * Math.sin(timeSec * 3.0));
        int colBot = (aBot << 24) | rgb;
        int colTop = (0x08 << 24) | rgb;
        VertexConsumer vc = buffer.getBuffer(holoTranslucent(WHITE_TEX));

        // Twin main armored holographic projector tower volumetric light fans (u = +-0.76, v = +0.44, y = 1.30)
        int ringCol = (0x88 << 24) | rgb;
        int ringDim = (0x40 << 24) | rgb;
        for (int sideSign = -1; sideSign <= 1; sideSign += 2) {
            Vec3 b0 = basis.worldPoint(sideSign * 0.76 - 0.045, 0.44, 1.30).subtract(refOrigin);
            Vec3 b1 = basis.worldPoint(sideSign * 0.76 + 0.045, 0.44, 1.30).subtract(refOrigin);
            Vec3 t1 = basis.worldPoint(sideSign * 0.66 + 0.24, 0.36, 1.56).subtract(refOrigin);
            Vec3 t0 = basis.worldPoint(sideSign * 0.66 - 0.24, 0.36, 1.56).subtract(refOrigin);
            emitQuadGradient(poseStack, vc, b0, b1, t1, t0, colBot, colTop);

            // Counter-rotating Fresnel aperture focusing rings hovering above twin projector lenses (y = 1.315)
            Vec3 towerLens = basis.worldPoint(sideSign * 0.76, 0.44, 1.315).subtract(refOrigin);
            drawSegmentedDeckRing(poseStack, vc, towerLens, basis, 0.050, 0.068, ringCol, 8, timeSec * 1.4 * sideSign);
            drawSegmentedDeckRing(poseStack, vc, towerLens.add(0.0, 0.020, 0.0), basis, 0.076, 0.090, ringDim, 8, -timeSec * 0.9 * sideSign);

            // Compact outer wing emitter pod volumetric light fans (u = +-1.18, v = +0.28, y = 1.125 -> wing lower edge)
            Vec3 wb0 = basis.worldPoint(sideSign * 1.18 - 0.038, 0.28, 1.125).subtract(refOrigin);
            Vec3 wb1 = basis.worldPoint(sideSign * 1.18 + 0.038, 0.28, 1.125).subtract(refOrigin);
            Vec3 wt1 = basis.worldPoint(sideSign * 1.14 + 0.20, 0.14, 1.34).subtract(refOrigin);
            Vec3 wt0 = basis.worldPoint(sideSign * 1.14 - 0.20, 0.14, 1.34).subtract(refOrigin);
            emitQuadGradient(poseStack, vc, wb0, wb1, wt1, wt0, colBot, colTop);

            Vec3 wingLens = basis.worldPoint(sideSign * 1.18, 0.28, 1.135).subtract(refOrigin);
            drawSegmentedDeckRing(poseStack, vc, wingLens, basis, 0.040, 0.055, ringCol, 6, -timeSec * 1.8 * sideSign);
        }
    }

    /**
     * Renders all 3 curved 3D WhiteSpace Hub panels using the Retina FBO textures produced by
     * {@link WhiteSpaceHubPanels}, plus 3D card elevation on hovered/selected skill cards.
     * Uses backface-culled {@code entityTranslucentCull} so mirrored backwards text is never visible from behind.
     */
    public static void drawHubPanelsFromFbo(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            List<TssBridge.SkillMetadata> skills,
            int selectedSkillIndex,
            int hoveredSkillSlot,
            float[] cardHoverSprings,
            boolean armed,
            float bootSweep,
            boolean linked,
            int skillScrollOffset,
            boolean idleCompact
    ) {
        PanelPlane centerPlane = ConsoleHubLayout.centerPanel(basis);
        PanelPlane leftWing = ConsoleHubLayout.leftWingPanel(basis);
        PanelPlane rightWing = ConsoleHubLayout.rightWingPanel(basis);

        if (idleCompact) {
            double scale = 0.72;
            centerPlane = compactIdlePlane(centerPlane, Vec3.ZERO, scale);
            leftWing = compactIdlePlane(leftWing, basis.rightVec().scale(0.24), scale);
            rightWing = compactIdlePlane(rightWing, basis.rightVec().scale(-0.24), scale);
        }

        if (!WhiteSpaceHubPanels.isReady()) {
            drawCrystalBacking(poseStack, buffer, refOrigin, centerPlane, armed);
            drawCrystalBacking(poseStack, buffer, refOrigin, leftWing, armed);
            drawCrystalBacking(poseStack, buffer, refOrigin, rightWing, armed);
            return;
        }

        // Rear technical hologram backplate + ultra-slim crystal backing + crisp top telemetry crown
        drawPanelBackplate(poseStack, buffer, refOrigin, centerPlane, armed, linked);
        drawPanelBackplate(poseStack, buffer, refOrigin, leftWing, armed, linked);
        drawPanelBackplate(poseStack, buffer, refOrigin, rightWing, armed, linked);
        drawCrystalSlab(poseStack, buffer, refOrigin, centerPlane, armed);
        drawCrystalSlab(poseStack, buffer, refOrigin, leftWing, armed);
        drawCrystalSlab(poseStack, buffer, refOrigin, rightWing, armed);
        drawHologramTopCrown(poseStack, buffer, refOrigin, centerPlane, armed, bootSweep);

        // Bind FBO textures with backface culling enabled so text never mirrors when walking behind console
        float alphaMult = idleCompact ? 0.86f : 1.0f;
        int bootAlphaByte = Mth.clamp(Math.round(Mth.lerp(Mth.clamp(bootSweep, 0.0f, 1.0f), 0.28f, 1.0f) * alphaMult * 255.0f), 40, 255);
        int tintArgb = (bootAlphaByte << 24) | 0x00FFFFFF;
        drawPanelQuad(
                poseStack,
                buffer.getBuffer(RenderType.entityTranslucentCull(WhiteSpaceHubPanels.CENTER_TEX)),
                refOrigin, centerPlane,
                -centerPlane.halfWidth(), -centerPlane.halfHeight(), centerPlane.halfWidth(), centerPlane.halfHeight(),
                0.0045, tintArgb, 0.0f, 1.0f, 1.0f, 0.0f
        );
        drawPanelQuad(
                poseStack,
                buffer.getBuffer(RenderType.entityTranslucentCull(WhiteSpaceHubPanels.LEFT_TEX)),
                refOrigin, leftWing,
                -leftWing.halfWidth(), -leftWing.halfHeight(), leftWing.halfWidth(), leftWing.halfHeight(),
                0.0045, tintArgb, 0.0f, 1.0f, 1.0f, 0.0f
        );
        drawPanelQuad(
                poseStack,
                buffer.getBuffer(RenderType.entityTranslucentCull(WhiteSpaceHubPanels.RIGHT_TEX)),
                refOrigin, rightWing,
                -rightWing.halfWidth(), -rightWing.halfHeight(), rightWing.halfWidth(), rightWing.halfHeight(),
                0.0045, tintArgb, 0.0f, 1.0f, 1.0f, 0.0f
        );

        // Sweeping holographic scanline when powering up / linking remote
        if (bootSweep > 0.01f && bootSweep < 0.99f) {
            int sweepCol = (0xB8 << 24) | (armed ? 0xF59E0B : 0x38BDF8);
            VertexConsumer holoVc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
            for (PanelPlane p : new PanelPlane[]{centerPlane, leftWing, rightWing}) {
                double sy = Mth.lerp(bootSweep, -p.halfHeight(), p.halfHeight() - 0.03);
                drawPanelQuad(poseStack, holoVc, refOrigin, p,
                        -p.halfWidth() + 0.02, sy, p.halfWidth() - 0.02, sy + 0.024,
                        0.008, sweepCol, 0f, 0f, 1f, 1f);
            }
        }

        // Signature 3D lift for hovered / selected skill card along LEFT_WING.normal
        if (!idleCompact && skills != null && !skills.isEmpty()) {
            int offset = Mth.clamp(skillScrollOffset, 0, Math.max(0, skills.size() - 6));
            int count = Math.min(6, Math.max(0, skills.size() - offset));
            VertexConsumer leftVc = buffer.getBuffer(RenderType.entityTranslucentCull(WhiteSpaceHubPanels.LEFT_TEX));
            for (int i = 0; i < count; i++) {
                boolean selected = skills.get(offset + i).index() == selectedSkillIndex;
                float spring = (cardHoverSprings != null && i < cardHoverSprings.length)
                        ? cardHoverSprings[i]
                        : (hoveredSkillSlot == i ? 1.0f : 0.0f);
                if (!selected && spring <= 0.03f) {
                    continue;
                }
                double lx0 = WhiteSpaceLayout.LEFT_CARD_X;
                double lx1 = lx0 + WhiteSpaceLayout.LEFT_CARD_W;
                double ly0 = WhiteSpaceLayout.LEFT_CARD_Y0 + i * WhiteSpaceLayout.LEFT_CARD_PITCH;
                double ly1 = ly0 + WhiteSpaceLayout.LEFT_CARD_H;

                double px0 = WhiteSpaceLayout.logicalToPanelX(leftWing, lx0, WhiteSpaceLayout.LEFT_W);
                double px1 = WhiteSpaceLayout.logicalToPanelX(leftWing, lx1, WhiteSpaceLayout.LEFT_W);
                double py1 = WhiteSpaceLayout.logicalToPanelY(leftWing, ly0, WhiteSpaceLayout.LEFT_H);
                double py0 = WhiteSpaceLayout.logicalToPanelY(leftWing, ly1, WhiteSpaceLayout.LEFT_H);

                float uMin = (float) (lx0 / WhiteSpaceLayout.LEFT_W);
                float uMax = (float) (lx1 / WhiteSpaceLayout.LEFT_W);
                float vTop = 1.0f - (float) (ly0 / WhiteSpaceLayout.LEFT_H);
                float vBot = 1.0f - (float) (ly1 / WhiteSpaceLayout.LEFT_H);

                double lift = 0.008 + (selected ? 0.012 : 0.0) + spring * 0.018;
                drawPanelQuad(poseStack, leftVc, refOrigin, leftWing, px0, py0, px1, py1, lift, 0xFFFFFFFF, uMin, vTop, uMax, vBot);
            }
        }
    }

    private static PanelPlane compactIdlePlane(PanelPlane plane, Vec3 inwardShift, double scale) {
        // Keep idle panels elevated cleanly above the desk surface (never drag downward toward deck bays)
        Vec3 newCenter = plane.center().add(inwardShift).add(0.0, 0.04, 0.0);
        return new PanelPlane(
                plane.id(),
                newCenter,
                plane.rightAxis(),
                plane.upAxis(),
                plane.normal(),
                plane.halfWidth() * scale,
                plane.halfHeight() * scale
        );
    }

    private static void drawCrystalBacking(PoseStack poseStack, MultiBufferSource buffer, Vec3 refOrigin, PanelPlane plane, boolean armed) {
        drawPanelPlate(poseStack, buffer, refOrigin, plane,
                -plane.halfWidth() + 0.01, -plane.halfHeight() + 0.01,
                plane.halfWidth() - 0.01, plane.halfHeight() - 0.01,
                0.0, 0.004, 0xCC091522);
        int rim = armed ? ConsoleHubLayout.SAO_GOLD : ConsoleHubLayout.SAO_CYAN;
        drawPanelPlate(poseStack, buffer, refOrigin, plane,
                -plane.halfWidth() + 0.02, plane.halfHeight() - 0.02,
                plane.halfWidth() - 0.02, plane.halfHeight() - 0.01,
                0.004, 0.006, rim);
    }

    private static void drawCrystalSlab(PoseStack poseStack, MultiBufferSource buffer, Vec3 refOrigin, PanelPlane plane, boolean armed) {
        int slabCol = armed ? 0x261C1408 : 0x22091522;
        int rimCol = armed ? 0x99F4B63F : 0x8838BDF8;
        VertexConsumer vcHolo = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        drawPanelQuad(poseStack, vcHolo, refOrigin, plane,
                -plane.halfWidth() + 0.010, -plane.halfHeight() + 0.010,
                plane.halfWidth() - 0.010, plane.halfHeight() - 0.010,
                0.001, slabCol, 0f, 0f, 1f, 1f);
        // Pure translucent holographic top & bottom light-edge hairlines (zero solid plastic bars)
        drawPanelQuad(poseStack, vcHolo, refOrigin, plane,
                -plane.halfWidth() + 0.012, plane.halfHeight() - 0.010,
                plane.halfWidth() - 0.012, plane.halfHeight() - 0.004,
                0.002, rimCol, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vcHolo, refOrigin, plane,
                -plane.halfWidth() + 0.024, -plane.halfHeight() + 0.004,
                plane.halfWidth() - 0.024, -plane.halfHeight() + 0.010,
                0.002, rimCol, 0f, 0f, 1f, 1f);
    }

    /**
     * Renders a pure translucent holographic projection field facing strictly backward (-normal) so
     * the floating 3-wing screens read unmistakably as projected light fields from behind and the side
     * — never solid opaque plastic monitor casings.
     */
    private static void drawPanelBackplate(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            PanelPlane plane,
            boolean armed,
            boolean linked
    ) {
        double hw = plane.halfWidth() - 0.008;
        double hh = plane.halfHeight() - 0.008;
        int stateRgb = armed ? 0xF59E0B : (linked ? 0x10B981 : 0x38BDF8);
        int veilCol = (0x1A << 24) | stateRgb;
        int frameCol = (0x7A << 24) | stateRgb;
        int bracketCol = (0xB4 << 24) | stateRgb;
        int scanCol = (0x28 << 24) | stateRgb;
        double backLift = -0.0025;

        VertexConsumer vc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        // 1. Ultra-sheer translucent holographic light veil (terrain/sky visible right through it!)
        emitBackQuad(poseStack, vc, refOrigin, plane, -hw, -hh, hw, hh, backLift, veilCol);

        // 2. Hairline holographic perimeter frame
        double ft = 0.0055;
        emitBackQuad(poseStack, vc, refOrigin, plane, -hw, hh - ft, hw, hh, backLift - 0.0008, frameCol);
        emitBackQuad(poseStack, vc, refOrigin, plane, -hw, -hh, hw, -hh + ft, backLift - 0.0008, frameCol);
        emitBackQuad(poseStack, vc, refOrigin, plane, -hw, -hh + ft, -hw + ft, hh - ft, backLift - 0.0008, frameCol);
        emitBackQuad(poseStack, vc, refOrigin, plane, hw - ft, -hh + ft, hw, hh - ft, backLift - 0.0008, frameCol);

        // 3. Crisp luminous L-shaped holographic corner lock brackets
        double blen = Math.min(hw, hh) * 0.24;
        double bt = 0.009;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                double cx = sx * hw;
                double cy = sy * hh;
                emitBackQuad(poseStack, vc, refOrigin, plane,
                        Math.min(cx, cx - sx * blen), Math.min(cy, cy - sy * bt),
                        Math.max(cx, cx - sx * blen), Math.max(cy, cy - sy * bt),
                        backLift - 0.0014, bracketCol);
                emitBackQuad(poseStack, vc, refOrigin, plane,
                        Math.min(cx, cx - sx * bt), Math.min(cy, cy - sy * blen),
                        Math.max(cx, cx - sx * bt), Math.max(cy, cy - sy * blen),
                        backLift - 0.0014, bracketCol);
            }
        }

        // 4. Delicate translucent holographic projection scanlines & subtle center focus reticle
        for (int i = -2; i <= 2; i++) {
            double sy = i * (hh * 0.34);
            emitBackQuad(poseStack, vc, refOrigin, plane, -hw * 0.88, sy - 0.0025, hw * 0.88, sy + 0.0025, backLift - 0.0010, scanCol);
        }
        emitBackQuad(poseStack, vc, refOrigin, plane, -0.045, -0.003, 0.045, 0.003, backLift - 0.0014, frameCol);
        emitBackQuad(poseStack, vc, refOrigin, plane, -0.003, -0.045, 0.003, 0.045, backLift - 0.0014, frameCol);
    }

    private static void emitBackQuad(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 refOrigin,
            PanelPlane plane,
            double px0, double py0, double px1, double py1,
            double lift, int argb
    ) {
        Vec3 tl = plane.panelPoint(px1, py1, lift).subtract(refOrigin);
        Vec3 bl = plane.panelPoint(px1, py0, lift).subtract(refOrigin);
        Vec3 br = plane.panelPoint(px0, py0, lift).subtract(refOrigin);
        Vec3 tr = plane.panelPoint(px0, py1, lift).subtract(refOrigin);
        emitQuad(poseStack, vc, tl, bl, br, tr, argb, 0f, 0f, 1f, 1f);
    }

    private static void drawHologramTopCrown(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            PanelPlane centerPlane,
            boolean armed,
            float bootSweep
    ) {
        int rgb = armed ? 0xF59E0B : 0x38BDF8;
        int alpha = Mth.clamp(Math.round(Mth.lerp(Mth.clamp(bootSweep, 0.0f, 1.0f), 40f, 195f)), 35, 220);
        int barCol = (alpha << 24) | rgb;
        int dimCol = ((alpha / 2) << 24) | rgb;
        VertexConsumer vc = buffer.getBuffer(holoTranslucent(WHITE_TEX));

        double baseY = centerPlane.halfHeight() + 0.014;
        double span = centerPlane.halfWidth() * 0.42;
        drawPanelQuad(poseStack, vc, refOrigin, centerPlane, -span, baseY, span, baseY + 0.010, 0.005, barCol, 0f, 0f, 1f, 1f);
        // 5 crisp segmented signal ticks above center crown
        for (int i = -2; i <= 2; i++) {
            double cx = i * 0.065;
            double h = (i == 0) ? 0.022 : (Math.abs(i) == 1 ? 0.016 : 0.011);
            drawPanelQuad(poseStack, vc, refOrigin, centerPlane,
                    cx - 0.018, baseY + 0.016, cx + 0.018, baseY + 0.016 + h,
                    0.005, i == 0 ? barCol : dimCol, 0f, 0f, 1f, 1f);
        }
    }

    /**
     * Sleek, label-free industrial lower Physical Deck:
     * - Left Remote Cradle with titanium guide rails & slim LED contact bar
     * - Brushed-steel safety toggle lever + micro-LED
     * - Multi-tier ruby mushroom LAUNCH switch under a crystal-clear smoked glass & thin-gold hinged cover
     * - Matte gunmetal ABORT bar with thin amber LED slit
     */
    private static final Vec3 UP_AXIS = new Vec3(0.0, 1.0, 0.0);

    public record DeckAnimParams(
            boolean remoteLinked,
            boolean armed,
            boolean allowGravitia,
            boolean dockHovered,
            boolean safetyHovered,
            boolean launchHovered,
            boolean abortHovered,
            boolean gravHovered,
            boolean keypadHovered,
            boolean plasmaHovered,
            boolean jogHovered,
            boolean gravitiaPending,
            boolean hasActiveStrikes,
            double armAnim,
            double launchPressAnim,
            double gravPressAnim,
            double jogAngle,
            double dockAnim,
            double dockBayOpen,
            double dockInsertProg,
            double gravHatchAnim,
            double abortPressAnim,
            double keypadPressAnim,
            double shockwaveProg,
            boolean shockwaveIsGravitia,
            double timeSec,
            boolean drawGlassCover,
            double targetAzimuthRad,
            double powerNorm,
            int activeSkillRgb
    ) {
        public DeckAnimParams(
                boolean remoteLinked, boolean armed, boolean allowGravitia,
                boolean dockHovered, boolean safetyHovered, boolean launchHovered,
                boolean abortHovered, boolean gravHovered, boolean keypadHovered,
                boolean plasmaHovered, boolean jogHovered, boolean gravitiaPending,
                boolean hasActiveStrikes, double armAnim, double launchPressAnim,
                double gravPressAnim, double jogAngle, double dockAnim,
                double dockBayOpen, double dockInsertProg, double gravHatchAnim,
                double abortPressAnim, double keypadPressAnim, double shockwaveProg,
                boolean shockwaveIsGravitia, double timeSec, boolean drawGlassCover
        ) {
            this(remoteLinked, armed, allowGravitia,
                    dockHovered, safetyHovered, launchHovered,
                    abortHovered, gravHovered, keypadHovered,
                    plasmaHovered, jogHovered, gravitiaPending,
                    hasActiveStrikes, armAnim, launchPressAnim,
                    gravPressAnim, jogAngle, dockAnim,
                    dockBayOpen, dockInsertProg, gravHatchAnim,
                    abortPressAnim, keypadPressAnim, shockwaveProg,
                    shockwaveIsGravitia, timeSec, drawGlassCover,
                    0.0, 0.5, 0x38BDF8);
        }
    }

    public static void drawPhysicalDeckHardware(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            DeckAnimParams p
    ) {
        PanelPlane deskLeft = ConsoleHubLayout.deskLeftPanel(basis);
        PanelPlane deskCenter = ConsoleHubLayout.deskCenterPanel(basis);
        PanelPlane deskRight = ConsoleHubLayout.deskRightPanel(basis);
        VertexConsumer holoVc = buffer.getBuffer(holoTranslucent(WHITE_TEX));

        // =========================================================================
        // ZONE A (LEFT WING +45 deg): Live Quantum Plasma Core + Motorized Remote Dock
        // =========================================================================
        double pu0 = ConsoleHubLayout.Z1_PLASMA_X0;
        double pu1 = ConsoleHubLayout.Z1_PLASMA_X1;
        double puMid = (pu0 + pu1) * 0.5;
        double pFrontMid = (ConsoleHubLayout.Z1_FRONT_Y0 + ConsoleHubLayout.Z1_FRONT_Y1) * 0.5;
        double pPulse = 0.5 + 0.5 * Math.sin(p.timeSec * (p.armed ? 7.5 : (p.remoteLinked ? 3.8 : 1.8)));
        double coreExpand = (0.004 + pPulse * 0.008) * (p.armed ? 1.35 : 1.0);
        int skillRgb = (p.activeSkillRgb & 0x00FFFFFF) != 0 ? (p.activeSkillRgb & 0x00FFFFFF) : 0x38BDF8;
        int coreRgb = p.armed ? 0xF472B6 : (p.remoteLinked ? skillRgb : 0x0EA5E9);
        int tubeTint = (0xE2 << 24) | coreRgb;
        double pv0 = pFrontMid - 0.056 - coreExpand * 0.5;
        double pv1 = pFrontMid + 0.056 + coreExpand * 0.5;
        // Inner white-hot plasma filament + outer animated containment sheath (zero static Z-fighting!)
        drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                puMid - 0.018 - coreExpand * 0.4, pFrontMid - 0.036, puMid + 0.018 + coreExpand * 0.4, pFrontMid + 0.036,
                0.048, 0.118, p.armed ? 0xFFFDF2F8 : 0xFFE0F2FE);
        drawTranslucentPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                puMid - 0.042 - coreExpand, pv0, puMid + 0.042 + coreExpand, pv1,
                0.042, 0.122, TEX_PLASMA, tubeTint);

        double ringSpeed = p.armed ? 3.8 : (p.remoteLinked ? 2.1 : 0.85);
        double pAngle = p.timeSec * ringSpeed;
        int fluxCol = (0xBB << 24) | coreRgb;
        Vec3 plasmaCenter = deskLeft.panelPoint(puMid, pFrontMid, 0.082).subtract(refOrigin);
        for (int rIdx = 0; rIdx < 2; rIdx++) {
            double dir = (rIdx == 0) ? 1.0 : -1.35;
            double vOff = (rIdx == 0) ? -0.038 : 0.038;
            Vec3 ringOrigin = plasmaCenter.add(deskLeft.upAxis().scale(vOff));
            double rIn = 0.060 + pPulse * 0.004;
            double rOut = rIn + 0.013;
            for (int s = 0; s < 12; s++) {
                double a0 = pAngle * dir + (s * Math.PI * 2.0) / 12.0;
                double a1 = a0 + (Math.PI * 2.0) / 16.0;
                Vec3 d0 = deskLeft.rightAxis().scale(Math.cos(a0)).add(0.0, Math.sin(a0), 0.0);
                Vec3 d1 = deskLeft.rightAxis().scale(Math.cos(a1)).add(0.0, Math.sin(a1), 0.0);
                emitQuad(poseStack, holoVc,
                        ringOrigin.add(d0.scale(rIn)), ringOrigin.add(d0.scale(rOut)),
                        ringOrigin.add(d1.scale(rOut)), ringOrigin.add(d1.scale(rIn)),
                        fluxCol, 0f, 0f, 1f, 1f);
            }
        }
        if (p.plasmaHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskLeft,
                    pu0 + 0.015, ConsoleHubLayout.Z1_FRONT_Y0 + 0.01,
                    pu1 - 0.015, ConsoleHubLayout.Z1_FRONT_Y1 - 0.01,
                    0.024, 0xFF000000 | coreRgb);
        }
        // Live 4-bar encrypted Comms VU-meter pips + blinking Comms Antenna beacon LED on Zone A outer Comms module
        for (int vu = 0; vu < 4; vu++) {
            double wave = 0.5 + 0.5 * Math.sin(p.timeSec * (p.remoteLinked ? 5.2 : 2.0) + vu * 1.15);
            boolean lit = wave > (vu * 0.22);
            int vuCol = !lit ? 0xFF1E293B : (vu == 3 ? 0xFFF59E0B : (p.remoteLinked ? 0xFF10B981 : 0xFF38BDF8));
            double vy0 = -0.26 + vu * 0.056;
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    -0.398, vy0, -0.366, vy0 + 0.034,
                    0.039, 0.047, vuCol);
        }
        boolean antBlink = ((int) (p.timeSec * (p.hasActiveStrikes ? 7.0 : (p.armed ? 4.0 : 1.8))) % 2) == 0;
        int antCol = antBlink ? (p.armed ? 0xFFEF4444 : (p.remoteLinked ? 0xFF10B981 : 0xFF38BDF8)) : 0xFF1E293B;
        drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                -0.394, -0.002, -0.370, 0.026,
                0.128, 0.142, antCol);

        // Zone A Remote Dock: Sliding Bay Doors, Rising Cradle & Magnetic Alignment Clamps
        double du0 = ConsoleHubLayout.Z1_DOCK_X0;
        double du1 = ConsoleHubLayout.Z1_DOCK_X1;
        double dv0 = ConsoleHubLayout.Z1_FRONT_Y0;
        double dv1 = ConsoleHubLayout.Z1_FRONT_Y1;
        double duMid = (du0 + du1) * 0.5;
        double dvMid = (dv0 + dv1) * 0.5;
        double bay = smootherStep(Mth.clamp(p.dockBayOpen, 0.0, 1.0));
        double ins = smootherStep(Mth.clamp(p.dockInsertProg, 0.0, 1.0));
        // Stage 1 (bay 0.00 -> 0.52): Flush armored blast-gate doors slide smoothly apart ("mở cổng")
        double doorOpen = smootherStep(Mth.clamp(bay / 0.52, 0.0, 1.0));
        // Stage 2 (bay 0.36 -> 1.00): Motorized vertical cartridge elevator rises up cleanly ("đẩy chỗ đặt remote lên")
        double elev = smootherStep(Mth.clamp((bay - 0.36) / 0.64, 0.0, 1.0));
        int dockCrossCol = p.remoteLinked ? 0xFF10B981 : (p.dockHovered ? 0xFF38BDF8 : 0xFF0284C7);
        // Recessed dark carbon-weave shaft floor & armored side guide rails (zero untextured flat blocks!)
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                du0 + 0.022, dv0 + 0.018, du1 - 0.022, dv1 - 0.018,
                0.005, 0.010, TEX_CARBON, 0xFF334155);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                du0 + 0.024, dv0 + 0.022, du0 + 0.036, dv1 - 0.022,
                0.010, 0.017, TEX_ARMOR, 0xFF94A3B8);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                du1 - 0.036, dv0 + 0.022, du1 - 0.024, dv1 - 0.022,
                0.010, 0.017, TEX_ARMOR, 0xFF94A3B8);
        // Subtle recessed pit status strip along center floor
        int pitGlow = p.remoteLinked ? 0xFF065F46 : (p.dockHovered ? 0xFF0369A1 : 0xFF0F172A);
        drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                duMid - 0.088, dvMid - 0.007, duMid + 0.088, dvMid + 0.007,
                0.010, 0.012, pitGlow);

        // Motorized rising vertical cartridge elevator cradle (retracted cleanly beneath closed blast gates when elev == 0!)
        if (elev > 0.015) {
            double eBase = 0.014;
            double frontTop = eBase + elev * 0.062;
            double rearTop = eBase + elev * 0.074;
            double sideTop = eBase + elev * 0.056;
            // Elevating carrier platform inside open bay
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.132, dvMid - 0.086, duMid + 0.132, dvMid + 0.086,
                    eBase, eBase + elev * 0.020, TEX_ARMOR, 0xFFFFFFFF);
            // Front & Rear armored vertical cartridge slot walls
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.118, dvMid - 0.076, duMid + 0.118, dvMid - 0.026,
                    eBase + elev * 0.012, frontTop, TEX_TOWER_PEDESTAL, 0xFFFFFFFF);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.118, dvMid + 0.026, duMid + 0.118, dvMid + 0.082,
                    eBase + elev * 0.012, rearTop, TEX_TOWER_PEDESTAL, 0xFFFFFFFF);
            // Left & Right end-cap shoulders
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.134, dvMid - 0.072, duMid - 0.104, dvMid + 0.076,
                    eBase + elev * 0.012, sideTop, TEX_ARMOR, 0xFFE2E8F0);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid + 0.104, dvMid - 0.072, duMid + 0.134, dvMid + 0.076,
                    eBase + elev * 0.012, sideTop, TEX_ARMOR, 0xFFE2E8F0);
            // Sleek thin micro-LED slot guide rims + 3 copper vertical contact pins (no chunky flat green bars!)
            int rimCol = p.remoteLinked ? 0xFF10B981 : (p.dockHovered ? 0xFF38BDF8 : 0xFF0EA5E9);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.084, dvMid - 0.028, duMid + 0.084, dvMid - 0.023,
                    Math.max(eBase, frontTop - 0.002), frontTop + 0.0025, rimCol);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.084, dvMid + 0.023, duMid + 0.084, dvMid + 0.028,
                    Math.max(eBase, rearTop - 0.002), rearTop + 0.0025, rimCol);
            for (double pxOff : new double[]{-0.048, 0.0, 0.048}) {
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                        duMid + pxOff - 0.011, dvMid + 0.016, duMid + pxOff + 0.011, dvMid + 0.026,
                        eBase + elev * 0.018, eBase + elev * 0.062, TEX_COPPER, 0xFFFFFFFF);
            }

            // Motorized side clamping jaws rising with the elevator & closing smoothly to lock the upright remote
            double jawSpread = (p.remoteLinked && ins < 0.72) ? (1.0 - ins / 0.72) * 0.032 : 0.0;
            double jawGrip = smootherStep(Mth.clamp(p.dockAnim, 0.0, 1.0)) * 0.078 - jawSpread;
            int jawTint = p.remoteLinked ? 0xFFBAE6FD : 0xFFE2E8F0;
            double jL0 = duMid - 0.146 + jawGrip;
            double jL1 = jL0 + 0.032;
            double jR1 = duMid + 0.146 - jawGrip;
            double jR0 = jR1 - 0.032;
            double jBot = eBase + elev * 0.020;
            double jTop = eBase + elev * 0.068;
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jL0, dvMid - 0.034, jL1, dvMid + 0.034,
                    jBot, jTop, TEX_BRUSHED_METAL, jawTint);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jL1 - 0.007, dvMid - 0.024, jL1 + 0.005, dvMid + 0.024,
                    jBot + 0.004, jTop + 0.006, TEX_COPPER, 0xFFFFFFFF);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jR0, dvMid - 0.034, jR1, dvMid + 0.034,
                    jBot, jTop, TEX_BRUSHED_METAL, jawTint);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jR0 - 0.005, dvMid - 0.024, jR0 + 0.007, dvMid + 0.024,
                    jBot + 0.004, jTop + 0.006, TEX_COPPER, 0xFFFFFFFF);

            // Slim optical data pulses traveling strictly along the rear fiber bus (v = 0.042..0.090)
            double plugEngage = p.remoteLinked ? Mth.clamp((ins - 0.50) / 0.50, 0.0, 1.0) : 0.0;
            if (p.remoteLinked && plugEngage > 0.45) {
                for (int dp = 0; dp < 2; dp++) {
                    double phase = (p.timeSec * 2.2 + dp * 0.5) % 1.0;
                    double pyPulse = 0.044 + phase * 0.044;
                    int pCol = p.armed ? 0xFFF59E0B : 0xFF38BDF8;
                    drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                            duMid - 0.011, pyPulse, duMid + 0.011, pyPulse + 0.008,
                            0.031, 0.034, pCol);
                }
            }
        }

        // Stage 1: Flush armored sliding blast-gate doors (retract completely into side rails when open!)
        double doorMaxW = duMid - (du0 + 0.022);
        double doorSlide = doorOpen * doorMaxW;
        double doorW = Math.max(0.0, doorMaxW - doorSlide);
        if (doorW > 0.012) {
            double dLeftEnd = du0 + 0.022 + doorW;
            double dRightStart = du1 - 0.022 - doorW;
            double dFullW = (du1 - 0.022) - (du0 + 0.022);
            double dFullH = (dv1 - 0.020) - (dv0 + 0.020);
            float frac = (float) Mth.clamp(doorW / Math.max(0.01, doorMaxW), 0.05, 1.0);
            float uHalf = 0.5f * (float) Math.min(1.0, dFullW / Math.max(0.01, dFullH));
            float vHalf = 0.5f * (float) Math.min(1.0, dFullH / Math.max(0.01, dFullW));
            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskLeft,
                    du0 + 0.022, dv0 + 0.020, dLeftEnd, dv1 - 0.020,
                    0.032, 0.042, TEX_BULKHEAD, 0xFFE2E8F0,
                    0.5f - uHalf * frac, 0.5f - vHalf, 0.5f, 0.5f + vHalf);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    Math.max(du0 + 0.022, dLeftEnd - 0.008), dv0 + 0.026, dLeftEnd, dv1 - 0.026,
                    0.033, 0.044, dockCrossCol);
            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskLeft,
                    dRightStart, dv0 + 0.020, du1 - 0.022, dv1 - 0.020,
                    0.032, 0.042, TEX_BULKHEAD, 0xFFE2E8F0,
                    0.5f, 0.5f - vHalf, 0.5f + uHalf * frac, 0.5f + vHalf);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    dRightStart, dv0 + 0.026, Math.min(du1 - 0.022, dRightStart + 0.008), dv1 - 0.026,
                    0.033, 0.044, dockCrossCol);
        }

        // Compact front status pip centered cleanly ABOVE z1_dock_trim (zero Z-fighting!)
        int ledCol = p.remoteLinked ? ConsoleHubLayout.SAO_READY : (p.dockHovered ? ConsoleHubLayout.SAO_CYAN : ConsoleHubLayout.SAO_GOLD);
        drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                duMid - 0.055, dv0 + 0.006, duMid + 0.055, dv0 + 0.018, 0.019, 0.023, ledCol);
        if (p.remoteLinked && ins > 0.02 && ins < 0.94) {
            double beamAlpha = Math.sin(ins * Math.PI);
            int beamCol = ((int) (175 * beamAlpha) << 24) | 0x38BDF8;
            Vec3 dBot = deskLeft.panelPoint(duMid, dvMid, 0.03).subtract(refOrigin);
            Vec3 dTop = dBot.add(0.0, 0.34 * (1.0 - ins * 0.5), 0.0);
            Vec3 rx = deskLeft.rightAxis().scale(0.024);
            Vec3 fx = deskLeft.upAxis().scale(0.024);
            emitQuadGradient(poseStack, holoVc, dBot.subtract(rx), dBot.add(rx), dTop.add(rx), dTop.subtract(rx), beamCol, (0x18 << 24) | 0x7DD3FC);
            emitQuadGradient(poseStack, holoVc, dBot.subtract(fx), dBot.add(fx), dTop.add(fx), dTop.subtract(fx), beamCol, (0x18 << 24) | 0x7DD3FC);

            double ringR = Mth.lerp(ins, 0.13, 0.045);
            int ringCol = ((int) (210 * beamAlpha) << 24) | 0x10B981;
            drawHorizontalDeckRing(poseStack, holoVc, dBot.add(0.0, 0.02, 0.0), basis, ringR, ringR + 0.016, ringCol, 12);
        }
        if (p.dockHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskLeft,
                    du0 + 0.01, dv0 + 0.008, du1 - 0.01, dv1 - 0.008,
                    0.043, p.remoteLinked ? 0xFF10B981 : 0xFF38BDF8);
        }

        // =========================================================================
        // ZONE B (CENTER 0 deg): Safety Lever + Hero Launch + Main Jog Wheel + Wide Abort
        // =========================================================================
        double su0 = ConsoleHubLayout.Z2_SAFE_X0;
        double su1 = ConsoleHubLayout.Z2_SAFE_X1;
        double sv0 = ConsoleHubLayout.Z2_MID_Y0;
        double sv1 = ConsoleHubLayout.Z2_MID_Y1;
        double swMidU = (su0 + su1) * 0.5;
        double swMidV = (sv0 + sv1) * 0.5;

        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.052, swMidV - 0.082, swMidU + 0.052, swMidV + 0.082,
                0.020, 0.032, TEX_SAFETY_PLATE, 0xFFFFFFFF);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.030, swMidV - 0.014, swMidU + 0.030, swMidV + 0.014,
                0.030, 0.042, TEX_BRUSHED_METAL, 0xFFFFFFFF);

        double leverAngle = (smootherStep(p.armAnim) - 0.5) * 1.26;
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U - 0.016, ConsoleHubLayout.SAFE_U + 0.016, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034, 0.068, 0.026, leverAngle,
                TEX_BRUSHED_METAL, p.safetyHovered ? 0xFFFFFFFF : 0xFFE2E8F0);
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U - 0.028, ConsoleHubLayout.SAFE_U + 0.028, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034 + 0.054, 0.024, 0.034, leverAngle,
                TEX_COPPER, 0xFFFFFFFF);

        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.034, sv1 - 0.032, swMidU + 0.034, sv1 - 0.016,
                0.026, 0.035, p.armed ? 0xFF22C55E : 0xFF14532D);
        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.034, sv0 + 0.016, swMidU + 0.034, sv0 + 0.032,
                0.026, 0.035, !p.armed ? (p.safetyHovered ? 0xFFF59E0B : 0xFFEF4444) : 0xFF450A0A);
        if (p.safetyHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    su0 + 0.008, sv0 + 0.006, su1 - 0.008, sv1 - 0.006,
                    0.040, p.armed ? 0xFF22C55E : 0xFFF59E0B);
        }

        // Zone B Hero Launch Switch (Enlarged monumental switch on deep center deck)
        double lu0 = ConsoleHubLayout.Z2_LAUNCH_X0;
        double lu1 = ConsoleHubLayout.Z2_LAUNCH_X1;
        double luMid = (lu0 + lu1) * 0.5;
        double pressDrop = p.launchPressAnim * 0.024;
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.092, swMidV - 0.072, luMid + 0.092, swMidV + 0.072,
                0.022, 0.038, TEX_LAUNCH_HOUSING, 0xFFFFFFFF);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.044, swMidV - 0.036, luMid + 0.044, swMidV + 0.036,
                0.034, Math.max(0.036, 0.052 - pressDrop), TEX_BRUSHED_METAL, 0xFFE2E8F0);
        int capTint = p.armed ? (p.launchHovered ? 0xFFFFFFFF : 0xFFFFE4E6) : (p.launchHovered ? 0xFFD1D5DB : 0xFF9CA3AF);
        double skirtBot = Math.max(0.030, 0.048 - pressDrop);
        double skirtTop = Math.max(0.038, 0.068 - pressDrop);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.096, swMidV - 0.074, luMid + 0.096, swMidV + 0.074,
                skirtBot, skirtTop, TEX_LAUNCH_HOUSING, 0xFFFFFFFF);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.078, swMidV - 0.060, luMid + 0.078, swMidV + 0.060,
                skirtTop, skirtTop + 0.020, TEX_LAUNCH_CAP, capTint);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                lu0 + 0.024, sv1 - 0.018, lu1 - 0.024, sv1,
                0.024, 0.044, TEX_COPPER, 0xFFFFFFFF);
        if (p.launchHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    lu0 + 0.008, sv0 + 0.006, lu1 - 0.008, sv1 - 0.006,
                    0.034, p.armed ? 0xFFEF4444 : 0xFFF59E0B);
        }
        if (p.drawGlassCover) {
            drawPhysicalDeckOverlayGlass(poseStack, buffer, refOrigin, basis, p.armAnim, p.launchHovered);
        }

        // Zone B Main Jog/Shuttle Wheel (Enlarged CAD Zone B focal dial)
        double ju0 = ConsoleHubLayout.Z2_JOG_X0;
        double ju1 = ConsoleHubLayout.Z2_JOG_X1;
        double juMid = (ju0 + ju1) * 0.5;
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                juMid - 0.092, swMidV - 0.086, juMid + 0.092, swMidV + 0.086,
                0.022, 0.040, TEX_ARMOR, 0xFFFFFFFF);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                juMid - 0.068, swMidV - 0.066, juMid + 0.068, swMidV + 0.066,
                0.040, p.jogHovered ? 0.066 : 0.060, TEX_JOG_WHEEL, p.jogHovered ? 0xFFFFFFFF : 0xFFE2E8F0);
        double pipAng = p.jogAngle;
        double pipX = juMid + Math.sin(pipAng) * 0.042;
        double pipY = swMidV + Math.cos(pipAng) * 0.040;
        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                pipX - 0.011, pipY - 0.011, pipX + 0.011, pipY + 0.011,
                0.060, 0.070, p.armed ? 0xFFF59E0B : 0xFF38BDF8);
        // 12-segment radial LED encoder arc around Jog/Shuttle Wheel bezel
        double normJog = ((pipAng % (Math.PI * 2.0)) + Math.PI * 2.0) % (Math.PI * 2.0);
        int activeTicks = Math.max(1, Math.min(12, (int) Math.round((normJog / (Math.PI * 2.0)) * 12.0)));
        int jogOnCol = p.armed ? 0xFFF59E0B : (p.jogHovered ? 0xFF7DD3FC : 0xFF38BDF8);
        for (int t = 0; t < 12; t++) {
            double ta = (t * Math.PI * 2.0) / 12.0;
            double tx = juMid + Math.sin(ta) * 0.078;
            double ty = swMidV + Math.cos(ta) * 0.074;
            boolean lit = t < activeTicks || (p.jogHovered && (t % 2 == 0));
            drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                    tx - 0.006, ty - 0.006, tx + 0.006, ty + 0.006,
                    0.040, 0.046, lit ? jogOnCol : 0xFF1E293B);
        }
        if (p.jogHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    ju0 + 0.008, sv0 + 0.006, ju1 - 0.008, sv1 - 0.006,
                    0.032, 0xFF38BDF8);
        }

        // Wide Emergency Abort Bar along front palm edge of Zone B
        double abU0 = ConsoleHubLayout.Z2_ABORT_X0;
        double abU1 = ConsoleHubLayout.Z2_ABORT_X1;
        double ab0 = ConsoleHubLayout.Z2_ABORT_Y0;
        double ab1 = ConsoleHubLayout.Z2_ABORT_Y1;
        double abDip = p.abortPressAnim * 0.014;
        double abTop = Math.max(0.024, (p.abortHovered ? 0.048 : 0.042) - abDip);
        int abortBodyCol = p.abortHovered ? 0xFFFFFFFF : (p.hasActiveStrikes ? 0xFFFEE2E2 : 0xFFE2E8F0);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                abU0 + 0.024, ab0 + 0.008, abU1 - 0.024, ab1 - 0.008,
                0.020, abTop, TEX_ABORT_BAR, abortBodyCol);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                abU0 + 0.008, ab0 + 0.012, abU0 + 0.026, ab1 - 0.012,
                0.022, 0.038, TEX_COPPER, 0xFFFFFFFF);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                abU1 - 0.026, ab0 + 0.012, abU1 - 0.008, ab1 - 0.012,
                0.022, 0.038, TEX_COPPER, 0xFFFFFFFF);
        if (p.abortHovered || p.hasActiveStrikes) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    abU0 + 0.006, ab0 + 0.004, abU1 - 0.006, ab1 - 0.004,
                    0.028, 0xFFEF4444);
        }

        // =========================================================================
        // ZONE C (RIGHT WING -45 deg): Coordinate Keypad + Omega Gravitia Vault
        // =========================================================================
        double ku0 = ConsoleHubLayout.Z3_KEYPAD_X0;
        double ku1 = ConsoleHubLayout.Z3_KEYPAD_X1;
        double kv0 = ConsoleHubLayout.Z3_MAIN_Y0;
        double kv1 = ConsoleHubLayout.Z3_MAIN_Y1;
        double keyDip = p.keypadPressAnim * 0.008;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 4; col++) {
                double kx0 = ku0 + 0.036 + col * 0.074;
                double ky0 = kv0 + 0.056 + row * 0.118;
                double kx1 = kx0 + 0.058;
                double ky1 = ky0 + 0.076;
                boolean isExe = (row == 0 && col == 3);
                boolean isClr = (row == 0 && col == 0);
                boolean scanHot = p.keypadHovered && (((int) (p.timeSec * 8) % 12) == (row * 4 + col));
                int keyLedCol = isExe ? 0xFF10B981 : (isClr ? 0xFFF59E0B : (scanHot ? 0xFFE0F2FE : (p.keypadHovered ? 0xFF7DD3FC : 0xFF38BDF8)));
                int keyCapTint = scanHot ? 0xFF94A3B8 : (isExe ? 0xFF1E3A34 : (isClr ? 0xFF453018 : (p.keypadHovered ? 0xFF475569 : 0xFF334155)));
                double dip = scanHot ? 0.004 : keyDip;
                double capTop = Math.max(0.042, 0.051 - dip);
                // 1. Dark gunmetal recessed key socket collar
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                        kx0, ky0, kx1, ky1,
                        0.035, 0.042, TEX_ARMOR, 0xFF475569);
                // 2. Inset beveled metallic tactile keycap
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                        kx0 + 0.006, ky0 + 0.007, kx1 - 0.006, ky1 - 0.007,
                        0.042, capTop, TEX_BRUSHED_METAL, keyCapTint);
                // 3. Crisp backlit top LED indicator slit
                drawPanelPlate(poseStack, buffer, refOrigin, deskRight,
                        kx0 + 0.013, ky1 - 0.020, kx1 - 0.013, ky1 - 0.011,
                        capTop, capTop + 0.0025, keyLedCol);
            }
        }
        for (double rOff : new double[]{0.10, 0.26}) {
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    ku0 + rOff - 0.028, kv1 - 0.095, ku0 + rOff + 0.028, kv1 - 0.038,
                    0.036, 0.052, TEX_BRUSHED_METAL, 0xFFE2E8F0);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    ku0 + rOff - 0.016, kv1 - 0.082, ku0 + rOff + 0.016, kv1 - 0.050,
                    0.052, 0.062, TEX_ROCKER_MODULE, 0xFFFFFFFF);
        }
        if (p.keypadHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskRight,
                    ku0 + 0.008, kv0 + 0.008, ku1 - 0.008, kv1 - 0.008,
                    0.034, 0xFF38BDF8);
        }

        // Zone C Omega Gravitia Vault + Alarm Status Cluster
        double gu0 = ConsoleHubLayout.Z3_GRAV_X0;
        double gu1 = ConsoleHubLayout.Z3_GRAV_X1;
        double gv0 = ConsoleHubLayout.Z3_MAIN_Y0;
        double gv1 = ConsoleHubLayout.Z3_MAIN_Y1;
        double guMid = (gu0 + gu1) * 0.5;
        double gvMid = (gv0 + gv1) * 0.5;
        double gHatch = smootherStep(Mth.clamp(p.gravHatchAnim, 0.0, 1.0));
        double gDrop = smootherStep(Mth.clamp(p.gravPressAnim, 0.0, 1.0)) * 0.018;
        double pedRise = gHatch * 0.030 - gDrop;

        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                guMid - 0.070, gvMid - 0.070, guMid + 0.070, gvMid + 0.070,
                0.016, Math.max(0.022, 0.028 + pedRise), TEX_GRAVITIA_VAULT, 0xFFFFFFFF);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                guMid - 0.046, gvMid - 0.046, guMid + 0.046, gvMid + 0.046,
                Math.max(0.020, 0.026 + pedRise), Math.max(0.026, 0.038 + pedRise), TEX_BRUSHED_METAL, 0xFFD8B4FE);

        // 3D Miniature Planet Earth Core + 3 Concentric Counter-Rotating Dyson-Sphere Gyroscopic Orbital Rings!
        if (gHatch > 0.06) {
            double gyroScale = smootherStep(Mth.clamp((gHatch - 0.06) / 0.94, 0.0, 1.0));
            double cY = ConsoleHubLayout.DECK_Y + 0.060 + pedRise + 0.090 * gyroScale;
            Vec3 gyroCenter = basis.worldPoint(ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, cY).subtract(refOrigin);
            drawGravitiaPlanetGyro(poseStack, buffer, holoVc, gyroCenter, basis, gyroScale, p.timeSec, p.gravitiaPending, p.gravHovered);
        }

        double gDoorMaxW = guMid - (gu0 + 0.024);
        double gSlide = gHatch * (gDoorMaxW * 0.85);
        double gDoorW = Math.max(0.012, gDoorMaxW - gSlide);
        if (gDoorW > 0.018) {
            double glEnd = gu0 + 0.024 + gDoorW;
            double grStart = gu1 - 0.024 - gDoorW;
            double gFullW = (gu1 - 0.024) - (gu0 + 0.024);
            double gFullH = (gv1 - 0.024) - (gv0 + 0.024);
            // Exact 1:1 square-texel UV split: circular violet seal stays 100% round when closed & splits cleanly when sliding!
            float gFrac = (float) Mth.clamp(gDoorW / Math.max(0.01, gDoorMaxW), 0.05, 1.0);
            float uHalf = 0.5f * (float) Math.min(1.0, gFullW / Math.max(0.01, gFullH));
            float vHalf = 0.5f * (float) Math.min(1.0, gFullH / Math.max(0.01, gFullW));
            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskRight,
                    gu0 + 0.024, gv0 + 0.024, glEnd, gv1 - 0.024,
                    0.044, 0.052, TEX_GRAVITIA_VAULT, 0xFFFFFFFF,
                    0.5f - uHalf * gFrac, 0.5f - vHalf, 0.5f, 0.5f + vHalf);
            drawPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    glEnd - 0.009, gv0 + 0.032, glEnd, gv1 - 0.032,
                    0.045, 0.053, 0xFFA855F7);
            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskRight,
                    grStart, gv0 + 0.024, gu1 - 0.024, gv1 - 0.024,
                    0.044, 0.052, TEX_GRAVITIA_VAULT, 0xFFFFFFFF,
                    0.5f, 0.5f - vHalf, 0.5f + uHalf * gFrac, 0.5f + vHalf);
            drawPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    grStart, gv0 + 0.032, grStart + 0.009, gv1 - 0.032,
                    0.045, 0.053, 0xFFA855F7);
        }

        int pipCol = p.gravitiaPending && ((int) (p.timeSec * 8) % 2 == 0)
                ? 0xFFFFFFFF
                : (p.armed ? 0xFFD946EF : 0xFF7E22CE);
        for (double cu : new double[]{gu0 + 0.028, gu1 - 0.046}) {
            for (double cv : new double[]{gv0 + 0.028, gv1 - 0.046}) {
                drawPanelPlate(poseStack, buffer, refOrigin, deskRight, cu, cv, cu + 0.018, cv + 0.018, 0.024, 0.032, pipCol);
            }
        }
        if (p.gravHovered || p.gravitiaPending) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskRight,
                    gu0 + 0.01, gv0 + 0.01, gu1 - 0.01, gv1 - 0.01,
                    0.054, p.gravitiaPending ? 0xFFF0ABFC : 0xFFC084FC);
        }
        // Live pulsing master-status micro-LEDs along Zone C wide rear Alarm Annunciator Visor
        for (int a = 0; a < 4; a++) {
            double ax0 = -0.32 + a * 0.175;
            boolean blink = ((int) (p.timeSec * (p.armed ? 6.0 : 2.0)) + a) % 2 == 0;
            int alCol = p.armed
                    ? (blink ? 0xFFEF4444 : 0xFFF59E0B)
                    : (p.remoteLinked ? (a == 2 ? 0xFFA855F7 : 0xFF10B981) : 0xFF38BDF8);
            drawPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    ax0, 0.270, ax0 + 0.12, 0.312,
                    0.078, 0.086, alCol);
        }

        // =========================================================================
        // LIVE ELBOW INSTRUMENT PODS (Right Orbital Compass + Left Aux Gauges + Rear Sub-Screen Equalizer)
        // =========================================================================
        drawLiveElbowInstrumentsAndSubScreen(poseStack, buffer, holoVc, refOrigin, basis, p);

        // Expanding 3D Radial Shockwave Ring after Launch / Gravitia Slam
        if (p.shockwaveProg > 0.01 && p.shockwaveProg < 1.0) {
            double swU = p.shockwaveIsGravitia ? ConsoleHubLayout.GRAV_U : ConsoleHubLayout.LAUNCH_U;
            double swV = p.shockwaveIsGravitia ? ConsoleHubLayout.GRAV_V : ConsoleHubLayout.LAUNCH_V;
            Vec3 swCenter = basis.worldPoint(swU, swV, ConsoleHubLayout.DECK_Y + 0.055).subtract(refOrigin);
            double rIn = 0.05 + p.shockwaveProg * 0.42;
            double rOut = rIn + 0.032 * (1.0 - p.shockwaveProg * 0.5);
            int swAlpha = Mth.clamp((int) (230 * (1.0 - p.shockwaveProg)), 0, 255);
            int swCol = (swAlpha << 24) | (p.shockwaveIsGravitia ? 0xE879F9 : 0xFF4D4D);
            drawHorizontalDeckRing(poseStack, holoVc, swCenter, basis, rIn, rOut, swCol, 16);
        }
    }

    /**
     * State for the 6 physical switchboard modules mounted across the upper/rear half of the Physical Deck
     * (`v = -0.01 .. +0.20`): MODE, BREAK, ERASE, FILMS, CINEMA/VOX, and SAT CAM/RIMU.
     */
    public record RearSwitchState(
            boolean live3DMode,
            boolean breakBlocks,
            boolean eraseAll,
            boolean eraseAllowed,
            boolean filmsForAll,
            boolean cutscenesEnabled,
            int hoveredRearIndex,
            double rearPressAnim,
            double rearPressU,
            double rearPressV,
            double timeSec
    ) {
    }

    public static void drawRearSwitchboardHardware(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            RearSwitchState s
    ) {
        PanelPlane deskLeft = ConsoleHubLayout.deskLeftPanel(basis);
        PanelPlane deskCenter = ConsoleHubLayout.deskCenterPanel(basis);
        double[] x0s = {
                ConsoleHubLayout.Z1_MODE_X0, ConsoleHubLayout.Z2_BREAK_X0, ConsoleHubLayout.Z2_ERASE_X0,
                ConsoleHubLayout.Z1_FILMS_X0, ConsoleHubLayout.Z2_CINEMA_X0, ConsoleHubLayout.Z1_SATCAM_X0
        };
        double[] x1s = {
                ConsoleHubLayout.Z1_MODE_X1, ConsoleHubLayout.Z2_BREAK_X1, ConsoleHubLayout.Z2_ERASE_X1,
                ConsoleHubLayout.Z1_FILMS_X1, ConsoleHubLayout.Z2_CINEMA_X1, ConsoleHubLayout.Z1_SATCAM_X1
        };
        int[] hoverCols = {
                0xFF38BDF8, 0xFF10B981, 0xFFEF4444, 0xFF7DD3FC, 0xFFF59E0B, 0xFFA855F7
        };

        for (int idx = 0; idx < 6; idx++) {
            boolean inZoneA = (idx == 0 || idx == 3 || idx == 5);
            PanelPlane plane = inZoneA ? deskLeft : deskCenter;
            double pu0 = x0s[idx];
            double pu1 = x1s[idx];
            double rv0 = inZoneA ? ConsoleHubLayout.Z1_REAR_Y0 : ConsoleHubLayout.Z2_REAR_Y0;
            double rv1 = inZoneA ? ConsoleHubLayout.Z1_REAR_Y1 : ConsoleHubLayout.Z2_REAR_Y1;
            double rvMid = (rv0 + rv1) * 0.5;
            double yBase = 0.015;
            double pMid = (pu0 + pu1) * 0.5;
            double[] wuv = ConsoleHubLayout.rearSwitchWorldUV(idx);
            boolean hov = s.hoveredRearIndex == idx;
            double dip = (s.rearPressAnim > 0.01 && Math.hypot(s.rearPressU - wuv[0], s.rearPressV - wuv[1]) < 0.16)
                    ? (s.rearPressAnim * 0.012) : 0.0;

            // Dedicated recessed rocker module shroud
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                    pu0 + 0.020, rv0 + 0.016, pu1 - 0.020, rv1 - 0.016,
                    yBase + 0.012, yBase + 0.022, TEX_ROCKER_MODULE, 0xFFFFFFFF);

            switch (idx) {
                case 0 -> {
                    // R0: Dual-Split Mode Rocker [2D MAP | 3D LIVE]
                    int modeLed = s.live3DMode ? 0xFF38BDF8 : 0xFF10B981;
                    double tiltL = s.live3DMode ? 0.026 : 0.036;
                    double tiltR = s.live3DMode ? 0.036 : 0.026;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.028, rv0 + 0.026, pMid - 0.008, rv1 - 0.026,
                            yBase + 0.018, yBase + tiltL - dip, TEX_ROCKER_MODULE, s.live3DMode ? 0xFF94A3B8 : 0xFFBAE6FD);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid + 0.008, rv0 + 0.026, pu1 - 0.028, rv1 - 0.026,
                            yBase + 0.018, yBase + tiltR - dip, TEX_ROCKER_MODULE, s.live3DMode ? 0xFF7DD3FC : 0xFF94A3B8);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.034, rv0 + 0.020, pu1 - 0.034, rv0 + 0.032,
                            yBase + 0.020, yBase + 0.030 - dip, modeLed);
                }
                case 1 -> {
                    // R1: Heavy Break-Blocks Breaker Toggle
                    int brkCol = s.breakBlocks ? 0xFF10B981 : 0xFF38BDF8;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.042, rv0 + 0.026, pMid + 0.042, rv1 - 0.026,
                            yBase + 0.018, yBase + 0.028, TEX_SAFETY_PLATE, 0xFFFFFFFF);
                    double batV0 = s.breakBlocks ? rvMid : (rv0 + 0.024);
                    double batV1 = s.breakBlocks ? (rv1 - 0.024) : rvMid;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.026, batV0, pMid + 0.026, batV1,
                            yBase + 0.026, yBase + 0.054 - dip, TEX_BRUSHED_METAL, 0xFFFFFFFF);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.020, batV0 + 0.005, pMid + 0.020, batV1 - 0.005,
                            yBase + 0.053 - dip, yBase + 0.060 - dip, brkCol);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.034, rv0 + 0.020, pu1 - 0.034, rv0 + 0.030,
                            yBase + 0.020, yBase + 0.028, brkCol);
                }
                case 2 -> {
                    // R2: Erase-All Crimson Launch-Style Keycap
                    float pulse = 0.72f + 0.28f * (float) Math.sin(s.timeSec * 6.0);
                    int erTint = !s.eraseAllowed ? 0xFF64748B : (s.eraseAll ? 0xFFFFFFFF : 0xFFCBD5E1);
                    int erLed = !s.eraseAllowed ? 0xFF475569 : (s.eraseAll ? (0xFF000000 | ((int) (255 * pulse) << 16) | 0x3333) : 0xFFF59E0B);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.030, rv0 + 0.024, pu1 - 0.030, rv1 - 0.024,
                            yBase + 0.018, yBase + 0.040 - dip, TEX_LAUNCH_HOUSING, erTint);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.052, rvMid - 0.024, pMid + 0.052, rvMid + 0.024,
                            yBase + 0.038 - dip, yBase + 0.048 - dip, erLed);
                }
                case 3 -> {
                    // R3: Films-for-All Comms Uplink Rocker + Twin Micro-Antennae
                    int filmLed = s.filmsForAll ? 0xFF38BDF8 : 0xFF64748B;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.030, rv0 + 0.026, pu1 - 0.030, rv1 - 0.036,
                            yBase + 0.018, yBase + 0.036 - dip, TEX_ROCKER_MODULE, s.filmsForAll ? 0xFFE0F2FE : 0xFFCBD5E1);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.038, rv1 - 0.032, pu0 + 0.058, rv1 - 0.016,
                            yBase + 0.020, yBase + 0.060, TEX_BRUSHED_METAL, 0xFFFFFFFF);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu1 - 0.058, rv1 - 0.032, pu1 - 0.038, rv1 - 0.016,
                            yBase + 0.020, yBase + 0.060, TEX_BRUSHED_METAL, 0xFFFFFFFF);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.046, rvMid - 0.018, pMid + 0.046, rvMid + 0.014,
                            yBase + 0.035 - dip, yBase + 0.043 - dip, filmLed);
                }
                case 4 -> {
                    // R4: Dedicated Launch Cutscene Illuminated Push-Button
                    int cinLed = s.cutscenesEnabled ? 0xFF10B981 : 0xFFF59E0B;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.026, rv0 + 0.026, pu1 - 0.026, rv1 - 0.026,
                            yBase + 0.018, yBase + 0.038 - dip, TEX_ROCKER_MODULE, 0xFFFFFFFF);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.044, rv0 + 0.036, pu1 - 0.044, rv1 - 0.036,
                            yBase + 0.037 - dip, yBase + 0.045 - dip, cinLed);
                }
                default -> {
                    // R5: Raised Optical SAT CAM Dome + Cyan-Emerald Optics Ring
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.028, rv0 + 0.022, pu1 - 0.028, rv1 - 0.022,
                            yBase + 0.018, yBase + 0.030, TEX_DOCK_CRADLE, 0xFFFFFFFF);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.044, rv0 + 0.034, pu1 - 0.044, rv1 - 0.034,
                            yBase + 0.029, yBase + 0.046 - dip, 0xFF10B981);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.038, rvMid - 0.022, pMid + 0.038, rvMid + 0.022,
                            yBase + 0.045 - dip, yBase + 0.054 - dip, TEX_GLASS, 0xFF7DD3FC);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.032, rv0 + 0.018, pu1 - 0.032, rv0 + 0.028,
                            yBase + 0.028, yBase + 0.035, 0xFF38BDF8);
                }
            }

            if (hov) {
                drawBayHoverRim(poseStack, buffer, refOrigin, plane,
                        pu0 + 0.010, rv0 + 0.008, pu1 - 0.010, rv1 - 0.008,
                        yBase + 0.032, hoverCols[idx]);
            }
        }
    }

    /**
     * Renders the hinged Launch safety glass cover separately after 3D holographic panels so
     * its translucent pane never punches depth holes through the tactical map behind it.
     * Opens backward ~127 deg so it never obscures the lifted hologram screens.
     */
    public static void drawPhysicalDeckOverlayGlass(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            double armAnim,
            boolean launchHovered
    ) {
        // Open wide (~154 deg) with smooth quintic easing so the clear safety lid lies back neatly and never obstructs ERASE
        double hingeAngle = smootherStep(armAnim) * 2.68;
        int frameCol = launchHovered ? 0xFFFDE047 : 0xFFF4B63F;
        int glassCol = launchHovered ? 0x2E7DD3FC : 0x18E2E8F0;
        double wu0 = ConsoleHubLayout.DESK_CENTER_CENTER_U + ConsoleHubLayout.Z2_LAUNCH_X0 + 0.016;
        double wu1 = ConsoleHubLayout.DESK_CENTER_CENTER_U + ConsoleHubLayout.Z2_LAUNCH_X1 - 0.016;
        double wv0 = ConsoleHubLayout.DESK_CENTER_CENTER_V + ConsoleHubLayout.Z2_MID_Y0 + 0.010;
        double wv1 = ConsoleHubLayout.DESK_CENTER_CENTER_V + ConsoleHubLayout.Z2_MID_Y1 - 0.008;
        drawHingedCover(poseStack, buffer, refOrigin, basis,
                wu0, wv0, wu1, wv1,
                wv1, ConsoleHubLayout.DECK_Y + 0.090, 0.007, hingeAngle,
                frameCol, glassCol);
        double cosH = Math.cos(hingeAngle);
        double sinH = Math.sin(hingeAngle);
        double fV1 = wv0 + 0.014;
        double tu0 = ConsoleHubLayout.LAUNCH_U - 0.036;
        double tu1 = ConsoleHubLayout.LAUNCH_U + 0.036;
        double bY = ConsoleHubLayout.DECK_Y + 0.090;
        Vec3 tabTl = hingedPoint(basis, tu0, fV1, wv1, bY, 0.010, cosH, sinH).subtract(refOrigin);
        Vec3 tabBl = hingedPoint(basis, tu0, wv0, wv1, bY, 0.010, cosH, sinH).subtract(refOrigin);
        Vec3 tabBr = hingedPoint(basis, tu1, wv0, wv1, bY, 0.010, cosH, sinH).subtract(refOrigin);
        Vec3 tabTr = hingedPoint(basis, tu1, fV1, wv1, bY, 0.010, cosH, sinH).subtract(refOrigin);
        VertexConsumer tabVc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEX_COPPER));
        emitQuad(poseStack, tabVc, tabTl, tabBl, tabBr, tabTr, frameCol, 0f, 0f, 1f, 1f);
    }

    /**
     * Renders an interactive 3D player forearm & hand reaching out onto the desk hardware along a natural curved arc.
     */
    public static void drawInteractivePlayerArm(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            double targetU,
            double targetV,
            double targetY,
            double progress
    ) {
        if (progress < 0.0 || progress > 1.0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation skinTex = (mc != null && mc.player != null)
                ? mc.player.getSkinTextureLocation()
                : TEX_ARMOR;

        Vec3 elbow = basis.worldPoint(targetU + 0.14, -0.82, ConsoleHubLayout.DECK_Y + 0.34).subtract(refOrigin);
        Vec3 hoverPt = basis.worldPoint(targetU, targetV, targetY + 0.17).subtract(refOrigin);
        Vec3 pressPt = basis.worldPoint(targetU, targetV, targetY).subtract(refOrigin);
        Vec3 startHand = basis.worldPoint(targetU + 0.11, -0.60, ConsoleHubLayout.DECK_Y + 0.22).subtract(refOrigin);

        Vec3 handPos;
        if (progress < 0.36) {
            double k = smoothStep(progress / 0.36);
            double arcLift = Math.sin(k * Math.PI) * 0.045;
            handPos = startHand.lerp(hoverPt, k).add(0.0, arcLift, 0.0);
        } else if (progress < 0.56) {
            double k = smoothStep((progress - 0.36) / 0.20);
            handPos = hoverPt.lerp(pressPt, k);
        } else if (progress < 0.72) {
            handPos = pressPt;
        } else {
            double k = smoothStep((progress - 0.72) / 0.28);
            double arcLift = Math.sin(k * Math.PI) * 0.035;
            handPos = pressPt.lerp(startHand, k).add(0.0, arcLift, 0.0);
        }

        Vec3 axis = handPos.subtract(elbow);
        double len = axis.length();
        if (len < 0.05) {
            return;
        }
        Vec3 dir = axis.scale(1.0 / len);
        Vec3 upGuess = new Vec3(0.0, 1.0, 0.0);
        Vec3 side = dir.cross(upGuess);
        if (side.lengthSqr() < 1.0e-5) {
            side = basis.rightVec();
        } else {
            side = side.normalize();
        }
        Vec3 up = side.cross(dir).normalize();

        double armLen = Math.min(0.42, len);
        Vec3 backStart = handPos.subtract(dir.scale(armLen));
        double hw = 0.044;
        double hh = 0.044;

        Vec3 sTl = backStart.add(up.scale(hh)).subtract(side.scale(hw));
        Vec3 sBl = backStart.subtract(up.scale(hh)).subtract(side.scale(hw));
        Vec3 sBr = backStart.subtract(up.scale(hh)).add(side.scale(hw));
        Vec3 sTr = backStart.add(up.scale(hh)).add(side.scale(hw));

        Vec3 eTl = handPos.add(up.scale(hh)).subtract(side.scale(hw));
        Vec3 eBl = handPos.subtract(up.scale(hh)).subtract(side.scale(hw));
        Vec3 eBr = handPos.subtract(up.scale(hh)).add(side.scale(hw));
        Vec3 eTr = handPos.add(up.scale(hh)).add(side.scale(hw));

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(skinTex));
        // Right-arm sleeve/skin UVs on standard 64x64 player skin texture
        float u0 = 44f / 64f, u1 = 48f / 64f, v0 = 20f / 64f, v1 = 32f / 64f;
        float fu0 = 44f / 64f, fu1 = 48f / 64f, fv0 = 16f / 64f, fv1 = 20f / 64f;
        emitQuad(poseStack, vc, sTl, eTl, eTr, sTr, 0xFFFFFFFF, u0, v0, u1, v1); // top
        emitQuad(poseStack, vc, eBl, sBl, sBr, eBr, 0xFFD8DEE9, u0, v0, u1, v1); // bottom
        emitQuad(poseStack, vc, sTl, sBl, eBl, eTl, 0xFFECEFF4, u0, v0, u1, v1); // left
        emitQuad(poseStack, vc, eTr, eBr, sBr, sTr, 0xFFE5E9F0, u0, v0, u1, v1); // right
        emitQuad(poseStack, vc, eTl, eBl, eBr, eTr, 0xFFFFFFFF, fu0, fv0, fu1, fv1); // fist tip
        emitQuad(poseStack, vc, sTr, sBr, sBl, sTl, 0xFFCBD5E1, fu0, fv0, fu1, fv1); // elbow cap
    }

    /**
     * Renders the player-skin-textured right forearm descending smoothly onto the Launch/Gravitia plunger
     * and pressing it all the way down during Shot 2 (left-side close-up of the button).
     */
    public static void drawLaunchCutscenePressArm(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            double targetU,
            double targetV,
            double shot2Progress
    ) {
        if (shot2Progress < 0.0 || shot2Progress > 1.0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation skinTex = (mc != null && mc.player != null)
                ? mc.player.getSkinTextureLocation()
                : TEX_ARMOR;

        // Anchor elbow on the operator/right-foreground side so it frames cleanly opposite the left-side camera
        Vec3 elbow = basis.worldPoint(targetU + 0.18, targetV - 0.52, ConsoleHubLayout.DECK_Y + 0.44).subtract(refOrigin);
        Vec3 highHover = basis.worldPoint(targetU + 0.02, targetV - 0.03, ConsoleHubLayout.DECK_Y + 0.24).subtract(refOrigin);
        Vec3 lowHover = basis.worldPoint(targetU, targetV, ConsoleHubLayout.DECK_Y + 0.135).subtract(refOrigin);
        Vec3 pressedPt = basis.worldPoint(targetU, targetV, ConsoleHubLayout.DECK_Y + 0.044).subtract(refOrigin);

        Vec3 handPos;
        if (shot2Progress < 0.16) {
            // Seamless match-cut continuation from Shot 1's lowering hand
            double k = smoothStep(shot2Progress / 0.16);
            handPos = highHover.lerp(lowHover, k);
        } else if (shot2Progress < 0.44) {
            // Firm downward press onto the Launch/Gravitia plunger cap (synchronized with ticks 14..18)
            double k = smoothStep((shot2Progress - 0.16) / 0.28);
            handPos = lowHover.lerp(pressedPt, k);
        } else {
            // Hold pressed with slight tactile recoil settle
            double settle = Math.sin(Math.min(1.0, (shot2Progress - 0.44) / 0.35) * Math.PI) * 0.008;
            handPos = pressedPt.add(0.0, settle, 0.0);
        }

        Vec3 axis = handPos.subtract(elbow);
        double len = axis.length();
        if (len < 0.05) {
            return;
        }
        Vec3 dir = axis.scale(1.0 / len);
        Vec3 upGuess = new Vec3(0.0, 1.0, 0.0);
        Vec3 side = dir.cross(upGuess);
        if (side.lengthSqr() < 1.0e-5) {
            side = basis.rightVec();
        } else {
            side = side.normalize();
        }
        Vec3 up = side.cross(dir).normalize();

        double armLen = Math.min(0.56, len);
        Vec3 backStart = handPos.subtract(dir.scale(armLen));
        double hw = 0.052;
        double hh = 0.052;

        Vec3 sTl = backStart.add(up.scale(hh)).subtract(side.scale(hw));
        Vec3 sBl = backStart.subtract(up.scale(hh)).subtract(side.scale(hw));
        Vec3 sBr = backStart.subtract(up.scale(hh)).add(side.scale(hw));
        Vec3 sTr = backStart.add(up.scale(hh)).add(side.scale(hw));

        Vec3 eTl = handPos.add(up.scale(hh)).subtract(side.scale(hw));
        Vec3 eBl = handPos.subtract(up.scale(hh)).subtract(side.scale(hw));
        Vec3 eBr = handPos.subtract(up.scale(hh)).add(side.scale(hw));
        Vec3 eTr = handPos.add(up.scale(hh)).add(side.scale(hw));

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(skinTex));
        float u0 = 44f / 64f, u1 = 48f / 64f, v0 = 20f / 64f, v1 = 32f / 64f;
        float fu0 = 44f / 64f, fu1 = 48f / 64f, fv0 = 16f / 64f, fv1 = 20f / 64f;
        emitQuad(poseStack, vc, sTl, eTl, eTr, sTr, 0xFFFFFFFF, u0, v0, u1, v1);
        emitQuad(poseStack, vc, eBl, sBl, sBr, eBr, 0xFFD8DEE9, u0, v0, u1, v1);
        emitQuad(poseStack, vc, sTl, sBl, eBl, eTl, 0xFFECEFF4, u0, v0, u1, v1);
        emitQuad(poseStack, vc, eTr, eBr, sBr, sTr, 0xFFE5E9F0, u0, v0, u1, v1);
        emitQuad(poseStack, vc, eTl, eBl, eBr, eTr, 0xFFFFFFFF, fu0, fv0, fu1, fv1);
        emitQuad(poseStack, vc, sTr, sBr, sBl, sTl, 0xFFCBD5E1, fu0, fv0, fu1, fv1);
    }

    private static double smoothStep(double t) {
        double c = Mth.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    private static double smootherStep(double t) {
        double c = Mth.clamp(t, 0.0, 1.0);
        return c * c * c * (c * (c * 6.0 - 15.0) + 10.0);
    }

    /**
     * Renders the Gravitia Dyson-Sphere Button Core: a high-res shaded 3D miniature Planet Earth with
     * organic continents, swirling atmospheric clouds, and 3 slim precision counter-rotating Dyson orbital rings.
     */
    private static void drawGravitiaPlanetGyro(
            PoseStack poseStack,
            MultiBufferSource buffer,
            VertexConsumer holoVc,
            Vec3 center,
            ConsoleBasis basis,
            double scale,
            double timeSec,
            boolean gravPending,
            boolean hovered
    ) {
        VertexConsumer solidVc = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        double speedMul = gravPending ? 2.4 : (hovered ? 1.55 : 1.0);

        // 1. High-Res Shaded 3D Planet Earth Core (12x24 smooth sphere, sunlit hemisphere + twilight shadow)
        double rPlanet = 0.042 * scale;
        double planetSpin = timeSec * 0.42 * speedMul;
        int latSteps = 12;
        int lonSteps = 24;
        Vec3 rAx = basis.rightVec();
        Vec3 fAx = basis.forwardVec();
        Vec3 uAx = UP_AXIS;
        double tilt = Math.toRadians(23.5);
        Vec3 pUp = uAx.scale(Math.cos(tilt)).add(rAx.scale(Math.sin(tilt))).normalize();
        Vec3 pRight = fAx.cross(pUp).normalize();
        Vec3 pFwd = pUp.cross(pRight).normalize();
        Vec3 sunDir = rAx.scale(0.55).add(fAx.scale(-0.60)).add(uAx.scale(0.58)).normalize();

        for (int i = 0; i < latSteps; i++) {
            double phi0 = -Math.PI * 0.5 + (i * Math.PI) / latSteps;
            double phi1 = -Math.PI * 0.5 + ((i + 1) * Math.PI) / latSteps;
            double phiMid = 0.5 * (phi0 + phi1);
            double absLat = Math.abs(phiMid) / (Math.PI * 0.5);
            for (int j = 0; j < lonSteps; j++) {
                double lonLocal = (j + 0.5) * (Math.PI * 2.0) / lonSteps;
                double th0 = planetSpin + (j * Math.PI * 2.0) / lonSteps;
                double th1 = planetSpin + ((j + 1) * Math.PI * 2.0) / lonSteps;
                double thMid = 0.5 * (th0 + th1);

                Vec3 v00 = spherePoint(center, pRight, pFwd, pUp, rPlanet, phi0, th0);
                Vec3 v10 = spherePoint(center, pRight, pFwd, pUp, rPlanet, phi1, th0);
                Vec3 v11 = spherePoint(center, pRight, pFwd, pUp, rPlanet, phi1, th1);
                Vec3 v01 = spherePoint(center, pRight, pFwd, pUp, rPlanet, phi0, th1);

                // Smooth unit normal for directional sunlight + twilight hemisphere shading
                double cp = Math.cos(phiMid);
                Vec3 nrm = pRight.scale(cp * Math.cos(thMid))
                        .add(pFwd.scale(cp * Math.sin(thMid)))
                        .add(pUp.scale(Math.sin(phiMid))).normalize();
                double ndl = nrm.dot(sunDir);
                double shade = 0.34 + 0.66 * Mth.clamp(ndl * 0.65 + 0.52, 0.0, 1.0);

                // Organic multi-harmonic continental elevation field
                double landNoise = Math.sin(lonLocal * 2.0 + phiMid * 1.4) * 0.50
                        + Math.cos(lonLocal * 3.0 - phiMid * 2.8 + 0.8) * 0.34
                        + Math.sin(lonLocal * 5.0 + phiMid * 3.2 - 0.5) * 0.16;

                int r, g, b;
                if (absLat > 0.82) {
                    r = 220; g = 238; b = 252; // Polar ice cap
                } else if (landNoise > 0.24) {
                    if (landNoise > 0.54) {
                        r = 128; g = 148; b = 104; // Highland olive-tan interior
                    } else {
                        r = 38; g = 146; b = 102; // Lush coastal green continent
                    }
                } else if (landNoise > 0.08) {
                    r = 46; g = 152; b = 222; // Shallow cerulean shelf
                } else {
                    r = 18; g = 74; b = 158; // Deep planetary sapphire ocean
                }
                // Subtle atmospheric limb blue glow on sunlit edge
                double limb = Math.max(0.0, 1.0 - Math.abs(ndl));
                r = Mth.clamp((int) Math.round(r * shade + 16 * limb * shade), 6, 255);
                g = Mth.clamp((int) Math.round(g * shade + 34 * limb * shade), 12, 255);
                b = Mth.clamp((int) Math.round(b * shade + 58 * limb * shade), 24, 255);
                int patchCol = 0xFF000000 | (r << 16) | (g << 8) | b;
                emitQuad(poseStack, solidVc, v00, v10, v11, v01, patchCol, 0f, 0f, 1f, 1f);
            }
        }

        // 1.5. Separate Translucent Swirling Atmospheric Cloud Deck (slightly above Earth surface)
        double rCloud = rPlanet * 1.038;
        double cloudSpin = timeSec * 0.56 * speedMul + 0.7;
        int cLat = 10;
        int cLon = 20;
        for (int i = 1; i < cLat - 1; i++) {
            double phi0 = -Math.PI * 0.5 + (i * Math.PI) / cLat;
            double phi1 = -Math.PI * 0.5 + ((i + 1) * Math.PI) / cLat;
            double phiMid = 0.5 * (phi0 + phi1);
            for (int j = 0; j < cLon; j++) {
                double lonLocal = (j + 0.5) * (Math.PI * 2.0) / cLon;
                double swirl = Math.sin(lonLocal * 3.0 + phiMid * 4.5) * 0.55
                        + Math.cos(lonLocal * 5.0 - phiMid * 2.5 + 1.3) * 0.45;
                if (swirl < 0.30) {
                    continue;
                }
                double th0 = cloudSpin + (j * Math.PI * 2.0) / cLon;
                double th1 = cloudSpin + ((j + 1) * Math.PI * 2.0) / cLon;
                Vec3 v00 = spherePoint(center, pRight, pFwd, pUp, rCloud, phi0, th0);
                Vec3 v10 = spherePoint(center, pRight, pFwd, pUp, rCloud, phi1, th0);
                Vec3 v11 = spherePoint(center, pRight, pFwd, pUp, rCloud, phi1, th1);
                Vec3 v01 = spherePoint(center, pRight, pFwd, pUp, rCloud, phi0, th1);
                int cAlpha = Mth.clamp((int) Math.round((swirl - 0.30) * 260.0), 40, 175);
                emitQuad(poseStack, holoVc, v00, v10, v11, v01, (cAlpha << 24) | 0xF1F5F9, 0f, 0f, 1f, 1f);
            }
        }

        // Soft glowing atmospheric aura halo around Earth
        int atmoCol = gravPending ? 0xAAF0ABFC : (hovered ? 0x887DD3FC : 0x6638BDF8);
        drawHorizontalDeckRing(poseStack, holoVc, center, basis, rPlanet * 1.07, rPlanet * 1.22, atmoCol, 24);

        // 2. Three Slim Precision-Engineered Concentric Counter-Rotating Dyson Orbital Rings (28 segs each!)
        // Outer Ring: sleek dark titanium dual-truss + luminous white-cyan inner rail + 6 compact orange actuator clamps
        drawGyroRing3D(poseStack, solidVc, holoVc, center, basis,
                0.086 * scale, 0.0068 * scale, 0.0046 * scale,
                Math.toRadians(26.0), timeSec * 0.38 * speedMul, timeSec * 0.65 * speedMul,
                28, 0xFF1E293B, 0xFFE0F2FE, 0xFFEA580C, 6);

        // Middle Ring: precision steel-slate truss + bright sky-cyan rail + 4 compact orange relay nodes (counter-rotating)
        drawGyroRing3D(poseStack, solidVc, holoVc, center, basis,
                0.074 * scale, 0.0058 * scale, 0.0040 * scale,
                Math.toRadians(-48.0), -timeSec * 0.52 * speedMul + 1.1, -timeSec * 1.00 * speedMul,
                28, 0xFF334155, 0xFF7DD3FC, 0xFFF97316, 4);

        // Inner Ring: fine silver-titanium stabilizer ring + violet-white singularity track + 4 micro amber nodes
        drawGyroRing3D(poseStack, solidVc, holoVc, center, basis,
                0.062 * scale, 0.0048 * scale, 0.0034 * scale,
                Math.toRadians(64.0), timeSec * 0.78 * speedMul + 2.3, timeSec * 1.45 * speedMul,
                28, 0xFF64748B, gravPending ? 0xFFF5D0FE : 0xFFE9D5FF, 0xFFF59E0B, 4);
    }

    private static Vec3 spherePoint(Vec3 c, Vec3 rAx, Vec3 fAx, Vec3 uAx, double r, double phi, double theta) {
        double cp = Math.cos(phi);
        double sp = Math.sin(phi);
        return c.add(rAx.scale(cp * Math.cos(theta) * r))
                .add(fAx.scale(cp * Math.sin(theta) * r))
                .add(uAx.scale(sp * r));
    }

    private static void drawGyroRing3D(
            PoseStack poseStack,
            VertexConsumer solidVc,
            VertexConsumer holoVc,
            Vec3 center,
            ConsoleBasis basis,
            double radius,
            double bandWidth,
            double thickness,
            double tiltRad,
            double precessRad,
            double spinRad,
            int segs,
            int trussCol,
            int railCol,
            int podCol,
            int podCount
    ) {
        Vec3 r0 = basis.rightVec().scale(Math.cos(precessRad)).add(basis.forwardVec().scale(Math.sin(precessRad)));
        Vec3 f0 = basis.forwardVec().scale(Math.cos(precessRad)).subtract(basis.rightVec().scale(Math.sin(precessRad)));
        Vec3 up0 = UP_AXIS;

        Vec3 uRing = r0.normalize();
        Vec3 vRing = f0.scale(Math.cos(tiltRad)).add(up0.scale(Math.sin(tiltRad))).normalize();
        Vec3 nRing = uRing.cross(vRing).normalize();

        double rIn = Math.max(0.004, radius - bandWidth * 0.5);
        double rOut = radius + bandWidth * 0.5;
        double halfT = thickness * 0.5;
        int podEvery = Math.max(2, segs / Math.max(1, podCount));

        for (int s = 0; s < segs; s++) {
            double a0 = spinRad + (s * Math.PI * 2.0) / segs;
            double a1 = spinRad + ((s + 1) * Math.PI * 2.0) / segs;
            Vec3 d0 = uRing.scale(Math.cos(a0)).add(vRing.scale(Math.sin(a0)));
            Vec3 d1 = uRing.scale(Math.cos(a1)).add(vRing.scale(Math.sin(a1)));

            boolean isPod = (s % podEvery == 0);
            int topCol = isPod ? 0xFF475569 : ((s % 2 == 0) ? trussCol : 0xFF283548);
            int sideCol = isPod ? podCol : 0xFF0F172A;
            double segIn = isPod ? (rIn - bandWidth * 0.12) : rIn;
            double segOut = isPod ? (rOut + bandWidth * 0.24) : rOut;
            double segHalfT = isPod ? (halfT * 1.38) : halfT;

            Vec3 in0Top = center.add(d0.scale(segIn)).add(nRing.scale(segHalfT));
            Vec3 out0Top = center.add(d0.scale(segOut)).add(nRing.scale(segHalfT));
            Vec3 out1Top = center.add(d1.scale(segOut)).add(nRing.scale(segHalfT));
            Vec3 in1Top = center.add(d1.scale(segIn)).add(nRing.scale(segHalfT));

            Vec3 in0Bot = center.add(d0.scale(segIn)).subtract(nRing.scale(segHalfT));
            Vec3 out0Bot = center.add(d0.scale(segOut)).subtract(nRing.scale(segHalfT));
            Vec3 out1Bot = center.add(d1.scale(segOut)).subtract(nRing.scale(segHalfT));
            Vec3 in1Bot = center.add(d1.scale(segIn)).subtract(nRing.scale(segHalfT));

            // Slim precision machined ring body (orange accent only on outer pod clamp faces!)
            emitQuad(poseStack, solidVc, in0Top, out0Top, out1Top, in1Top, topCol, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, solidVc, out0Bot, in0Bot, in1Bot, out1Bot, topCol, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, solidVc, out0Bot, out0Top, out1Top, out1Bot, sideCol, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, solidVc, in0Top, in0Bot, in1Bot, in1Top, 0xFF1E293B, 0f, 0f, 1f, 1f);

            // Crisp luminous white-cyan inner track on both top and bottom faces
            double rRail0 = rIn + bandWidth * 0.30;
            double rRail1 = rIn + bandWidth * 0.70;
            int trackCol = isPod ? podCol : railCol;
            Vec3 rl0T = center.add(d0.scale(rRail0)).add(nRing.scale(segHalfT + 0.0008));
            Vec3 rr0T = center.add(d0.scale(rRail1)).add(nRing.scale(segHalfT + 0.0008));
            Vec3 rr1T = center.add(d1.scale(rRail1)).add(nRing.scale(segHalfT + 0.0008));
            Vec3 rl1T = center.add(d1.scale(rRail0)).add(nRing.scale(segHalfT + 0.0008));
            emitQuad(poseStack, holoVc, rl0T, rr0T, rr1T, rl1T, trackCol, 0f, 0f, 1f, 1f);

            Vec3 rl0B = center.add(d0.scale(rRail0)).subtract(nRing.scale(segHalfT + 0.0008));
            Vec3 rr0B = center.add(d0.scale(rRail1)).subtract(nRing.scale(segHalfT + 0.0008));
            Vec3 rr1B = center.add(d1.scale(rRail1)).subtract(nRing.scale(segHalfT + 0.0008));
            Vec3 rl1B = center.add(d1.scale(rRail0)).subtract(nRing.scale(segHalfT + 0.0008));
            emitQuad(poseStack, holoVc, rr0B, rl0B, rl1B, rr1B, trackCol, 0f, 0f, 1f, 1f);
        }
    }

    /**
     * Renders live dynamic instrumentation on previously static console pods:
     * - Right Elbow Orbital Compass: 3D rotating golden-amber target-bearing needle tracking (targetX, targetZ)
     * - Left Elbow Aux Gauges: 3 live animated power/capacitor/thermal telemetry bars
     * - Zone B Rear Micro-OLED Sub-Screen: 8 live animated signal equalizer bars
     */
    private static void drawLiveElbowInstrumentsAndSubScreen(
            PoseStack poseStack,
            MultiBufferSource buffer,
            VertexConsumer holoVc,
            Vec3 refOrigin,
            ConsoleBasis basis,
            DeckAnimParams p
    ) {
        VertexConsumer solidVc = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        double podTopY = 15.56 / 16.0 + 0.004;

        // 1. Right Elbow Orbital Compass (bu = +0.64, bv = -0.04, yaw = -22.5 deg, local ly = 0.19)
        // Uses exact ConsoleHubLayout.wingLocalToU/V so needle sits dead-center on elbow_right_gauge_pod!
        double rcU = ConsoleHubLayout.wingLocalToU(0.64, -22.5, 0.0, 0.19);
        double rcV = ConsoleHubLayout.wingLocalToV(-0.04, -22.5, 0.0, 0.19);
        Vec3 compCtr = basis.worldPoint(rcU, rcV, podTopY).subtract(refOrigin);
        // Subtle radar sweep shimmer + real target-azimuth needle with gentle magnetic micro-oscillation
        double needleAng = p.targetAzimuthRad + Math.sin(p.timeSec * 3.2) * 0.022;
        Vec3 dirFwd = basis.rightVec().scale(Math.sin(needleAng)).add(basis.forwardVec().scale(Math.cos(needleAng)));
        Vec3 dirSide = basis.rightVec().scale(Math.cos(needleAng)).subtract(basis.forwardVec().scale(Math.sin(needleAng)));

        Vec3 tip = compCtr.add(dirFwd.scale(0.062)).add(0.0, 0.004, 0.0);
        Vec3 tail = compCtr.subtract(dirFwd.scale(0.020)).add(0.0, 0.003, 0.0);
        Vec3 wL = compCtr.subtract(dirSide.scale(0.009)).add(0.0, 0.004, 0.0);
        Vec3 wR = compCtr.add(dirSide.scale(0.009)).add(0.0, 0.004, 0.0);
        int needleCol = p.armed ? 0xFFEF4444 : 0xFFF4B63F;
        emitQuad(poseStack, solidVc, tip, wL, tail, wR, needleCol, 0f, 0f, 1f, 1f);
        // Glowing target bearing pip at outer dial rim + rotating radar sweep arm
        Vec3 pipC = compCtr.add(dirFwd.scale(0.066)).add(0.0, 0.005, 0.0);
        Vec3 psR = basis.rightVec().scale(0.005);
        Vec3 psF = basis.forwardVec().scale(0.005);
        emitQuad(poseStack, holoVc,
                pipC.subtract(psR).add(psF), pipC.subtract(psR).subtract(psF),
                pipC.add(psR).subtract(psF), pipC.add(psR).add(psF),
                p.armed ? 0xEEEF4444 : 0xEE38BDF8, 0f, 0f, 1f, 1f);
        double sweepAng = p.timeSec * (p.armed ? 2.8 : 1.4);
        Vec3 sw0 = basis.rightVec().scale(Math.sin(sweepAng)).add(basis.forwardVec().scale(Math.cos(sweepAng)));
        Vec3 sw1 = basis.rightVec().scale(Math.sin(sweepAng - 0.35)).add(basis.forwardVec().scale(Math.cos(sweepAng - 0.35)));
        emitQuad(poseStack, holoVc,
                compCtr.add(0.0, 0.002, 0.0), compCtr.add(sw1.scale(0.064)).add(0.0, 0.002, 0.0),
                compCtr.add(sw0.scale(0.064)).add(0.0, 0.002, 0.0), compCtr.add(0.0, 0.002, 0.0),
                p.armed ? 0x44F59E0B : 0x4438BDF8, 0f, 0f, 1f, 1f);

        // 2. Left Elbow Aux Gauges (bu = -0.64, bv = -0.04, yaw = +22.5 deg, local ly = 0.19)
        // Exact wingLocalToU/V + matching horizontalDeskWing local axes so 3 bars sit squarely inside the 3 gauge troughs!
        double lYaw = Math.toRadians(22.5);
        double lcU = ConsoleHubLayout.wingLocalToU(-0.64, 22.5, 0.0, 0.19);
        double lcV = ConsoleHubLayout.wingLocalToV(-0.04, 22.5, 0.0, 0.19);
        Vec3 lRight = basis.rightVec().scale(Math.cos(lYaw)).add(basis.forwardVec().scale(Math.sin(lYaw)));
        Vec3 lFwd = basis.forwardVec().scale(Math.cos(lYaw)).subtract(basis.rightVec().scale(Math.sin(lYaw)));
        Vec3 auxCtr = basis.worldPoint(lcU, lcV, podTopY + 0.002).subtract(refOrigin);
        double[] barVals = {
                Mth.clamp(p.powerNorm, 0.14, 1.0),
                p.remoteLinked ? (0.72 + 0.24 * Math.sin(p.timeSec * 3.1)) : 0.18,
                p.armed ? (0.85 + 0.14 * Math.sin(p.timeSec * 6.5)) : (0.35 + 0.15 * Math.cos(p.timeSec * 1.9))
        };
        int[] barCols = {
                0xFF38BDF8,
                p.remoteLinked ? 0xFF10B981 : 0xFFF59E0B,
                p.armed ? 0xFFEF4444 : 0xFF7DD3FC
        };
        for (int bIdx = 0; bIdx < 3; bIdx++) {
            double bx = -0.043 + bIdx * 0.043;
            double fillLen = 0.122 * barVals[bIdx];
            Vec3 b0 = auxCtr.add(lRight.scale(bx - 0.011)).add(lFwd.scale(-0.062));
            Vec3 b1 = auxCtr.add(lRight.scale(bx + 0.011)).add(lFwd.scale(-0.062));
            Vec3 b2 = auxCtr.add(lRight.scale(bx + 0.011)).add(lFwd.scale(-0.062 + fillLen));
            Vec3 b3 = auxCtr.add(lRight.scale(bx - 0.011)).add(lFwd.scale(-0.062 + fillLen));
            emitQuad(poseStack, solidVc, b3, b0, b1, b2, barCols[bIdx], 0f, 0f, 1f, 1f);
        }

        // 3. Zone B Rear Micro-OLED Auxiliary Sub-Screen Live Equalizer (front face at v = 0.391)
        int eqCount = 8;
        double eqBaseY = 14.84 / 16.0;
        double eqMaxH = 0.044;
        for (int e = 0; e < eqCount; e++) {
            double wave = 0.35 + 0.65 * Math.abs(Math.sin(p.timeSec * (p.hasActiveStrikes ? 7.0 : (p.armed ? 4.4 : 2.2)) + e * 0.85));
            double eh = eqMaxH * Mth.clamp(wave * (0.45 + 0.55 * p.powerNorm), 0.18, 1.0);
            double eu0 = -0.38 + e * 0.102;
            double eu1 = eu0 + 0.066;
            int eqCol = p.hasActiveStrikes ? 0xFFEF4444 : (p.armed ? 0xFFF59E0B : (p.remoteLinked ? 0xFF38BDF8 : 0xFF64748B));
            Vec3 qTl = basis.worldPoint(eu0, 0.391, eqBaseY + eh).subtract(refOrigin);
            Vec3 qBl = basis.worldPoint(eu0, 0.391, eqBaseY).subtract(refOrigin);
            Vec3 qBr = basis.worldPoint(eu1, 0.391, eqBaseY).subtract(refOrigin);
            Vec3 qTr = basis.worldPoint(eu1, 0.391, eqBaseY + eh).subtract(refOrigin);
            emitQuad(poseStack, solidVc, qTl, qBl, qBr, qTr, eqCol, 0f, 0f, 1f, 1f);
        }
    }

    private static void drawHorizontalDeckRing(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 center,
            ConsoleBasis basis,
            double rIn,
            double rOut,
            int argb,
            int segs
    ) {
        for (int s = 0; s < segs; s++) {
            double a0 = (s * Math.PI * 2.0) / segs;
            double a1 = ((s + 1) * Math.PI * 2.0) / segs;
            Vec3 d0 = basis.rightVec().scale(Math.cos(a0)).add(basis.forwardVec().scale(Math.sin(a0)));
            Vec3 d1 = basis.rightVec().scale(Math.cos(a1)).add(basis.forwardVec().scale(Math.sin(a1)));
            emitQuad(poseStack, vc,
                    center.add(d0.scale(rIn)), center.add(d0.scale(rOut)),
                    center.add(d1.scale(rOut)), center.add(d1.scale(rIn)),
                    argb, 0f, 0f, 1f, 1f);
        }
    }

    private static void drawSegmentedDeckRing(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 center,
            ConsoleBasis basis,
            double rIn,
            double rOut,
            int argb,
            int segs,
            double angleOffset
    ) {
        double step = (Math.PI * 2.0) / segs;
        for (int s = 0; s < segs; s++) {
            double a0 = angleOffset + s * step;
            double a1 = a0 + step * 0.62;
            Vec3 d0 = basis.rightVec().scale(Math.cos(a0)).add(basis.forwardVec().scale(Math.sin(a0)));
            Vec3 d1 = basis.rightVec().scale(Math.cos(a1)).add(basis.forwardVec().scale(Math.sin(a1)));
            emitQuad(poseStack, vc,
                    center.add(d0.scale(rIn)), center.add(d0.scale(rOut)),
                    center.add(d1.scale(rOut)), center.add(d1.scale(rIn)),
                    argb, 0f, 0f, 1f, 1f);
        }
    }

    private static void drawAngledLeverBox(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            double u0,
            double u1,
            double hingeV,
            double baseY,
            double length,
            double thickness,
            double angleRad,
            ResourceLocation tex,
            int argb
    ) {
        double halfT = thickness * 0.5;
        double cos = Math.cos(angleRad);
        double sin = Math.sin(angleRad);
        Vec3 bFl = hingedPoint(basis, u0, hingeV - halfT, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);
        Vec3 bFr = hingedPoint(basis, u1, hingeV - halfT, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);
        Vec3 bBr = hingedPoint(basis, u1, hingeV + halfT, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);
        Vec3 bBl = hingedPoint(basis, u0, hingeV + halfT, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);

        Vec3 tFl = hingedPoint(basis, u0, hingeV - halfT, hingeV, baseY, length, cos, sin).subtract(refOrigin);
        Vec3 tFr = hingedPoint(basis, u1, hingeV - halfT, hingeV, baseY, length, cos, sin).subtract(refOrigin);
        Vec3 tBr = hingedPoint(basis, u1, hingeV + halfT, hingeV, baseY, length, cos, sin).subtract(refOrigin);
        Vec3 tBl = hingedPoint(basis, u0, hingeV + halfT, hingeV, baseY, length, cos, sin).subtract(refOrigin);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(tex));
        emitQuad(poseStack, vc, tBl, tFl, tFr, tBr, argb, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, vc, bFl, bFr, tFr, tFl, argb, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, vc, bBr, bBl, tBl, tBr, argb, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, vc, bBl, bFl, tFl, tBl, argb, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, vc, bFr, bBr, tBr, tFr, argb, 0f, 0f, 1f, 1f);
    }

    private static void drawBayHoverRim(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            PanelPlane deck,
            double px0, double py0, double px1, double py1,
            double lift, int argb
    ) {
        double t = 0.015;
        VertexConsumer vc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        int fillCol = (0x2A << 24) | (argb & 0x00FFFFFF);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0 + t, py0 + t, px1 - t, py1 - t, lift, fillCol, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0, py1 - t, px1, py1, lift + 0.002, argb, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0, py0, px1, py0 + t, lift + 0.002, argb, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0, py0 + t, px0 + t, py1 - t, lift + 0.002, argb, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px1 - t, py0 + t, px1, py1 - t, lift + 0.002, argb, 0f, 0f, 1f, 1f);
    }

    /**
     * Renders the Supercomputer's animated 3D Quantum Reactor Core inside the recessed front bay,
     * articulated cooling vent louvers, motorized rear holographic projector extensions,
     * live Rear Spine Telemetry Bar, and soaring orbital uplink plasma beam during PRESS.
     */
    public static void drawSupercomputerCoreAndVents(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            boolean linked,
            boolean armed,
            double dockAnim,
            double coreAngle,
            double ventOpen,
            float uplinkIntensity
    ) {
        VertexConsumer vc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        int coreRgb = uplinkIntensity > 0.05f ? 0xF97316
                : (armed ? 0xEF4444 : (ventOpen > 0.1f ? 0xF59E0B : (linked ? 0x22C55E : 0x38BDF8)));

        // 1. Spinning Quantum Reactor Core centered cleanly inside the armored glass reactor chamber (y = 0.44, v = +0.36)
        Vec3 coreCenter = basis.worldPoint(0.0, 0.36, 0.44).subtract(refOrigin);
        double coreRadius = linked ? 0.128 : 0.095;
        double cosA = Math.cos(coreAngle);
        double sinA = Math.sin(coreAngle);
        Vec3 axU = basis.rightVec().scale(cosA).add(basis.forwardVec().scale(sinA));
        Vec3 axV = new Vec3(0.0, 1.0, 0.0);
        Vec3 axW = basis.forwardVec().scale(cosA).subtract(basis.rightVec().scale(sinA));
        double hs = coreRadius * 0.58;
        int coreCol = (0xE8 << 24) | coreRgb;
        int rimCol = (0xA0 << 24) | coreRgb;
        for (int face = 0; face < 4; face++) {
            double ang = coreAngle + face * (Math.PI * 0.5);
            double angN = ang + Math.PI * 0.5;
            Vec3 p0 = coreCenter.add(basis.rightVec().scale(Math.cos(ang) * hs)).add(basis.forwardVec().scale(Math.sin(ang) * hs));
            Vec3 p1 = coreCenter.add(basis.rightVec().scale(Math.cos(angN) * hs)).add(basis.forwardVec().scale(Math.sin(angN) * hs));
            emitQuad(poseStack, vc,
                    coreCenter.add(axV.scale(hs)), p0, p1, coreCenter.add(axV.scale(hs)),
                    coreCol, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, vc,
                    p0, coreCenter.add(axV.scale(-hs)), coreCenter.add(axV.scale(-hs)), p1,
                    coreCol, 0f, 0f, 1f, 1f);
        }
        double rIn = coreRadius * 1.05;
        double rOut = coreRadius * 1.26;
        for (int s = 0; s < 12; s++) {
            double a0 = -coreAngle * 1.4 + (s * Math.PI * 2.0) / 12.0;
            double a1 = a0 + (Math.PI * 2.0) / 12.0;
            Vec3 d0 = axU.scale(Math.cos(a0)).add(axW.scale(Math.sin(a0)));
            Vec3 d1 = axU.scale(Math.cos(a1)).add(axW.scale(Math.sin(a1)));
            emitQuad(poseStack, vc,
                    coreCenter.add(d0.scale(rIn)), coreCenter.add(d0.scale(rOut)),
                    coreCenter.add(d1.scale(rOut)), coreCenter.add(d1.scale(rIn)),
                    rimCol, 0f, 0f, 1f, 1f);
        }
        // Second tilted counter-rotating magnetic containment ring around Quantum Core
        Vec3 tiltV = axV.scale(0.82).add(axW.scale(0.57)).normalize();
        Vec3 tiltW = basis.rightVec();
        double r2In = coreRadius * 1.32;
        double r2Out = coreRadius * 1.48;
        int ring2Col = (0x80 << 24) | coreRgb;
        for (int s = 0; s < 12; s++) {
            double a0 = coreAngle * 2.1 + (s * Math.PI * 2.0) / 12.0;
            double a1 = a0 + (Math.PI * 2.0) / 16.0;
            Vec3 d0 = tiltW.scale(Math.cos(a0)).add(tiltV.scale(Math.sin(a0)));
            Vec3 d1 = tiltW.scale(Math.cos(a1)).add(tiltV.scale(Math.sin(a1)));
            emitQuad(poseStack, vc,
                    coreCenter.add(d0.scale(r2In)), coreCenter.add(d0.scale(r2Out)),
                    coreCenter.add(d1.scale(r2Out)), coreCenter.add(d1.scale(r2In)),
                    ring2Col, 0f, 0f, 1f, 1f);
        }
        // Vertical axial plasma containment filament + upper/lower magnetic pole rings inside chamber (y = 0.20..0.68)
        Vec3 axisBot = basis.worldPoint(0.0, 0.36, 0.20).subtract(refOrigin);
        Vec3 axisTop = basis.worldPoint(0.0, 0.36, 0.68).subtract(refOrigin);
        Vec3 filR = basis.rightVec().scale(0.018);
        Vec3 filF = basis.forwardVec().scale(0.018);
        int filCol = (0xC8 << 24) | coreRgb;
        emitQuad(poseStack, vc, axisTop.subtract(filR), axisBot.subtract(filR), axisBot.add(filR), axisTop.add(filR), filCol, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, vc, axisTop.subtract(filF), axisBot.subtract(filF), axisBot.add(filF), axisTop.add(filF), filCol, 0f, 0f, 1f, 1f);
        drawSegmentedDeckRing(poseStack, vc, axisBot.add(0.0, 0.02, 0.0), basis, 0.080, 0.102, rimCol, 8, coreAngle * 1.1);
        drawSegmentedDeckRing(poseStack, vc, axisTop.add(0.0, -0.02, 0.0), basis, 0.080, 0.102, rimCol, 8, -coreAngle * 1.1);

        // 2. Articulated Cooling Vent Louvers on left/right rear armored exhaust pods
        if (ventOpen > 0.02) {
            int ventGlow = ((int) (180 * Mth.clamp(ventOpen, 0.0, 1.0)) << 24) | 0xF59E0B;
            double slideOut = ventOpen * 0.10;
            for (int side = -1; side <= 1; side += 2) {
                Vec3 ventInner = basis.worldPoint(side * (0.68 + slideOut), 0.56, 0.46).subtract(refOrigin);
                Vec3 rightOut = basis.rightVec().scale(side * 0.045);
                Vec3 fwdHalf = basis.forwardVec().scale(0.15);
                Vec3 upHalf = new Vec3(0.0, 0.19, 0.0);
                emitQuad(poseStack, vc,
                        ventInner.add(upHalf).subtract(fwdHalf),
                        ventInner.subtract(upHalf).subtract(fwdHalf),
                        ventInner.subtract(upHalf).add(fwdHalf).add(rightOut),
                        ventInner.add(upHalf).add(fwdHalf).add(rightOut),
                        ventGlow, 0f, 0f, 1f, 1f);
            }
        }

        // 3. Soft translucent holographic emitter core beam rising atop twin projector towers (u = +-0.76, v = +0.44)
        double extLift = dockAnim * 0.14;
        if (extLift > 0.01) {
            int armBotCol = (0x58 << 24) | (armed ? 0xF4B63F : (linked ? 0x22C55E : 0x38BDF8));
            int armTopCol = (0x0A << 24) | (armed ? 0xF4B63F : (linked ? 0x22C55E : 0x38BDF8));
            for (int side = -1; side <= 1; side += 2) {
                Vec3 armBot = basis.worldPoint(side * 0.76, 0.44, 1.30).subtract(refOrigin);
                Vec3 armTop = basis.worldPoint(side * 0.76, 0.44, 1.30 + extLift).subtract(refOrigin);
                Vec3 w = basis.rightVec().scale(0.022);
                emitQuadGradient(poseStack, vc, armBot.subtract(w), armBot.add(w), armTop.add(w), armTop.subtract(w),
                        armBotCol, armTopCol);
            }
        }

        // 4. Live Rear Spine Telemetry Bar flush on the armored Rear Mainframe Telemetry Screen (v = 0.684)
        double rearV = 0.684;
        int rearStatusCol = (0xDD << 24) | coreRgb;
        int rearDimCol = (0x55 << 24) | coreRgb;
        // Top status header bar
        emitRearVerticalQuad(poseStack, vc, refOrigin, basis, -0.22, 0.22, rearV, 0.78, 0.81, rearStatusCol);
        // Horizontal power level segments near bottom of rear screen
        double pulse = 0.5 + 0.5 * Math.sin(coreAngle * 2.2);
        int activeBars = armed ? 5 : (linked ? 4 : 2);
        for (int b = 0; b < 5; b++) {
            double bu0 = -0.20 + b * 0.084;
            double bu1 = bu0 + 0.068;
            double barH = 0.045 + 0.035 * Math.abs(Math.sin(coreAngle * 1.6 + b * 0.9)) * (linked ? 1.0 : 0.4);
            int col = (b < activeBars) ? rearStatusCol : rearDimCol;
            emitRearVerticalQuad(poseStack, vc, refOrigin, basis, bu0, bu1, rearV, 0.31, 0.31 + barH, col);
        }
        // Center pulse indicator ring bar
        double pSpan = 0.08 + 0.08 * pulse;
        emitRearVerticalQuad(poseStack, vc, refOrigin, basis, -pSpan, pSpan, rearV, 0.55, 0.57, rearStatusCol);

        // 5. Orbital Uplink Plasma Column rising skyward during PRESS
        if (uplinkIntensity > 0.02f) {
            int beamRgb = armed ? 0xEF4444 : 0x38BDF8;
            int colBot = (Mth.clamp((int) (200 * uplinkIntensity), 0, 255) << 24) | beamRgb;
            int colTop = (0x20 << 24) | beamRgb;
            double bw = 0.10 + 0.08 * uplinkIntensity;
            Vec3 centerPt = basis.worldPoint(0.0, 0.28, 1.05).subtract(refOrigin);
            Vec3 topPt = centerPt.add(0.0, 24.0, 0.0);
            Vec3 rx = basis.rightVec().scale(bw);
            Vec3 fx = basis.forwardVec().scale(bw);
            emitQuadGradient(poseStack, vc, centerPt.subtract(rx), centerPt.add(rx), topPt.add(rx), topPt.subtract(rx), colBot, colTop);
            emitQuadGradient(poseStack, vc, centerPt.subtract(fx), centerPt.add(fx), topPt.add(fx), topPt.subtract(fx), colBot, colTop);
        }
    }

    private static void emitRearVerticalQuad(
            PoseStack poseStack, VertexConsumer vc, Vec3 refOrigin, ConsoleBasis basis,
            double u0, double u1, double v, double y0, double y1, int argb
    ) {
        Vec3 tl = basis.worldPoint(u1, v, y1).subtract(refOrigin);
        Vec3 bl = basis.worldPoint(u1, v, y0).subtract(refOrigin);
        Vec3 br = basis.worldPoint(u0, v, y0).subtract(refOrigin);
        Vec3 tr = basis.worldPoint(u0, v, y1).subtract(refOrigin);
        emitQuad(poseStack, vc, tl, bl, br, tr, argb, 0f, 0f, 1f, 1f);
    }

    private static void drawHingedCover(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            double u0, double v0, double u1, double v1,
            double hingeV, double baseY, double thickness, double angleRad,
            int frameArgb, int glassArgb
    ) {
        double cos = Math.cos(angleRad);
        double sin = Math.sin(angleRad);
        Vec3 gTopTl = hingedPoint(basis, u0, v1, hingeV, baseY, thickness, cos, sin).subtract(refOrigin);
        Vec3 gTopBl = hingedPoint(basis, u0, v0, hingeV, baseY, thickness, cos, sin).subtract(refOrigin);
        Vec3 gTopBr = hingedPoint(basis, u1, v0, hingeV, baseY, thickness, cos, sin).subtract(refOrigin);
        Vec3 gTopTr = hingedPoint(basis, u1, v1, hingeV, baseY, thickness, cos, sin).subtract(refOrigin);

        Vec3 gBotTl = hingedPoint(basis, u0, v1, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);
        Vec3 gBotBl = hingedPoint(basis, u0, v0, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);
        Vec3 gBotBr = hingedPoint(basis, u1, v0, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);
        Vec3 gBotTr = hingedPoint(basis, u1, v1, hingeV, baseY, 0.0, cos, sin).subtract(refOrigin);

        VertexConsumer glassVc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        emitQuad(poseStack, glassVc, gTopTl, gTopBl, gTopBr, gTopTr, glassArgb, 0f, 0f, 1f, 1f);

        VertexConsumer frameVc = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        emitQuad(poseStack, frameVc, gBotBl, gBotBr, gTopBr, gTopBl, frameArgb, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, frameVc, gBotTl, gBotBl, gTopBl, gTopTl, frameArgb, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, frameVc, gBotBr, gBotTr, gTopTr, gTopBr, frameArgb, 0f, 0f, 1f, 1f);
    }

    private static Vec3 hingedPoint(ConsoleBasis basis, double u, double v, double hingeV, double baseY, double dh, double cos, double sin) {
        double dv = v - hingeV;
        double vRot = hingeV + dv * cos + dh * sin;
        double yRot = baseY + dh * cos - dv * sin;
        return basis.worldPoint(u, vRot, yRot);
    }

    public static void drawTranslucentPanelPlate(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            PanelPlane plane,
            double px0, double py0, double px1, double py1,
            double lift0, double lift1,
            ResourceLocation tex,
            int argb
    ) {
        VertexConsumer vc = buffer.getBuffer(holoTranslucent(tex));
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        int colSideV = (a << 24) | ((int) (r * 0.80f) << 16) | ((int) (g * 0.80f) << 8) | (int) (b * 0.80f);
        int colSideH = (a << 24) | ((int) (r * 0.68f) << 16) | ((int) (g * 0.68f) << 8) | (int) (b * 0.68f);

        Vec3 fTl = plane.panelPoint(px0, py1, lift1).subtract(refOrigin);
        Vec3 fBl = plane.panelPoint(px0, py0, lift1).subtract(refOrigin);
        Vec3 fBr = plane.panelPoint(px1, py0, lift1).subtract(refOrigin);
        Vec3 fTr = plane.panelPoint(px1, py1, lift1).subtract(refOrigin);
        emitQuad(poseStack, vc, fTl, fBl, fBr, fTr, argb, 0f, 0f, 1f, 1f);
        if (lift1 - lift0 > 0.0005) {
            Vec3 bTl = plane.panelPoint(px0, py1, lift0).subtract(refOrigin);
            Vec3 bBl = plane.panelPoint(px0, py0, lift0).subtract(refOrigin);
            Vec3 bBr = plane.panelPoint(px1, py0, lift0).subtract(refOrigin);
            Vec3 bTr = plane.panelPoint(px1, py1, lift0).subtract(refOrigin);
            emitQuad(poseStack, vc, bBl, bBr, fBr, fBl, colSideV, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, vc, fTl, fTr, bTr, bTl, colSideV, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, vc, bTl, bBl, fBl, fTl, colSideH, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, vc, fBr, bBr, bTr, fTr, colSideH, 0f, 0f, 1f, 1f);
        }
    }

    public static void drawTexturedPanelPlate(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            PanelPlane plane,
            double px0, double py0, double px1, double py1,
            double lift0, double lift1,
            ResourceLocation tex,
            int argb
    ) {
        drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, plane,
                px0, py0, px1, py1, lift0, lift1, tex, argb, 0f, 0f, 1f, 1f);
    }

    public static void drawTexturedPanelPlateUV(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            PanelPlane plane,
            double px0, double py0, double px1, double py1,
            double lift0, double lift1,
            ResourceLocation tex,
            int argb,
            float u0, float v0, float u1, float v1
    ) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(tex));
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        int colSideV = (a << 24) | ((int) (r * 0.80f) << 16) | ((int) (g * 0.80f) << 8) | (int) (b * 0.80f);
        int colSideH = (a << 24) | ((int) (r * 0.68f) << 16) | ((int) (g * 0.68f) << 8) | (int) (b * 0.68f);

        Vec3 fTl = plane.panelPoint(px0, py1, lift1).subtract(refOrigin);
        Vec3 fBl = plane.panelPoint(px0, py0, lift1).subtract(refOrigin);
        Vec3 fBr = plane.panelPoint(px1, py0, lift1).subtract(refOrigin);
        Vec3 fTr = plane.panelPoint(px1, py1, lift1).subtract(refOrigin);

        emitQuad(poseStack, vc, fTl, fBl, fBr, fTr, argb, u0, v0, u1, v1);

        if (lift1 - lift0 > 0.0005) {
            Vec3 bTl = plane.panelPoint(px0, py1, lift0).subtract(refOrigin);
            Vec3 bBl = plane.panelPoint(px0, py0, lift0).subtract(refOrigin);
            Vec3 bBr = plane.panelPoint(px1, py0, lift0).subtract(refOrigin);
            Vec3 bTr = plane.panelPoint(px1, py1, lift0).subtract(refOrigin);

            emitQuad(poseStack, vc, bBl, bBr, fBr, fBl, colSideV, u0, v0, u1, v1);
            emitQuad(poseStack, vc, fTl, fTr, bTr, bTl, colSideV, u0, v0, u1, v1);
            emitQuad(poseStack, vc, bTl, bBl, fBl, fTl, colSideH, u0, v0, u1, v1);
            emitQuad(poseStack, vc, fBr, bBr, bTr, fTr, colSideH, u0, v0, u1, v1);
            emitQuad(poseStack, vc, bTr, bBr, bBl, bTl, colSideH, u0, v0, u1, v1);
        }
    }

    public static void drawPanelPlate(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            PanelPlane plane,
            double px0, double py0, double px1, double py1,
            double lift0, double lift1,
            int argb
    ) {
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane, px0, py0, px1, py1, lift0, lift1, WHITE_TEX, argb);
    }

    public static void drawPanelQuad(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 refOrigin,
            PanelPlane plane,
            double px0, double py0, double px1, double py1,
            double lift,
            int argb,
            float uMin, float vTop, float uMax, float vBot
    ) {
        Vec3 tl = plane.panelPoint(px0, py1, lift).subtract(refOrigin);
        Vec3 bl = plane.panelPoint(px0, py0, lift).subtract(refOrigin);
        Vec3 br = plane.panelPoint(px1, py0, lift).subtract(refOrigin);
        Vec3 tr = plane.panelPoint(px1, py1, lift).subtract(refOrigin);
        emitQuad(poseStack, vc, tl, bl, br, tr, argb, uMin, vTop, uMax, vBot);
    }

    public static void emitQuad(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 tl, Vec3 bl, Vec3 br, Vec3 tr,
            int argb,
            float uMin, float vTop, float uMax, float vBot
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f norm = pose.normal();
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        vc.vertex(mat, (float) tl.x, (float) tl.y, (float) tl.z).color(r, g, b, a).uv(uMin, vTop).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
        vc.vertex(mat, (float) bl.x, (float) bl.y, (float) bl.z).color(r, g, b, a).uv(uMin, vBot).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
        vc.vertex(mat, (float) br.x, (float) br.y, (float) br.z).color(r, g, b, a).uv(uMax, vBot).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
        vc.vertex(mat, (float) tr.x, (float) tr.y, (float) tr.z).color(r, g, b, a).uv(uMax, vTop).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
    }

    private static void emitQuadGradient(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 bl, Vec3 br, Vec3 tr, Vec3 tl,
            int colBot, int colTop
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f norm = pose.normal();
        int ab = (colBot >>> 24) & 0xFF, rb = (colBot >>> 16) & 0xFF, gb = (colBot >>> 8) & 0xFF, bb = colBot & 0xFF;
        int at = (colTop >>> 24) & 0xFF, rt = (colTop >>> 16) & 0xFF, gt = (colTop >>> 8) & 0xFF, bt = colTop & 0xFF;
        vc.vertex(mat, (float) tl.x, (float) tl.y, (float) tl.z).color(rt, gt, bt, at).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
        vc.vertex(mat, (float) bl.x, (float) bl.y, (float) bl.z).color(rb, gb, bb, ab).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
        vc.vertex(mat, (float) br.x, (float) br.y, (float) br.z).color(rb, gb, bb, ab).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
        vc.vertex(mat, (float) tr.x, (float) tr.y, (float) tr.z).color(rt, gt, bt, at).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0f, 1f, 0f).endVertex();
    }
}

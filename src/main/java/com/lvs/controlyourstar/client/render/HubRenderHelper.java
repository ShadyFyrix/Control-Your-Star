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
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/misc/white.png");
    public static final ResourceLocation TEX_PLASMA =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_plasma.png");
    public static final ResourceLocation TEX_GLASS =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_glass.png");
    public static final ResourceLocation TEX_ARMOR =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_armor.png");
    public static final ResourceLocation TEX_CARBON =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_carbon.png");
    public static final ResourceLocation TEX_COPPER =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_copper.png");
    public static final ResourceLocation TEX_HAZARD =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_hazard.png");
    public static final ResourceLocation TEX_DOCK_CRADLE =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_dock_cradle.png");
    public static final ResourceLocation TEX_SAFETY_PLATE =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_safety_plate.png");
    public static final ResourceLocation TEX_LAUNCH_HOUSING =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_launch_housing.png");
    public static final ResourceLocation TEX_LAUNCH_CAP =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_launch_cap.png");
    public static final ResourceLocation TEX_ABORT_BAR =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_abort_bar.png");
    public static final ResourceLocation TEX_GRAVITIA_VAULT =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_gravitia_vault.png");
    public static final ResourceLocation TEX_ROCKER_MODULE =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_rocker_module.png");
    public static final ResourceLocation TEX_BULKHEAD =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_bulkhead.png");
    public static final ResourceLocation TEX_BRUSHED_METAL =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_brushed_metal.png");
    public static final ResourceLocation TEX_DESK_MATTE =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_desk_matte.png");
    public static final ResourceLocation TEX_JOG_WHEEL =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_jog_wheel.png");
    public static final ResourceLocation TEX_TOWER_PEDESTAL =
            ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "textures/block/orbital_console_tower_pedestal.png");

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
            int activeSkillRgb,
            int omegaStage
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
                boolean shockwaveIsGravitia, double timeSec, boolean drawGlassCover,
                double targetAzimuthRad, double powerNorm, int activeSkillRgb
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
                    targetAzimuthRad, powerNorm, activeSkillRgb, 0);
        }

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
                    0.0, 0.5, 0x38BDF8, 0);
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
        // ZONE A (LEFT WING +45 deg): v2 Gyroscopic Quantum Plasma Core + Motorized Remote Dock
        // =========================================================================
        double pu0 = ConsoleHubLayout.Z1_PLASMA_X0;
        double pu1 = ConsoleHubLayout.Z1_PLASMA_X1;
        double puMid = (pu0 + pu1) * 0.5;
        double pFrontMid = (ConsoleHubLayout.Z1_FRONT_Y0 + ConsoleHubLayout.Z1_FRONT_Y1) * 0.5;
        boolean omegaNeedPlasma = p.omegaStage == 1;
        int skillRgb = (p.activeSkillRgb & 0x00FFFFFF) != 0 ? (p.activeSkillRgb & 0x00FFFFFF) : 0x38BDF8;
        int coreRgb = omegaNeedPlasma
                ? ((((int) (p.timeSec * 6.0)) % 2 == 0) ? 0xD946EF : 0xF59E0B)
                : (p.armed ? 0xF472B6 : (p.remoteLinked ? skillRgb : 0x38BDF8));
        drawQuantumPlasmaCoreV2(poseStack, buffer, holoVc, refOrigin, basis, deskLeft,
                puMid, pFrontMid, coreRgb, p.remoteLinked, p.armed, p.plasmaHovered, omegaNeedPlasma, p.timeSec);
        if (p.plasmaHovered || omegaNeedPlasma) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskLeft,
                    pu0 + 0.015, ConsoleHubLayout.Z1_FRONT_Y0 + 0.01,
                    pu1 - 0.015, ConsoleHubLayout.Z1_FRONT_Y1 - 0.01,
                    0.026, (omegaNeedPlasma ? 0xFFE879F9 : (0xFF000000 | coreRgb)));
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

        // Zone A Remote Dock: Precision Aerospace Recessed Bay, Interlocking Blast Gates & Dual-Stage Clamps
        double du0 = ConsoleHubLayout.Z1_DOCK_X0;
        double du1 = ConsoleHubLayout.Z1_DOCK_X1;
        double dv0 = ConsoleHubLayout.Z1_FRONT_Y0;
        double dv1 = ConsoleHubLayout.Z1_FRONT_Y1;
        double duMid = (du0 + du1) * 0.5;
        double dvMid = (dv0 + dv1) * 0.5;
        double bay = smootherStep(Mth.clamp(p.dockBayOpen, 0.0, 1.0));
        double ins = smootherStep(Mth.clamp(p.dockInsertProg, 0.0, 1.0));
        // Stage 1 (bay 0.00 -> 0.50): Interlocking armored blast-gate shutters retract completely into side pockets
        double doorOpen = smootherStep(Mth.clamp(bay / 0.50, 0.0, 1.0));
        // Stage 2 (bay 0.34 -> 1.00): Precision machined vertical cartridge cradle rises cleanly from recessed shaft
        double elev = smootherStep(Mth.clamp((bay - 0.34) / 0.66, 0.0, 1.0));
        int dockAccent = p.remoteLinked ? 0xFF2EE6A0 : (p.dockHovered ? 0xFF38D6FF : 0xFF0E7FA8);

        // Recessed dark carbon-weave shaft floor & sleek dark-titanium side linear guide tracks
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                du0 + 0.020, dv0 + 0.016, du1 - 0.020, dv1 - 0.016,
                0.004, 0.009, TEX_CARBON, 0xFF64748B);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                du0 + 0.020, dv0 + 0.018, du0 + 0.032, dv1 - 0.018,
                0.009, 0.018, TEX_BRUSHED_METAL, 0xFF94A3B8);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                du1 - 0.032, dv0 + 0.018, du1 - 0.020, dv1 - 0.018,
                0.009, 0.018, TEX_BRUSHED_METAL, 0xFF94A3B8);
        // Subtle recessed floor centerline optical track
        int pitGlow = p.remoteLinked ? 0xFF0F7A53 : (p.dockHovered ? 0xFF0E7FA8 : 0xFF1B212B);
        drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                duMid - 0.095, dvMid - 0.004, duMid + 0.095, dvMid + 0.004,
                0.009, 0.011, pitGlow);

        // Motorized rising vertical cartridge cradle (fully retracted under closed shutters when elev == 0)
        if (elev > 0.015) {
            double eBase = 0.012;
            double platTop = eBase + elev * 0.018;
            double frontWallTop = eBase + elev * 0.052;
            double rearWallTop = eBase + elev * 0.068;
            double cheekTop = eBase + elev * 0.048;

            // Dark anodized titanium carrier baseplate + brushed steel underside trim
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.130, dvMid - 0.082, duMid + 0.130, dvMid + 0.082,
                    eBase, platTop, TEX_DESK_MATTE, 0xFFCBD5E1);
            // Low-profile front & taller back machined cartridge slot cheeks (clean brushed titanium, no wall seams!)
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.114, dvMid - 0.070, duMid + 0.114, dvMid - 0.030,
                    platTop, frontWallTop, TEX_BRUSHED_METAL, 0xFF94A3B8);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.114, dvMid + 0.030, duMid + 0.114, dvMid + 0.076,
                    platTop, rearWallTop, TEX_BRUSHED_METAL, 0xFF94A3B8);
            // Tapered brushed-titanium end shoulders holding linear rail bushings
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.132, dvMid - 0.064, duMid - 0.106, dvMid + 0.068,
                    platTop, cheekTop, TEX_BRUSHED_METAL, 0xFF94A3B8);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid + 0.106, dvMid - 0.064, duMid + 0.132, dvMid + 0.068,
                    platTop, cheekTop, TEX_BRUSHED_METAL, 0xFF94A3B8);
            // Razor-slim recessed micro-LED optical alignment strips along inner slot lip (3mm slim!)
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.092, dvMid - 0.033, duMid + 0.092, dvMid - 0.029,
                    Math.max(eBase, frontWallTop - 0.001), frontWallTop + 0.002, dockAccent);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    duMid - 0.092, dvMid + 0.029, duMid + 0.092, dvMid + 0.033,
                    Math.max(eBase, rearWallTop - 0.001), rearWallTop + 0.002, dockAccent);
            // 5 precision warm-copper pogo data/power contact pins along rear cartridge bus
            for (double pxOff : new double[]{-0.064, -0.032, 0.0, 0.032, 0.064}) {
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                        duMid + pxOff - 0.006, dvMid + 0.020, duMid + pxOff + 0.006, dvMid + 0.029,
                        platTop + elev * 0.004, eBase + elev * 0.056, TEX_COPPER, 0xFFFFFFFF);
            }

            // Dual-stage articulated side clamping jaws (dark titanium arms + precision copper grip pads)
            double jawSpread = (p.remoteLinked && ins < 0.72) ? (1.0 - ins / 0.72) * 0.030 : 0.0;
            double jawGrip = smootherStep(Mth.clamp(p.dockAnim, 0.0, 1.0)) * 0.076 - jawSpread;
            int jawTint = p.remoteLinked ? 0xFFCBD5E1 : 0xFF94A3B8;
            double jL0 = duMid - 0.144 + jawGrip;
            double jL1 = jL0 + 0.028;
            double jR1 = duMid + 0.144 - jawGrip;
            double jR0 = jR1 - 0.028;
            double jBot = platTop;
            double jTop = eBase + elev * 0.062;
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jL0, dvMid - 0.030, jL1, dvMid + 0.030,
                    jBot, jTop, TEX_BRUSHED_METAL, jawTint);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jL1 - 0.006, dvMid - 0.022, jL1 + 0.004, dvMid + 0.022,
                    jBot + 0.004, jTop + 0.004, TEX_COPPER, 0xFFFFFFFF);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jL0 + 0.004, dvMid - 0.014, jL0 + 0.009, dvMid + 0.014,
                    jTop, jTop + 0.002, dockAccent);

            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jR0, dvMid - 0.030, jR1, dvMid + 0.030,
                    jBot, jTop, TEX_BRUSHED_METAL, jawTint);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jR0 - 0.004, dvMid - 0.022, jR0 + 0.006, dvMid + 0.022,
                    jBot + 0.004, jTop + 0.004, TEX_COPPER, 0xFFFFFFFF);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    jR1 - 0.009, dvMid - 0.014, jR1 - 0.004, dvMid + 0.014,
                    jTop, jTop + 0.002, dockAccent);

            // Slim optical telemetry packets travelling along rear fiber channel when remote engaged
            double plugEngage = p.remoteLinked ? Mth.clamp((ins - 0.50) / 0.50, 0.0, 1.0) : 0.0;
            if (p.remoteLinked && plugEngage > 0.45) {
                for (int dp = 0; dp < 2; dp++) {
                    double phase = (p.timeSec * 2.2 + dp * 0.5) % 1.0;
                    double pyPulse = 0.044 + phase * 0.044;
                    int pCol = p.armed ? 0xFFFFB02E : 0xFF38D6FF;
                    drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                            duMid - 0.010, pyPulse, duMid + 0.010, pyPulse + 0.006,
                            0.028, 0.031, pCol);
                }
            }
        }

        // Stage 1: Interlocking beveled blast-gate shutters (retract 100% flush into side pockets when open!)
        double doorMaxW = duMid - (du0 + 0.020);
        double doorSlide = doorOpen * doorMaxW;
        double doorW = Math.max(0.0, doorMaxW - doorSlide);
        if (doorW > 0.010) {
            double dLeftEnd = du0 + 0.020 + doorW;
            double dRightStart = du1 - 0.020 - doorW;
            double dFullW = (du1 - 0.020) - (du0 + 0.020);
            double dFullH = (dv1 - 0.018) - (dv0 + 0.018);
            float frac = (float) Mth.clamp(doorW / Math.max(0.01, doorMaxW), 0.05, 1.0);
            float uHalf = 0.5f * (float) Math.min(1.0, dFullW / Math.max(0.01, dFullH));
            float vHalf = 0.5f * (float) Math.min(1.0, dFullH / Math.max(0.01, dFullW));
            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskLeft,
                    du0 + 0.020, dv0 + 0.018, dLeftEnd, dv1 - 0.018,
                    0.028, 0.036, TEX_DOCK_CRADLE, 0xFFE2E8F0,
                    0.5f - uHalf * frac, 0.5f - vHalf, 0.5f, 0.5f + vHalf);
            // Machined interlock bevel lip + hairline neon seam along meeting edge
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    Math.max(du0 + 0.020, dLeftEnd - 0.010), dv0 + 0.020, dLeftEnd, dv1 - 0.020,
                    0.036, 0.039, TEX_BRUSHED_METAL, 0xFF94A3B8);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    Math.max(du0 + 0.020, dLeftEnd - 0.004), dv0 + 0.032, dLeftEnd, dv1 - 0.032,
                    0.039, 0.041, dockAccent);

            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskLeft,
                    dRightStart, dv0 + 0.018, du1 - 0.020, dv1 - 0.018,
                    0.028, 0.036, TEX_DOCK_CRADLE, 0xFFE2E8F0,
                    0.5f, 0.5f - vHalf, 0.5f + uHalf * frac, 0.5f + vHalf);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    dRightStart, dv0 + 0.020, Math.min(du1 - 0.020, dRightStart + 0.010), dv1 - 0.020,
                    0.036, 0.039, TEX_BRUSHED_METAL, 0xFF94A3B8);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    dRightStart, dv0 + 0.032, Math.min(du1 - 0.020, dRightStart + 0.004), dv1 - 0.032,
                    0.039, 0.041, dockAccent);
        }

        // Flush front dock status micro-bar centered neatly on front lip
        int ledCol = p.remoteLinked ? 0xFF2EE6A0 : (p.dockHovered ? 0xFF38D6FF : 0xFFFFB02E);
        drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                duMid - 0.052, dv0 + 0.006, duMid + 0.052, dv0 + 0.014, 0.018, 0.021, ledCol);
        if (p.remoteLinked && ins > 0.02 && ins < 0.94) {
            double beamAlpha = Math.sin(ins * Math.PI);
            int beamCol = ((int) (175 * beamAlpha) << 24) | 0x38D6FF;
            Vec3 dBot = deskLeft.panelPoint(duMid, dvMid, 0.03).subtract(refOrigin);
            Vec3 dTop = dBot.add(0.0, 0.34 * (1.0 - ins * 0.5), 0.0);
            Vec3 rx = deskLeft.rightAxis().scale(0.024);
            Vec3 fx = deskLeft.upAxis().scale(0.024);
            emitQuadGradient(poseStack, holoVc, dBot.subtract(rx), dBot.add(rx), dTop.add(rx), dTop.subtract(rx), beamCol, (0x18 << 24) | 0x7DD3FC);
            emitQuadGradient(poseStack, holoVc, dBot.subtract(fx), dBot.add(fx), dTop.add(fx), dTop.subtract(fx), beamCol, (0x18 << 24) | 0x7DD3FC);

            double ringR = Mth.lerp(ins, 0.13, 0.045);
            int ringCol = ((int) (210 * beamAlpha) << 24) | 0x2EE6A0;
            drawHorizontalDeckRing(poseStack, holoVc, dBot.add(0.0, 0.02, 0.0), basis, ringR, ringR + 0.016, ringCol, 12);
        }
        if (p.dockHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskLeft,
                    du0 + 0.01, dv0 + 0.008, du1 - 0.01, dv1 - 0.008,
                    0.042, p.remoteLinked ? 0xFF2EE6A0 : 0xFF38D6FF);
        }

        // =========================================================================
        // ZONE B (CENTER 0 deg): Guarded T-Handle Safety Lever + 3-Tier Hero Launch + Shuttle Jog + Armored Abort
        // =========================================================================
        double su0 = ConsoleHubLayout.Z2_SAFE_X0;
        double su1 = ConsoleHubLayout.Z2_SAFE_X1;
        double sv0 = ConsoleHubLayout.Z2_MID_Y0;
        double sv1 = ConsoleHubLayout.Z2_MID_Y1;
        double swMidU = (su0 + su1) * 0.5;
        double swMidV = (sv0 + sv1) * 0.5;

        // CNC-machined gated safety baseplate + twin fighter-jet protective side guard cheeks
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.068, swMidV - 0.088, swMidU + 0.068, swMidV + 0.088,
                0.020, 0.030, TEX_SAFETY_PLATE, 0xFFFFFFFF);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.068, swMidV - 0.084, swMidU - 0.052, swMidV + 0.084,
                0.030, 0.048, TEX_BRUSHED_METAL, 0xFFCBD5E1);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU + 0.052, swMidV - 0.084, swMidU + 0.068, swMidV + 0.084,
                0.030, 0.048, TEX_BRUSHED_METAL, 0xFFCBD5E1);
        // Central pivot trunnion block (clean brushed gunmetal, no wall seams)
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.032, swMidV - 0.016, swMidU + 0.032, swMidV + 0.016,
                0.030, 0.044, TEX_BRUSHED_METAL, 0xFF64748B);

        // Twin-rod articulated titanium lever arm + wide machined T-handle bar with copper end caps
        double leverAngle = (smootherStep(p.armAnim) - 0.5) * 1.24;
        int shaftCol = p.safetyHovered ? 0xFFFFFFFF : 0xFFCBD5E1;
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U - 0.024, ConsoleHubLayout.SAFE_U - 0.008, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034, 0.066, 0.014, leverAngle,
                TEX_BRUSHED_METAL, shaftCol);
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U + 0.008, ConsoleHubLayout.SAFE_U + 0.024, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034, 0.066, 0.014, leverAngle,
                TEX_BRUSHED_METAL, shaftCol);
        // Machined dark-titanium T-handle crossbar + copper grip ends
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U - 0.042, ConsoleHubLayout.SAFE_U + 0.042, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034 + 0.056, 0.022, 0.028, leverAngle,
                TEX_ROCKER_MODULE, p.armed ? 0xFFE2E8F0 : 0xFFCBD5E1);
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U - 0.050, ConsoleHubLayout.SAFE_U - 0.040, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034 + 0.054, 0.026, 0.030, leverAngle,
                TEX_COPPER, 0xFFFFFFFF);
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U + 0.040, ConsoleHubLayout.SAFE_U + 0.050, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034 + 0.054, 0.026, 0.030, leverAngle,
                TEX_COPPER, 0xFFFFFFFF);
        // Slim glowing status pip embedded into T-handle top
        drawAngledLeverBox(poseStack, buffer, refOrigin, basis,
                ConsoleHubLayout.SAFE_U - 0.024, ConsoleHubLayout.SAFE_U + 0.024, ConsoleHubLayout.SAFE_V,
                ConsoleHubLayout.DECK_Y + 0.034 + 0.074, 0.006, 0.010, leverAngle,
                WHITE_TEX, p.armed ? 0xFF2EE6A0 : 0xFFFFB02E);

        // Flush ARMED (top emerald) / SAFE (bottom crimson-amber) indicator slits
        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.034, sv1 - 0.026, swMidU + 0.034, sv1 - 0.017,
                0.028, 0.033, p.armed ? 0xFF2EE6A0 : 0xFF134E3A);
        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                swMidU - 0.034, sv0 + 0.017, swMidU + 0.034, sv0 + 0.026,
                0.028, 0.033, !p.armed ? (p.safetyHovered ? 0xFFFFB02E : 0xFFFF4D5A) : 0xFF45141A);
        if (p.safetyHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    su0 + 0.008, sv0 + 0.006, su1 - 0.008, sv1 - 0.006,
                    0.048, p.armed ? 0xFF2EE6A0 : 0xFFFFB02E);
        }

        // Zone B Hero Launch Switch (Heavy stepped armored bezel + 3-tier machined military crimson plunger)
        double lu0 = ConsoleHubLayout.Z2_LAUNCH_X0;
        double lu1 = ConsoleHubLayout.Z2_LAUNCH_X1;
        double luMid = (lu0 + lu1) * 0.5;
        double pressDrop = p.launchPressAnim * 0.022;
        // Heavy stepped outer housing collar + 4 corner titanium hold-down bolts
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.112, swMidV - 0.088, luMid + 0.112, swMidV + 0.088,
                0.022, 0.036, TEX_LAUNCH_HOUSING, 0xFFFFFFFF);
        for (double bx : new double[]{luMid - 0.096, luMid + 0.096}) {
            for (double by : new double[]{swMidV - 0.072, swMidV + 0.072}) {
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                        bx - 0.009, by - 0.009, bx + 0.009, by + 0.009,
                        0.036, 0.043, TEX_BRUSHED_METAL, 0xFFE2E8F0);
            }
        }
        // Recessed dark switch neck shaft
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.056, swMidV - 0.046, luMid + 0.056, swMidV + 0.046,
                0.034, Math.max(0.036, 0.050 - pressDrop), TEX_BRUSHED_METAL, 0xFF94A3B8);
        // 3-tier tactile crimson launch plunger (anodized lower skirt + glowing perimeter ring + beveled cap)
        int capTint = p.armed ? (p.launchHovered ? 0xFFFFFFFF : 0xFFFFE4E6) : (p.launchHovered ? 0xFFCBD5E1 : 0xFF7B8594);
        double skirtBot = Math.max(0.032, 0.046 - pressDrop);
        double skirtTop = Math.max(0.042, 0.064 - pressDrop);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.086, swMidV - 0.068, luMid + 0.086, swMidV + 0.068,
                skirtBot, skirtTop, TEX_BRUSHED_METAL, 0xFF64748B);
        // Subtle glowing perimeter authorization ring under crimson dome
        int launchRingCol = p.armed ? 0xFFFF4D5A : 0xFF475569;
        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.080, swMidV - 0.062, luMid + 0.080, swMidV + 0.062,
                skirtTop, skirtTop + 0.004, launchRingCol);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                luMid - 0.074, swMidV - 0.056, luMid + 0.074, swMidV + 0.056,
                skirtTop + 0.004, skirtTop + 0.020, TEX_LAUNCH_CAP, capTint);
        // Twin machined rear hinge knuckles (copper pin inside brushed steel clevis)
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                lu0 + 0.024, sv1 - 0.022, lu0 + 0.068, sv1 - 0.002,
                0.024, 0.046, TEX_BRUSHED_METAL, 0xFFE2E8F0);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                lu1 - 0.068, sv1 - 0.022, lu1 - 0.024, sv1 - 0.002,
                0.024, 0.046, TEX_BRUSHED_METAL, 0xFFE2E8F0);
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                lu0 + 0.068, sv1 - 0.017, lu1 - 0.068, sv1 - 0.007,
                0.032, 0.044, TEX_COPPER, 0xFFFFFFFF);
        if (p.launchHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    lu0 + 0.008, sv0 + 0.006, lu1 - 0.008, sv1 - 0.006,
                    0.038, p.armed ? 0xFFFF4D5A : 0xFFFFB02E);
        }
        if (p.drawGlassCover) {
            drawPhysicalDeckOverlayGlass(poseStack, buffer, refOrigin, basis, p.armAnim, p.launchHovered);
        }

        // Zone B Main Jog/Shuttle Wheel (Stepped recessed bezel + multi-tiered tactile rotary shuttle dial)
        double ju0 = ConsoleHubLayout.Z2_JOG_X0;
        double ju1 = ConsoleHubLayout.Z2_JOG_X1;
        double juMid = (ju0 + ju1) * 0.5;
        // Stepped recessed encoder well + outer dark bezel (dedicated matte metal, no hull armor)
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                juMid - 0.094, swMidV - 0.088, juMid + 0.094, swMidV + 0.088,
                0.022, 0.036, TEX_DESK_MATTE, 0xFFCBD5E1);
        // Outer knurled dark-titanium shuttle ring
        double jogTop = p.jogHovered ? 0.062 : 0.056;
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                juMid - 0.070, swMidV - 0.068, juMid + 0.070, swMidV + 0.068,
                0.036, jogTop, TEX_JOG_WHEEL, p.jogHovered ? 0xFFFFFFFF : 0xFFE2E8F0);
        // Recessed brushed-steel inner finger-spinner crown
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                juMid - 0.046, swMidV - 0.044, juMid + 0.046, swMidV + 0.044,
                jogTop, jogTop + 0.008, TEX_BRUSHED_METAL, 0xFFCBD5E1);
        // Glowing radial index pip tracking jogAngle cleanly
        double pipAng = p.jogAngle;
        double pipX = juMid + Math.sin(pipAng) * 0.034;
        double pipY = swMidV + Math.cos(pipAng) * 0.032;
        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                pipX - 0.008, pipY - 0.008, pipX + 0.008, pipY + 0.008,
                jogTop + 0.007, jogTop + 0.012, p.armed ? 0xFFFFB02E : 0xFF38D6FF);
        // 12-segment micro-LED encoder arc recessed flush into outer collar
        double normJog = ((pipAng % (Math.PI * 2.0)) + Math.PI * 2.0) % (Math.PI * 2.0);
        int activeTicks = Math.max(1, Math.min(12, (int) Math.round((normJog / (Math.PI * 2.0)) * 12.0)));
        boolean omegaNeedJog = p.omegaStage == 2;
        int jogOnCol = omegaNeedJog
                ? ((((int) (p.timeSec * 6.0)) % 2 == 0) ? 0xFFE879F9 : 0xFFF59E0B)
                : (p.armed ? 0xFFFFB02E : (p.jogHovered ? 0xFF7DD3FC : 0xFF38D6FF));
        for (int t = 0; t < 12; t++) {
            double ta = (t * Math.PI * 2.0) / 12.0;
            double tx = juMid + Math.sin(ta) * 0.080;
            double ty = swMidV + Math.cos(ta) * 0.076;
            boolean lit = omegaNeedJog || t < activeTicks || (p.jogHovered && (t % 2 == 0));
            drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                    tx - 0.005, ty - 0.005, tx + 0.005, ty + 0.005,
                    0.036, 0.040, lit ? jogOnCol : 0xFF1B212B);
        }
        if (p.jogHovered || omegaNeedJog) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    ju0 + 0.008, sv0 + 0.006, ju1 - 0.008, sv1 - 0.006,
                    0.038, omegaNeedJog ? 0xFFE879F9 : 0xFF38D6FF);
        }

        // Wide Emergency Abort Bar (Armored end clevises + stepped ergonomic crimson palm strike bar)
        double abU0 = ConsoleHubLayout.Z2_ABORT_X0;
        double abU1 = ConsoleHubLayout.Z2_ABORT_X1;
        double ab0 = ConsoleHubLayout.Z2_ABORT_Y0;
        double ab1 = ConsoleHubLayout.Z2_ABORT_Y1;
        double abDip = p.abortPressAnim * 0.013;
        double abTop = Math.max(0.026, (p.abortHovered ? 0.048 : 0.043) - abDip);
        int abortBodyCol = p.abortHovered ? 0xFFFFFFFF : (p.hasActiveStrikes ? 0xFFFFE4E6 : 0xFFE2E8F0);
        // Dark anodized safety trough under bar
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                abU0 + 0.006, ab0 + 0.006, abU1 - 0.006, ab1 - 0.006,
                0.020, 0.026, TEX_DESK_MATTE, 0xFF94A3B8);
        // Ergonomic stepped abort strike bar + twin glowing micro-LED caution slits on top bevel
        drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                abU0 + 0.032, ab0 + 0.012, abU1 - 0.032, ab1 - 0.012,
                0.026, abTop, TEX_ABORT_BAR, abortBodyCol);
        int abortLed = p.hasActiveStrikes
                ? (((int) (p.timeSec * 8) % 2 == 0) ? 0xFFFF4D5A : 0xFFFFB02E)
                : (p.abortHovered ? 0xFFFF4D5A : 0xFF8F1D28);
        drawPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                abU0 + 0.065, ab1 - 0.022, abU1 - 0.065, ab1 - 0.016,
                abTop, abTop + 0.003, abortLed);
        // Armored left & right pivot guard brackets with copper hinge pins (clean brushed gunmetal)
        for (double sideX : new double[]{abU0 + 0.008, abU1 - 0.034}) {
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                    sideX, ab0 + 0.008, sideX + 0.026, ab1 - 0.008,
                    0.026, 0.044, TEX_BRUSHED_METAL, 0xFF64748B);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskCenter,
                    sideX + 0.005, ab0 + 0.016, sideX + 0.021, ab1 - 0.016,
                    0.044, 0.049, TEX_COPPER, 0xFFFFFFFF);
        }
        if (p.abortHovered || p.hasActiveStrikes) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskCenter,
                    abU0 + 0.006, ab0 + 0.004, abU1 - 0.006, ab1 - 0.004,
                    0.030, 0xFFFF4D5A);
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
                // 1. Dark anodized recessed key socket collar
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                        kx0, ky0, kx1, ky1,
                        0.035, 0.042, TEX_DESK_MATTE, 0xFF64748B);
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
        // Twin precision dark-titanium micro-encoder knobs along upper keypad header
        for (int idxR = 0; idxR < 2; idxR++) {
            double rOff = idxR == 0 ? 0.10 : 0.26;
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    ku0 + rOff - 0.026, kv1 - 0.094, ku0 + rOff + 0.026, kv1 - 0.040,
                    0.036, 0.048, TEX_DESK_MATTE, 0xFFCBD5E1);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    ku0 + rOff - 0.017, kv1 - 0.084, ku0 + rOff + 0.017, kv1 - 0.050,
                    0.048, 0.060, TEX_BRUSHED_METAL, 0xFF94A3B8);
            drawPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    ku0 + rOff - 0.011, kv1 - 0.056, ku0 + rOff + 0.011, kv1 - 0.052,
                    0.060, 0.063, idxR == 0 ? 0xFF38D6FF : 0xFFFFB02E);
        }
        if (p.keypadHovered) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskRight,
                    ku0 + 0.008, kv0 + 0.008, ku1 - 0.008, kv1 - 0.008,
                    0.034, 0xFF38BDF8);
        }

        // Zone C Omega Gravitia Singularity Vault (v2 Armored Interlocking Doors + Black-Hole Singularity Core)
        double gu0 = ConsoleHubLayout.Z3_GRAV_X0;
        double gu1 = ConsoleHubLayout.Z3_GRAV_X1;
        double gv0 = ConsoleHubLayout.Z3_MAIN_Y0;
        double gv1 = ConsoleHubLayout.Z3_MAIN_Y1;
        double guMid = (gu0 + gu1) * 0.5;
        double gvMid = (gv0 + gv1) * 0.5;
        double gHatch = smootherStep(Mth.clamp(p.gravHatchAnim, 0.0, 1.0));
        double gDrop = smootherStep(Mth.clamp(p.gravPressAnim, 0.0, 1.0)) * 0.016;
        double pedRise = gHatch * 0.024 - gDrop;

        // Compact stepped octagonal-profile gunmetal & copper containment crucible plinth (only rises as doors open)
        if (gHatch > 0.04) {
            double pVis = smootherStep(Mth.clamp((gHatch - 0.04) / 0.45, 0.0, 1.0));
            double pTop = 0.016 + pedRise * pVis;
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    guMid - 0.056, gvMid - 0.056, guMid + 0.056, gvMid + 0.056,
                    0.010, Math.max(0.016, pTop), TEX_DESK_MATTE, 0xFFCBD5E1);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                    guMid - 0.036, gvMid - 0.036, guMid + 0.036, gvMid + 0.036,
                    Math.max(0.016, pTop), Math.max(0.022, pTop + 0.008), TEX_COPPER, 0xFFFFFFFF);
            // 4 precision angled copper gravitational field-emitter prongs around the plinth
            double prongLift = Math.max(0.022, pTop + 0.008);
            double prongTop = prongLift + 0.024 * pVis;
            for (double sx : new double[]{-1.0, 1.0}) {
                for (double sy : new double[]{-1.0, 1.0}) {
                    double px = guMid + sx * 0.044;
                    double py = gvMid + sy * 0.044;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                            px - 0.008, py - 0.008, px + 0.008, py + 0.008,
                            prongLift - 0.004, prongTop, TEX_COPPER, 0xFFFFFFFF);
                    drawPanelPlate(poseStack, buffer, refOrigin, deskRight,
                            px - 0.004, py - 0.004, px + 0.004, py + 0.004,
                            prongTop, prongTop + 0.004, p.gravitiaPending ? 0xFFF5D0FE : 0xFFC084FC);
                }
            }
        }

        // True Black-Hole Singularity Core + Luminous Multi-Band Accretion Disk + Counter-Rotating Dyson Rings
        if (gHatch > 0.08) {
            double gyroScale = smootherStep(Mth.clamp((gHatch - 0.08) / 0.92, 0.0, 1.0));
            double cY = ConsoleHubLayout.DECK_Y + 0.068 + pedRise + 0.082 * gyroScale;
            Vec3 gyroCenter = basis.worldPoint(ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, cY).subtract(refOrigin);
            drawGravitiaSingularityCoreV2(poseStack, buffer, holoVc, gyroCenter, basis,
                    gyroScale, p.timeSec, p.gravitiaPending, p.gravHovered, p.omegaStage);
        }

        // Armored Interlocking Satin-Titanium & Gunmetal Blast Doors (NO fat purple bars, NO duplicated floor stencil!)
        double gDoorMaxW = guMid - (gu0 + 0.022);
        double gSlide = gHatch * (gDoorMaxW * 0.96);
        double gDoorW = Math.max(0.0, gDoorMaxW - gSlide);
        if (gDoorW > 0.018) {
            double glEnd = gu0 + 0.022 + gDoorW;
            double grStart = gu1 - 0.022 - gDoorW;
            double dInY0 = gv0 + 0.022;
            double dInY1 = gv1 - 0.022;
            float uFrac = (float) Mth.clamp(gDoorW / Math.max(0.01, gDoorMaxW), 0.08, 1.0);

            // Left armored door leaf (satin titanium armor + recessed dark gunmetal inset + copper locking jaws)
            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskRight,
                    gu0 + 0.022, dInY0, glEnd, dInY1,
                    0.036, 0.046, TEX_ARMOR, 0xFFDAE2EC,
                    0.5f - 0.5f * uFrac, 0.0f, 0.5f, 1.0f);
            if (gDoorW > 0.046) {
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                        gu0 + 0.036, dInY0 + 0.032, glEnd - 0.014, dInY1 - 0.032,
                        0.046, 0.050, TEX_DESK_MATTE, 0xFF94A3B8);
                // Twin machined copper locking clasps near center split
                for (double cy : new double[]{gvMid - 0.095, gvMid + 0.095}) {
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                            glEnd - 0.024, cy - 0.018, glEnd - 0.002, cy + 0.018,
                            0.046, 0.053, TEX_COPPER, 0xFFFFFFFF);
                }
            }

            // Right armored door leaf
            drawTexturedPanelPlateUV(poseStack, buffer, refOrigin, deskRight,
                    grStart, dInY0, gu1 - 0.022, dInY1,
                    0.036, 0.046, TEX_ARMOR, 0xFFDAE2EC,
                    0.5f, 0.0f, 0.5f + 0.5f * uFrac, 1.0f);
            if (gDoorW > 0.046) {
                drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                        grStart + 0.014, dInY0 + 0.032, gu1 - 0.036, dInY1 - 0.032,
                        0.046, 0.050, TEX_DESK_MATTE, 0xFF94A3B8);
                for (double cy : new double[]{gvMid - 0.095, gvMid + 0.095}) {
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskRight,
                            grStart + 0.002, cy - 0.018, grStart + 0.024, cy + 0.018,
                            0.046, 0.053, TEX_COPPER, 0xFFFFFFFF);
                }
            }

            // Razor-slim recessed containment seam glow (only visible while closed/cracking, fades out completely when open)
            if (gHatch < 0.70) {
                float seamAlpha = (float) Mth.clamp(1.0 - gHatch / 0.70, 0.0, 1.0);
                int sA = Mth.clamp((int) (seamAlpha * 215.0f), 0, 220);
                int seamRgb = p.omegaStage > 0 ? 0xF59E0B : (p.armed ? 0xC084FC : 0x6B21A8);
                int seamCol = (sA << 24) | seamRgb;
                drawPanelQuad(poseStack, holoVc, refOrigin, deskRight,
                        glEnd - 0.003, dInY0 + 0.028, glEnd, dInY1 - 0.028,
                        0.0475, seamCol, 0f, 0f, 1f, 1f);
                drawPanelQuad(poseStack, holoVc, refOrigin, deskRight,
                        grStart, dInY0 + 0.028, grStart + 0.003, dInY1 - 0.028,
                        0.0475, seamCol, 0f, 0f, 1f, 1f);
            }
        }

        // Subtle recessed corner lock indicator micro-pips (compact 0.010m, zero clutter!)
        int pipCol = p.gravitiaPending && ((int) (p.timeSec * 8) % 2 == 0)
                ? 0xFFFF4D5A
                : (p.omegaStage > 0 ? 0xFFF59E0B : (p.armed ? 0xFFC084FC : 0xFF4C1D95));
        for (double cu : new double[]{gu0 + 0.024, gu1 - 0.034}) {
            for (double cv : new double[]{gv0 + 0.024, gv1 - 0.034}) {
                drawPanelPlate(poseStack, buffer, refOrigin, deskRight, cu, cv, cu + 0.010, cv + 0.010, 0.020, 0.024, pipCol);
            }
        }
        if (p.gravHovered || p.gravitiaPending) {
            drawBayHoverRim(poseStack, buffer, refOrigin, deskRight,
                    gu0 + 0.010, gv0 + 0.010, gu1 - 0.010, gv1 - 0.010,
                    0.052, p.gravitiaPending ? 0xFFFF4D5A : 0xFFC084FC);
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
                0xFF38D6FF, 0xFF2EE6A0, 0xFFFF4D5A, 0xFF38D6FF, 0xFFFFB02E, 0xFF2EE6A0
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
                    ? (s.rearPressAnim * 0.011) : 0.0;

            // Sleek dark anodized titanium recessed switch socket collar (clean matte metal, zero wall seams!)
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                    pu0 + 0.018, rv0 + 0.015, pu1 - 0.018, rv1 - 0.015,
                    yBase + 0.012, yBase + 0.021, TEX_DESK_MATTE, 0xFFCBD5E1);

            switch (idx) {
                case 0 -> {
                    // R0: Dual-Split Aerospace See-Saw Rocker [2D MAP | 3D LIVE] with slim edge LEDs
                    double tiltL = s.live3DMode ? 0.027 : 0.037;
                    double tiltR = s.live3DMode ? 0.037 : 0.027;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.026, rv0 + 0.024, pMid - 0.005, rv1 - 0.024,
                            yBase + 0.020, yBase + tiltL - dip, TEX_ROCKER_MODULE, s.live3DMode ? 0xFF64748B : 0xFFE2E8F0);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid + 0.005, rv0 + 0.024, pu1 - 0.026, rv1 - 0.024,
                            yBase + 0.020, yBase + tiltR - dip, TEX_ROCKER_MODULE, s.live3DMode ? 0xFFE2E8F0 : 0xFF64748B);
                    // Slim indicator strip on active side only
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.034, rv0 + 0.030, pMid - 0.012, rv0 + 0.037,
                            yBase + tiltL - dip, yBase + tiltL + 0.0025 - dip, s.live3DMode ? 0xFF1E293B : 0xFF2EE6A0);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid + 0.012, rv0 + 0.030, pu1 - 0.034, rv0 + 0.037,
                            yBase + tiltR - dip, yBase + tiltR + 0.0025 - dip, s.live3DMode ? 0xFF38D6FF : 0xFF1E293B);
                }
                case 1 -> {
                    // R1: Guarded Missile Breaker Toggle (twin steel side cheeks + flipping metallic toggle bat)
                    int brkCol = s.breakBlocks ? 0xFF2EE6A0 : 0xFF38D6FF;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.048, rv0 + 0.022, pMid + 0.048, rv1 - 0.022,
                            yBase + 0.020, yBase + 0.027, TEX_SAFETY_PLATE, 0xFFFFFFFF);
                    // Twin side guard cheeks
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.048, rv0 + 0.024, pMid - 0.036, rv1 - 0.024,
                            yBase + 0.027, yBase + 0.040, TEX_BRUSHED_METAL, 0xFF94A3B8);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid + 0.036, rv0 + 0.024, pMid + 0.048, rv1 - 0.024,
                            yBase + 0.027, yBase + 0.040, TEX_BRUSHED_METAL, 0xFF94A3B8);
                    double batV0 = s.breakBlocks ? (rvMid - 0.004) : (rv0 + 0.026);
                    double batV1 = s.breakBlocks ? (rv1 - 0.026) : (rvMid + 0.004);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.022, batV0, pMid + 0.022, batV1,
                            yBase + 0.027, yBase + 0.052 - dip, TEX_BRUSHED_METAL, 0xFFE2E8F0);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.016, batV0 + 0.008, pMid + 0.016, batV0 + 0.015,
                            yBase + 0.052 - dip, yBase + 0.055 - dip, brkCol);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.034, rv0 + 0.018, pu1 - 0.034, rv0 + 0.024,
                            yBase + 0.021, yBase + 0.024, brkCol);
                }
                case 2 -> {
                    // R2: Recessed Tactical ERASE Switch (armored protective surround + slim crimson indicator rim)
                    float pulse = 0.72f + 0.28f * (float) Math.sin(s.timeSec * 6.0);
                    int erTint = !s.eraseAllowed ? 0xFF475569 : (s.eraseAll ? 0xFFE2E8F0 : 0xFF94A3B8);
                    int erLed = !s.eraseAllowed ? 0xFF334155 : (s.eraseAll ? (0xFF000000 | ((int) (255 * pulse) << 16) | 0x3D48) : 0xFFFFB02E);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.028, rv0 + 0.022, pu1 - 0.028, rv1 - 0.022,
                            yBase + 0.020, yBase + 0.034, TEX_LAUNCH_HOUSING, erTint);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.052, rvMid - 0.028, pMid + 0.052, rvMid + 0.028,
                            yBase + 0.032, yBase + 0.044 - dip, TEX_ROCKER_MODULE, s.eraseAll ? 0xFFFECDD3 : 0xFF94A3B8);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.040, rvMid - 0.005, pMid + 0.040, rvMid + 0.005,
                            yBase + 0.044 - dip, yBase + 0.047 - dip, erLed);
                }
                case 3 -> {
                    // R3: Comms Broadcast Rocker + Twin Slim Micro-Dipole Aerials with tip LEDs
                    int filmLed = s.filmsForAll ? 0xFF38D6FF : 0xFF475569;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.028, rv0 + 0.024, pu1 - 0.028, rv1 - 0.038,
                            yBase + 0.020, yBase + 0.036 - dip, TEX_ROCKER_MODULE, s.filmsForAll ? 0xFFE2E8F0 : 0xFF94A3B8);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.044, rvMid - 0.014, pMid + 0.044, rvMid - 0.006,
                            yBase + 0.036 - dip, yBase + 0.039 - dip, filmLed);
                    for (double ax : new double[]{pu0 + 0.042, pu1 - 0.054}) {
                        drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                                ax, rv1 - 0.030, ax + 0.012, rv1 - 0.018,
                                yBase + 0.020, yBase + 0.058, TEX_BRUSHED_METAL, 0xFFCBD5E1);
                        drawPanelPlate(poseStack, buffer, refOrigin, plane,
                                ax + 0.002, rv1 - 0.028, ax + 0.010, rv1 - 0.020,
                                yBase + 0.058, yBase + 0.062, filmLed);
                    }
                }
                case 4 -> {
                    // R4: Precision Machined Cinema Toggle Button with slim horizontal optical slit
                    int cinLed = s.cutscenesEnabled ? 0xFF2EE6A0 : 0xFFFFB02E;
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.028, rv0 + 0.024, pu1 - 0.028, rv1 - 0.024,
                            yBase + 0.020, yBase + 0.038 - dip, TEX_ROCKER_MODULE, 0xFFE2E8F0);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.046, rvMid - 0.006, pu1 - 0.046, rvMid + 0.006,
                            yBase + 0.038 - dip, yBase + 0.041 - dip, cinLed);
                }
                default -> {
                    // R5: Precision Armored SAT CAM Optical Turret (stepped brushed bezel + copper focus ring + sapphire dome)
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.026, rv0 + 0.022, pu1 - 0.026, rv1 - 0.022,
                            yBase + 0.020, yBase + 0.032, TEX_ROCKER_MODULE, 0xFFE2E8F0);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.042, rv0 + 0.032, pu1 - 0.042, rv1 - 0.032,
                            yBase + 0.032, yBase + 0.043 - dip, TEX_COPPER, 0xFFFFFFFF);
                    drawTexturedPanelPlate(poseStack, buffer, refOrigin, plane,
                            pMid - 0.040, rvMid - 0.024, pMid + 0.040, rvMid + 0.024,
                            yBase + 0.043 - dip, yBase + 0.052 - dip, TEX_GLASS, 0xFF38D6FF);
                    drawPanelPlate(poseStack, buffer, refOrigin, plane,
                            pu0 + 0.034, rv0 + 0.017, pu1 - 0.034, rv0 + 0.023,
                            yBase + 0.021, yBase + 0.025, 0xFF2EE6A0);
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
        // Open wide (~154 deg) with smooth quintic easing so the smoked aerospace safety lid lies back cleanly
        double hingeAngle = smootherStep(armAnim) * 2.68;
        int frameCol = launchHovered ? 0xFFFFCA58 : 0xFFFFB02E;
        int glassCol = launchHovered ? 0x2838D6FF : 0x1694A3B8;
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
     * Renders both articulated 2-bone bent player arms (upper arm + forearm + outer jacket sleeve)
     * driven by {@link ConsoleHandRig} using the live player's Minecraft skin (auto-detecting Wide vs Slim).
     */
    public static void drawArticulatedPlayerArms(
            PoseStack poseStack,
            MultiBufferSource buffer,
            ConsoleBasis basis,
            ConsoleHandRig.HandPose pose
    ) {
        if (pose == null || pose.visibility() <= 0.02f) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation skinTex = (mc != null && mc.player != null)
                ? mc.player.getSkin().texture()
                : TEX_ARMOR;
        boolean slim = mc != null && mc.player != null && mc.player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        int alpha = Mth.clamp(Math.round(pose.visibility() * 255.0f), 12, 255);
        int baseCol = (alpha << 24) | 0xFFFFFF;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(skinTex));

        drawBentSkinArm(poseStack, vc, basis, pose.rightShoulder(), pose.rightElbow(), pose.rightHand(), true, slim, baseCol);
        drawBentSkinArm(poseStack, vc, basis, pose.leftShoulder(), pose.leftElbow(), pose.leftHand(), false, slim, baseCol);
    }

    private static void drawBentSkinArm(
            PoseStack poseStack,
            VertexConsumer vc,
            ConsoleBasis basis,
            Vec3 shoulder,
            Vec3 elbow,
            Vec3 hand,
            boolean isRight,
            boolean slim,
            int argb
    ) {
        double halfW = slim ? 0.036 : 0.044;
        double halfD = 0.044;
        // Extend forearm 0.018m back into elbow knuckle so the bent joint never shows a seam
        Vec3 foreDir = hand.subtract(elbow);
        double foreLen = foreDir.length();
        Vec3 elbowOverlap = foreLen > 0.02 ? elbow.subtract(foreDir.scale(0.018 / foreLen)) : elbow;

        // Skin UV base coordinates on standard 64x64 player skin sheet
        int skinU = isRight ? 40 : 32;
        int skinV = isRight ? 16 : 48;
        int slvU = isRight ? 40 : 48;
        int slvV = isRight ? 32 : 48;
        int wPx = slim ? 3 : 4;

        // 1. Base skin upper arm & forearm
        drawArmSegmentBox(poseStack, vc, basis, shoulder, elbow, halfW, halfD, skinU, skinV, wPx, false, argb);
        drawArmSegmentBox(poseStack, vc, basis, elbowOverlap, hand, halfW, halfD, skinU, skinV, wPx, true, argb);

        // 2. Outer jacket sleeve overlay (+0.0045m inflation)
        double slW = halfW + 0.0045;
        double slD = halfD + 0.0045;
        drawArmSegmentBox(poseStack, vc, basis, shoulder, elbow, slW, slD, slvU, slvV, wPx, false, argb);
        drawArmSegmentBox(poseStack, vc, basis, elbowOverlap, hand, slW, slD, slvU, slvV, wPx, true, argb);
    }

    private static void drawArmSegmentBox(
            PoseStack poseStack,
            VertexConsumer vc,
            ConsoleBasis basis,
            Vec3 start,
            Vec3 end,
            double hw,
            double hh,
            int uvBaseX,
            int uvBaseY,
            int wPx,
            boolean isForearm,
            int argb
    ) {
        Vec3 axis = end.subtract(start);
        double len = axis.length();
        if (len < 0.02) {
            return;
        }
        Vec3 dir = axis.scale(1.0 / len);
        Vec3 side = dir.cross(UP_AXIS);
        if (side.lengthSqr() < 1.0e-5) {
            side = basis.rightVec();
        } else {
            side = side.normalize();
        }
        Vec3 up = side.cross(dir).normalize();

        Vec3 sTl = start.add(up.scale(hh)).subtract(side.scale(hw));
        Vec3 sBl = start.subtract(up.scale(hh)).subtract(side.scale(hw));
        Vec3 sBr = start.subtract(up.scale(hh)).add(side.scale(hw));
        Vec3 sTr = start.add(up.scale(hh)).add(side.scale(hw));

        Vec3 eTl = end.add(up.scale(hh)).subtract(side.scale(hw));
        Vec3 eBl = end.subtract(up.scale(hh)).subtract(side.scale(hw));
        Vec3 eBr = end.subtract(up.scale(hh)).add(side.scale(hw));
        Vec3 eTr = end.add(up.scale(hh)).add(side.scale(hw));

        float vStart = (uvBaseY + (isForearm ? 10.0f : 4.0f)) / 64.0f;
        float vEnd = (uvBaseY + (isForearm ? 16.0f : 10.2f)) / 64.0f;
        float uOut0 = uvBaseX / 64.0f;
        float uFront0 = (uvBaseX + 4.0f) / 64.0f;
        float uIn0 = (uvBaseX + 4.0f + wPx) / 64.0f;
        float uBack0 = (uvBaseX + 8.0f + wPx) / 64.0f;
        float uBack1 = (uvBaseX + 8.0f + wPx * 2.0f) / 64.0f;

        emitQuadShaded(poseStack, vc, sTl, eTl, eTr, sTr, argb, uFront0, vStart, uIn0, vEnd);   // top (front of arm)
        emitQuadShaded(poseStack, vc, eBl, sBl, sBr, eBr, argb, uBack0, vEnd, uBack1, vStart); // bottom (back of arm)
        emitQuadShaded(poseStack, vc, sTl, sBl, eBl, eTl, argb, uOut0, vStart, uFront0, vEnd); // left side
        emitQuadShaded(poseStack, vc, eTr, eBr, sBr, sTr, argb, uIn0, vEnd, uBack0, vStart);   // right side
        if (isForearm) {
            float fu0 = (uvBaseX + 4.0f + wPx) / 64.0f;
            float fu1 = (uvBaseX + 4.0f + wPx * 2.0f) / 64.0f;
            float fv0 = uvBaseY / 64.0f;
            float fv1 = (uvBaseY + 4.0f) / 64.0f;
            emitQuadShaded(poseStack, vc, eTl, eBl, eBr, eTr, argb, fu0, fv0, fu1, fv1);       // fist/hand end cap
        }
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
                ? mc.player.getSkin().texture()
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
                ? mc.player.getSkin().texture()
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
    /**
     * Renders the redesigned v2 Aerospace Quantum Plasma Core on Zone A:
     * - 4 machined copper/titanium corner magnetic emitter pylons seated inside the circular well
     * - Hovering faceted crystal octahedron core with directional facet shading & soft plasma aura
     * - 2 tilted precision metallic gyroscopic containment rings counter-rotating around the core
     * - 4 hairline energy conduits linking emitter tips to the hovering crystal
     */
    private static void drawQuantumPlasmaCoreV2(
            PoseStack poseStack,
            MultiBufferSource buffer,
            VertexConsumer holoVc,
            Vec3 refOrigin,
            ConsoleBasis basis,
            PanelPlane deskLeft,
            double puMid,
            double pFrontMid,
            int coreRgb,
            boolean remoteLinked,
            boolean armed,
            boolean hovered,
            boolean omegaTarget,
            double timeSec
    ) {
        VertexConsumer solidVc = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        double speedMul = omegaTarget ? 3.2 : (armed ? 2.4 : (remoteLinked ? 1.45 : 0.75));
        double pulse = 0.5 + 0.5 * Math.sin(timeSec * (omegaTarget ? 8.5 : (armed ? 5.5 : 2.6)));
        double hoverLift = 0.090 + 0.006 * Math.sin(timeSec * 2.4);
        Vec3 center = deskLeft.panelPoint(puMid, pFrontMid, hoverLift).subtract(refOrigin);

        // 1. Four precision copper & dark-titanium emitter pylons at 45° corners of the circular emitter well
        double pylonR = 0.056;
        for (int i = 0; i < 4; i++) {
            double ang = Math.toRadians(45.0 + i * 90.0);
            double px = puMid + Math.cos(ang) * pylonR;
            double py = pFrontMid + Math.sin(ang) * pylonR;
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    px - 0.009, py - 0.009, px + 0.009, py + 0.009,
                    0.040, 0.058, TEX_DESK_MATTE, 0xFF94A3B8);
            drawTexturedPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    px - 0.006, py - 0.006, px + 0.006, py + 0.006,
                    0.058, 0.068, TEX_COPPER, 0xFFFFFFFF);
            drawPanelPlate(poseStack, buffer, refOrigin, deskLeft,
                    px - 0.0035, py - 0.0035, px + 0.0035, py + 0.0035,
                    0.068, 0.072, 0xFF000000 | coreRgb);

            // Hairline luminous containment conduit linking emitter tip -> hovering crystal center
            Vec3 tip = deskLeft.panelPoint(px, py, 0.071).subtract(refOrigin);
            Vec3 dir = center.subtract(tip);
            Vec3 perp = dir.cross(UP_AXIS);
            if (perp.lengthSqr() < 1.0e-6) {
                perp = basis.rightVec();
            }
            perp = perp.normalize().scale(0.0022 + pulse * 0.0008);
            int arcAlpha = Mth.clamp((int) (125 + 85 * pulse), 60, 225);
            int arcCol = (arcAlpha << 24) | coreRgb;
            emitQuad(poseStack, holoVc, tip.subtract(perp), tip.add(perp), center.add(perp), center.subtract(perp), arcCol, 0f, 0f, 1f, 1f);
        }

        // 2. Faceted 3D Energy Octahedron Crystal Core (rotating double-pyramid with directional facet lighting)
        double rEq = 0.025 + pulse * 0.0025;
        double hTip = 0.036 + pulse * 0.003;
        double spin = timeSec * 1.15 * speedMul;
        Vec3 rAx = deskLeft.rightAxis();
        Vec3 fAx = deskLeft.upAxis();
        Vec3 uAx = deskLeft.normal();
        Vec3 pTop = center.add(uAx.scale(hTip));
        Vec3 pBot = center.subtract(uAx.scale(hTip));
        Vec3[] eq = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double a = spin + i * (Math.PI * 0.5);
            eq[i] = center.add(rAx.scale(Math.cos(a) * rEq)).add(fAx.scale(Math.sin(a) * rEq));
        }
        int cr = (coreRgb >>> 16) & 0xFF;
        int cg = (coreRgb >>> 8) & 0xFF;
        int cb = coreRgb & 0xFF;
        int crystalBase = 0xFF000000
                | (Math.min(255, cr + 70) << 16)
                | (Math.min(255, cg + 70) << 8)
                | Math.min(255, cb + 70);
        for (int i = 0; i < 4; i++) {
            Vec3 a = eq[i];
            Vec3 b = eq[(i + 1) & 3];
            emitQuadShaded(poseStack, solidVc, pTop, a, b, pTop, crystalBase, 0f, 0f, 1f, 1f);
            emitQuadShaded(poseStack, solidVc, a, pBot, pBot, b, ConsoleMotion.shadeArgb(crystalBase, 0.82f), 0f, 0f, 1f, 1f);
        }

        // Translucent outer energy aura shell hugging the crystal
        double rAura = rEq * 1.32;
        double hAura = hTip * 1.26;
        Vec3 aTop = center.add(uAx.scale(hAura));
        Vec3 aBot = center.subtract(uAx.scale(hAura));
        int auraCol = ((int) (72 + 48 * pulse) << 24) | coreRgb;
        Vec3[] aEq = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double a = -spin * 0.6 + i * (Math.PI * 0.5);
            aEq[i] = center.add(rAx.scale(Math.cos(a) * rAura)).add(fAx.scale(Math.sin(a) * rAura));
        }
        for (int i = 0; i < 4; i++) {
            Vec3 a = aEq[i];
            Vec3 b = aEq[(i + 1) & 3];
            emitQuad(poseStack, holoVc, aTop, a, b, aTop, auraCol, 0f, 0f, 1f, 1f);
            emitQuad(poseStack, holoVc, a, aBot, aBot, b, auraCol, 0f, 0f, 1f, 1f);
        }

        // 3. Two Precision Tilted Metallic Gyroscopic Containment Rings (reusing sleek 3D truss geometry)
        int railCol = 0xFF000000 | coreRgb;
        int podCol = omegaTarget ? 0xFFF59E0B : 0xFFCC8B52;
        drawGyroRing3D(poseStack, solidVc, holoVc, center, basis,
                0.056, 0.0052, 0.0038,
                Math.toRadians(34.0), timeSec * 0.45 * speedMul, timeSec * 0.95 * speedMul,
                24, 0xFF283244, railCol, podCol, 4);
        drawGyroRing3D(poseStack, solidVc, holoVc, center, basis,
                0.044, 0.0044, 0.0032,
                Math.toRadians(-46.0), -timeSec * 0.62 * speedMul + 0.9, -timeSec * 1.35 * speedMul,
                24, 0xFF475569, 0xFFE0F2FE, podCol, 4);
    }

    private static final int BH_LAT = 12;
    private static final int BH_LON = 22;
    private static final double[] BH_COS_PHI = new double[BH_LAT + 1];
    private static final double[] BH_SIN_PHI = new double[BH_LAT + 1];
    private static final double[] BH_COS_TH = new double[BH_LON + 1];
    private static final double[] BH_SIN_TH = new double[BH_LON + 1];
    private static final double[] BH_MID_COS_PHI = new double[BH_LAT];
    private static final double[] BH_MID_SIN_PHI = new double[BH_LAT];
    private static final double[] BH_MID_COS_TH = new double[BH_LON];
    private static final double[] BH_MID_SIN_TH = new double[BH_LON];

    static {
        for (int i = 0; i <= BH_LAT; i++) {
            double phi = -Math.PI * 0.5 + (i * Math.PI) / BH_LAT;
            BH_COS_PHI[i] = Math.cos(phi);
            BH_SIN_PHI[i] = Math.sin(phi);
            if (i < BH_LAT) {
                double phiMid = -Math.PI * 0.5 + ((i + 0.5) * Math.PI) / BH_LAT;
                BH_MID_COS_PHI[i] = Math.cos(phiMid);
                BH_MID_SIN_PHI[i] = Math.sin(phiMid);
            }
        }
        for (int j = 0; j <= BH_LON; j++) {
            double th = (j * Math.PI * 2.0) / BH_LON;
            BH_COS_TH[j] = Math.cos(th);
            BH_SIN_TH[j] = Math.sin(th);
            if (j < BH_LON) {
                double thMid = ((j + 0.5) * Math.PI * 2.0) / BH_LON;
                BH_MID_COS_TH[j] = Math.cos(thMid);
                BH_MID_SIN_TH[j] = Math.sin(thMid);
            }
        }
    }

    /**
     * Renders the redesigned v2 SS-06 Gravitia Singularity Core:
     * - Pitch-black Obsidian Event Horizon Sphere with subtle violet relativistic limb glow
     * - Multi-band tilted glowing Accretion Disk (white-hot photon ring + violet plasma + amber halo)
     * - Twin vertical relativistic polar jets when approaching full unseal
     * - 2 slim counter-rotating machined Titanium/Copper Dyson containment rings
     */
    private static void drawGravitiaSingularityCoreV2(
            PoseStack poseStack,
            MultiBufferSource buffer,
            VertexConsumer holoVc,
            Vec3 center,
            ConsoleBasis basis,
            double scale,
            double timeSec,
            boolean gravPending,
            boolean hovered,
            int omegaStage
    ) {
        VertexConsumer solidVc = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        double speedMul = gravPending ? 2.8 : (omegaStage == 2 ? 2.0 : (omegaStage == 1 ? 1.4 : (hovered ? 1.35 : 1.0)));

        // 1. Jet-Black Relativistic Event Horizon Sphere (12x22 precomputed trig LUT + shared row vertices)
        double rBh = 0.032 * scale;
        Vec3 rAx = basis.rightVec();
        Vec3 fAx = basis.forwardVec();
        Vec3 uAx = UP_AXIS;
        Vec3 viewLight = rAx.scale(0.35).add(fAx.scale(-0.65)).add(uAx.scale(0.66)).normalize();
        double vlR = rAx.dot(viewLight);
        double vlF = fAx.dot(viewLight);
        double vlU = uAx.dot(viewLight);
        int rrScale = gravPending ? 175 : 105;
        int ggScale = gravPending ? 65 : 42;
        int bbScale = gravPending ? 220 : 175;

        Vec3[] prevRow = new Vec3[BH_LON + 1];
        Vec3[] currRow = new Vec3[BH_LON + 1];
        for (int j = 0; j <= BH_LON; j++) {
            double cp = BH_COS_PHI[0] * rBh;
            prevRow[j] = center.add(
                    rAx.x * (cp * BH_COS_TH[j]) + fAx.x * (cp * BH_SIN_TH[j]) + uAx.x * (BH_SIN_PHI[0] * rBh),
                    rAx.y * (cp * BH_COS_TH[j]) + fAx.y * (cp * BH_SIN_TH[j]) + uAx.y * (BH_SIN_PHI[0] * rBh),
                    rAx.z * (cp * BH_COS_TH[j]) + fAx.z * (cp * BH_SIN_TH[j]) + uAx.z * (BH_SIN_PHI[0] * rBh));
        }
        for (int i = 0; i < BH_LAT; i++) {
            double cp1 = BH_COS_PHI[i + 1] * rBh;
            double sp1 = BH_SIN_PHI[i + 1] * rBh;
            for (int j = 0; j <= BH_LON; j++) {
                currRow[j] = center.add(
                        rAx.x * (cp1 * BH_COS_TH[j]) + fAx.x * (cp1 * BH_SIN_TH[j]) + uAx.x * sp1,
                        rAx.y * (cp1 * BH_COS_TH[j]) + fAx.y * (cp1 * BH_SIN_TH[j]) + uAx.y * sp1,
                        rAx.z * (cp1 * BH_COS_TH[j]) + fAx.z * (cp1 * BH_SIN_TH[j]) + uAx.z * sp1);
            }
            double cpMid = BH_MID_COS_PHI[i];
            double spMid = BH_MID_SIN_PHI[i];
            for (int j = 0; j < BH_LON; j++) {
                double ndot = Math.abs(cpMid * BH_MID_COS_TH[j] * vlR + cpMid * BH_MID_SIN_TH[j] * vlF + spMid * vlU);
                double inv = Math.max(0.0, 1.0 - ndot);
                double limb = inv * inv * inv;
                int rr = Mth.clamp((int) (5 + limb * rrScale), 4, 210);
                int gg = Mth.clamp((int) (2 + limb * ggScale), 2, 110);
                int bb = Mth.clamp((int) (12 + limb * bbScale), 10, 245);
                emitQuad(poseStack, solidVc, prevRow[j], currRow[j], currRow[j + 1], prevRow[j + 1],
                        0xFF000000 | (rr << 16) | (gg << 8) | bb, 0f, 0f, 1f, 1f);
            }
            Vec3[] swap = prevRow;
            prevRow = currRow;
            currRow = swap;
        }

        // 2. Multi-Band Tilted Luminous Accretion Disk (28 smooth segments, inclined 20 deg)
        double diskTilt = Math.toRadians(20.0);
        double diskPrecess = timeSec * 0.25 * speedMul;
        Vec3 dRight = rAx.scale(Math.cos(diskPrecess)).add(fAx.scale(Math.sin(diskPrecess))).normalize();
        Vec3 dFwd = fAx.scale(Math.cos(diskPrecess)).subtract(rAx.scale(Math.sin(diskPrecess)));
        Vec3 dV = dFwd.scale(Math.cos(diskTilt)).add(uAx.scale(Math.sin(diskTilt))).normalize();
        Vec3 dN = dRight.cross(dV).normalize();

        double diskSpin = timeSec * 2.1 * speedMul;
        int dSegs = 28;
        double r0 = rBh * 1.12;
        double r1 = rBh * 1.40;
        double r2 = rBh * 1.92;
        double r3 = rBh * 2.42;
        for (int s = 0; s < dSegs; s++) {
            double a0 = diskSpin + (s * Math.PI * 2.0) / dSegs;
            double a1 = diskSpin + ((s + 1) * Math.PI * 2.0) / dSegs;
            double aMid = 0.5 * (a0 + a1);
            Vec3 p0 = dRight.scale(Math.cos(a0)).add(dV.scale(Math.sin(a0)));
            Vec3 p1 = dRight.scale(Math.cos(a1)).add(dV.scale(Math.sin(a1)));

            double swirl = 0.65 + 0.35 * Math.sin(aMid * 3.0 - timeSec * 3.2);
            // Inner blazing photon ring
            int innerA = Mth.clamp((int) (225 * swirl), 140, 240);
            int innerCol = (innerA << 24) | (gravPending ? 0xFFF0FA : 0xF5D0FE);
            emitQuad(poseStack, holoVc, center.add(p0.scale(r0)), center.add(p0.scale(r1)), center.add(p1.scale(r1)), center.add(p1.scale(r0)), innerCol, 0f, 0f, 1f, 1f);
            // Mid incandescent violet-magenta plasma ring
            int midA = Mth.clamp((int) (175 * swirl), 80, 200);
            int midCol = (midA << 24) | (gravPending ? 0xF43F5E : 0xC084FC);
            emitQuad(poseStack, holoVc, center.add(p0.scale(r1)), center.add(p0.scale(r2)), center.add(p1.scale(r2)), center.add(p1.scale(r1)), midCol, 0f, 0f, 1f, 1f);
            // Outer warm amber-violet warped halo
            int outA = Mth.clamp((int) (85 * swirl), 30, 110);
            int outCol = (outA << 24) | (gravPending ? 0xFB923C : 0x9333EA);
            emitQuad(poseStack, holoVc, center.add(p0.scale(r2)), center.add(p0.scale(r3)), center.add(p1.scale(r3)), center.add(p1.scale(r2)), outCol, 0f, 0f, 1f, 1f);
        }

        // 3. Twin Relativistic Polar Energy Jets (subtle translucent vertical spires)
        if (scale > 0.35) {
            double jetH = (0.056 + (gravPending ? 0.028 : 0.0)) * scale;
            double jetW = 0.0045 * scale;
            int jetCol = ((int) (gravPending ? 175 : 105) << 24) | (gravPending ? 0xFDA4AF : 0xE9D5FF);
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 jBase = center.add(dN.scale(sign * rBh * 0.96));
                Vec3 jTip = center.add(dN.scale(sign * (rBh + jetH)));
                emitQuad(poseStack, holoVc, jBase.subtract(dRight.scale(jetW)), jBase.add(dRight.scale(jetW)), jTip, jTip, jetCol, 0f, 0f, 1f, 1f);
                emitQuad(poseStack, holoVc, jBase.subtract(dV.scale(jetW)), jBase.add(dV.scale(jetW)), jTip, jTip, jetCol, 0f, 0f, 1f, 1f);
            }
        }

        // 4. Two Slim Precision Counter-Rotating Titanium & Copper Dyson Containment Rings
        drawGyroRing3D(poseStack, solidVc, holoVc, center, basis,
                0.088 * scale, 0.0056 * scale, 0.0040 * scale,
                Math.toRadians(36.0), timeSec * 0.36 * speedMul, timeSec * 0.72 * speedMul,
                28, 0xFF1F2735, gravPending ? 0xFFFDA4AF : 0xFFE9D5FF, 0xFFCC8B52, 6);
        drawGyroRing3D(poseStack, solidVc, holoVc, center, basis,
                0.072 * scale, 0.0048 * scale, 0.0034 * scale,
                Math.toRadians(-54.0), -timeSec * 0.54 * speedMul + 1.2, -timeSec * 1.15 * speedMul,
                28, 0xFF334155, gravPending ? 0xFFF59E0B : 0xFFC084FC, 0xFFF59E0B, 4);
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
        double podTopY = 15.56 / 16.0 + 0.004;

        // 1. Right Elbow Orbital Compass (bu = +0.64, bv = -0.04, yaw = -22.5 deg, local ly = 0.19)
        // Uses exact ConsoleHubLayout.wingLocalToU/V so needle sits dead-center on elbow_right_gauge_pod!
        double rcU = ConsoleHubLayout.wingLocalToU(0.64, -22.5, 0.0, 0.19);
        double rcV = ConsoleHubLayout.wingLocalToV(-0.04, -22.5, 0.0, 0.19);
        Vec3 compCtr = basis.worldPoint(rcU, rcV, podTopY).subtract(refOrigin);
        // Ultra-subtle translucent radar sweep underneath needle — acquire fresh translucent buffer BEFORE solidVc!
        VertexConsumer sweepVc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        double sweepAng = p.timeSec * (p.armed ? 2.4 : 1.15);
        Vec3 sw0 = basis.rightVec().scale(Math.sin(sweepAng)).add(basis.forwardVec().scale(Math.cos(sweepAng)));
        Vec3 sw1 = basis.rightVec().scale(Math.sin(sweepAng - 0.42)).add(basis.forwardVec().scale(Math.cos(sweepAng - 0.42)));
        emitQuad(poseStack, sweepVc,
                compCtr.add(0.0, 0.0015, 0.0), compCtr.add(sw1.scale(0.056)).add(0.0, 0.0015, 0.0),
                compCtr.add(sw0.scale(0.056)).add(0.0, 0.0015, 0.0), compCtr.add(0.0, 0.0015, 0.0),
                p.armed ? 0x26F59E0B : 0x2238BDF8, 0f, 0f, 1f, 1f);
        // Now acquire solid cutout buffer for crisp opaque needle, pivot cap, Aux Gauges & EQ bars
        VertexConsumer solidVc = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        // Precision two-tone diamond azimuth pointer + machined copper center pivot cap
        double needleAng = p.targetAzimuthRad + Math.sin(p.timeSec * 3.0) * 0.018;
        Vec3 dirFwd = basis.rightVec().scale(Math.sin(needleAng)).add(basis.forwardVec().scale(Math.cos(needleAng)));
        Vec3 dirSide = basis.rightVec().scale(Math.cos(needleAng)).subtract(basis.forwardVec().scale(Math.sin(needleAng)));
        Vec3 tip = compCtr.add(dirFwd.scale(0.056)).add(0.0, 0.0042, 0.0);
        Vec3 tail = compCtr.subtract(dirFwd.scale(0.024)).add(0.0, 0.0036, 0.0);
        Vec3 wL = compCtr.subtract(dirSide.scale(0.0075)).add(0.0, 0.0042, 0.0);
        Vec3 wR = compCtr.add(dirSide.scale(0.0075)).add(0.0, 0.0042, 0.0);
        int needleCol = p.armed ? 0xFFEF4444 : 0xFFF5B73B;
        emitQuad(poseStack, solidVc, tip, wL, compCtr.add(0.0, 0.0042, 0.0), wR, needleCol, 0f, 0f, 1f, 1f);
        emitQuad(poseStack, solidVc, compCtr.add(0.0, 0.0038, 0.0), wL, tail, wR, 0xFF475569, 0f, 0f, 1f, 1f);
        // Machined copper center pivot cap
        Vec3 capR = basis.rightVec().scale(0.0065);
        Vec3 capF = basis.forwardVec().scale(0.0065);
        Vec3 capC = compCtr.add(0.0, 0.0052, 0.0);
        emitQuad(poseStack, solidVc,
                capC.subtract(capR).add(capF), capC.subtract(capR).subtract(capF),
                capC.add(capR).subtract(capF), capC.add(capR).add(capF),
                0xFFD4925A, 0f, 0f, 1f, 1f);

        // 2. Left Elbow Aux Gauges (bu = -0.64, bv = -0.04, yaw = +22.5 deg, local ly = 0.19)
        // Aligned dead-center inside the 3 clean dark recessed meter channels of orbital_console_aux_gauges.png
        double lYaw = Math.toRadians(22.5);
        double lcU = ConsoleHubLayout.wingLocalToU(-0.64, 22.5, 0.0, 0.19);
        double lcV = ConsoleHubLayout.wingLocalToV(-0.04, 22.5, 0.0, 0.19);
        Vec3 lRight = basis.rightVec().scale(Math.cos(lYaw)).add(basis.forwardVec().scale(Math.sin(lYaw)));
        Vec3 lFwd = basis.forwardVec().scale(Math.cos(lYaw)).subtract(basis.rightVec().scale(Math.sin(lYaw)));
        Vec3 auxCtr = basis.worldPoint(lcU, lcV, podTopY + 0.002).subtract(refOrigin);
        double[] barVals = {
                Mth.clamp(p.powerNorm, 0.16, 1.0),
                p.remoteLinked ? (0.72 + 0.22 * Math.sin(p.timeSec * 3.1)) : 0.18,
                p.armed ? (0.84 + 0.14 * Math.sin(p.timeSec * 6.2)) : (0.36 + 0.14 * Math.cos(p.timeSec * 1.9))
        };
        int[] barCols = {
                0xFF38BDF8,
                p.remoteLinked ? 0xFF10B981 : 0xFFF59E0B,
                p.armed ? 0xFFEF4444 : 0xFF7DD3FC
        };
        int[] capCols = {
                0xFFE0F2FE,
                p.remoteLinked ? 0xFFA7F3D0 : 0xFFFDE68A,
                p.armed ? 0xFFFECACA : 0xFFE0F2FE
        };
        for (int bIdx = 0; bIdx < 3; bIdx++) {
            double bx = -0.044 + bIdx * 0.044;
            double barBot = -0.052;
            double fillLen = 0.114 * barVals[bIdx];
            double barTop = barBot + fillLen;
            Vec3 b0 = auxCtr.add(lRight.scale(bx - 0.0095)).add(lFwd.scale(barBot));
            Vec3 b1 = auxCtr.add(lRight.scale(bx + 0.0095)).add(lFwd.scale(barBot));
            Vec3 b2 = auxCtr.add(lRight.scale(bx + 0.0095)).add(lFwd.scale(barTop));
            Vec3 b3 = auxCtr.add(lRight.scale(bx - 0.0095)).add(lFwd.scale(barTop));
            emitQuad(poseStack, solidVc, b3, b0, b1, b2, barCols[bIdx], 0f, 0f, 1f, 1f);
            // Crisp bright peak-hold LED cap along the top edge of each live bar
            double capStart = Math.max(barBot, barTop - 0.008);
            Vec3 c0 = auxCtr.add(lRight.scale(bx - 0.0095)).add(lFwd.scale(capStart)).add(0.0, 0.0008, 0.0);
            Vec3 c1 = auxCtr.add(lRight.scale(bx + 0.0095)).add(lFwd.scale(capStart)).add(0.0, 0.0008, 0.0);
            Vec3 c2 = auxCtr.add(lRight.scale(bx + 0.0095)).add(lFwd.scale(barTop)).add(0.0, 0.0008, 0.0);
            Vec3 c3 = auxCtr.add(lRight.scale(bx - 0.0095)).add(lFwd.scale(barTop)).add(0.0, 0.0008, 0.0);
            emitQuad(poseStack, solidVc, c3, c0, c1, c2, capCols[bIdx], 0f, 0f, 1f, 1f);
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
        double w = Math.abs(px1 - px0);
        double h = Math.abs(py1 - py0);
        double t = 0.0055;
        double armX = Math.min(0.055, w * 0.24);
        double armY = Math.min(0.055, h * 0.24);
        VertexConsumer vc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        int fillCol = (0x14 << 24) | (argb & 0x00FFFFFF);
        int rimCol = (0xCC << 24) | (argb & 0x00FFFFFF);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0 + t, py0 + t, px1 - t, py1 - t, lift, fillCol, 0f, 0f, 1f, 1f);
        double l2 = lift + 0.0018;
        // Top-Left corner L-bracket
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0, py1 - t, px0 + armX, py1, l2, rimCol, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0, py1 - armY, px0 + t, py1 - t, l2, rimCol, 0f, 0f, 1f, 1f);
        // Top-Right corner L-bracket
        drawPanelQuad(poseStack, vc, refOrigin, deck, px1 - armX, py1 - t, px1, py1, l2, rimCol, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px1 - t, py1 - armY, px1, py1 - t, l2, rimCol, 0f, 0f, 1f, 1f);
        // Bottom-Left corner L-bracket
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0, py0, px0 + armX, py0 + t, l2, rimCol, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px0, py0 + t, px0 + t, py0 + armY, l2, rimCol, 0f, 0f, 1f, 1f);
        // Bottom-Right corner L-bracket
        drawPanelQuad(poseStack, vc, refOrigin, deck, px1 - armX, py0, px1, py0 + t, l2, rimCol, 0f, 0f, 1f, 1f);
        drawPanelQuad(poseStack, vc, refOrigin, deck, px1 - t, py0 + t, px1, py0 + armY, l2, rimCol, 0f, 0f, 1f, 1f);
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

    /**
     * Renders living v2 ambient console hardware (LOD-guarded by caller at 24 blocks):
     * - Spinning 3-blade cooling exhaust fans + alpha motion-blur disc inside twin rear exhaust bays
     * - Counter-rotating optical Fresnel emitter rings hovering above main projector towers
     * - Sequential chasing perimeter LED nodes along both wing edges (with 1.2s boot cascade & armed heartbeat)
     * - Rotating armed tower alert beacons + subtle breathing wing pier hydraulic collar accents
     */
    public static void drawAmbientHardwareV2(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            boolean linked,
            boolean armed,
            double timeSec,
            float fanAngle,
            float powerUp
    ) {
        VertexConsumer vc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
        double hb = armed ? ConsoleMotion.heartbeat(timeSec) : 0.0;
        int accentRgb = armed ? 0xEF4444 : (linked ? 0x22C55E : 0x38BDF8);

        // 1. Twin Rear Exhaust Cooling Fans (3 spinning metallic blades + radial motion-blur sheen)
        Vec3 rVec = basis.rightVec();
        Vec3 uVec = new Vec3(0.0, 1.0, 0.0);
        int bladeCol = armed ? 0xE0C8D4E0 : 0xD89FB0C4;
        int hubCol = 0xFFCC8B52;
        int blurCol = ((int) (46 + 44 * (armed ? hb : 0.35)) << 24) | accentRgb;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 center = basis.worldPoint(side * 0.58, 0.658, 0.45).subtract(refOrigin);
            double spin = side > 0 ? fanAngle : -fanAngle;
            double rBlur = 0.092;
            for (int b = 0; b < 3; b++) {
                double a = spin + b * (Math.PI * 2.0 / 3.0);
                double ca = Math.cos(a), sa = Math.sin(a);
                double px = -sa * 0.022, py = ca * 0.022;
                Vec3 pIn = center.add(rVec.scale(ca * 0.018)).add(uVec.scale(sa * 0.018));
                Vec3 pOut = center.add(rVec.scale(ca * rBlur)).add(uVec.scale(sa * rBlur));
                Vec3 perp = rVec.scale(px).add(uVec.scale(py));
                emitQuad(poseStack, vc,
                        pIn.subtract(perp.scale(0.5)), pOut.subtract(perp),
                        pOut.add(perp), pIn.add(perp.scale(0.5)),
                        bladeCol, 0f, 0f, 1f, 1f);
                double aTrail = a - (side > 0 ? 0.38 : -0.38);
                Vec3 pTrail = center.add(rVec.scale(Math.cos(aTrail) * rBlur * 0.92))
                        .add(uVec.scale(Math.sin(aTrail) * rBlur * 0.92));
                emitQuad(poseStack, vc, pIn, pOut, pTrail, pIn, blurCol, 0f, 0f, 1f, 1f);
            }
            double hr = 0.024;
            emitQuad(poseStack, vc,
                    center.add(rVec.scale(-hr)).add(uVec.scale(hr)),
                    center.add(rVec.scale(-hr)).add(uVec.scale(-hr)),
                    center.add(rVec.scale(hr)).add(uVec.scale(-hr)),
                    center.add(rVec.scale(hr)).add(uVec.scale(hr)),
                    hubCol, 0f, 0f, 1f, 1f);
        }

        // 2. Counter-Rotating Optical Fresnel Holographic Rings atop Twin Main Projector Towers
        int ringRgb = armed ? 0xF59E0B : accentRgb;
        int ringAlpha = (int) (130 + 70 * (armed ? hb : (0.5 + 0.5 * Math.sin(timeSec * 2.0))));
        int fresnelCol = (Mth.clamp(ringAlpha, 40, 225) << 24) | ringRgb;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 lensPos = basis.worldPoint(side * 0.76, 0.44, 1.318).subtract(refOrigin);
            drawSegmentedDeckRing(poseStack, vc, lensPos, basis, 0.056, 0.072, fresnelCol, 6, side * timeSec * 1.35);
            if (armed) {
                double ba = timeSec * 4.4 * side;
                Vec3 bDir = basis.rightVec().scale(Math.cos(ba) * 0.095).add(basis.forwardVec().scale(Math.sin(ba) * 0.095));
                Vec3 bPerp = basis.rightVec().scale(-Math.sin(ba) * 0.016).add(basis.forwardVec().scale(Math.cos(ba) * 0.016));
                Vec3 bCenter = lensPos.add(0.0, 0.022, 0.0);
                int bCol = ((int) (165 + 85 * hb) << 24) | 0xFF3B3B;
                emitQuad(poseStack, vc,
                        bCenter.subtract(bDir).subtract(bPerp), bCenter.add(bDir).subtract(bPerp),
                        bCenter.add(bDir).add(bPerp), bCenter.subtract(bDir).add(bPerp),
                        bCol, 0f, 0f, 1f, 1f);
            }
        }

        // 3. Sequential Chasing Perimeter Light Nodes + 1.2s Boot Cascade along Left & Right Wing Edges
        double bootVis = ConsoleMotion.easeOutCubic(Math.max(powerUp, linked ? 0.65 : 0.35));
        double chasePhase = timeSec * (armed ? 0.95 : (linked ? 0.52 : 0.28));
        PanelPlane[] wings = {ConsoleHubLayout.deskLeftPanel(basis), ConsoleHubLayout.deskRightPanel(basis)};
        for (int w = 0; w < 2; w++) {
            PanelPlane wp = wings[w];
            double edgeLx = (w == 0) ? -0.437 : 0.437;
            int nodeRgb = (w == 1 && !armed) ? 0xA855F7 : accentRgb;
            for (int n = 0; n < 6; n++) {
                double cascadeGate = Mth.clamp((bootVis * 6.0 - n), 0.0, 1.0);
                if (cascadeGate <= 0.02) {
                    continue;
                }
                double c = ConsoleMotion.chase(chasePhase, n, 6, 0.30);
                double intensity = (0.28 + 0.72 * c) * cascadeGate * (armed ? (0.55 + 0.45 * hb) : 1.0);
                int na = Mth.clamp((int) (intensity * 230.0), 0, 240);
                if (na < 14) {
                    continue;
                }
                double ly = -0.26 + n * 0.104;
                drawPanelQuad(poseStack, vc, refOrigin, wp,
                        edgeLx - 0.011, ly - 0.024, edgeLx + 0.011, ly + 0.024,
                        0.032, (na << 24) | nodeRgb, 0f, 0f, 1f, 1f);
            }
        }

        // 4. Subtle Breathing Hydraulic Piston Telemetry Pips on Twin Wing Piers
        double breathY = ConsoleMotion.smoothNoise(timeSec * 1.4) * 0.009;
        int pipCol = ((int) (130 + 60 * Math.abs(Math.sin(timeSec * 1.5))) << 24) | accentRgb;
        for (int w = 0; w < 2; w++) {
            double sgn = (w == 0) ? -1.0 : 1.0;
            Vec3 pPos = basis.worldPoint(sgn * 1.04, -0.34, 0.45 + breathY).subtract(refOrigin);
            Vec3 pr = basis.rightVec().scale(0.024);
            Vec3 pu = new Vec3(0.0, 0.016, 0.0);
            emitQuad(poseStack, vc,
                    pPos.subtract(pr).add(pu), pPos.subtract(pr).subtract(pu),
                    pPos.add(pr).subtract(pu), pPos.add(pr).add(pu),
                    pipCol, 0f, 0f, 1f, 1f);
        }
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
        Vec3 fTl = plane.panelPoint(px0, py1, lift1).subtract(refOrigin);
        Vec3 fBl = plane.panelPoint(px0, py0, lift1).subtract(refOrigin);
        Vec3 fBr = plane.panelPoint(px1, py0, lift1).subtract(refOrigin);
        Vec3 fTr = plane.panelPoint(px1, py1, lift1).subtract(refOrigin);
        emitQuadShaded(poseStack, vc, fTl, fBl, fBr, fTr, argb, 0f, 0f, 1f, 1f);
        if (lift1 - lift0 > 0.0005) {
            Vec3 bTl = plane.panelPoint(px0, py1, lift0).subtract(refOrigin);
            Vec3 bBl = plane.panelPoint(px0, py0, lift0).subtract(refOrigin);
            Vec3 bBr = plane.panelPoint(px1, py0, lift0).subtract(refOrigin);
            Vec3 bTr = plane.panelPoint(px1, py1, lift0).subtract(refOrigin);
            emitQuadShaded(poseStack, vc, bBl, bBr, fBr, fBl, argb, 0f, 0f, 1f, 1f);
            emitQuadShaded(poseStack, vc, fTl, fTr, bTr, bTl, argb, 0f, 0f, 1f, 1f);
            emitQuadShaded(poseStack, vc, bTl, bBl, fBl, fTl, argb, 0f, 0f, 1f, 1f);
            emitQuadShaded(poseStack, vc, fBr, bBr, bTr, fTr, argb, 0f, 0f, 1f, 1f);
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
        Vec3 fTl = plane.panelPoint(px0, py1, lift1).subtract(refOrigin);
        Vec3 fBl = plane.panelPoint(px0, py0, lift1).subtract(refOrigin);
        Vec3 fBr = plane.panelPoint(px1, py0, lift1).subtract(refOrigin);
        Vec3 fTr = plane.panelPoint(px1, py1, lift1).subtract(refOrigin);

        emitQuadShaded(poseStack, vc, fTl, fBl, fBr, fTr, argb, u0, v0, u1, v1);

        if (lift1 - lift0 > 0.0005) {
            Vec3 bTl = plane.panelPoint(px0, py1, lift0).subtract(refOrigin);
            Vec3 bBl = plane.panelPoint(px0, py0, lift0).subtract(refOrigin);
            Vec3 bBr = plane.panelPoint(px1, py0, lift0).subtract(refOrigin);
            Vec3 bTr = plane.panelPoint(px1, py1, lift0).subtract(refOrigin);

            emitQuadShaded(poseStack, vc, bBl, bBr, fBr, fBl, argb, u0, v0, u1, v1);
            emitQuadShaded(poseStack, vc, fTl, fTr, bTr, bTl, argb, u0, v0, u1, v1);
            emitQuadShaded(poseStack, vc, bTl, bBl, fBl, fTl, argb, u0, v0, u1, v1);
            emitQuadShaded(poseStack, vc, fBr, bBr, bTr, fTr, argb, u0, v0, u1, v1);
            emitQuadShaded(poseStack, vc, bTr, bBr, bBl, bTl, argb, u0, v0, u1, v1);

            // Subtle machined top-edge specular catchlight rail on raised physical controls (v2 anti-plastic!)
            double wSpan = Math.abs(px1 - px0);
            double hSpan = Math.abs(py1 - py0);
            if (wSpan > 0.025 && hSpan > 0.025 && (lift1 - lift0) >= 0.008) {
                int a = (argb >>> 24) & 0xFF;
                if (a >= 200) {
                    int rimCol = (0x52 << 24) | 0xE2F0FF;
                    double rimW = Math.min(0.004, Math.min(wSpan, hSpan) * 0.08);
                    double rimLift = lift1 + 0.0006;
                    VertexConsumer rimVc = buffer.getBuffer(holoTranslucent(WHITE_TEX));
                    drawPanelQuad(poseStack, rimVc, refOrigin, plane,
                            px0, py1 - rimW, px1, py1, rimLift, rimCol, 0f, 0f, 1f, 1f);
                    drawPanelQuad(poseStack, rimVc, refOrigin, plane,
                            px0, py0, px0 + rimW, py1 - rimW, rimLift, rimCol, 0f, 0f, 1f, 1f);
                }
            }
        }
    }

    private static void emitQuadShaded(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 tl, Vec3 bl, Vec3 br, Vec3 tr,
            int argb,
            float uMin, float vTop, float uMax, float vBot
    ) {
        Vec3 n = bl.subtract(tl).cross(br.subtract(tl));
        float shade = ConsoleMotion.mcFaceShade(n.x, n.y, n.z);
        emitQuad(poseStack, vc, tl, bl, br, tr, ConsoleMotion.shadeArgb(argb, shade), uMin, vTop, uMax, vBot);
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
        vc.addVertex(mat, (float) tl.x, (float) tl.y, (float) tl.z).setColor(r, g, b, a).setUv(uMin, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(mat, (float) bl.x, (float) bl.y, (float) bl.z).setColor(r, g, b, a).setUv(uMin, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(mat, (float) br.x, (float) br.y, (float) br.z).setColor(r, g, b, a).setUv(uMax, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(mat, (float) tr.x, (float) tr.y, (float) tr.z).setColor(r, g, b, a).setUv(uMax, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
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
        vc.addVertex(mat, (float) tl.x, (float) tl.y, (float) tl.z).setColor(rt, gt, bt, at).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(mat, (float) bl.x, (float) bl.y, (float) bl.z).setColor(rb, gb, bb, ab).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(mat, (float) br.x, (float) br.y, (float) br.z).setColor(rb, gb, bb, ab).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
        vc.addVertex(mat, (float) tr.x, (float) tr.y, (float) tr.z).setColor(rt, gt, bt, at).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
    }
}

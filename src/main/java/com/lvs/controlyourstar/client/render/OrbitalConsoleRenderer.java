package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.ClientConsoleState;
import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import com.lvs.controlyourstar.client.render.ConsoleHubLayout.ConsoleBasis;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.CenterHitKind;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHit;
import com.lvs.controlyourstar.client.render.WhiteSpaceLayout.RightHitKind;
import com.lvs.controlyourstar.compat.cinematic.CinematicCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * In-world 3D BlockEntityRenderer for the 2-Tier Orbital Command Console:
 * - Twin holographic emitter cones projecting upward from the rear pylons
 * - Curved 3-Wing Retina SaoUi WhiteSpace Hub above the console
 * - Sleek machined lower Physical Deck hardware
 */
public class OrbitalConsoleRenderer implements BlockEntityRenderer<OrbitalConsoleBlockEntity, OrbitalConsoleRenderer.ConsoleRenderState> {
    public static final class ConsoleRenderState extends BlockEntityRenderState {
        public @Nullable OrbitalConsoleBlockEntity blockEntity;
        public float partialTick;
        public final ItemStackRenderState dockedRemoteState = new ItemStackRenderState();
    }

    public OrbitalConsoleRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public ConsoleRenderState createRenderState() {
        return new ConsoleRenderState();
    }

    @Override
    public void extractRenderState(
            OrbitalConsoleBlockEntity be,
            ConsoleRenderState renderState,
            float partialTick,
            Vec3 cameraPosition,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(be, renderState, partialTick, cameraPosition, crumblingOverlay);
        renderState.blockEntity = be;
        renderState.partialTick = partialTick;
        ItemStack stackToRender = be.getDockedRemote();
        if (stackToRender.isEmpty()) {
            SupercomputerAnimState.Entry anim = SupercomputerAnimState.getOrCreate(be.getBlockPos());
            if (anim.dockEjectTimer > 0 && !anim.cachedRemote.isEmpty()) {
                stackToRender = anim.cachedRemote;
            }
        }
        if (!stackToRender.isEmpty()) {
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(
                    renderState.dockedRemoteState,
                    stackToRender,
                    ItemDisplayContext.FIXED,
                    be.getLevel(),
                    null,
                    0
            );
        } else {
            renderState.dockedRemoteState.clear();
        }
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void submit(
            ConsoleRenderState renderState,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        OrbitalConsoleBlockEntity be = renderState.blockEntity;
        if (be == null || be.isRemoved()) {
            return;
        }
        SubmitBufferSource submitBuffer = new SubmitBufferSource();
        renderInternal(be, renderState.partialTick, poseStack, submitBuffer, collector, renderState.dockedRemoteState, renderState.lightCoords);
        submitBuffer.flushTo(collector);
    }

    private void renderInternal(
            OrbitalConsoleBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            SubmitNodeCollector collector,
            ItemStackRenderState dockedRemoteState,
            int packedLight
    ) {
        BlockPos pos = be.getBlockPos();
        BlockState state = be.getBlockState();
        Direction facing = state.hasProperty(OrbitalConsoleBlock.FACING)
                ? state.getValue(OrbitalConsoleBlock.FACING)
                : Direction.NORTH;
        boolean linked = state.hasProperty(OrbitalConsoleBlock.LINKED) && state.getValue(OrbitalConsoleBlock.LINKED);
        boolean armed = (state.hasProperty(OrbitalConsoleBlock.ARMED) && state.getValue(OrbitalConsoleBlock.ARMED)) || be.isArmed();
        boolean cinematicOwnsDesk = CinematicCompat.isSceneAt(pos);
        double timeSec = (be.getLevel() != null ? (be.getLevel().getGameTime() + partialTick) : 0.0) / 20.0;

        ConsoleBasis basis = ConsoleHubLayout.computeBasis(pos, facing);
        Vec3 refOrigin = Vec3.atLowerCornerOf(pos);

        ItemStack remote = be.getDockedRemote();
        boolean hasRemote = !remote.isEmpty();
        boolean remoteLinked = linked || hasRemote;
        SupercomputerAnimState.observeRemoteState(pos, remoteLinked, true);
        SupercomputerAnimState.Entry anim = SupercomputerAnimState.getOrCreate(pos);
        float uplinkIntensity = ClientLaunchCutscene.getUplinkBeamIntensity(pos, partialTick);

        float dockAnim = SupercomputerAnimState.lerpDockAnim(anim, partialTick);
        float dockBayOpen = SupercomputerAnimState.lerpDockBayEased(anim, partialTick);
        float dockInsertProg = SupercomputerAnimState.getDockInsertProgress(anim, partialTick);
        float gravHatchAnim = SupercomputerAnimState.lerpGravHatchAnim(anim, partialTick);
        float abortPressAnim = SupercomputerAnimState.lerpAbortPressAnim(anim, partialTick);
        float keypadPressAnim = SupercomputerAnimState.lerpKeypadPressAnim(anim, partialTick);
        float rearPressAnim = SupercomputerAnimState.lerpRearPressAnim(anim, partialTick);
        float bootSweep = SupercomputerAnimState.lerpBootSweep(anim, partialTick);
        float coreAngle = SupercomputerAnimState.lerpCoreAngle(anim, partialTick);
        float ventOpen = SupercomputerAnimState.lerpVentOpen(anim, partialTick);
        float shockwaveProg = SupercomputerAnimState.lerpShockwaveProg(anim, partialTick);
        float fanAngle = SupercomputerAnimState.lerpFanAngle(anim, partialTick);
        float powerUp = SupercomputerAnimState.lerpPowerUp(anim, partialTick);

        Minecraft mcLod = Minecraft.getInstance();
        double distSq = (mcLod != null && mcLod.player != null)
                ? mcLod.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                : 0.0;
        boolean withinAmbientLod = distSq <= 576.0;
        boolean withinDetailLod = distSq <= 1024.0;

        if (cinematicOwnsDesk) {
            HubRenderHelper.drawProjectorBeams(poseStack, buffer, refOrigin, basis, remoteLinked, armed, timeSec);
            HubRenderHelper.drawSupercomputerCoreAndVents(
                    poseStack, buffer, refOrigin, basis,
                    remoteLinked, armed, dockAnim, coreAngle, ventOpen, uplinkIntensity
            );
            if (withinAmbientLod) {
                HubRenderHelper.drawAmbientHardwareV2(
                        poseStack, buffer, refOrigin, basis, remoteLinked, armed, timeSec, fanAngle, powerUp
                );
            }
            return;
        }

        boolean hasActiveStrikes = !ClientConsoleState.getActiveStrikes().isEmpty();
        OrbitalConsoleScreen activeScreen = OrbitalConsoleScreen.getActiveFor(pos);
        if (activeScreen != null) {
            ItemStack activeRemote = activeScreen.getDockedRemoteStack();
            if (activeRemote.isEmpty()) {
                activeRemote = remote;
            }
            boolean activeRemoteOk = TssBridge.isStellarRemote(activeRemote);
            boolean activeArmed = activeScreen.isArmed();
            boolean gravPending = activeScreen.isGravitiaConfirmPending();
            SupercomputerAnimState.observeConsoleContext(
                    pos, activeArmed, ClientConsoleState.isAllowGravitia(),
                    activeScreen.isHoverDock(), activeScreen.isHoverGrav(), gravPending, activeRemote
            );
            boolean launchIsGrav = SupercomputerAnimState.isActiveLaunchGravitia();
            double launchAnim = activeScreen.getLaunchPressAnim(partialTick);
            double smoothArmAnim = activeScreen.getArmAnim(partialTick);
            float cutscenePress = ClientLaunchCutscene.getButtonPressProgress(pos, partialTick);
            double effectiveLaunchPress = Math.max(launchIsGrav ? 0.0 : launchAnim, launchIsGrav ? 0.0 : cutscenePress);
            double effectiveGravPress = Math.max(launchIsGrav ? launchAnim : 0.0, launchIsGrav ? cutscenePress : 0.0);

            TssBridge.SkillMetadata activeSk = ClientConsoleState.findSkillByIndex(activeScreen.getSelectedSkillIndex());
            double activePowerNorm = activeSk != null ? activeSk.powerPosition(activeScreen.getPower()) : 0.5;
            int activeSkillCol = activeSk != null
                    ? ClientRimulibIntegration.resolveSkillColor(activeSk.index(), activeSk.color())
                    : 0x38BDF8;
            double activeAzimuth = computeTargetAzimuthRad(basis, pos, activeScreen.getTargetX(), activeScreen.getTargetZ());

            HubRenderHelper.DeckAnimParams deckParams = new HubRenderHelper.DeckAnimParams(
                    activeRemoteOk, activeArmed, ClientConsoleState.isAllowGravitia(),
                    activeScreen.isHoverDock(), activeScreen.isHoverSafe(), activeScreen.isHoverLaunch(),
                    activeScreen.isHoverAbort(), activeScreen.isHoverGrav(), activeScreen.isHoverKeypad(),
                    activeScreen.isHoverPlasma(), activeScreen.isHoverJog(), gravPending, hasActiveStrikes,
                    smoothArmAnim, effectiveLaunchPress, effectiveGravPress,
                    activeScreen.getJogWheelAngle(),
                    dockAnim, dockBayOpen, dockInsertProg,
                    gravHatchAnim, abortPressAnim, keypadPressAnim,
                    shockwaveProg, anim.shockwaveIsGravitia, timeSec, false,
                    activeAzimuth, activePowerNorm, activeSkillCol, activeScreen.getOmegaStage()
            );
            HubRenderHelper.drawPhysicalDeckHardware(poseStack, buffer, refOrigin, basis, deckParams);
            HubRenderHelper.drawRearSwitchboardHardware(poseStack, buffer, refOrigin, basis,
                    new HubRenderHelper.RearSwitchState(
                            activeScreen.isLive3DMode(),
                            activeScreen.isBreakBlocks(),
                            activeScreen.isEraseAll(),
                            activeSk == null || activeSk.erasureAllowed(),
                            activeScreen.isFilmsForAll(),
                            ClientRimulibIntegration.isConsoleCutscenesEnabled(),
                            activeScreen.getHoveredRearIndex(),
                            rearPressAnim,
                            anim.rearPressU,
                            anim.rearPressV,
                            timeSec
                    ));

            renderDockedRemoteItem(poseStack, collector, dockedRemoteState, refOrigin, basis, facing, activeRemote, be, anim, dockBayOpen, partialTick);

            activeScreen.requestActiveRendererFeed();
            WhiteSpaceHubPanels.requestUpdate(activeScreen.buildPanelSnapshot(timeSec), true, distSq);

            HubRenderHelper.drawHubPanelsFromFbo(
                    poseStack, buffer, refOrigin, basis,
                    ClientConsoleState.getSkills(),
                    activeScreen.getSelectedSkillIndex(),
                    activeScreen.getHoverSkillSlot(),
                    activeScreen.getCardHoverSprings(),
                    activeArmed,
                    bootSweep,
                    activeRemoteOk,
                    activeScreen.getSkillScrollOffset(),
                    false
            );

            // Render non-depth-writing translucent overlays strictly after the 3-wing screens
            HubRenderHelper.drawPhysicalDeckOverlayGlass(
                    poseStack, buffer, refOrigin, basis, smoothArmAnim, activeScreen.isHoverLaunch()
            );
            HubRenderHelper.drawProjectorBeams(poseStack, buffer, refOrigin, basis, activeRemoteOk, activeArmed, timeSec);
            HubRenderHelper.drawSupercomputerCoreAndVents(
                    poseStack, buffer, refOrigin, basis,
                    activeRemoteOk, activeArmed, dockAnim, coreAngle, ventOpen, uplinkIntensity
            );
            HubRenderHelper.drawAmbientHardwareV2(
                    poseStack, buffer, refOrigin, basis, activeRemoteOk, activeArmed, timeSec, fanAngle, powerUp
            );
            renderInteractiveArmIfActive(poseStack, buffer, refOrigin, basis, pos, partialTick, anim, packedLight);
            return;
        }

        // 1. Physical Lower Deck Hardware (out-of-screen world render)
        SupercomputerAnimState.observeConsoleContext(
                pos, armed, ClientConsoleState.isAllowGravitia(),
                false, false, false, remote
        );
        boolean launchIsGrav = SupercomputerAnimState.isActiveLaunchGravitia();
        float worldArmAnim = SupercomputerAnimState.lerpWorldArmAnim(anim, partialTick);
        float pressProgress = ClientLaunchCutscene.getButtonPressProgress(pos, partialTick);
        TssBridge.SkillMetadata worldSk = ClientConsoleState.findSkillByIndex(be.getSelectedSkillIndex());
        double worldPowerNorm = worldSk != null ? worldSk.powerPosition(be.getPower()) : 0.5;
        double worldJogAngle = (worldPowerNorm - 0.5) * Math.PI * 1.65;
        int worldSkillCol = worldSk != null
                ? ClientRimulibIntegration.resolveSkillColor(worldSk.index(), worldSk.color())
                : 0x38BDF8;
        double worldAzimuth = computeTargetAzimuthRad(basis, pos, be.getTargetX(), be.getTargetZ());

        if (withinDetailLod) {
            HubRenderHelper.DeckAnimParams worldDeckParams = new HubRenderHelper.DeckAnimParams(
                    remoteLinked, armed, ClientConsoleState.isAllowGravitia(),
                    false, false, false, false, false, false, false, false,
                    false, hasActiveStrikes,
                    worldArmAnim, launchIsGrav ? 0.0 : pressProgress, launchIsGrav ? pressProgress : 0.0,
                    worldJogAngle,
                    dockAnim, dockBayOpen, dockInsertProg,
                    gravHatchAnim, abortPressAnim, keypadPressAnim,
                    shockwaveProg, anim.shockwaveIsGravitia, timeSec, false,
                    worldAzimuth, worldPowerNorm, worldSkillCol, anim.ctxOmegaStep
            );
            HubRenderHelper.drawPhysicalDeckHardware(poseStack, buffer, refOrigin, basis, worldDeckParams);
            HubRenderHelper.drawRearSwitchboardHardware(poseStack, buffer, refOrigin, basis,
                    new HubRenderHelper.RearSwitchState(
                            false,
                            be.isBreakBlocks(),
                            be.isEraseAll(),
                            worldSk == null || worldSk.erasureAllowed(),
                            be.isFilmsForAll(),
                            ClientRimulibIntegration.isConsoleCutscenesEnabled(),
                            -1,
                            rearPressAnim,
                            anim.rearPressU,
                            anim.rearPressV,
                            timeSec
                    ));
        }

        renderDockedRemoteItem(poseStack, collector, dockedRemoteState, refOrigin, basis, facing, remote, be, anim, dockBayOpen, partialTick);

        // 2. Idle in-world hologram uses 60 FPS 2D heightmap cache (zero 3D PIP GPU drain)
        if (withinAmbientLod) {
            LiveTacticalMapRenderer.requestUpdate(pos, be.getTargetX(), be.getTargetZ());
            WhiteSpaceHubPanels.requestUpdate(new WhiteSpaceHubPanels.PanelStateSnapshot(
                    pos,
                    be,
                    be.getTargetX(),
                    be.getTargetY(),
                    be.getTargetZ(),
                    be.isAutoSurfaceY(),
                    be.getSelectedSkillIndex(),
                    be.getPower(),
                    be.getDamage(),
                    be.getSpeed(),
                    remoteLinked,
                    armed,
                    be.isBreakBlocks(),
                    be.isEraseAll(),
                    ClientConsoleState.isAllowGravitia(),
                    false,
                    be.getTargetX(),
                    be.getTargetZ(),
                    2,
                    false,
                    0, 64, 0,
                    false,
                    -1,
                    CenterHitKind.NONE,
                    new RightHit(RightHitKind.NONE, -1),
                    0,
                    timeSec,
                    true,
                    be.getTargetX() + ", " + (be.isAutoSurfaceY() ? "AUTO" : be.getTargetY()) + ", " + be.getTargetZ(),
                    0.0f,
                    be.getWidth(),
                    be.getColor(),
                    be.isFilmsForAll(),
                    ClientRimulibIntegration.isConsoleCutscenesEnabled(),
                    0
            ), false, distSq);
        }

        List<TssBridge.SkillMetadata> skills = ClientConsoleState.getSkills();
        HubRenderHelper.drawHubPanelsFromFbo(
                poseStack, buffer, refOrigin, basis,
                skills, be.getSelectedSkillIndex(), -1, null, armed, bootSweep, remoteLinked, 0, true
        );

        if (withinDetailLod) {
            HubRenderHelper.drawPhysicalDeckOverlayGlass(
                    poseStack, buffer, refOrigin, basis, worldArmAnim, false
            );
        }
        HubRenderHelper.drawProjectorBeams(poseStack, buffer, refOrigin, basis, remoteLinked, armed, timeSec);
        HubRenderHelper.drawSupercomputerCoreAndVents(
                poseStack, buffer, refOrigin, basis,
                remoteLinked, armed, dockAnim, coreAngle, ventOpen, uplinkIntensity
        );
        if (withinAmbientLod) {
            HubRenderHelper.drawAmbientHardwareV2(
                    poseStack, buffer, refOrigin, basis, remoteLinked, armed, timeSec, fanAngle, powerUp
            );
        }
        renderInteractiveArmIfActive(poseStack, buffer, refOrigin, basis, pos, partialTick, anim, packedLight);
    }

    private static void renderInteractiveArmIfActive(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 refOrigin,
            ConsoleBasis basis,
            BlockPos pos,
            float partialTick,
            SupercomputerAnimState.Entry anim,
            int packedLight
    ) {
        if (ClientLaunchCutscene.isPressPhaseActive()) {
            // Shot 1 (0..12t): only real LocalPlayer is visible lowering hand;
            // Shot 2 (12..26t): draw close-up player forearm physically descending & pressing the button from the left-side angle!
            float shot2Prog = ClientLaunchCutscene.getPressShot2ArmProgress(pos, partialTick);
            if (shot2Prog >= 0.0f) {
                boolean isGrav = SupercomputerAnimState.isActiveLaunchGravitia();
                double btnU = isGrav ? ConsoleHubLayout.GRAV_U : ConsoleHubLayout.LAUNCH_U;
                double btnV = isGrav ? ConsoleHubLayout.GRAV_V : ConsoleHubLayout.LAUNCH_V;
                HubRenderHelper.drawLaunchCutscenePressArm(poseStack, buffer, refOrigin, basis, btnU, btnV, shot2Prog, packedLight);
            }
            return;
        }
        if (ConsoleHandRig.isActiveFor(pos)) {
            ConsoleHandRig.HandPose pose = ConsoleHandRig.stepAndComputePose(
                    pos, basis, refOrigin,
                    OrbitalConsoleScreen.getLiveCamEye(),
                    OrbitalConsoleScreen.getLiveCamLook(),
                    OrbitalConsoleScreen.getLiveCamFov(),
                    OrbitalConsoleScreen.getLiveCamAspect()
            );
            if (pose != null) {
                HubRenderHelper.drawArticulatedPlayerArms(poseStack, buffer, basis, pose, packedLight);
            }
            return;
        }
        float handProg = SupercomputerAnimState.getHandProgress(anim, partialTick);
        if (handProg < 0.0f || anim.handAction == SupercomputerAnimState.HandAction.NONE) {
            return;
        }
        double targetU;
        double targetV;
        double targetY = ConsoleHubLayout.DECK_Y + 0.05;
        switch (anim.handAction) {
            case DOCK_INSERT, DOCK_REMOVE -> {
                targetU = ConsoleHubLayout.DOCK_U;
                targetV = ConsoleHubLayout.DOCK_V;
                targetY = ConsoleHubLayout.DECK_Y + 0.04;
            }
            case FLIP_SAFETY -> {
                targetU = ConsoleHubLayout.SAFE_U;
                targetV = ConsoleHubLayout.SAFE_V;
                targetY = ConsoleHubLayout.DECK_Y + 0.06;
            }
            case OPEN_GRAVITIA, PRESS_GRAVITIA -> {
                targetU = ConsoleHubLayout.GRAV_U;
                targetV = ConsoleHubLayout.GRAV_V;
            }
            case PRESS_ABORT -> {
                targetU = ConsoleHubLayout.ABORT_U;
                targetV = ConsoleHubLayout.ABORT_V;
            }
            case PRESS_REAR_SWITCH -> {
                targetU = anim.rearPressU;
                targetV = anim.rearPressV;
                targetY = ConsoleHubLayout.DECK_Y + 0.06;
            }
            default -> {
                targetU = ConsoleHubLayout.LAUNCH_U;
                targetV = ConsoleHubLayout.LAUNCH_V;
            }
        }
        HubRenderHelper.drawInteractivePlayerArm(poseStack, buffer, refOrigin, basis, targetU, targetV, targetY, handProg, packedLight);
    }

    private static double smootherStep(double t) {
        double c = net.minecraft.util.Mth.clamp(t, 0.0, 1.0);
        return c * c * c * (c * (c * 6.0 - 15.0) + 10.0);
    }

    private static void renderDockedRemoteItem(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            ItemStackRenderState dockedRemoteState,
            Vec3 refOrigin,
            ConsoleBasis basis,
            Direction facing,
            ItemStack remote,
            OrbitalConsoleBlockEntity be,
            SupercomputerAnimState.Entry anim,
            float dockBayOpen,
            float partialTick
    ) {
        ItemStack stackToRender = remote;
        double dockLx = (ConsoleHubLayout.Z1_DOCK_X0 + ConsoleHubLayout.Z1_DOCK_X1) * 0.5;
        double dockLy = (ConsoleHubLayout.Z1_FRONT_Y0 + ConsoleHubLayout.Z1_FRONT_Y1) * 0.5;
        double bay = smootherStep(net.minecraft.util.Mth.clamp(dockBayOpen, 0.0, 1.0));
        double elev = smootherStep(net.minecraft.util.Mth.clamp((bay - 0.36) / 0.64, 0.0, 1.0));
        // Plugged DOWN vertically into the motorized rising cartridge cradle (rides smoothly with elevator!)
        double seatedY = 0.118 + elev * 0.056;
        double yLift = seatedY;
        float pitchDeg = 10.0f;
        float rollDeg = 0.0f;

        if (!stackToRender.isEmpty()) {
            float ins = SupercomputerAnimState.getDockInsertProgress(anim, partialTick);
            if (ins < 0.48f) {
                // Stage 1: Hover & align smoothly above the opening blast gate while cartridge elevator rises up
                double ease = smootherStep(ins / 0.48);
                dockLy = net.minecraft.util.Mth.lerp(ease, dockLy - 0.10, dockLy);
                yLift = net.minecraft.util.Mth.lerp(ease, 0.44, 0.295);
                pitchDeg = (float) net.minecraft.util.Mth.lerp(ease, 28.0, 10.0);
                rollDeg = (float) net.minecraft.util.Mth.lerp(ease, -10.0, 0.0);
            } else if (ins < 0.995f) {
                // Stage 2: Plunge smoothly straight DOWN vertically into the raised cartridge slot!
                double plunge = smootherStep((ins - 0.48) / 0.515);
                yLift = net.minecraft.util.Mth.lerp(plunge, 0.295, seatedY);
            }
        } else if (anim.dockEjectTimer > 0 && !anim.cachedRemote.isEmpty()) {
            stackToRender = anim.cachedRemote;
            float ej = SupercomputerAnimState.getDockEjectProgress(anim, partialTick);
            double ease = smootherStep(ej);
            yLift = net.minecraft.util.Mth.lerp(ease, seatedY, 0.44);
            pitchDeg = (float) net.minecraft.util.Mth.lerp(ease, 10.0, 26.0);
        } else {
            return;
        }

        double uPos = ConsoleHubLayout.wingLocalToU(ConsoleHubLayout.DESK_LEFT_CENTER_U, ConsoleHubLayout.DESK_WING_YAW_DEG, dockLx, dockLy);
        double vPos = ConsoleHubLayout.wingLocalToV(ConsoleHubLayout.DESK_LEFT_CENTER_V, ConsoleHubLayout.DESK_WING_YAW_DEG, dockLx, dockLy);
        Vec3 dockWorld = basis.worldPoint(uPos, vPos, ConsoleHubLayout.DECK_Y + yLift);
        Vec3 dockRel = dockWorld.subtract(refOrigin);
        float yRot = switch (facing) {
            case EAST -> -90.0f;
            case SOUTH -> 180.0f;
            case WEST -> 90.0f;
            default -> 0.0f;
        };
        yRot += (float) ConsoleHubLayout.DESK_WING_YAW_DEG;
        poseStack.pushPose();
        poseStack.translate(dockRel.x, dockRel.y, dockRel.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rollDeg));
        poseStack.scale(0.32f, 0.32f, 0.32f);
        if (!dockedRemoteState.isEmpty()) {
            dockedRemoteState.submit(poseStack, collector, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        }
        poseStack.popPose();
    }

    private static double computeTargetAzimuthRad(ConsoleBasis basis, BlockPos pos, int targetX, int targetZ) {
        double dx = targetX - pos.getX();
        double dz = targetZ - pos.getZ();
        if (dx * dx + dz * dz < 1.0e-4) {
            return 0.0;
        }
        double localR = dx * basis.rightVec().x + dz * basis.rightVec().z;
        double localF = dx * basis.forwardVec().x + dz * basis.forwardVec().z;
        return Math.atan2(localR, localF);
    }
}

package com.lvs.controlyourstar;

import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.compat.cinematic.CinematicCompat;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import com.lvs.controlyourstar.client.render.Console3DFeedRenderer;
import com.lvs.controlyourstar.client.render.LiveTacticalMapRenderer;
import com.lvs.controlyourstar.client.render.OrbitalConsoleRenderer;
import com.lvs.controlyourstar.client.render.SupercomputerAnimState;
import com.lvs.controlyourstar.client.render.WhiteSpaceHubPanels;
import com.lvs.controlyourstar.registry.ModRegistry;
import cyou.rimuru.rimulib.mc1201.client.api.MenuApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import org.lwjgl.glfw.GLFW;

public final class ClientInit {
    private ClientInit() {
    }

    public static void registerModEvents(IEventBus modBus) {
        modBus.addListener(ClientInit::onRegisterRenderers);
        ClientRimulibIntegration.initEarlyClient();

        MinecraftForge.EVENT_BUS.addListener(ClientInit::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onRenderTick);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onRenderHand);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onRenderPlayerPre);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onRenderOverlayPre);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onRenderBlockHighlight);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientInit::onComputeFov);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onMovementInput);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onRenderLevelStage);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onKeyInput);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.ORBITAL_CONSOLE_BE.get(), OrbitalConsoleRenderer::new);
    }

    public static void registerScreens() {
        MenuScreens.register(ModRegistry.ORBITAL_CONSOLE_MENU.get(), OrbitalConsoleScreen::new);
        ClientLaunchCutscene.registerHooks();
        ClientRimulibIntegration.initClientSetup();
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientSatelliteCamera.clientTick();
            ClientLaunchCutscene.clientTick();
            SupercomputerAnimState.clientTick();
        }
    }

    private static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            Console3DFeedRenderer.onRenderTickStart(event.renderTickTime);
            LiveTacticalMapRenderer.onRenderTickStart(event.renderTickTime);
            WhiteSpaceHubPanels.onRenderTickStart(event.renderTickTime);
        }
    }

    private static void onRenderHand(RenderHandEvent event) {
        if (ClientSatelliteCamera.isActive() || ClientLaunchCutscene.isBlockingControl()) {
            event.setCanceled(true);
        }
    }

    private static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && event.getEntity() == mc.player
                && (OrbitalConsoleScreen.isScreenOpen()
                || OrbitalConsoleScreen.isExitGlideActive()
                || OrbitalConsoleScreen.isSeamlessReturnPending())) {
            event.setCanceled(true);
        }
    }

    private static void onRenderBlockHighlight(RenderHighlightEvent.Block event) {
        if (OrbitalConsoleScreen.isScreenOpen()
                || OrbitalConsoleScreen.isExitGlideActive()
                || OrbitalConsoleScreen.isSeamlessReturnPending()
                || ClientLaunchCutscene.isActive()
                || ClientSatelliteCamera.isActive()) {
            event.setCanceled(true);
        }
    }

    private static void onRenderOverlayPre(RenderGuiOverlayEvent.Pre event) {
        if (ClientSatelliteCamera.isActive()
                || OrbitalConsoleScreen.isScreenOpen()
                || OrbitalConsoleScreen.isSeamlessReturnPending()) {
            event.setCanceled(true);
        }
    }

    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (ClientSatelliteCamera.isActive()) {
            double fov = event.getFOV() / Math.max(0.55f, ClientSatelliteCamera.getRenderZoom((float) event.getPartialTick()));
            event.setFOV(Math.max(22.0, Math.min(92.0, fov)));
        }
    }

    private static void onMovementInput(MovementInputUpdateEvent event) {
        if (ClientSatelliteCamera.isActive() || ClientLaunchCutscene.isBlockingControl()) {
            var input = event.getInput();
            input.forwardImpulse = 0.0f;
            input.leftImpulse = 0.0f;
            input.jumping = false;
            input.shiftKeyDown = false;
        }
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            if (ClientSatelliteCamera.isActive()) {
                ClientSatelliteCamera.updateRenderMatrices(
                        event.getCamera(),
                        event.getPoseStack().last().pose(),
                        event.getProjectionMatrix()
                );
            } else if (OrbitalConsoleScreen.isScreenOpen()) {
                OrbitalConsoleScreen.updateRenderMatrices(
                        event.getCamera(),
                        event.getPoseStack().last().pose(),
                        event.getProjectionMatrix()
                );
            }
        }
    }

    private static void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS || Minecraft.getInstance().screen != null) {
            return;
        }
        if (ClientLaunchCutscene.isActive()) {
            KeyMapping filmKey = MenuApi.filmKey();
            boolean isSkipKey = event.getKey() == GLFW.GLFW_KEY_ESCAPE
                    || (filmKey != null && event.getKey() == filmKey.getKey().getValue());
            if (isSkipKey) {
                ClientLaunchCutscene.skipOrExit();
            }
        } else if (event.getKey() == GLFW.GLFW_KEY_ESCAPE && CinematicCompat.isOurConsoleSceneActive()) {
            CinematicCompat.dropActiveScene();
        }
    }
}

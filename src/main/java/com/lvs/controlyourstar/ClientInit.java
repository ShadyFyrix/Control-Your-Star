package com.lvs.controlyourstar;

import com.lvs.controlyourstar.client.ClientRimulibIntegration;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import com.lvs.controlyourstar.client.render.Console3DFeedRenderer;
import com.lvs.controlyourstar.client.render.LiveTacticalMapRenderer;
import com.lvs.controlyourstar.client.render.OrbitalConsoleRenderer;
import com.lvs.controlyourstar.client.render.SupercomputerAnimState;
import com.lvs.controlyourstar.client.render.WhiteSpaceHubPanels;
import com.lvs.controlyourstar.compat.cinematic.CinematicCompat;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.registry.ModRegistry;
import cyou.rimuru.rimulib.client.api.MenuApi;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import org.lwjgl.glfw.GLFW;

public final class ClientInit implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModNetwork.registerClient();
        BlockEntityRenderers.register(ModRegistry.ORBITAL_CONSOLE_BE.get(), OrbitalConsoleRenderer::new);
        MenuScreens.register(ModRegistry.ORBITAL_CONSOLE_MENU.get(), OrbitalConsoleScreen::new);

        ClientRimulibIntegration.initEarlyClient();
        ClientLaunchCutscene.registerHooks();
        ClientRimulibIntegration.initClientSetup();
        CinematicCompat.registerClient();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientSatelliteCamera.clientTick();
            ClientLaunchCutscene.clientTick();
            SupercomputerAnimState.clientTick();
        });

        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, hit) ->
                !(OrbitalConsoleScreen.isScreenOpen()
                        || OrbitalConsoleScreen.isExitGlideActive()
                        || OrbitalConsoleScreen.isSeamlessReturnPending()
                        || ClientLaunchCutscene.isActive()
                        || ClientSatelliteCamera.isActive()));

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (ClientSatelliteCamera.isActive()) {
                ClientSatelliteCamera.updateRenderMatrices(
                        context.camera(),
                        context.matrixStack().last().pose(),
                        context.projectionMatrix()
                );
            } else if (OrbitalConsoleScreen.isScreenOpen()) {
                OrbitalConsoleScreen.updateRenderMatrices(
                        context.camera(),
                        context.matrixStack().last().pose(),
                        context.projectionMatrix()
                );
            }
        });
    }

    public static void onRenderTickStart(float partialTick) {
        Console3DFeedRenderer.onRenderTickStart(partialTick);
        LiveTacticalMapRenderer.onRenderTickStart(partialTick);
        WhiteSpaceHubPanels.onRenderTickStart(partialTick);
    }

    public static void onKeyPress(int key, int action) {
        if (action != GLFW.GLFW_PRESS || Minecraft.getInstance().screen != null) {
            return;
        }
        if (ClientLaunchCutscene.isActive()) {
            KeyMapping filmKey = MenuApi.filmKey();
            boolean isSkipKey = key == GLFW.GLFW_KEY_ESCAPE
                    || (filmKey != null && filmKey.matches(key, 0));
            if (isSkipKey) {
                ClientLaunchCutscene.skipOrExit();
            }
        } else if (key == GLFW.GLFW_KEY_ESCAPE && CinematicCompat.isOurConsoleSceneActive()) {
            CinematicCompat.dropActiveScene();
        }
    }
}

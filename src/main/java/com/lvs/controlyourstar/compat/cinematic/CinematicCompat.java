package com.lvs.controlyourstar.compat.cinematic;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.menu.OrbitalConsoleMenu;
import dev.dyslexic.cinematic.api.AddonStations;
import dev.dyslexic.cinematic.api.client.AddonScenes;
import dev.dyslexic.cinematic.client.Scene;
import dev.dyslexic.cinematic.client.SceneScreen;
import dev.dyslexic.cinematic.station.StationKind;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;

import java.util.List;

public final class CinematicCompat {
    public static final ResourceLocation STATION_ID = new ResourceLocation(ControlYourStar.MOD_ID, "orbital_console");
    public static final ResourceLocation BLOCK_ID = new ResourceLocation(ControlYourStar.MOD_ID, "orbital_console");

    private CinematicCompat() {
    }

    public static boolean isLoaded() {
        // Control Your Star permanently uses its built-in standalone interaction rig & camera glides
        // so desk re-entry, SAT CAM return, and hand animations work identically with or without
        // Cinematic Interactions installed.
        return false;
    }

    public static void registerCommon() {
        // Control Your Star embeds its own standalone articulated dual-hand & enter/exit camera rig
        // directly in OrbitalConsoleScreen + ConsoleHandRig so the console works identically whether
        // Cinematic Interactions is installed or removed.
    }

    public static void registerClient() {
        // Standalone native interaction rig active; no external AddonScenes hijack needed.
    }

    private static final class CommonBridge {
        static void register() {
            AddonStations.register(new AddonStations.Definition(
                    STATION_ID,
                    BLOCK_ID,
                    OrbitalConsoleMenu.class,
                    state -> List.of(state.getValue(OrbitalConsoleBlock.FACING))
            ));
            ControlYourStar.LOGGER.info("Registered Orbital Console with Cinematic Interactions AddonStations API");
        }
    }

    public static void dropActiveScene() {
        if (isLoaded()) {
            ClientBridge.dropScene();
        }
    }

    public static boolean isSceneAt(BlockPos pos) {
        return isLoaded() && pos != null && ClientBridge.isSceneAt(pos);
    }

    public static boolean isOurConsoleSceneActive() {
        return isLoaded() && ClientBridge.isOurConsoleSceneActive();
    }

    public static boolean tryTriggerDeskHandSlam(BlockPos pos) {
        return isLoaded() && pos != null && ClientBridge.tryTriggerDeskHandSlam(pos);
    }

    public static void reopenDeskScene(BlockPos pos) {
        if (isLoaded() && pos != null) {
            ClientBridge.reopenDeskScene(pos);
        }
    }

    public static void reopenDeskSceneInstant(BlockPos pos) {
        if (isLoaded() && pos != null) {
            ClientBridge.reopenDeskSceneInstant(pos);
        }
    }

    public static void preferLive3DOnNextOpen(BlockPos pos) {
        if (isLoaded() && pos != null) {
            ClientBridge.preferLive3DOnNextOpen(pos);
        }
    }

    private static final class ClientBridge {
        static void register() {
            AddonScenes.register(STATION_ID, OrbitalConsoleStation::new);
            ControlYourStar.LOGGER.info("Registered Orbital Console 3D first-person scene with Cinematic Interactions");
        }

        static void dropScene() {
            if (Scene.active()) {
                Scene.abort();
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof SceneScreen) {
                mc.setScreen(null);
            }
        }

        static boolean isSceneAt(BlockPos pos) {
            return Scene.active() && Scene.station != null && pos.equals(Scene.station.pos);
        }

        static boolean isOurConsoleSceneActive() {
            return Scene.active() && Scene.station instanceof OrbitalConsoleStation;
        }

        static boolean tryTriggerDeskHandSlam(BlockPos pos) {
            if (Scene.active() && Scene.station instanceof OrbitalConsoleStation st && pos.equals(st.pos)) {
                st.startFirstPersonHandLaunch();
                return true;
            }
            if (Scene.active()) {
                Scene.abort();
            }
            if (Scene.beginClientOnly(pos, StationKind.ADDON) && Scene.station instanceof OrbitalConsoleStation st) {
                if (Scene.phase == Scene.Phase.INTRO) {
                    Scene.time = Math.max(Scene.time, Scene.introLength + 0.05);
                }
                st.startFirstPersonHandLaunch();
                return true;
            }
            return false;
        }

        static void reopenDeskScene(BlockPos pos) {
            if (Scene.active()) {
                Scene.abort();
            }
            Scene.begin(pos, StationKind.ADDON);
        }

        static void reopenDeskSceneInstant(BlockPos pos) {
            if (Scene.active()) {
                Scene.abort();
            }
            Scene.begin(pos, StationKind.ADDON);
            if (Scene.phase == Scene.Phase.INTRO && Scene.station != null && pos.equals(Scene.station.pos)) {
                Scene.time = Math.max(Scene.time, Scene.introLength + 0.05);
            }
        }

        static void preferLive3DOnNextOpen(BlockPos pos) {
            OrbitalConsoleStation.preferLive3DOnNextOpen(pos);
        }
    }
}

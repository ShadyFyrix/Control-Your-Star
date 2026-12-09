package com.lvs.controlyourstar.compat.cinematic;

import com.lvs.controlyourstar.ControlYourStar;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * Optional Cinematic Interactions compatibility hook (no-op on Fabric 1.21.11 until a 1.21.11 addon API is present).
 */
public final class CinematicCompat {
    public static final Identifier STATION_ID = Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "orbital_console");
    public static final Identifier BLOCK_ID = Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "orbital_console");

    private CinematicCompat() {
    }

    public static boolean isLoaded() {
        return false;
    }

    public static void registerCommon() {
    }

    public static void registerClient() {
    }

    public static void dropActiveScene() {
    }

    public static boolean isSceneAt(BlockPos pos) {
        return false;
    }

    public static boolean isOurConsoleSceneActive() {
        return false;
    }

    public static boolean tryTriggerDeskHandSlam(BlockPos pos) {
        return false;
    }

    public static void reopenDeskScene(BlockPos pos) {
    }

    public static void reopenDeskSceneInstant(BlockPos pos) {
    }

    public static void preferLive3DOnNextOpen(BlockPos pos) {
    }
}

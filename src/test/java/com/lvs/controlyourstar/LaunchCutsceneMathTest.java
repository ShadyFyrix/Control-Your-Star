package com.lvs.controlyourstar;

import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LaunchCutsceneMathTest {
    @Test
    void computesSmoothButtonPressProgressAcrossTicks() {
        assertEquals(0.0f, LaunchCutsceneManager.computeButtonPressProgress(0.0f), 1e-6f);
        assertEquals(0.0f, LaunchCutsceneManager.computeButtonPressProgress(6.0f), 1e-6f);
        float mid = LaunchCutsceneManager.computeButtonPressProgress(10.0f);
        assertEquals(0.5f, mid, 1e-5f);
        assertEquals(1.0f, LaunchCutsceneManager.computeButtonPressProgress(14.0f), 1e-6f);
        assertEquals(1.0f, LaunchCutsceneManager.computeButtonPressProgress(22.0f), 1e-6f);
    }

    @Test
    void computesUplinkBeamRampAndPulseWindow() {
        assertEquals(0.0f, LaunchCutsceneManager.computeUplinkBeamIntensity(8.0f), 1e-6f);
        float rising = LaunchCutsceneManager.computeUplinkBeamIntensity(15.0f);
        assertEquals(0.25f, rising, 1e-5f);
        float sustain = LaunchCutsceneManager.computeUplinkBeamIntensity(20.0f);
        assertTrue(sustain >= 0.7f && sustain <= 1.0f, "Sustain pulse intensity should stay in [0.7, 1.0]");
        assertEquals(0.0f, LaunchCutsceneManager.computeUplinkBeamIntensity(35.0f), 1e-6f);
    }

    @Test
    void enforcesClientWatchdogTimeoutBoundaries() {
        int pressLimit = LaunchCutsceneManager.CLIENT_PRESS_TIMEOUT_TICKS;
        assertFalse(LaunchCutsceneManager.isClientPressTimedOut(0));
        assertFalse(LaunchCutsceneManager.isClientPressTimedOut(LaunchCutsceneManager.PRESS_DURATION_TICKS));
        assertFalse(LaunchCutsceneManager.isClientPressTimedOut(pressLimit));
        assertTrue(LaunchCutsceneManager.isClientPressTimedOut(pressLimit + 1));

        // Short strike respects 180-tick floor
        assertFalse(LaunchCutsceneManager.isClientStrikeLiveTimedOut(180, 40));
        assertTrue(LaunchCutsceneManager.isClientStrikeLiveTimedOut(181, 40));

        // Long strike scales with estimatedTicks + 80
        assertFalse(LaunchCutsceneManager.isClientStrikeLiveTimedOut(240, 160));
        assertTrue(LaunchCutsceneManager.isClientStrikeLiveTimedOut(241, 160));
    }

    @Test
    void suppressesExternalCutscenesOnlyWhenDisabledFromConsoleOrRecentSilentLaunch() {
        // Never suppress our own launch/aftermath cutscenes
        assertFalse(LaunchCutsceneManager.shouldSuppressExternalCutscene(true, false, true, true));

        // Never suppress when console cutscenes are ON
        assertFalse(LaunchCutsceneManager.shouldSuppressExternalCutscene(false, true, true, true));

        // Suppress external TSS cutscenes when cutscenes are OFF and console screen is open or just launched silently
        assertTrue(LaunchCutsceneManager.shouldSuppressExternalCutscene(false, false, true, false));
        assertTrue(LaunchCutsceneManager.shouldSuppressExternalCutscene(false, false, false, true));
        assertTrue(LaunchCutsceneManager.shouldSuppressExternalCutscene(false, false, true, true));

        // Outside the console and outside silent-launch window, do not interfere with unrelated cutscenes
        assertFalse(LaunchCutsceneManager.shouldSuppressExternalCutscene(false, false, false, false));
    }

    @Test
    void scalesSessionWatchdogForLongAddonStrikes() {
        assertEquals(LaunchCutsceneManager.SESSION_MAX_TOTAL_TICKS,
                LaunchCutsceneManager.computeSessionWatchdogTicks(120, false));
        assertTrue(LaunchCutsceneManager.computeSessionWatchdogTicks(533, false) >= 533 + 180,
                "533-tick Solar Flare must exceed 600-tick base watchdog");
        assertTrue(LaunchCutsceneManager.computeSessionWatchdogTicks(653, false) >= 653 + 180,
                "653-tick Stellar Convergence must exceed 600-tick base watchdog");
        assertEquals(LaunchCutsceneManager.GRAVITIA_SESSION_MAX_TOTAL_TICKS,
                LaunchCutsceneManager.computeSessionWatchdogTicks(533, true));
    }

    @Test
    void distinguishesExternalClockDrivenAddonCutscenesFromParameterizedShots() {
        Vec3 pos = new Vec3(10.0, 65.0, 20.0);
        assertTrue(LaunchCutsceneManager.isExternalClockDrivenShot(pos, 45.0f, -10.0f, pos, 45.0f, -10.0f),
                "Identical pose at u=0.25 and u=0.75 indicates FilmApi.time()-driven addon cutscene");
        assertFalse(LaunchCutsceneManager.isExternalClockDrivenShot(
                pos, 45.0f, -10.0f, pos.add(0.5, 0.0, 0.0), 45.0f, -10.0f),
                "Varying pose across u indicates standard parameterized shot");
    }
}

package com.lvs.controlyourstar;

import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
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
}

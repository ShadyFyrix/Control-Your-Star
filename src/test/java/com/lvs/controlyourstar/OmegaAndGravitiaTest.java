package com.lvs.controlyourstar;

import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import com.lvs.controlyourstar.cutscene.OmegaAuthProtocol;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OmegaAndGravitiaTest {

    @Test
    void gravitiaDurationAndWatchdogCoverFullPlanetarySequence() {
        int gravEst = TssBridge.estimateStrikeDurationTicks("gravitia", 0, 1.0f);
        assertTrue(gravEst >= 2118, "Gravitia estimate must cover full 2118-tick event: " + gravEst);

        int watchdog = LaunchCutsceneManager.computeSessionWatchdogTicks(true);
        assertTrue(watchdog >= 2300, "Gravitia watchdog must not cut off 106s sequence: " + watchdog);

        assertFalse(LaunchCutsceneManager.isClientStrikeLiveTimedOut(1500, gravEst, true));
        assertTrue(LaunchCutsceneManager.isClientStrikeLiveTimedOut(2600, gravEst, true));

        int stdEst = TssBridge.estimateStrikeDurationTicks("railgun", 80, 1.0f);
        assertEquals(80, stdEst);
        assertEquals(LaunchCutsceneManager.SESSION_MAX_TOTAL_TICKS, LaunchCutsceneManager.computeSessionWatchdogTicks(false));
        assertTrue(LaunchCutsceneManager.isClientStrikeLiveTimedOut(300, stdEst, false));
    }

    @Test
    void omegaHardwareSequenceRequiresOrderedPlasmaThenJogToUnseal() {
        OmegaAuthProtocol auth = new OmegaAuthProtocol();
        long t0 = 10_000L;
        assertEquals(OmegaAuthProtocol.STAGE_IDLE, auth.stage());
        assertEquals(OmegaAuthProtocol.StepResult.IGNORED, auth.triggerPlasmaOvercharge(t0));

        auth.startSequence(t0);
        assertTrue(auth.isAwaitingPlasma(t0));
        assertFalse(auth.isUnsealed(t0));
        assertEquals(0.30f, OmegaAuthProtocol.targetHatchOpenForStage(auth.stage()), 1.0e-5f);

        // Skipping Plasma and touching Jog out-of-order returns WRONG_STEP and keeps stage 1
        assertEquals(OmegaAuthProtocol.StepResult.WRONG_STEP, auth.triggerJogCalibrate(t0 + 200));
        assertEquals(OmegaAuthProtocol.STAGE_PLASMA_OVERCHARGE, auth.stage());

        // Step 1: Overcharge Quantum Plasma Core
        assertEquals(OmegaAuthProtocol.StepResult.ADVANCED_TO_JOG, auth.triggerPlasmaOvercharge(t0 + 500));
        assertTrue(auth.isAwaitingJog(t0 + 500));
        assertEquals(1, auth.completedPrepSteps());
        assertEquals(0.65f, OmegaAuthProtocol.targetHatchOpenForStage(auth.stage()), 1.0e-5f);

        // Step 2: Calibrate Main Jog Dial -> Vault UNSEALS
        assertEquals(OmegaAuthProtocol.StepResult.UNSEALED, auth.triggerJogCalibrate(t0 + 1000));
        assertTrue(auth.isUnsealed(t0 + 1000));
        assertEquals(2, auth.completedPrepSteps());
        assertEquals(1.00f, OmegaAuthProtocol.targetHatchOpenForStage(auth.stage()), 1.0e-5f);

        // Expires cleanly after 12s ignition window
        assertFalse(auth.isUnsealed(t0 + 1000 + OmegaAuthProtocol.UNSEALED_WINDOW_MS + 1));
        assertTrue(auth.tickExpire(t0 + 1000 + OmegaAuthProtocol.UNSEALED_WINDOW_MS + 1));
        assertEquals(OmegaAuthProtocol.STAGE_IDLE, auth.stage());
    }

    @Test
    void silentSuppressionDurationsCoverFullGravitia() {
        assertTrue(OmegaAuthProtocol.silentSuppressionDurationMs(true) >= 120_000L);
        assertEquals(15_000L, OmegaAuthProtocol.silentSuppressionDurationMs(false));
    }
}

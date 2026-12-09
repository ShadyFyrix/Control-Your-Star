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
        // TSS reports raw duration = 0 for Gravitia; actual sequence runs up to 2118 ticks (105.9s)
        int gravEst = TssBridge.estimateStrikeDurationTicks("gravitia", 0, 1.0f);
        assertTrue(gravEst >= 2118, "Gravitia estimate must cover full 2118-tick event: " + gravEst);

        int watchdog = LaunchCutsceneManager.computeSessionWatchdogTicks(true);
        assertTrue(watchdog >= 2300, "Gravitia watchdog must not cut off 106s sequence: " + watchdog);

        assertFalse(LaunchCutsceneManager.isClientStrikeLiveTimedOut(1500, gravEst, true));
        assertTrue(LaunchCutsceneManager.isClientStrikeLiveTimedOut(2600, gravEst, true));

        // Non-Gravitia strikes retain tighter bounds
        int stdEst = TssBridge.estimateStrikeDurationTicks("railgun", 80, 1.0f);
        assertEquals(80, stdEst);
        assertEquals(LaunchCutsceneManager.SESSION_MAX_TOTAL_TICKS, LaunchCutsceneManager.computeSessionWatchdogTicks(false));
        assertTrue(LaunchCutsceneManager.isClientStrikeLiveTimedOut(300, stdEst, false));
    }

    @Test
    void omegaProtocolRequiresExactFourDigitCodeAndUnseals() {
        OmegaAuthProtocol auth = new OmegaAuthProtocol();
        long t0 = 10_000L;
        assertEquals(OmegaAuthProtocol.STAGE_IDLE, auth.stage());

        auth.startChallengeWithCode(t0, "4827");
        assertTrue(auth.isAwaitingCode(t0));
        assertFalse(auth.isUnsealed(t0));

        assertEquals(OmegaAuthProtocol.KeyResult.DIGIT_OK, auth.inputKey('4', t0 + 100));
        assertEquals(OmegaAuthProtocol.KeyResult.DIGIT_OK, auth.inputKey('8', t0 + 200));
        assertEquals(2, auth.enteredDigits());

        // Wrong digit resets typed progress without clearing the challenge
        assertEquals(OmegaAuthProtocol.KeyResult.WRONG_DIGIT, auth.inputKey('9', t0 + 300));
        assertEquals(0, auth.enteredDigits());
        assertTrue(auth.isAwaitingCode(t0 + 300));

        // Re-enter correctly
        assertEquals(OmegaAuthProtocol.KeyResult.DIGIT_OK, auth.inputKey('4', t0 + 400));
        assertEquals(OmegaAuthProtocol.KeyResult.CLEARED, auth.inputKey('C', t0 + 500));
        assertEquals(0, auth.enteredDigits());

        assertEquals(OmegaAuthProtocol.KeyResult.DIGIT_OK, auth.inputKey('4', t0 + 600));
        assertEquals(OmegaAuthProtocol.KeyResult.DIGIT_OK, auth.inputKey('8', t0 + 700));
        assertEquals(OmegaAuthProtocol.KeyResult.DIGIT_OK, auth.inputKey('2', t0 + 800));
        assertEquals(OmegaAuthProtocol.KeyResult.UNSEALED, auth.inputKey('7', t0 + 900));

        assertTrue(auth.isUnsealed(t0 + 900));
        assertFalse(auth.isUnsealed(t0 + 900 + OmegaAuthProtocol.UNSEALED_WINDOW_MS + 1));
    }

    @Test
    void keypadGridMaps3x4CornersAccurately() {
        double x0 = -0.38, x1 = -0.02, y0 = -0.30, y1 = 0.24;
        assertEquals('1', OmegaAuthProtocol.mapKeypadCell(x0 + 0.02, y1 - 0.02, x0, x1, y0, y1));
        assertEquals('3', OmegaAuthProtocol.mapKeypadCell(x1 - 0.02, y1 - 0.02, x0, x1, y0, y1));
        assertEquals('5', OmegaAuthProtocol.mapKeypadCell((x0 + x1) * 0.5, y1 - (y1 - y0) * 0.35, x0, x1, y0, y1));
        assertEquals('C', OmegaAuthProtocol.mapKeypadCell(x0 + 0.02, y0 + 0.02, x0, x1, y0, y1));
        assertEquals('0', OmegaAuthProtocol.mapKeypadCell((x0 + x1) * 0.5, y0 + 0.02, x0, x1, y0, y1));
        assertEquals('E', OmegaAuthProtocol.mapKeypadCell(x1 - 0.02, y0 + 0.02, x0, x1, y0, y1));

        assertTrue(OmegaAuthProtocol.silentSuppressionDurationMs(true) >= 120_000L);
        assertEquals(15_000L, OmegaAuthProtocol.silentSuppressionDurationMs(false));
    }
}

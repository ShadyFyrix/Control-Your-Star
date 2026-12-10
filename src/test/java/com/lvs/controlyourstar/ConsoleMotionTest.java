package com.lvs.controlyourstar;

import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import com.lvs.controlyourstar.client.render.ConsoleMotion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleMotionTest {

    @Test
    void easingBoundariesAndOvershoot() {
        assertEquals(0.0, ConsoleMotion.easeOutCubic(0.0), 1.0e-5);
        assertEquals(1.0, ConsoleMotion.easeOutCubic(1.0), 1.0e-5);
        assertTrue(ConsoleMotion.easeOutCubic(0.5) > 0.5);

        assertEquals(0.0, ConsoleMotion.easeInOutCubic(0.0), 1.0e-5);
        assertEquals(0.5, ConsoleMotion.easeInOutCubic(0.5), 1.0e-5);
        assertEquals(1.0, ConsoleMotion.easeInOutCubic(1.0), 1.0e-5);

        assertEquals(0.0, ConsoleMotion.easeOutBack(0.0), 1.0e-5);
        assertEquals(1.0, ConsoleMotion.easeOutBack(1.0), 1.0e-5);
        // Overshoot above 1.0 near t=0.65
        assertTrue(ConsoleMotion.easeOutBack(0.65) > 1.0);
    }

    @Test
    void springAndChaseBehaveCorrectly() {
        assertEquals(0.0, ConsoleMotion.spring(0.0, 4.0, 12.0), 1.0e-5);
        assertEquals(1.0, ConsoleMotion.spring(5.0, 4.0, 12.0), 1.0e-3);

        // Chasing light peaks when head aligns with element center (idx=0 of 4 -> pos=0.125)
        double peak = ConsoleMotion.chase(0.125, 0, 4, 0.20);
        double far = ConsoleMotion.chase(0.625, 0, 4, 0.20);
        assertEquals(1.0, peak, 1.0e-5);
        assertEquals(0.0, far, 1.0e-5);
    }

    @Test
    void mcFaceShadeMatchesVanillaDirectionalFactors() {
        assertEquals(1.00f, ConsoleMotion.mcFaceShade(0.0, 1.0, 0.0), 1.0e-4f);
        assertEquals(0.45f, ConsoleMotion.mcFaceShade(0.0, -1.0, 0.0), 1.0e-4f);
        assertEquals(0.82f, ConsoleMotion.mcFaceShade(0.0, 0.0, 1.0), 1.0e-4f);
        assertEquals(0.66f, ConsoleMotion.mcFaceShade(1.0, 0.0, 0.0), 1.0e-4f);

        int shaded = ConsoleMotion.shadeArgb(0xFF804020, 0.5f);
        assertEquals(0xFF402010, shaded);
    }

    @Test
    void heartbeatAndSmoothNoiseStayBounded() {
        for (int i = 0; i < 100; i++) {
            double t = i * 0.05;
            double hb = ConsoleMotion.heartbeat(t);
            assertTrue(hb >= 0.0 && hb <= 1.0, "heartbeat out of range: " + hb);
            double n = ConsoleMotion.smoothNoise(t);
            assertTrue(n >= -1.0 && n <= 1.0, "smoothNoise out of range: " + n);
        }
    }

    @Test
    void consoleEnterAndSettleCurvesAreBoundedAndSmooth() {
        assertEquals(0.0f, OrbitalConsoleScreen.computeEnterPosEase(0.0f), 1.0e-5f);
        assertEquals(1.0f, OrbitalConsoleScreen.computeEnterPosEase(1.0f), 1.0e-5f);
        assertTrue(OrbitalConsoleScreen.computeEnterPosEase(0.5f) > 0.5f);

        assertEquals(0.0, OrbitalConsoleScreen.computeEnterSettleDip(0.0f), 1.0e-5);
        assertEquals(0.0, OrbitalConsoleScreen.computeEnterSettleDip(0.60f), 1.0e-5);
        assertTrue(OrbitalConsoleScreen.computeEnterSettleDip(0.83f) < -0.025);
        assertEquals(0.0, OrbitalConsoleScreen.computeEnterSettleDip(1.0f), 1.0e-5);

        // Close-range straight-ahead lean-in & gaze nod must be unmistakable mid-entry and zero at boundaries
        assertEquals(0.0, OrbitalConsoleScreen.computeCloseEnterLeanBack(0.0f), 1.0e-5);
        assertEquals(0.0, OrbitalConsoleScreen.computeCloseEnterLeanBack(1.0f), 1.0e-5);
        assertTrue(OrbitalConsoleScreen.computeCloseEnterLeanBack(0.45f) < -0.20);

        assertEquals(0.0, OrbitalConsoleScreen.computeCloseEnterGazeNodY(0.0f), 1.0e-5);
        assertEquals(0.0, OrbitalConsoleScreen.computeCloseEnterGazeNodY(1.0f), 1.0e-5);
        assertTrue(OrbitalConsoleScreen.computeCloseEnterGazeNodY(0.42f) < -0.20);
    }
}

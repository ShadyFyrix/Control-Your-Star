package com.lvs.controlyourstar;

import com.lvs.controlyourstar.map.WardRadarMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WardRadarMathTest {
    @Test
    void intersectsBoundsDetectsCenterInsideCornerGrazeAndDisjointCircles() {
        // Center squarely inside tile [0..128] x [0..128]
        assertTrue(WardRadarMath.intersectsBounds(64.0, 64.0, 16.0, 0, 128, 0, 128));

        // Center outside X/Z bounds, radius grazes tile edge
        assertTrue(WardRadarMath.intersectsBounds(-10.0, 64.0, 10.0, 0, 128, 0, 128));

        // Diagonal corner distance = sqrt(10^2 + 10^2) = 14.142
        assertTrue(WardRadarMath.intersectsBounds(-10.0, -10.0, 14.5, 0, 128, 0, 128));
        assertFalse(WardRadarMath.intersectsBounds(-10.0, -10.0, 14.0, 0, 128, 0, 128));

        // Reversed bounds still normalized cleanly
        assertTrue(WardRadarMath.intersectsBounds(150.0, 64.0, 25.0, 128, 0, 128, 0));

        // Negative radius never intersects
        assertFalse(WardRadarMath.intersectsBounds(64.0, 64.0, -1.0, 0, 128, 0, 128));
    }

    @Test
    void containsHorizontalChecksCircularFootprint() {
        assertTrue(WardRadarMath.containsHorizontal(100.5, -200.5, 32.0, 100.5, -200.5));
        assertTrue(WardRadarMath.containsHorizontal(100.5, -200.5, 32.0, 132.5, -200.5));
        assertFalse(WardRadarMath.containsHorizontal(100.5, -200.5, 32.0, 132.6, -200.5));
        assertFalse(WardRadarMath.containsHorizontal(100.5, -200.5, -5.0, 100.5, -200.5));
    }
}

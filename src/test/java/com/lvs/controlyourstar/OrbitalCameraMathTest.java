package com.lvs.controlyourstar;

import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class OrbitalCameraMathTest {
    @Test
    void clampsCoordinatesWithinWorldBorderAndAltitudeBounds() {
        double[] clamped = OrbitalCameraManager.clampCameraPos(
                35_000_000.0,
                999.0,
                -35_000_000.0,
                -64,
                320,
                -29_999_980.0,
                29_999_980.0,
                -29_999_980.0,
                29_999_980.0
        );
        assertArrayEquals(new double[]{29_999_980.0, 500.0, -29_999_980.0}, clamped, 1e-6);

        double[] lowAlt = OrbitalCameraManager.clampCameraPos(
                10.5, -100.0, -25.5,
                -64, 320,
                -1000.0, 1000.0, -1000.0, 1000.0
        );
        assertArrayEquals(new double[]{10.5, -48.0, -25.5}, lowAlt, 1e-6);
    }

    @Test
    void computesSafeHoverAltitudeAboveSurface() {
        double alt = OrbitalCameraManager.computeRecommendedAltitude(68, -64, 320);
        assertEquals(140.0, alt, 1e-6);

        double lowClamped = OrbitalCameraManager.computeRecommendedAltitude(-150, -64, 320);
        assertEquals(-40.0, lowClamped, 1e-6);

        double highClamped = OrbitalCameraManager.computeRecommendedAltitude(450, -64, 320);
        assertEquals(460.0, highClamped, 1e-6);
    }
}

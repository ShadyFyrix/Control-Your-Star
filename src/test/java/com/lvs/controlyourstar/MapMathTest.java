package com.lvs.controlyourstar;

import com.lvs.controlyourstar.map.MapMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MapMathTest {

    @Test
    void clampsScaleAndZoomSteps() {
        assertEquals(1, MapMath.clampScale(0));
        assertEquals(1, MapMath.clampScale(1));
        assertEquals(2, MapMath.clampScale(2));
        assertEquals(4, MapMath.clampScale(3));
        assertEquals(8, MapMath.clampScale(16));

        assertEquals(4, MapMath.nextZoomIn(8));
        assertEquals(2, MapMath.nextZoomIn(4));
        assertEquals(1, MapMath.nextZoomIn(2));
        assertEquals(1, MapMath.nextZoomIn(1));

        assertEquals(2, MapMath.nextZoomOut(1));
        assertEquals(4, MapMath.nextZoomOut(2));
        assertEquals(8, MapMath.nextZoomOut(4));
        assertEquals(8, MapMath.nextZoomOut(8));
    }

    @Test
    void centerMapsToHalfNormalizedCoords() {
        int cx = 1024;
        int cz = -512;
        for (int scale : new int[]{1, 2, 4, 8}) {
            assertEquals(0.5, MapMath.worldToNormX(cx, scale, cx), 1e-6);
            assertEquals(0.5, MapMath.worldToNormZ(cz, scale, cz), 1e-6);
            assertEquals(cx, MapMath.normToWorldX(cx, scale, 0.5), 1e-6);
            assertEquals(cz, MapMath.normToWorldZ(cz, scale, 0.5), 1e-6);
        }
    }
}

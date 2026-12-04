package com.lvs.controlyourstar;

import com.lvs.controlyourstar.client.render.SupercomputerAnimState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnimLerpTest {
    @Test
    void lerpAngleRadHandlesLinearMidpointsAndWrapAroundShortestArc() {
        assertEquals(0.75f, SupercomputerAnimState.lerpAngleRad(0.5f, 1.0f, 0.5f), 1e-4f);
        assertEquals(1.0f, SupercomputerAnimState.lerpAngleRad(0.5f, 1.0f, 1.0f), 1e-4f);
        assertEquals(0.5f, SupercomputerAnimState.lerpAngleRad(0.5f, 1.0f, 0.0f), 1e-4f);

        float twoPi = (float) (Math.PI * 2.0);
        float prev = 6.18f;
        float curr = 0.10f;
        float mid = SupercomputerAnimState.lerpAngleRad(prev, curr, 0.5f);
        float normalizedMid = ((mid % twoPi) + twoPi) % twoPi;
        assertTrue(normalizedMid > 6.10f || normalizedMid < 0.18f,
                "Expected shortest-arc wrap near 0/2pi, got " + normalizedMid);
    }
}

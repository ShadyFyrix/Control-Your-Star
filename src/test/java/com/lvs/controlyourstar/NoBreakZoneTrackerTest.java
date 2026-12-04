package com.lvs.controlyourstar;

import com.lvs.controlyourstar.bridge.NoBreakZoneTracker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoBreakZoneTrackerTest {
    @AfterEach
    void tearDown() {
        NoBreakZoneTracker.clearAll();
    }

    @Test
    void protectsWithinRadiusAndMarginInSameDimensionOnly() {
        NoBreakZoneTracker.registerZone("minecraft:overworld", 100.0, -50.0, 20.0, 1000L);

        assertTrue(NoBreakZoneTracker.isPointProtected("minecraft:overworld", 900L, 100.0, -50.0, 0.0));
        assertTrue(NoBreakZoneTracker.isPointProtected("minecraft:overworld", 950L, 123.0, -50.0, 4.0));
        assertFalse(NoBreakZoneTracker.isPointProtected("minecraft:overworld", 950L, 125.0, -50.0, 4.0));

        // Dimension isolation
        assertFalse(NoBreakZoneTracker.isPointProtected("minecraft:the_nether", 900L, 100.0, -50.0, 16.0));
    }

    @Test
    void prunesExpiredZonesAutomatically() {
        NoBreakZoneTracker.registerZone("minecraft:overworld", 0.0, 0.0, 16.0, 500L);

        assertTrue(NoBreakZoneTracker.isPointProtected("minecraft:overworld", 500L, 4.0, 4.0, 0.0));
        assertFalse(NoBreakZoneTracker.isPointProtected("minecraft:overworld", 501L, 4.0, 4.0, 0.0));
        // Still pruned when querying earlier timestamp later
        assertFalse(NoBreakZoneTracker.isPointProtected("minecraft:overworld", 400L, 4.0, 4.0, 0.0));
    }

    @Test
    void boxOverlapProtectsHugeStrikesEvenWhenFirstChunkIsOutsideCircle() {
        NoBreakZoneTracker.registerZone("minecraft:overworld", 0.0, 0.0, 25.0, 2000L);
        assertTrue(NoBreakZoneTracker.isBoxProtected("minecraft:overworld", 1500L, -500.0, 500.0, -500.0, 500.0, 16.0));
        assertFalse(NoBreakZoneTracker.isBoxProtected("minecraft:overworld", 1500L, 200.0, 600.0, 200.0, 600.0, 16.0));
    }
}

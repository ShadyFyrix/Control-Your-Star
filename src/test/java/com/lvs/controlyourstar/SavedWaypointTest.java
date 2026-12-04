package com.lvs.controlyourstar;

import com.lvs.controlyourstar.data.SavedWaypoint;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SavedWaypointTest {

    @Test
    void sanitizesNameAndRoundTripsNbt() {
        SavedWaypoint wp = new SavedWaypoint("  Alpha Base Very Long Name Exceeding Limit  ", 1234, 72, -9876, true, "minecraft:overworld");
        assertEquals(SavedWaypoint.MAX_NAME_LENGTH, wp.name().length());
        assertTrue(wp.name().startsWith("Alpha Base"));

        CompoundTag nbt = wp.toNbt();
        SavedWaypoint restored = SavedWaypoint.fromNbt(nbt);
        assertEquals(wp, restored);
    }

    @Test
    void handlesBlankNameAndDimension() {
        SavedWaypoint wp = new SavedWaypoint("   ", 0, 64, 0, false, "");
        assertEquals("Waypoint", wp.name());
        assertEquals("minecraft:overworld", wp.dimension());
        assertFalse(wp.autoY());
    }
}

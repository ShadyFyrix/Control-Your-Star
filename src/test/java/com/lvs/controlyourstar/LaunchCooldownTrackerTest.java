package com.lvs.controlyourstar;

import com.lvs.controlyourstar.config.LaunchCooldownTracker;
import com.lvs.controlyourstar.config.ModConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LaunchCooldownTrackerTest {
    @AfterEach
    void cleanup() {
        LaunchCooldownTracker.clearAll();
    }

    @Test
    void tracksGlobalCooldownAcrossModesAndClearsDynamically() {
        UUID player = UUID.randomUUID();
        LaunchCooldownTracker.recordLaunch(player, 0, 1000L);

        // Global scope locks skill 2 right after skill 0 was launched
        assertEquals(200, LaunchCooldownTracker.getRemainingTicks(player, 2, 1000L, 200, ModConfig.CooldownScope.GLOBAL));
        assertEquals(120, LaunchCooldownTracker.getRemainingTicks(player, 2, 1080L, 200, ModConfig.CooldownScope.GLOBAL));
        assertEquals(0, LaunchCooldownTracker.getRemainingTicks(player, 2, 1200L, 200, ModConfig.CooldownScope.GLOBAL));

        // Lowering configuredTicks to 0 disables countdown immediately
        assertEquals(0, LaunchCooldownTracker.getRemainingTicks(player, 2, 1050L, 0, ModConfig.CooldownScope.GLOBAL));
    }

    @Test
    void tracksPerSkillCooldownIndependently() {
        UUID player = UUID.randomUUID();
        LaunchCooldownTracker.recordLaunch(player, 0, 500L);

        assertEquals(100, LaunchCooldownTracker.getRemainingTicks(player, 0, 500L, 100, ModConfig.CooldownScope.PER_SKILL));
        assertEquals(0, LaunchCooldownTracker.getRemainingTicks(player, 1, 500L, 100, ModConfig.CooldownScope.PER_SKILL));

        LaunchCooldownTracker.recordLaunch(player, 1, 540L);
        assertEquals(60, LaunchCooldownTracker.getRemainingTicks(player, 0, 540L, 100, ModConfig.CooldownScope.PER_SKILL));
        assertEquals(100, LaunchCooldownTracker.getRemainingTicks(player, 1, 540L, 100, ModConfig.CooldownScope.PER_SKILL));
    }

    @Test
    void handlesWorldTimeResetClearAndConfigClamping() {
        UUID player = UUID.randomUUID();
        LaunchCooldownTracker.recordLaunch(player, 3, 2000L);

        // Negative elapsed (e.g., /time set 0) safely resets remaining ticks to 0
        assertEquals(0, LaunchCooldownTracker.getRemainingTicks(player, 3, 100L, 200, ModConfig.CooldownScope.GLOBAL));

        LaunchCooldownTracker.clearPlayer(player);
        assertEquals(0, LaunchCooldownTracker.getRemainingTicks(player, 3, 2050L, 200, ModConfig.CooldownScope.GLOBAL));

        assertEquals(0, ModConfig.clampCooldownSeconds(-5));
        assertEquals(45, ModConfig.clampCooldownSeconds(45));
        assertEquals(ModConfig.MAX_COOLDOWN_SECONDS, ModConfig.clampCooldownSeconds(99999));
    }
}

package com.lvs.controlyourstar.config;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks custom orbital launch timestamps per player so server admins can enforce either
 * a global countdown across all orbital modes or an independent per-mode countdown.
 */
public final class LaunchCooldownTracker {
    private static final class PlayerState {
        volatile long lastGlobalLaunchTick = Long.MIN_VALUE;
        final Map<Integer, Long> lastSkillLaunchTick = new ConcurrentHashMap<>();
    }

    private static final Map<UUID, PlayerState> STATES = new ConcurrentHashMap<>();

    private LaunchCooldownTracker() {
    }

    public static void recordLaunch(UUID playerId, int skillIndex, long currentGameTick) {
        if (playerId == null) {
            return;
        }
        PlayerState state = STATES.computeIfAbsent(playerId, id -> new PlayerState());
        state.lastGlobalLaunchTick = currentGameTick;
        state.lastSkillLaunchTick.put(skillIndex, currentGameTick);
    }

    public static int getRemainingTicks(
            UUID playerId,
            int skillIndex,
            long currentGameTick,
            int configuredTicks,
            ModConfig.CooldownScope scope
    ) {
        if (playerId == null || configuredTicks <= 0) {
            return 0;
        }
        PlayerState state = STATES.get(playerId);
        if (state == null) {
            return 0;
        }
        long lastTick = (scope == ModConfig.CooldownScope.PER_SKILL)
                ? state.lastSkillLaunchTick.getOrDefault(skillIndex, Long.MIN_VALUE)
                : state.lastGlobalLaunchTick;
        if (lastTick == Long.MIN_VALUE) {
            return 0;
        }
        long elapsed = currentGameTick - lastTick;
        if (elapsed < 0 || elapsed >= configuredTicks) {
            return 0;
        }
        long remaining = configuredTicks - elapsed;
        return remaining > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) remaining;
    }

    public static void clearPlayer(UUID playerId) {
        if (playerId != null) {
            STATES.remove(playerId);
        }
    }

    public static void clearAll() {
        STATES.clear();
    }
}

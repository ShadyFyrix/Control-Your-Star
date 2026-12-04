package com.lvs.controlyourstar.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ModConfig {
    public enum CooldownScope {
        GLOBAL,
        PER_SKILL
    }

    public static final int MAX_COOLDOWN_SECONDS = 3600;
    public static final ForgeConfigSpec SERVER_SPEC;

    public static final ForgeConfigSpec.BooleanValue REQUIRE_REMOTE_IN_SLOT;
    public static final ForgeConfigSpec.IntValue MAX_STRIKE_RANGE;
    public static final ForgeConfigSpec.BooleanValue ALLOW_GRAVITIA_FROM_CONSOLE;
    public static final ForgeConfigSpec.BooleanValue SHOW_PLAYERS_ON_RADAR;
    public static final ForgeConfigSpec.BooleanValue ALLOW_ABORT_FOR_NON_OPS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_LIVE_RECON_CHUNK_LOADING;
    public static final ForgeConfigSpec.IntValue LIVE_RECON_CHUNK_RADIUS;
    public static final ForgeConfigSpec.IntValue LIVE_RECON_CHUNKS_PER_TICK;

    public static final ForgeConfigSpec.IntValue COOLDOWN_SECONDS;
    public static final ForgeConfigSpec.EnumValue<CooldownScope> COOLDOWN_SCOPE;
    public static final ForgeConfigSpec.BooleanValue BLOCK_WHILE_STRIKE_ACTIVE;
    public static final ForgeConfigSpec.BooleanValue APPLY_COOLDOWN_IN_CREATIVE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("console");
        REQUIRE_REMOTE_IN_SLOT = builder
                .comment("Require a Stellar Remote item docked in the Orbital Console slot in Survival mode.")
                .define("requireRemoteInSlot", true);
        MAX_STRIKE_RANGE = builder
                .comment("Maximum horizontal strike range in blocks from the console (0 = unlimited within same dimension).")
                .defineInRange("maxStrikeRange", 0, 0, 30_000_000);
        ALLOW_GRAVITIA_FROM_CONSOLE = builder
                .comment("Allow firing SS-06 Gravitia (irreversible world transformation) from the Orbital Console.")
                .define("allowGravitiaFromConsole", true);
        SHOW_PLAYERS_ON_RADAR = builder
                .comment("Show online players in the same dimension as blips on the console tactical map.")
                .define("showPlayersOnRadar", true);
        ALLOW_ABORT_FOR_NON_OPS = builder
                .comment("Allow non-operator players to use the Emergency Abort button on the console.")
                .define("allowAbortForNonOps", true);
        builder.pop();

        builder.push("liveReconMap");
        ENABLE_LIVE_RECON_CHUNK_LOADING = builder
                .comment("Progressively load chunks around the inspected/targeted coordinate so the console shows real live blocks, builds, and post-strike craters.")
                .define("enableLiveReconChunkLoading", true);
        LIVE_RECON_CHUNK_RADIUS = builder
                .comment("Chunk radius around the target point loaded temporarily (6s auto-expiring ticket) for live map recon.")
                .defineInRange("liveReconChunkRadius", 3, 1, 6);
        LIVE_RECON_CHUNKS_PER_TICK = builder
                .comment("Maximum number of recon chunks requested per server tick to prevent server lag.")
                .defineInRange("liveReconChunksPerTick", 2, 1, 8);
        builder.pop();

        builder.push("cooldown");
        COOLDOWN_SECONDS = builder
                .comment("Custom launch countdown in seconds between orbital strikes (0 = disabled, use default TSS cooldown only).")
                .defineInRange("cooldownSeconds", 0, 0, MAX_COOLDOWN_SECONDS);
        COOLDOWN_SCOPE = builder
                .comment("How custom cooldown applies: GLOBAL shares one countdown across all weapons; PER_SKILL tracks each weapon separately.")
                .defineEnum("cooldownScope", CooldownScope.GLOBAL);
        BLOCK_WHILE_STRIKE_ACTIVE = builder
                .comment("Block firing new orbital strikes while any active strike is still in progress in the same dimension.")
                .define("blockWhileStrikeActive", false);
        APPLY_COOLDOWN_IN_CREATIVE = builder
                .comment("Enforce the custom launch countdown and active-strike lock in Creative mode as well.")
                .define("applyCooldownInCreative", true);
        builder.pop();

        SERVER_SPEC = builder.build();
    }

    public static int clampCooldownSeconds(int seconds) {
        return Math.max(0, Math.min(MAX_COOLDOWN_SECONDS, seconds));
    }

    private ModConfig() {
    }
}

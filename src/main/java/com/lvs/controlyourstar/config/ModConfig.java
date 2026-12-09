package com.lvs.controlyourstar.config;

import com.lvs.controlyourstar.ControlYourStar;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ModConfig {
    public enum CooldownScope {
        GLOBAL,
        PER_SKILL
    }

    public static final class ConfigValue<T> {
        private volatile T value;

        private ConfigValue(T defaultValue) {
            this.value = defaultValue;
        }

        public T get() {
            return value;
        }

        public void set(T newValue) {
            if (newValue != null) {
                this.value = newValue;
                save();
            }
        }

        void setSilent(T newValue) {
            if (newValue != null) {
                this.value = newValue;
            }
        }
    }

    public static final int MAX_COOLDOWN_SECONDS = 3600;

    public static final ConfigValue<Boolean> REQUIRE_REMOTE_IN_SLOT = new ConfigValue<>(true);
    public static final ConfigValue<Integer> MAX_STRIKE_RANGE = new ConfigValue<>(0);
    public static final ConfigValue<Boolean> ALLOW_GRAVITIA_FROM_CONSOLE = new ConfigValue<>(true);
    public static final ConfigValue<Boolean> SHOW_PLAYERS_ON_RADAR = new ConfigValue<>(true);
    public static final ConfigValue<Boolean> ALLOW_ABORT_FOR_NON_OPS = new ConfigValue<>(true);
    public static final ConfigValue<Boolean> ENABLE_LIVE_RECON_CHUNK_LOADING = new ConfigValue<>(true);
    public static final ConfigValue<Integer> LIVE_RECON_CHUNK_RADIUS = new ConfigValue<>(3);
    public static final ConfigValue<Integer> LIVE_RECON_CHUNKS_PER_TICK = new ConfigValue<>(2);

    public static final ConfigValue<Integer> COOLDOWN_SECONDS = new ConfigValue<>(0);
    public static final ConfigValue<CooldownScope> COOLDOWN_SCOPE = new ConfigValue<>(CooldownScope.GLOBAL);
    public static final ConfigValue<Boolean> BLOCK_WHILE_STRIKE_ACTIVE = new ConfigValue<>(false);
    public static final ConfigValue<Boolean> APPLY_COOLDOWN_IN_CREATIVE = new ConfigValue<>(true);

    private static final String CONFIG_FILE = "control_your_star-server.properties";

    private ModConfig() {
    }

    public static int clampCooldownSeconds(int seconds) {
        return Math.max(0, Math.min(MAX_COOLDOWN_SECONDS, seconds));
    }

    private static Path configPath() {
        try {
            return FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static synchronized void load() {
        Path path = configPath();
        if (path == null) {
            return;
        }
        if (!Files.exists(path)) {
            save();
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
            REQUIRE_REMOTE_IN_SLOT.setSilent(parseBool(props, "requireRemoteInSlot", true));
            MAX_STRIKE_RANGE.setSilent(clampInt(parseInt(props, "maxStrikeRange", 0), 0, 30_000_000));
            ALLOW_GRAVITIA_FROM_CONSOLE.setSilent(parseBool(props, "allowGravitiaFromConsole", true));
            SHOW_PLAYERS_ON_RADAR.setSilent(parseBool(props, "showPlayersOnRadar", true));
            ALLOW_ABORT_FOR_NON_OPS.setSilent(parseBool(props, "allowAbortForNonOps", true));
            ENABLE_LIVE_RECON_CHUNK_LOADING.setSilent(parseBool(props, "enableLiveReconChunkLoading", true));
            LIVE_RECON_CHUNK_RADIUS.setSilent(clampInt(parseInt(props, "liveReconChunkRadius", 3), 1, 6));
            LIVE_RECON_CHUNKS_PER_TICK.setSilent(clampInt(parseInt(props, "liveReconChunksPerTick", 2), 1, 8));
            COOLDOWN_SECONDS.setSilent(clampCooldownSeconds(parseInt(props, "cooldownSeconds", 0)));
            COOLDOWN_SCOPE.setSilent(parseScope(props.getProperty("cooldownScope"), CooldownScope.GLOBAL));
            BLOCK_WHILE_STRIKE_ACTIVE.setSilent(parseBool(props, "blockWhileStrikeActive", false));
            APPLY_COOLDOWN_IN_CREATIVE.setSilent(parseBool(props, "applyCooldownInCreative", true));
        } catch (IOException e) {
            ControlYourStar.LOGGER.warn("Failed to load {}: {}", path, e.getMessage());
        }
    }

    public static synchronized void save() {
        Path path = configPath();
        if (path == null) {
            return;
        }
        Properties props = new Properties();
        props.setProperty("requireRemoteInSlot", String.valueOf(REQUIRE_REMOTE_IN_SLOT.get()));
        props.setProperty("maxStrikeRange", String.valueOf(MAX_STRIKE_RANGE.get()));
        props.setProperty("allowGravitiaFromConsole", String.valueOf(ALLOW_GRAVITIA_FROM_CONSOLE.get()));
        props.setProperty("showPlayersOnRadar", String.valueOf(SHOW_PLAYERS_ON_RADAR.get()));
        props.setProperty("allowAbortForNonOps", String.valueOf(ALLOW_ABORT_FOR_NON_OPS.get()));
        props.setProperty("enableLiveReconChunkLoading", String.valueOf(ENABLE_LIVE_RECON_CHUNK_LOADING.get()));
        props.setProperty("liveReconChunkRadius", String.valueOf(LIVE_RECON_CHUNK_RADIUS.get()));
        props.setProperty("liveReconChunksPerTick", String.valueOf(LIVE_RECON_CHUNKS_PER_TICK.get()));
        props.setProperty("cooldownSeconds", String.valueOf(COOLDOWN_SECONDS.get()));
        props.setProperty("cooldownScope", COOLDOWN_SCOPE.get().name());
        props.setProperty("blockWhileStrikeActive", String.valueOf(BLOCK_WHILE_STRIKE_ACTIVE.get()));
        props.setProperty("applyCooldownInCreative", String.valueOf(APPLY_COOLDOWN_IN_CREATIVE.get()));
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                props.store(out, "Control Your Star Server Configuration");
            }
        } catch (IOException e) {
            ControlYourStar.LOGGER.warn("Failed to save {}: {}", path, e.getMessage());
        }
    }

    private static boolean parseBool(Properties p, String key, boolean def) {
        String v = p.getProperty(key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    private static int parseInt(Properties p, String key, int def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException ignored) {
            return def;
        }
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static CooldownScope parseScope(String raw, CooldownScope def) {
        if (raw == null) return def;
        try {
            return CooldownScope.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return def;
        }
    }
}

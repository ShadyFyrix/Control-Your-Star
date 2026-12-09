package com.lvs.controlyourstar.client;

import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.bridge.TssPreviewMode;
import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen;
import com.lvs.controlyourstar.client.gui.SatelliteCameraScreen;
import com.lvs.controlyourstar.config.ModConfig;
import com.lvs.controlyourstar.network.C2SUpdateLaunchPolicyPacket;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CLaunchPolicyPacket;
import com.lvs.controlyourstar.network.S2CWardAlertPacket;
import com.lvs.controlyourstar.registry.ModRegistry;
import cyou.rimuru.rimulib.mc1201.RimuConfig;
import cyou.rimuru.rimulib.mc1201.api.SkillApi;
import cyou.rimuru.rimulib.mc1201.client.ClientHooks;
import cyou.rimuru.rimulib.mc1201.client.Photosensitive;
import cyou.rimuru.rimulib.mc1201.client.api.FilmApi;
import cyou.rimuru.rimulib.mc1201.client.api.FxApi;
import cyou.rimuru.rimulib.mc1201.client.api.MenuApi;
import cyou.rimuru.rimulib.mc1201.client.api.NetClientApi;
import cyou.rimuru.rimulib.mc1201.client.bulwark.BulwarkView;
import cyou.rimuru.rimulib.mc1201.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.mc1201.client.magic.ConfigPage;
import cyou.rimuru.rimulib.mc1201.client.magic.WhiteSpace;
import cyou.rimuru.rimulib.mc1201.client.render.ScreenFx;
import cyou.rimuru.rimulib.mc1201.math.Recolor;
import cyou.rimuru.rimulib.mc1201.skill.Skill;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

/**
 * Client-only bridge for Rimulib's official UI, Menu, Film, FX Shader, Bulwark, and NetClient APIs.
 * Never loaded on dedicated servers.
 */
public final class ClientRimulibIntegration {
    public static final FxApi.Stage FX_STAGE = FxApi.stage(ControlYourStar.MOD_ID);

    private static RimuConfig clientPrefs;
    private static volatile boolean consoleCutscenes = true;
    private static volatile boolean defaultLive3D = false;
    private static volatile long wardAlertUntilMs = 0L;
    private static volatile ConfigPage.Note serverPolicyNote = null;
    private static boolean clientSetupDone = false;

    private ClientRimulibIntegration() {
    }

    public static void initEarlyClient() {
        // Touch FX_STAGE before ShaderWarmup runs so orbital_optics.fsh warms on startup
        FilmApi.enableKey();
        FilmApi.holdInput(() -> ClientLaunchCutscene.isActive() || ClientSatelliteCamera.isActive());
        FilmApi.hideHand(() -> ClientLaunchCutscene.isActive()
                || ClientSatelliteCamera.isActive()
                || OrbitalConsoleScreen.isScreenOpen()
                || OrbitalConsoleScreen.isExitGlideActive());
    }

    public static void initClientSetup() {
        if (clientSetupDone) {
            return;
        }
        clientSetupDone = true;

        ClientHooks.stage(OrbitalConsoleScreen::computeCameraStagePose);
        BulwarkView.aware(ControlYourStar.MOD_ID);

        clientPrefs = ControlYourStar.RIMU_MOD.properties("control_your_star_client.properties");
        consoleCutscenes = clientPrefs.getBoolean("console_cutscenes", true);
        defaultLive3D = clientPrefs.getBoolean("default_live_3d", false);

        MenuApi.source(ControlYourStar.MOD_ID)
                .order(4)
                .films(true)
                .everyone(true)
                .credit("Orbital Uplink Addon", "Control Your Star")
                .config(createConsoleConfigPage())
                .toggle(
                        "Console Launch Cutscenes",
                        "Play 3-phase desk & monitor camera sequence when launching from an Orbital Console",
                        ClientRimulibIntegration::isConsoleCutscenesEnabled,
                        ClientRimulibIntegration::setConsoleCutscenesEnabled
                );

        NetClientApi.receive(S2CWardAlertPacket.PACKET, (payload, ctx) -> {
            wardAlertUntilMs = System.currentTimeMillis() + 4500L;
            ClientConsoleState.showFeedback(false, Component.translatable("message.control_your_star.ward_triggered"));
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                net.minecraft.sounds.SoundEvent sfx = TssSounds.error(); if (sfx != null) mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sfx, 0.92f, 0.85f));
            }
        });

        FX_STAGE.add(frame -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            if (ClientSatelliteCamera.isActive() && mc.screen instanceof SatelliteCameraScreen sat) {
                int tx = sat.getTargetX();
                int ty = sat.getResolvedTargetY();
                int tz = sat.getTargetZ();
                int skillIdx = sat.getSelectedSkillIndex();
                TssBridge.SkillMetadata sk = ClientConsoleState.findSkillByIndex(skillIdx);
                TssPreviewMode mode = sk != null ? TssPreviewMode.fromSkillId(sk.id()) : TssPreviewMode.RAILGUN;
                float blastSize = (mode == TssPreviewMode.GRAVITIA)
                        ? 72.0f
                        : (sk != null ? sk.estimateBlastRadius(sat.getPower()) : 16.0f);
                boolean armed = sat.isArmed();
                boolean warded = isPointWardProtected(tx, ty, tz);
                Recolor turn = resolveSkillRecolor(skillIdx);
                int baseRgb = (sk != null && sk.color() != 0) ? sk.color() : 0x38BDF8;
                float baseR = ((baseRgb >> 16) & 0xFF) / 255.0f;
                float baseG = ((baseRgb >> 8) & 0xFF) / 255.0f;
                float baseB = (baseRgb & 0xFF) / 255.0f;
                Vec3 relTarget = new Vec3(tx + 0.5, ty + 0.2, tz + 0.5).subtract(frame.camera().position());

                frame.pass("orbital_optics", u -> {
                    u.v3("Target", relTarget);
                    u.f4("P0", blastSize, armed ? 1.0f : 0.0f, warded ? 1.0f : 0.0f, (float) mode.shaderId());
                    u.f4("P1", baseR, baseG, baseB, ClientSatelliteCamera.isNightVisionEnabled() ? 1.0f : 0.0f);
                    float[] rc = turn.shader();
                    u.f4("Recolor", rc[0], rc[1], rc[2], rc[3]);
                });

                ScreenFx fx = frame.screen();
                fx.vignette = 0.14f;
                fx.contrast = 0.03f;
                fx.aberration = armed ? 0.06f : 0.02f;
            } else if (ClientLaunchCutscene.isActive()) {
                ClientLaunchCutscene.applyFxFrame(frame);
            } else if (OrbitalConsoleScreen.isScreenOpen()) {
                ScreenFx fx = frame.screen();
                fx.vignette = Math.max(fx.vignette, 0.16f);
                fx.contrast = Math.max(fx.contrast, 0.02f);
            }
        });
    }

    /**
     * Dismisses any floating Rimulib {@link WhiteSpace} hologram (such as Stellar Remote's
     * floating menu) so it never overlaps the Orbital Command Console UI.
     */
    public static void closeExternalWhiteSpace() {
        try {
            if (WhiteSpace.active()) {
                WhiteSpace.clear();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void stopActiveCutscene() {
        try {
            if (CutsceneDirector.active()) {
                CutsceneDirector.clear();
                if (CutsceneDirector.skippable()) {
                    CutsceneDirector.skip();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isConsoleCutscenesEnabled() {
        return consoleCutscenes;
    }

    public static void setConsoleCutscenesEnabled(boolean enabled) {
        consoleCutscenes = enabled;
        CutsceneDirector.setEnabled(enabled);
        if (!enabled && CutsceneDirector.active()) {
            CutsceneDirector.clear();
        }
        if (clientPrefs != null) {
            clientPrefs.set("console_cutscenes", enabled);
            clientPrefs.save();
        }
    }

    public static boolean isDefaultLive3D() {
        return defaultLive3D;
    }

    public static void setDefaultLive3D(boolean enabled) {
        defaultLive3D = enabled;
        if (clientPrefs != null) {
            clientPrefs.set("default_live_3d", enabled);
            clientPrefs.save();
        }
    }

    public static boolean isPhotosensitiveMode() {
        return Photosensitive.on();
    }

    public static void setPhotosensitiveMode(boolean enabled) {
        Photosensitive.set(enabled);
    }

    public static void onLaunchPolicySynced(S2CLaunchPolicyPacket pkt) {
        if (pkt != null && pkt.noteKey() != null && !pkt.noteKey().isBlank()) {
            serverPolicyNote = new ConfigPage.Note(
                    Component.translatable(pkt.noteKey()),
                    pkt.noteError(),
                    System.currentTimeMillis()
            );
        }
    }

    private static ConfigPage createConsoleConfigPage() {
        List<ConfigPage.Section> sections = List.of(
                new ConfigPage.Section(
                        "console",
                        Component.translatable("config.control_your_star.section.console"),
                        List.of(
                                ConfigPage.Row.toggle(
                                        "cutscenes",
                                        Component.translatable("config.control_your_star.cutscenes.title"),
                                        Component.translatable("config.control_your_star.cutscenes.desc")
                                ),
                                ConfigPage.Row.toggle(
                                        "live3d",
                                        Component.translatable("config.control_your_star.live3d.title"),
                                        Component.translatable("config.control_your_star.live3d.desc")
                                ),
                                ConfigPage.Row.toggle(
                                        "films_all",
                                        Component.translatable("config.control_your_star.films_all.title"),
                                        Component.translatable("config.control_your_star.films_all.desc")
                                ),
                                ConfigPage.Row.toggle(
                                        "photosensitive",
                                        Component.translatable("config.control_your_star.photosensitive.title"),
                                        Component.translatable("config.control_your_star.photosensitive.desc")
                                )
                        )
                ),
                new ConfigPage.Section(
                        "cooldown",
                        Component.translatable("config.control_your_star.section.cooldown"),
                        List.of(
                                ConfigPage.Row.toggle(
                                        "block_while_active",
                                        Component.translatable("config.control_your_star.block_while_active.title"),
                                        Component.translatable("config.control_your_star.block_while_active.desc")
                                ),
                                ConfigPage.Row.boxes(
                                        Component.translatable("config.control_your_star.cooldown_seconds.title"),
                                        Component.translatable("config.control_your_star.cooldown_seconds.desc"),
                                        ConfigPage.Box.number(
                                                "cooldown_seconds",
                                                Component.translatable("config.control_your_star.cooldown_seconds.label")
                                        )
                                ),
                                ConfigPage.Row.choice(
                                        "cooldown_scope",
                                        Component.translatable("config.control_your_star.cooldown_scope.title"),
                                        Component.translatable("config.control_your_star.cooldown_scope.desc"),
                                        new ConfigPage.Option("global", Component.translatable("config.control_your_star.cooldown_scope.global")),
                                        new ConfigPage.Option("per_skill", Component.translatable("config.control_your_star.cooldown_scope.per_skill"))
                                ),
                                ConfigPage.Row.toggle(
                                        "cooldown_in_creative",
                                        Component.translatable("config.control_your_star.cooldown_in_creative.title"),
                                        Component.translatable("config.control_your_star.cooldown_in_creative.desc")
                                ),
                                ConfigPage.Row.button(
                                        "clear_cooldowns",
                                        Component.translatable("config.control_your_star.clear_cooldowns.title"),
                                        Component.translatable("config.control_your_star.clear_cooldowns.desc"),
                                        Component.translatable("config.control_your_star.clear_cooldowns.btn"),
                                        false
                                )
                        )
                )
        );

        return new ConfigPage() {
            private ConfigPage.Note lastNote = null;

            @Override
            public boolean allowed() {
                return true;
            }

            @Override
            public void opened() {
                lastNote = null;
                serverPolicyNote = null;
            }

            @Override
            public List<ConfigPage.Section> sections() {
                return sections;
            }

            @Override
            public String value(String key) {
                return switch (key) {
                    case "cutscenes" -> Boolean.toString(isConsoleCutscenesEnabled());
                    case "live3d" -> Boolean.toString(isDefaultLive3D());
                    case "films_all" -> Boolean.toString(CutsceneDirector.everyone());
                    case "photosensitive" -> Boolean.toString(isPhotosensitiveMode());
                    case "block_while_active" -> Boolean.toString(ClientConsoleState.isPolicyBlockWhileStrikeActive());
                    case "cooldown_seconds" -> Integer.toString(ClientConsoleState.getPolicyCooldownSeconds());
                    case "cooldown_scope" -> ClientConsoleState.isPolicyPerSkillScope() ? "per_skill" : "global";
                    case "cooldown_in_creative" -> Boolean.toString(ClientConsoleState.isPolicyApplyInCreative());
                    default -> "false";
                };
            }

            @Override
            public void change(String key, String val) {
                boolean enabled = "true".equalsIgnoreCase(val) || "1".equals(val) || "on".equalsIgnoreCase(val);
                switch (key) {
                    case "cutscenes" -> {
                        setConsoleCutscenesEnabled(enabled);
                        lastNote = new ConfigPage.Note(
                                Component.translatable(enabled
                                        ? "config.control_your_star.note.cutscenes_on"
                                        : "config.control_your_star.note.cutscenes_off"),
                                false, System.currentTimeMillis());
                    }
                    case "live3d" -> {
                        setDefaultLive3D(enabled);
                        lastNote = new ConfigPage.Note(
                                Component.translatable(enabled
                                        ? "config.control_your_star.note.live3d_on"
                                        : "config.control_your_star.note.live3d_off"),
                                false, System.currentTimeMillis());
                    }
                    case "films_all" -> {
                        CutsceneDirector.setEveryone(enabled);
                        lastNote = new ConfigPage.Note(
                                Component.translatable(enabled
                                        ? "config.control_your_star.note.films_all_on"
                                        : "config.control_your_star.note.films_all_off"),
                                false, System.currentTimeMillis());
                    }
                    case "photosensitive" -> {
                        setPhotosensitiveMode(enabled);
                        lastNote = new ConfigPage.Note(
                                Component.translatable(enabled
                                        ? "config.control_your_star.note.photosensitive_on"
                                        : "config.control_your_star.note.photosensitive_off"),
                                false, System.currentTimeMillis());
                    }
                    case "block_while_active" -> ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            ClientConsoleState.isPolicyPerSkillScope(),
                            enabled,
                            ClientConsoleState.isPolicyApplyInCreative(),
                            false
                    ));
                    case "cooldown_seconds" -> {
                        try {
                            String trimmed = val != null ? val.trim() : "";
                            if (trimmed.isEmpty()) {
                                lastNote = new ConfigPage.Note(
                                        Component.translatable("config.control_your_star.note.invalid_number"),
                                        true, System.currentTimeMillis());
                                return;
                            }
                            int secs = ModConfig.clampCooldownSeconds((int) Math.round(Double.parseDouble(trimmed)));
                            ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                                    secs,
                                    ClientConsoleState.isPolicyPerSkillScope(),
                                    ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                                    ClientConsoleState.isPolicyApplyInCreative(),
                                    false
                            ));
                        } catch (NumberFormatException ex) {
                            lastNote = new ConfigPage.Note(
                                    Component.translatable("config.control_your_star.note.invalid_number"),
                                    true, System.currentTimeMillis());
                        }
                    }
                    case "cooldown_scope" -> ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            "per_skill".equalsIgnoreCase(val),
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            ClientConsoleState.isPolicyApplyInCreative(),
                            false
                    ));
                    case "cooldown_in_creative" -> ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            ClientConsoleState.isPolicyPerSkillScope(),
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            enabled,
                            false
                    ));
                    case "clear_cooldowns" -> ModNetwork.sendToServer(new C2SUpdateLaunchPolicyPacket(
                            ClientConsoleState.getPolicyCooldownSeconds(),
                            ClientConsoleState.isPolicyPerSkillScope(),
                            ClientConsoleState.isPolicyBlockWhileStrikeActive(),
                            ClientConsoleState.isPolicyApplyInCreative(),
                            true
                    ));
                    default -> {
                    }
                }
            }

            @Override
            public ConfigPage.Note note() {
                ConfigPage.Note remote = serverPolicyNote;
                if (remote != null && (lastNote == null || remote.at() >= lastNote.at())) {
                    return remote;
                }
                return lastNote;
            }
        };
    }

    public static int resolveSkillColor(int skillIndex, int fallbackColor) {
        Skill skill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, skillIndex);
        if (skill != null) {
            int c = MenuApi.color(skill);
            if ((c & 0x00FFFFFF) != 0) {
                return c;
            }
        }
        return fallbackColor;
    }

    public static Recolor resolveSkillRecolor(int skillIndex) {
        Skill skill = SkillApi.byIndex(TssBridge.TSS_NAMESPACE, skillIndex);
        return skill != null ? MenuApi.recolor(skill) : Recolor.NONE;
    }

    public static boolean isPointWardProtected(int wx, int wy, int wz) {
        if (BulwarkView.shelters(wx + 0.5, wy + 0.5, wz + 0.5)) {
            return true;
        }
        if (ClientConsoleState.mapCache().isTargetInWard(wx, wz)) {
            return true;
        }
        return System.currentTimeMillis() < wardAlertUntilMs;
    }

    public static String filmSkipHintLabel(String action) {
        KeyMapping fk = MenuApi.filmKey();
        if (fk != null) {
            String keyLabel = fk.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
            if (!keyLabel.isBlank()) {
                return "[" + keyLabel + " / ESC] " + action;
            }
        }
        return "[ESC] " + action;
    }
}

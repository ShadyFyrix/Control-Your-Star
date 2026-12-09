package com.lvs.controlyourstar.bridge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves native SoundEvents registered by The Shooting Star (shooting_star_demo)
 * and Rimulib (rimulib) at runtime so the Orbital Command Console matches TSS audio 100%.
 */
public final class TssSounds {
    private static final String TSS = TssBridge.TSS_NAMESPACE;
    private static final String RIMU = "rimulib";

    public static final Identifier ID_UI_CLICK = Identifier.fromNamespaceAndPath(RIMU, "ws_bind");
    public static final Identifier ID_DIAL_TICK = Identifier.fromNamespaceAndPath(RIMU, "ws_hover");
    public static final Identifier ID_SWITCH_TOGGLE = Identifier.fromNamespaceAndPath(TSS, "grav_lock_s1");
    public static final Identifier ID_CONFIRM = Identifier.fromNamespaceAndPath(RIMU, "ws_bound");
    public static final Identifier ID_ERROR = Identifier.fromNamespaceAndPath(RIMU, "ws_deny");
    public static final Identifier ID_DOCK_INSERT = Identifier.fromNamespaceAndPath(TSS, "grav_lock_m1");
    public static final Identifier ID_DOCK_EJECT = Identifier.fromNamespaceAndPath(RIMU, "ws_info_close");
    public static final Identifier ID_SAFETY_ARM = Identifier.fromNamespaceAndPath(TSS, "star_arm");
    public static final Identifier ID_LAUNCH_PRESS = Identifier.fromNamespaceAndPath(TSS, "star_press");
    public static final Identifier ID_GRAVITIA_HATCH = Identifier.fromNamespaceAndPath(TSS, "grav_charge");
    public static final Identifier ID_OMEGA_INIT = Identifier.fromNamespaceAndPath(TSS, "grav_lock_l1");
    public static final Identifier ID_OMEGA_PLASMA = Identifier.fromNamespaceAndPath(TSS, "grav_lock_l2");
    public static final Identifier ID_OMEGA_UNSEAL = Identifier.fromNamespaceAndPath(TSS, "grav_locked");
    public static final Identifier ID_OMEGA_ASSEMBLE = Identifier.fromNamespaceAndPath(TSS, "grav_assemble");
    public static final Identifier ID_OMEGA_IGNITE = Identifier.fromNamespaceAndPath(TSS, "grav_push");
    public static final Identifier ID_TABLE_ENTER = Identifier.fromNamespaceAndPath(RIMU, "ws_info_open");
    public static final Identifier ID_TABLE_EXIT = Identifier.fromNamespaceAndPath(RIMU, "ws_info_close");
    public static final Identifier ID_ABORT = Identifier.fromNamespaceAndPath(TSS, "shield_crack");
    public static final Identifier ID_SCAN_LOCK = Identifier.fromNamespaceAndPath(TSS, "grav_lock_s2");

    private TssSounds() {
    }

    public static @Nullable SoundEvent resolve(Identifier id) {
        return BuiltInRegistries.SOUND_EVENT.getValue(id);
    }

    public static @Nullable SoundEvent uiClick() {
        return resolve(ID_UI_CLICK);
    }

    public static @Nullable SoundEvent dialTick() {
        return resolve(ID_DIAL_TICK);
    }

    public static @Nullable SoundEvent switchToggle() {
        return resolve(ID_SWITCH_TOGGLE);
    }

    public static @Nullable SoundEvent confirm() {
        return resolve(ID_CONFIRM);
    }

    public static @Nullable SoundEvent error() {
        return resolve(ID_ERROR);
    }

    public static @Nullable SoundEvent dockInsert() {
        return resolve(ID_DOCK_INSERT);
    }

    public static @Nullable SoundEvent dockEject() {
        return resolve(ID_DOCK_EJECT);
    }

    public static @Nullable SoundEvent safetyArm() {
        return resolve(ID_SAFETY_ARM);
    }

    public static @Nullable SoundEvent launchPress() {
        return resolve(ID_LAUNCH_PRESS);
    }

    public static @Nullable SoundEvent gravitiaHatch() {
        return resolve(ID_GRAVITIA_HATCH);
    }

    public static @Nullable SoundEvent omegaInit() {
        return resolve(ID_OMEGA_INIT);
    }

    public static @Nullable SoundEvent omegaPlasma() {
        return resolve(ID_OMEGA_PLASMA);
    }

    public static @Nullable SoundEvent omegaUnseal() {
        return resolve(ID_OMEGA_UNSEAL);
    }

    public static @Nullable SoundEvent omegaAssemble() {
        return resolve(ID_OMEGA_ASSEMBLE);
    }

    public static @Nullable SoundEvent omegaIgnite() {
        return resolve(ID_OMEGA_IGNITE);
    }

    public static @Nullable SoundEvent tableEnter() {
        return resolve(ID_TABLE_ENTER);
    }

    public static @Nullable SoundEvent tableExit() {
        return resolve(ID_TABLE_EXIT);
    }

    public static @Nullable SoundEvent abort() {
        return resolve(ID_ABORT);
    }

    public static @Nullable SoundEvent scanLock() {
        return resolve(ID_SCAN_LOCK);
    }

    public static void playWorld(Level level, BlockPos pos, @Nullable SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (level != null && pos != null && sound != null) {
            level.playSound(null, pos, sound, source, volume, pitch);
        }
    }

    public static void playLocal(Level level, double x, double y, double z, @Nullable SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (level != null && sound != null) {
            level.playLocalSound(x, y, z, sound, source, volume, pitch, false);
        }
    }
}

package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.registry.ModRegistry;
import net.minecraft.client.Minecraft;
import com.lvs.controlyourstar.cutscene.OmegaAuthProtocol;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-console client animation state driving the Supercomputer's mechanical docking clamps
 * & bay doors, Gravitia blast shutters, pivoting safety toggle, Quantum Reactor Core spin,
 * holographic projector elevation, interactive player-arm reach, and launch shockwaves.
 */
public final class SupercomputerAnimState {
    public enum HandAction {
        NONE,
        DOCK_INSERT,
        DOCK_REMOVE,
        FLIP_SAFETY,
        OPEN_GRAVITIA,
        PRESS_LAUNCH,
        PRESS_GRAVITIA,
        PRESS_ABORT,
        PRESS_REAR_SWITCH,
        CHARGE_PLASMA,
        TURN_JOG
    }

    public static final int DOCK_INSERT_MAX_TICKS = 36;
    public static final int DOCK_EJECT_MAX_TICKS = 26;

    public static final class Entry {
        public boolean initializedLink = false;
        public boolean lastRemoteLinked = false;
        public float dockAnim = 0.0f;
        public float prevDockAnim = 0.0f;
        public float bootSweep = 1.0f;
        public float prevBootSweep = 1.0f;
        public float coreAngle = 0.0f;
        public float prevCoreAngle = 0.0f;
        public int postLaunchCoolTicks = 0;
        public float ventOpen = 0.0f;
        public float prevVentOpen = 0.0f;

        // Multi-stage interactive bay & hand animation scalars
        public float dockBayOpen = 0.0f;
        public float prevDockBayOpen = 0.0f;
        public int dockInsertTimer = 0;
        public int prevDockInsertTimer = 0;
        public int dockEjectTimer = 0;
        public int prevDockEjectTimer = 0;
        public ItemStack cachedRemote = ItemStack.EMPTY;

        public float gravHatchAnim = 0.0f;
        public float prevGravHatchAnim = 0.0f;
        public float worldArmAnim = 0.0f;
        public float prevWorldArmAnim = 0.0f;
        public float abortPressAnim = 0.0f;
        public float prevAbortPressAnim = 0.0f;
        public float keypadPressAnim = 0.0f;
        public float prevKeypadPressAnim = 0.0f;
        public float rearPressAnim = 0.0f;
        public float prevRearPressAnim = 0.0f;
        public double rearPressU = 0.0;
        public double rearPressV = 0.0;

        public float shockwaveProg = 0.0f;
        public float prevShockwaveProg = 0.0f;
        public boolean shockwaveIsGravitia = false;

        // v2 live motion scalars: boot cascade (1.2s up / 0.6s down), rear fans, Omega auth stage
        public float powerUp = 0.0f;
        public float prevPowerUp = 0.0f;
        public float fanAngle = 0.0f;
        public float prevFanAngle = 0.0f;
        public boolean ctxConsoleOpen = false;
        public int ctxOmegaStep = 0;
        public int ctxOmegaDigits = 0;

        public HandAction handAction = HandAction.NONE;
        public int handActionTicks = 0;
        public int prevHandActionTicks = 0;
        public int handActionDuration = 18;

        public boolean ctxArmed = false;
        public boolean ctxAllowGravitia = true;
        public boolean ctxDockHovered = false;
        public boolean ctxGravHovered = false;
        public boolean ctxGravPending = false;
        public long ctxSeenMs = 0L;
    }

    private static final Map<BlockPos, Entry> STATES = new ConcurrentHashMap<>();
    private static volatile boolean activeLaunchIsGravitia = false;

    private SupercomputerAnimState() {
    }

    public static Entry getOrCreate(BlockPos pos) {
        if (pos == null) {
            return new Entry();
        }
        return STATES.computeIfAbsent(pos.immutable(), k -> new Entry());
    }

    public static void setActiveLaunchIsGravitia(boolean gravitia) {
        activeLaunchIsGravitia = gravitia;
    }

    public static boolean isActiveLaunchGravitia() {
        return activeLaunchIsGravitia;
    }

    public static void observeConsoleContext(
            BlockPos pos,
            boolean armed,
            boolean allowGravitia,
            boolean dockHovered,
            boolean gravHovered,
            boolean gravPending,
            ItemStack remoteStack
    ) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        if (!e.initializedLink) {
            e.worldArmAnim = e.prevWorldArmAnim = armed ? 1.0f : 0.0f;
        }
        e.ctxArmed = armed;
        e.ctxAllowGravitia = allowGravitia;
        e.ctxDockHovered = dockHovered;
        e.ctxGravHovered = gravHovered;
        e.ctxGravPending = gravPending;
        e.ctxSeenMs = System.currentTimeMillis();
        if (remoteStack != null && !remoteStack.isEmpty()) {
            e.cachedRemote = remoteStack.copy();
        }
    }

    public static void observeScreenSession(BlockPos pos, boolean open, int omegaStep, int omegaDigits) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        e.ctxConsoleOpen = open;
        e.ctxOmegaStep = omegaStep;
        e.ctxOmegaDigits = omegaDigits;
        e.ctxSeenMs = System.currentTimeMillis();
    }

    public static void triggerHandAction(BlockPos pos, HandAction action, int durationTicks) {
        if (pos == null || action == null || action == HandAction.NONE) {
            return;
        }
        Entry e = getOrCreate(pos);
        e.handAction = action;
        e.handActionDuration = Math.max(4, durationTicks);
        e.handActionTicks = e.prevHandActionTicks = e.handActionDuration;
        forwardHandRigGesture(pos, e, action);
    }

    private static void forwardHandRigGesture(BlockPos pos, Entry e, HandAction action) {
        double y = ConsoleHubLayout.DECK_Y + 0.05;
        switch (action) {
            case DOCK_INSERT, DOCK_REMOVE -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.DOCK_HANDLE,
                    ConsoleHubLayout.DOCK_U, ConsoleHubLayout.DOCK_V, ConsoleHubLayout.DECK_Y + 0.04, true);
            case CHARGE_PLASMA -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.PLASMA_CHARGE,
                    ConsoleHubLayout.PLASMA_U, ConsoleHubLayout.PLASMA_V, ConsoleHubLayout.DECK_Y + 0.08, true);
            case FLIP_SAFETY -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.FLIP_LEVER,
                    ConsoleHubLayout.SAFE_U, ConsoleHubLayout.SAFE_V, ConsoleHubLayout.DECK_Y + 0.06, false);
            case TURN_JOG -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.DIAL_TURN,
                    ConsoleHubLayout.JOG_U, ConsoleHubLayout.JOG_V, ConsoleHubLayout.DECK_Y + 0.06, false);
            case OPEN_GRAVITIA -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.TAP,
                    ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, y, false);
            case PRESS_GRAVITIA -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.SLAM_LAUNCH,
                    ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, y, false);
            case PRESS_LAUNCH -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.SLAM_LAUNCH,
                    ConsoleHubLayout.LAUNCH_U, ConsoleHubLayout.LAUNCH_V, y, false);
            case PRESS_ABORT -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.SLAM_LAUNCH,
                    ConsoleHubLayout.ABORT_U, ConsoleHubLayout.ABORT_V, ConsoleHubLayout.DECK_Y + 0.04, false);
            case PRESS_REAR_SWITCH -> ConsoleHandRig.triggerGesture(
                    pos, ConsoleHandRig.GestureKind.TAP,
                    e.rearPressU, e.rearPressV, ConsoleHubLayout.DECK_Y + 0.06, e.rearPressU < -0.35);
            default -> {
            }
        }
    }

    public static void triggerLaunchShockwave(BlockPos pos, boolean gravitia) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        e.shockwaveProg = 0.02f;
        e.shockwaveIsGravitia = gravitia;
        spawnBayBurst(pos, gravitia ? ConsoleHubLayout.GRAV_U : ConsoleHubLayout.LAUNCH_U,
                gravitia ? ConsoleHubLayout.GRAV_V : ConsoleHubLayout.LAUNCH_V, gravitia);
    }

    public static void triggerAbortPress(BlockPos pos) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        e.abortPressAnim = 1.0f;
    }

    public static void triggerKeypadPress(BlockPos pos) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        e.keypadPressAnim = 1.0f;
        ConsoleHandRig.triggerGesture(
                pos, ConsoleHandRig.GestureKind.TAP,
                ConsoleHubLayout.KEYPAD_U, ConsoleHubLayout.KEYPAD_V, ConsoleHubLayout.DECK_Y + 0.055, false);
    }

    public static void triggerRearSwitchPress(BlockPos pos, double uMid) {
        triggerRearSwitchPress(pos, uMid, 0.0);
    }

    public static void triggerRearSwitchPress(BlockPos pos, double uMid, double vMid) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        e.rearPressAnim = 1.0f;
        e.rearPressU = uMid;
        e.rearPressV = vMid;
        triggerHandAction(pos, HandAction.PRESS_REAR_SWITCH, 12);
    }

    public static void spawnGravitiaBurst(BlockPos pos) {
        if (pos == null) {
            return;
        }
        spawnBayBurst(pos, ConsoleHubLayout.GRAV_U, ConsoleHubLayout.GRAV_V, true);
    }

    public static float lerpAngleRad(float prev, float curr, float partialTick) {
        float t = Mth.clamp(partialTick, 0.0f, 1.0f);
        float delta = curr - prev;
        if (delta < -Math.PI) {
            delta += Mth.TWO_PI;
        } else if (delta > Math.PI) {
            delta -= Mth.TWO_PI;
        }
        float out = (prev + delta * t) % Mth.TWO_PI;
        return out < 0.0f ? out + Mth.TWO_PI : out;
    }

    public static float lerpDockAnim(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevDockAnim, e.dockAnim);
    }

    public static float lerpDockBayOpen(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevDockBayOpen, e.dockBayOpen);
    }

    public static float lerpDockBayEased(Entry e, float partialTick) {
        // HubRenderHelper already applies smootherStep to both the blast-gate doors and elevator lift,
        // so returning the steady motorized linear scalar avoids triple-stacked snap-open acceleration.
        return lerpDockBayOpen(e, partialTick);
    }

    public static float lerpPowerUp(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevPowerUp, e.powerUp);
    }

    public static float lerpFanAngle(Entry e, float partialTick) {
        return e == null ? 0.0f : lerpAngleRad(e.prevFanAngle, e.fanAngle, partialTick);
    }

    public static float lerpWorldArmAnim(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevWorldArmAnim, e.worldArmAnim);
    }

    public static float lerpGravHatchAnim(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevGravHatchAnim, e.gravHatchAnim);
    }

    public static float lerpAbortPressAnim(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevAbortPressAnim, e.abortPressAnim);
    }

    public static float lerpKeypadPressAnim(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevKeypadPressAnim, e.keypadPressAnim);
    }

    public static float lerpRearPressAnim(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevRearPressAnim, e.rearPressAnim);
    }

    public static float lerpBootSweep(Entry e, float partialTick) {
        return e == null ? 1.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevBootSweep, e.bootSweep);
    }

    public static float lerpCoreAngle(Entry e, float partialTick) {
        return e == null ? 0.0f : lerpAngleRad(e.prevCoreAngle, e.coreAngle, partialTick);
    }

    public static float lerpVentOpen(Entry e, float partialTick) {
        return e == null ? 0.0f : Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevVentOpen, e.ventOpen);
    }

    public static float lerpShockwaveProg(Entry e, float partialTick) {
        if (e == null || e.shockwaveProg <= 0.0f) {
            return 0.0f;
        }
        return Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevShockwaveProg, e.shockwaveProg);
    }

    public static float getDockInsertProgress(Entry e) {
        return getDockInsertProgress(e, 1.0f);
    }

    public static float getDockInsertProgress(Entry e, float partialTick) {
        if (e == null) {
            return 1.0f;
        }
        float ticksLeft = Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevDockInsertTimer, e.dockInsertTimer);
        if (ticksLeft <= 0.0f) {
            return e.lastRemoteLinked ? 1.0f : 0.0f;
        }
        return Mth.clamp(1.0f - (ticksLeft / (float) DOCK_INSERT_MAX_TICKS), 0.0f, 1.0f);
    }

    public static float getDockEjectProgress(Entry e) {
        return getDockEjectProgress(e, 1.0f);
    }

    public static float getDockEjectProgress(Entry e, float partialTick) {
        if (e == null) {
            return 1.0f;
        }
        float ticksLeft = Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevDockEjectTimer, e.dockEjectTimer);
        if (ticksLeft <= 0.0f) {
            return 1.0f;
        }
        return Mth.clamp(1.0f - (ticksLeft / (float) DOCK_EJECT_MAX_TICKS), 0.0f, 1.0f);
    }

    public static float getHandProgress(Entry e) {
        return getHandProgress(e, 1.0f);
    }

    public static float getHandProgress(Entry e, float partialTick) {
        if (e == null || e.handAction == HandAction.NONE || e.handActionDuration <= 0) {
            return -1.0f;
        }
        float ticksLeft = Mth.lerp(Mth.clamp(partialTick, 0.0f, 1.0f), e.prevHandActionTicks, e.handActionTicks);
        if (ticksLeft <= 0.0f) {
            return -1.0f;
        }
        return Mth.clamp(1.0f - (ticksLeft / (float) e.handActionDuration), 0.0f, 1.0f);
    }

    public static void observeRemoteState(BlockPos pos, boolean remoteLinked, boolean playVoiceAndParticles) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        if (!e.initializedLink) {
            e.initializedLink = true;
            e.lastRemoteLinked = remoteLinked;
            e.dockAnim = e.prevDockAnim = remoteLinked ? 1.0f : 0.0f;
            e.dockBayOpen = e.prevDockBayOpen = remoteLinked ? 1.0f : 0.0f;
            e.bootSweep = e.prevBootSweep = remoteLinked ? 1.0f : 0.0f;
            return;
        }
        if (remoteLinked != e.lastRemoteLinked) {
            e.lastRemoteLinked = remoteLinked;
            if (remoteLinked) {
                e.bootSweep = e.prevBootSweep = 0.0f;
                e.dockInsertTimer = e.prevDockInsertTimer = DOCK_INSERT_MAX_TICKS;
                e.dockEjectTimer = e.prevDockEjectTimer = 0;
                triggerHandAction(pos, HandAction.DOCK_INSERT, 22);
                if (playVoiceAndParticles) {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.level != null) {
                        TssSounds.playLocal(mc.level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, TssSounds.dockInsert(), net.minecraft.sounds.SoundSource.BLOCKS, 0.85f, 1.0f);
                    }
                    spawnDockSparks(pos);
                }
            } else {
                e.dockEjectTimer = e.prevDockEjectTimer = DOCK_EJECT_MAX_TICKS;
                e.dockInsertTimer = e.prevDockInsertTimer = 0;
                triggerHandAction(pos, HandAction.DOCK_REMOVE, 14);
                if (playVoiceAndParticles) {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.level != null) {
                        TssSounds.playLocal(mc.level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, TssSounds.dockEject(), net.minecraft.sounds.SoundSource.BLOCKS, 0.85f, 1.0f);
                    }
                }
            }
        }
    }

    public static void triggerPostLaunchCooldown(BlockPos pos) {
        if (pos == null) {
            return;
        }
        Entry e = getOrCreate(pos);
        e.postLaunchCoolTicks = 80;
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        long nowMs = System.currentTimeMillis();
        for (Map.Entry<BlockPos, Entry> kv : STATES.entrySet()) {
            BlockPos pos = kv.getKey();
            Entry e = kv.getValue();

            e.prevDockAnim = e.dockAnim;
            e.prevDockBayOpen = e.dockBayOpen;
            e.prevWorldArmAnim = e.worldArmAnim;
            e.prevGravHatchAnim = e.gravHatchAnim;
            e.prevAbortPressAnim = e.abortPressAnim;
            e.prevKeypadPressAnim = e.keypadPressAnim;
            e.prevRearPressAnim = e.rearPressAnim;
            e.prevBootSweep = e.bootSweep;
            e.prevCoreAngle = e.coreAngle;
            e.prevVentOpen = e.ventOpen;
            e.prevShockwaveProg = e.shockwaveProg;
            e.prevPowerUp = e.powerUp;
            e.prevFanAngle = e.fanAngle;
            e.prevHandActionTicks = e.handActionTicks;
            e.prevDockInsertTimer = e.dockInsertTimer;
            e.prevDockEjectTimer = e.dockEjectTimer;

            if (nowMs - e.ctxSeenMs > 500L) {
                e.ctxDockHovered = false;
                e.ctxGravHovered = false;
                e.ctxConsoleOpen = false;
                e.ctxOmegaStep = 0;
                e.ctxOmegaDigits = 0;
            }

            // 1.2s cascading boot-up (24 ticks) when console opens, 0.6s reverse shutdown (12 ticks) on close
            if (e.ctxConsoleOpen) {
                e.powerUp = Math.min(1.0f, e.powerUp + 0.042f);
            } else {
                e.powerUp = Math.max(0.0f, e.powerUp - 0.084f);
            }

            float fanSpeed = e.postLaunchCoolTicks > 0 ? 0.58f
                    : (e.ctxArmed ? 0.40f : (e.lastRemoteLinked ? 0.24f : 0.10f));
            e.fanAngle = (e.fanAngle + fanSpeed) % Mth.TWO_PI;

            float targetDock = e.lastRemoteLinked ? 1.0f : 0.0f;
            if (e.dockAnim < targetDock) {
                e.dockAnim = Math.min(targetDock, e.dockAnim + 0.055f);
            } else if (e.dockAnim > targetDock) {
                e.dockAnim = Math.max(targetDock, e.dockAnim - 0.055f);
            }

            boolean wantBayOpen = e.ctxDockHovered || e.lastRemoteLinked || e.dockInsertTimer > 0 || e.dockEjectTimer > 0;
            float targetBay = wantBayOpen ? 1.0f : 0.0f;
            if (e.dockBayOpen < targetBay) {
                e.dockBayOpen = Math.min(targetBay, e.dockBayOpen + 0.036f);
            } else if (e.dockBayOpen > targetBay) {
                e.dockBayOpen = Math.max(targetBay, e.dockBayOpen - 0.032f);
            }

            if (e.dockInsertTimer > 0) {
                e.dockInsertTimer--;
            }
            if (e.dockEjectTimer > 0) {
                e.dockEjectTimer--;
                if (e.dockEjectTimer == 0 && !e.lastRemoteLinked) {
                    e.cachedRemote = ItemStack.EMPTY;
                }
            }

            float targetArm = e.ctxArmed ? 1.0f : 0.0f;
            e.worldArmAnim += (targetArm - e.worldArmAnim) * 0.18f;
            if (Math.abs(targetArm - e.worldArmAnim) < 0.002f) {
                e.worldArmAnim = targetArm;
            }

            float targetGravHatch;
            if (!e.ctxArmed || !e.ctxAllowGravitia) {
                targetGravHatch = 0.0f;
            } else if (e.ctxOmegaStep >= OmegaAuthProtocol.STAGE_UNSEALED || e.ctxGravPending || activeLaunchIsGravitia) {
                targetGravHatch = 1.0f;
            } else {
                targetGravHatch = OmegaAuthProtocol.targetHatchOpenForStage(e.ctxOmegaStep);
            }
            if (e.gravHatchAnim < targetGravHatch) {
                e.gravHatchAnim = Math.min(targetGravHatch, e.gravHatchAnim + 0.042f);
            } else if (e.gravHatchAnim > targetGravHatch) {
                e.gravHatchAnim = Math.max(targetGravHatch, e.gravHatchAnim - 0.048f);
            }

            if (e.handActionTicks > 0) {
                e.handActionTicks--;
                if (e.handActionTicks == 0) {
                    e.handAction = HandAction.NONE;
                }
            }

            e.abortPressAnim = Math.max(0.0f, e.abortPressAnim - 0.14f);
            e.keypadPressAnim = Math.max(0.0f, e.keypadPressAnim - 0.14f);
            e.rearPressAnim = Math.max(0.0f, e.rearPressAnim - 0.14f);

            if (e.shockwaveProg > 0.0f) {
                e.shockwaveProg += 0.075f;
                if (e.shockwaveProg >= 1.0f) {
                    e.shockwaveProg = 0.0f;
                }
            }

            if (e.lastRemoteLinked) {
                e.bootSweep = Math.min(1.0f, e.bootSweep + 0.06f);
            } else {
                e.bootSweep = Math.max(0.0f, e.bootSweep - 0.10f);
            }

            float spinSpeed = e.postLaunchCoolTicks > 0 ? 0.10f : (e.lastRemoteLinked ? 0.18f : 0.03f);
            e.coreAngle = (e.coreAngle + spinSpeed) % (Mth.TWO_PI);

            if (e.postLaunchCoolTicks > 0) {
                e.postLaunchCoolTicks--;
                e.ventOpen = Math.min(1.0f, e.ventOpen + 0.22f);
                if (!com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene.isActive()
                        && !com.lvs.controlyourstar.client.gui.OrbitalConsoleScreen.isScreenOpen()
                        && mc.level.getRandom().nextInt(3) == 0) {
                    spawnCooldownSteam(mc, pos);
                }
            } else {
                e.ventOpen = Math.max(0.0f, e.ventOpen - 0.10f);
            }
        }
    }

    private static Vec3 bayWorldPos(Minecraft mc, BlockPos pos, double u, double v) {
        Direction facing = Direction.NORTH;
        if (mc != null && mc.level != null) {
            BlockState st = mc.level.getBlockState(pos);
            if (st.hasProperty(OrbitalConsoleBlock.FACING)) {
                facing = st.getValue(OrbitalConsoleBlock.FACING);
            }
        }
        return ConsoleHubLayout.computeBasis(pos, facing).worldPoint(u, v, ConsoleHubLayout.DECK_Y + 0.05);
    }

    private static void spawnDockSparks(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 c = bayWorldPos(mc, pos, ConsoleHubLayout.DOCK_U, ConsoleHubLayout.DOCK_V);
        for (int i = 0; i < 12; i++) {
            double ox = (mc.level.getRandom().nextDouble() - 0.5) * 0.26;
            double oz = (mc.level.getRandom().nextDouble() - 0.5) * 0.22;
            mc.level.addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    c.x + ox, c.y + 0.03, c.z + oz,
                    ox * 0.14, 0.06 + mc.level.getRandom().nextDouble() * 0.05, oz * 0.14
            );
        }
    }

    private static void spawnBayBurst(BlockPos pos, double u, double v, boolean gravitia) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 c = bayWorldPos(mc, pos, u, v);
        for (int i = 0; i < 14; i++) {
            double ox = (mc.level.getRandom().nextDouble() - 0.5) * 0.22;
            double oz = (mc.level.getRandom().nextDouble() - 0.5) * 0.22;
            mc.level.addParticle(
                    gravitia ? ParticleTypes.WITCH : ParticleTypes.ELECTRIC_SPARK,
                    c.x + ox, c.y + 0.04, c.z + oz,
                    ox * 0.18, 0.07 + mc.level.getRandom().nextDouble() * 0.06, oz * 0.18
            );
            if (gravitia && i % 2 == 0) {
                mc.level.addParticle(ParticleTypes.PORTAL, c.x + ox, c.y + 0.08, c.z + oz, ox * 0.2, 0.08, oz * 0.2);
            }
        }
    }

    private static void spawnCooldownSteam(Minecraft mc, BlockPos pos) {
        for (int side = -1; side <= 1; side += 2) {
            double px = pos.getX() + 0.5 + side * 0.68 + (mc.level.getRandom().nextDouble() - 0.5) * 0.08;
            double py = pos.getY() + 0.28 + (mc.level.getRandom().nextDouble() - 0.5) * 0.08;
            double pz = pos.getZ() + 0.5 + (mc.level.getRandom().nextDouble() - 0.5) * 0.22;
            mc.level.addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    px, py, pz,
                    side * 0.025, 0.015 + mc.level.getRandom().nextDouble() * 0.01, 0.0
            );
            if (mc.level.getRandom().nextInt(3) == 0) {
                mc.level.addParticle(ParticleTypes.END_ROD, px, py + 0.04, pz, side * 0.018, 0.02, 0.0);
            }
        }
    }
}

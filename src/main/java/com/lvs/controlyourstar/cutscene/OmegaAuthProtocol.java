package com.lvs.controlyourstar.cutscene;

/**
 * Pure multi-step physical hardware interlock protocol for SS-06 Gravitia (zero number typing, zero holding):
 * <ol>
 *   <li>Safety Interlock Lever must be manually flipped to ARMED (no auto-arm).</li>
 *   <li>Click Gravitia Vault to initiate Omega Sequence (Stage 1: blast doors crack open 30%).</li>
 *   <li>Click the Quantum Plasma Core (Left Wing) to overcharge power routing (Stage 2: doors open 65%).</li>
 *   <li>Click/Scroll the Main Jog Dial (Center Deck) to calibrate gravitational phase (Stage 3: UNSEALED 100%, 12s window).</li>
 *   <li>Single click on the unsealed Gravitia Core / Launch button ignites SS-06 Gravitia immediately.</li>
 * </ol>
 */
public final class OmegaAuthProtocol {
    public static final int STAGE_IDLE = 0;
    public static final int STAGE_PLASMA_OVERCHARGE = 1;
    public static final int STAGE_JOG_CALIBRATE = 2;
    public static final int STAGE_UNSEALED = 3;

    public static final long STEP_WINDOW_MS = 25_000L;
    public static final long UNSEALED_WINDOW_MS = 12_000L;
    public static final long SILENT_GRAVITIA_SUPPRESS_MS = 120_000L;
    public static final long SILENT_STANDARD_SUPPRESS_MS = 15_000L;

    public enum StepResult {
        IGNORED,
        ADVANCED_TO_JOG,
        UNSEALED,
        WRONG_STEP
    }

    private int stage = STAGE_IDLE;
    private long deadlineMs = 0L;

    public int stage() {
        return stage;
    }

    public long deadlineMs() {
        return deadlineMs;
    }

    public void reset() {
        this.stage = STAGE_IDLE;
        this.deadlineMs = 0L;
    }

    public boolean tickExpire(long nowMs) {
        if (stage != STAGE_IDLE && nowMs > deadlineMs) {
            reset();
            return true;
        }
        return false;
    }

    public boolean isActive(long nowMs) {
        return stage != STAGE_IDLE && nowMs <= deadlineMs;
    }

    public boolean isAwaitingPlasma(long nowMs) {
        return stage == STAGE_PLASMA_OVERCHARGE && nowMs <= deadlineMs;
    }

    public boolean isAwaitingJog(long nowMs) {
        return stage == STAGE_JOG_CALIBRATE && nowMs <= deadlineMs;
    }

    public boolean isUnsealed(long nowMs) {
        return stage == STAGE_UNSEALED && nowMs <= deadlineMs;
    }

    public int completedPrepSteps() {
        return switch (stage) {
            case STAGE_JOG_CALIBRATE -> 1;
            case STAGE_UNSEALED -> 2;
            default -> 0;
        };
    }

    public int remainingSeconds(long nowMs) {
        if (stage == STAGE_IDLE || nowMs >= deadlineMs) {
            return 0;
        }
        return (int) ((deadlineMs - nowMs + 999L) / 1000L);
    }

    public void startSequence(long nowMs) {
        this.stage = STAGE_PLASMA_OVERCHARGE;
        this.deadlineMs = nowMs + STEP_WINDOW_MS;
    }

    public StepResult triggerPlasmaOvercharge(long nowMs) {
        if (stage == STAGE_IDLE) {
            return StepResult.IGNORED;
        }
        if (nowMs > deadlineMs) {
            reset();
            return StepResult.IGNORED;
        }
        if (stage == STAGE_PLASMA_OVERCHARGE) {
            this.stage = STAGE_JOG_CALIBRATE;
            this.deadlineMs = nowMs + STEP_WINDOW_MS;
            return StepResult.ADVANCED_TO_JOG;
        }
        return StepResult.WRONG_STEP;
    }

    public StepResult triggerJogCalibrate(long nowMs) {
        if (stage == STAGE_IDLE) {
            return StepResult.IGNORED;
        }
        if (nowMs > deadlineMs) {
            reset();
            return StepResult.IGNORED;
        }
        if (stage == STAGE_JOG_CALIBRATE) {
            this.stage = STAGE_UNSEALED;
            this.deadlineMs = nowMs + UNSEALED_WINDOW_MS;
            return StepResult.UNSEALED;
        }
        return StepResult.WRONG_STEP;
    }

    public static float targetHatchOpenForStage(int stage) {
        return switch (stage) {
            case STAGE_PLASMA_OVERCHARGE -> 0.30f;
            case STAGE_JOG_CALIBRATE -> 0.65f;
            case STAGE_UNSEALED -> 1.00f;
            default -> 0.00f;
        };
    }

    public static long silentSuppressionDurationMs(boolean isGravitia) {
        return isGravitia ? SILENT_GRAVITIA_SUPPRESS_MS : SILENT_STANDARD_SUPPRESS_MS;
    }
}

package com.lvs.controlyourstar.cutscene;

import java.util.Random;

/**
 * Pure 3-step Omega Launch Authorization state machine for SS-06 Gravitia:
 * <ol>
 *   <li>Safety Interlock must be manually flipped to ARMED (no auto-arm).</li>
 *   <li>Player punches a random 4-digit code on the 3D Tactical Keypad (or keyboard 0-9) within 20s.</li>
 *   <li>Vault unseals for 10s; one final click on the Gravitia Core / Launch button ignites immediately.</li>
 * </ol>
 */
public final class OmegaAuthProtocol {
    public static final int STAGE_IDLE = 0;
    public static final int STAGE_CODE_ENTRY = 1;
    public static final int STAGE_UNSEALED = 2;

    public static final long CODE_WINDOW_MS = 20_000L;
    public static final long UNSEALED_WINDOW_MS = 10_000L;
    public static final long SILENT_GRAVITIA_SUPPRESS_MS = 120_000L;
    public static final long SILENT_STANDARD_SUPPRESS_MS = 15_000L;

    public enum KeyResult {
        IGNORED,
        DIGIT_OK,
        WRONG_DIGIT,
        CLEARED,
        UNSEALED
    }

    private static final char[][] KEYPAD_GRID = {
            {'1', '2', '3'},
            {'4', '5', '6'},
            {'7', '8', '9'},
            {'C', '0', 'E'}
    };

    private int stage = STAGE_IDLE;
    private String expectedCode = "";
    private String enteredCode = "";
    private long deadlineMs = 0L;

    public int stage() {
        return stage;
    }

    public String expectedCode() {
        return expectedCode;
    }

    public String enteredCode() {
        return enteredCode;
    }

    public int enteredDigits() {
        return enteredCode.length();
    }

    public long deadlineMs() {
        return deadlineMs;
    }

    public void reset() {
        this.stage = STAGE_IDLE;
        this.expectedCode = "";
        this.enteredCode = "";
        this.deadlineMs = 0L;
    }

    public boolean tickExpire(long nowMs) {
        if (stage != STAGE_IDLE && nowMs > deadlineMs) {
            reset();
            return true;
        }
        return false;
    }

    public boolean isAwaitingCode(long nowMs) {
        return stage == STAGE_CODE_ENTRY && nowMs <= deadlineMs;
    }

    public boolean isUnsealed(long nowMs) {
        return stage == STAGE_UNSEALED && nowMs <= deadlineMs;
    }

    public int remainingSeconds(long nowMs) {
        if (stage == STAGE_IDLE || nowMs >= deadlineMs) {
            return 0;
        }
        return (int) ((deadlineMs - nowMs + 999L) / 1000L);
    }

    public String startChallenge(long nowMs, Random rng) {
        int val = rng != null ? rng.nextInt(10000) : 4827;
        return startChallengeWithCode(nowMs, String.format(java.util.Locale.ROOT, "%04d", Math.floorMod(val, 10000)));
    }

    public String startChallengeWithCode(long nowMs, String fourDigitCode) {
        this.stage = STAGE_CODE_ENTRY;
        this.expectedCode = (fourDigitCode != null && fourDigitCode.length() == 4) ? fourDigitCode : "4827";
        this.enteredCode = "";
        this.deadlineMs = nowMs + CODE_WINDOW_MS;
        return this.expectedCode;
    }

    public KeyResult inputKey(char key, long nowMs) {
        if (stage != STAGE_CODE_ENTRY) {
            return KeyResult.IGNORED;
        }
        if (nowMs > deadlineMs) {
            reset();
            return KeyResult.IGNORED;
        }
        if (key == 'C' || key == 'c' || key == '\b') {
            enteredCode = "";
            return KeyResult.CLEARED;
        }
        if (key == 'E' || key == 'e') {
            return KeyResult.IGNORED;
        }
        if (key >= '0' && key <= '9') {
            int pos = enteredCode.length();
            if (pos < expectedCode.length() && expectedCode.charAt(pos) == key) {
                enteredCode = enteredCode + key;
                if (enteredCode.length() >= expectedCode.length()) {
                    stage = STAGE_UNSEALED;
                    deadlineMs = nowMs + UNSEALED_WINDOW_MS;
                    return KeyResult.UNSEALED;
                }
                return KeyResult.DIGIT_OK;
            }
            enteredCode = "";
            return KeyResult.WRONG_DIGIT;
        }
        return KeyResult.IGNORED;
    }

    /**
     * Maps local Desk Right coordinates (lx, ly) inside the 3D Tactical Keypad footprint
     * to a 3x4 keypad token ('1'-'9', 'C'=CLR, '0', 'E'=ENT).
     */
    public static char mapKeypadCell(double lx, double ly, double x0, double x1, double y0, double y1) {
        double u = (lx - x0) / Math.max(1.0e-6, x1 - x0);
        double v = (y1 - ly) / Math.max(1.0e-6, y1 - y0);
        int col = Math.max(0, Math.min(2, (int) Math.floor(u * 3.0)));
        int row = Math.max(0, Math.min(3, (int) Math.floor(v * 4.0)));
        return KEYPAD_GRID[row][col];
    }

    public static String keyLabel(char token) {
        return switch (token) {
            case 'C' -> "CLR";
            case 'E' -> "ENT";
            default -> String.valueOf(token);
        };
    }

    public static long silentSuppressionDurationMs(boolean isGravitia) {
        return isGravitia ? SILENT_GRAVITIA_SUPPRESS_MS : SILENT_STANDARD_SUPPRESS_MS;
    }
}

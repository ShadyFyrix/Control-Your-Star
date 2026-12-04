package com.lvs.controlyourstar.bridge;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Holds the per-thread remote strike target override during a console-initiated cast.
 * Always cleared via {@link #withRemoteTarget(TargetOverride, Supplier)} so hand-held
 * Stellar Remote casts remain unaffected.
 */
public final class RemoteCastContext {
    public record TargetOverride(double x, double y, double z, boolean autoSurfaceY) {
    }

    private static final ThreadLocal<TargetOverride> CURRENT = new ThreadLocal<>();

    private RemoteCastContext() {
    }

    public static TargetOverride current() {
        return CURRENT.get();
    }

    public static boolean isActive() {
        return CURRENT.get() != null;
    }

    public static <T> T withRemoteTarget(TargetOverride override, Supplier<T> action) {
        Objects.requireNonNull(override, "override");
        Objects.requireNonNull(action, "action");
        TargetOverride previous = CURRENT.get();
        CURRENT.set(override);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static void withRemoteTarget(TargetOverride override, Runnable action) {
        withRemoteTarget(override, () -> {
            action.run();
            return null;
        });
    }
}

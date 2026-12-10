package io.k9ops.application.audit;

import io.k9ops.domain.shared.UuidV7;
import java.util.function.Supplier;

/** Per-thread correlation ID carried from the HTTP filter, job or CLI into audit writes. */
public final class CorrelationContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private CorrelationContext() {
    }

    public static void set(String correlationId) {
        CURRENT.set(correlationId);
    }

    public static String get() {
        return CURRENT.get();
    }

    public static String currentOrNew() {
        String current = CURRENT.get();
        if (current == null || current.isBlank()) {
            return UuidV7.generateString();
        }
        return current;
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static <T> T withCorrelation(String correlationId, Supplier<T> action) {
        String previous = CURRENT.get();
        CURRENT.set(correlationId);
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
}

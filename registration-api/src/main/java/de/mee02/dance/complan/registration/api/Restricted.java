package de.mee02.dance.complan.registration.api;

import java.util.function.Function;

/**
 * A field of a person's data that the actor may not be allowed to see. {@link #hidden()} means "not allowed";
 * a visible field can still be {@code null} when nothing is stored.
 */
public record Restricted<T>(boolean visible, T value) {
    public static <T> Restricted<T> of(T value) {
        return new Restricted<>(true, value);
    }

    public static <T> Restricted<T> hidden() {
        return new Restricted<>(false, null);
    }

    /** The value; throws if hidden. */
    public T get() {
        if (!visible) throw new IllegalStateException("The field is not visible to this actor");
        return value;
    }

    public T orElse(T fallback) {
        return visible && value != null ? value : fallback;
    }

    public <R> Restricted<R> map(Function<T, R> f) {
        return visible ? Restricted.of(value == null ? null : f.apply(value)) : Restricted.hidden();
    }
}

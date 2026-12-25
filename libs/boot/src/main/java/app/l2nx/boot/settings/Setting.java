/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.util.List;
import java.util.function.Supplier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.BindHandler;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;

/**
 * A group of settings that a reload changes while the server runs. A reader that needs two values takes the record once, or
 * a reload may come between them. A bean gets it as a {@link Supplier}; the constant is for code no bean reaches yet.
 */
public final class Setting<T extends Record> implements Supplier<T> {
    private final String prefix;
    private final Class<T> type;

    // Written by the start and by the loop of a reload, read by network threads and background tasks as well.
    private volatile T value;

    private Setting(Class<T> type) {
        this.type = type;
        prefix = type.getAnnotation(ConfigurationProperties.class).value();
        value = new Binder(List.of()).bindOrCreate(prefix, type);
    }

    /** Holds the defaults until the start has read the configuration. */
    public static <T extends Record> Setting<T> of(Class<T> type) {
        return new Setting<>(type);
    }

    @Override
    public T get() {
        return value;
    }

    public String prefix() {
        return prefix;
    }

    /** Changes nothing yet. @return puts what was read in place */
    Runnable read(Binder binder, BindHandler checks) {
        final T read = binder.bindOrCreate(prefix, Bindable.of(type), checks);
        return () -> value = read;
    }
}

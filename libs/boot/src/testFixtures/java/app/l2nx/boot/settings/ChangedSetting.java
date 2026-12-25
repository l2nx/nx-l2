/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.bind.BindHandler;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.handler.NoUnboundElementsBindHandler;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

/** Another value of a setting while a test runs; closing it puts the old one back. */
public final class ChangedSetting<T extends Record> implements AutoCloseable {
    private static final String VALUE = "value";

    private final Setting<T> setting;
    private final T before;

    private ChangedSetting(Setting<T> setting) {
        this.setting = setting;
        before = setting.get();
    }

    public static <T extends Record> ChangedSetting<T> of(Setting<T> setting, T value) {
        final ChangedSetting<T> changed = new ChangedSetting<>(setting);
        changed.to(value);
        return changed;
    }

    /** @param changes to the defaults, by the names an operator uses, such as {@code party-size=3} */
    public static <T extends Record> ChangedSetting<T> of(Setting<T> setting, String... changes) {
        final ChangedSetting<T> changed = new ChangedSetting<>(setting);
        changed.to(changes);
        return changed;
    }

    /** The defaults with these changes, whatever was changed before. */
    public void to(String... changes) {
        final Map<String, String> named = Arrays.stream(changes)
                .map(change -> change.split("=", 2))
                .collect(Collectors.toMap(change -> setting.prefix() + "." + change[0], change -> change[1]));
        final Binder binder = new Binder(new MapConfigurationPropertySource(named));
        setting.read(binder, new NoUnboundElementsBindHandler(BindHandler.DEFAULT))
                .run();
    }

    public void to(T value) {
        ReflectionTestUtils.setField(setting, VALUE, value);
    }

    @Override
    public void close() {
        to(before);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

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

    public void to(T value) {
        ReflectionTestUtils.setField(setting, VALUE, value);
    }

    @Override
    public void close() {
        to(before);
    }
}

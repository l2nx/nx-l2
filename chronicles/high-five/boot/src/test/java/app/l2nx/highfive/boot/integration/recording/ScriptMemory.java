/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.mechanics.script.Quest;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.util.ReflectionUtils;

/**
 * What a script keeps in fields of its own, as it was before the first case: an answer must not depend on the players of
 * the cases before it.
 */
final class ScriptMemory {
    private final List<Runnable> restores = new ArrayList<>();

    ScriptMemory(Object script) {
        for (Class<?> type = script.getClass();
                (type != Quest.class) && (type != Object.class);
                type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                keep(script, field);
            }
        }
    }

    void restore() {
        restores.forEach(Runnable::run);
    }

    private void keep(Object script, Field field) {
        ReflectionUtils.makeAccessible(field);
        final Object value = ReflectionUtils.getField(field, script);
        if (!Modifier.isFinal(field.getModifiers())) {
            restores.add(() -> ReflectionUtils.setField(field, script, value));
        }
        if (value instanceof Map<?, ?> map) {
            keepEntries(map);
        } else if (value instanceof Collection<?> collection) {
            keepElements(collection);
        }
    }

    // Written only when it has changed: the constants of a script cannot be written.
    private <K, V> void keepEntries(Map<K, V> map) {
        final Map<K, V> before = new LinkedHashMap<>(map);
        restores.add(() -> {
            if (!before.equals(map)) {
                map.clear();
                map.putAll(before);
            }
        });
    }

    private <T> void keepElements(Collection<T> collection) {
        final List<T> before = new ArrayList<>(collection);
        restores.add(() -> {
            if (!before.equals(new ArrayList<>(collection))) {
                collection.clear();
                collection.addAll(before);
            }
        });
    }
}

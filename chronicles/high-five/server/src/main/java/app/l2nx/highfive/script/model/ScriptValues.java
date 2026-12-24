/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.HashMap;
import java.util.Map;

/** What the scripts keep of one owner. A value of 0 is none at all. */
public record ScriptValues(Map<ScriptValueName, Long> byName) {
    public static final ComponentKey<ScriptValues> KEY = ComponentKey.of(ScriptValues.class);
    public static final ScriptValues NONE = new ScriptValues(Map.of());

    public ScriptValues {
        byName = Map.copyOf(byName);
    }

    public long get(ScriptValueName name) {
        return byName.getOrDefault(name, 0L);
    }

    public ScriptValues with(ScriptValueName name, long value) {
        if (get(name) == value) {
            return this;
        }
        final Map<ScriptValueName, Long> changed = new HashMap<>(byName);
        if (value == 0) {
            changed.remove(name);
        } else {
            changed.put(name, value);
        }
        return new ScriptValues(changed);
    }
}

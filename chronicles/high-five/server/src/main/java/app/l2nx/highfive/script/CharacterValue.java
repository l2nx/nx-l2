/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.model.ScriptValueName;
import app.l2nx.highfive.script.model.ScriptValues;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A number a script keeps for a character for good, outside the progress of a quest. A constant of the script. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class CharacterValue {
    private final ScriptValueName name;

    /** Both are stored: a new name forgets what was kept under the old one. */
    public static CharacterValue named(String script, String name) {
        return new CharacterValue(new ScriptValueName(script, name));
    }

    ScriptValueName name() {
        return name;
    }

    /** 0 for a character it was never set for. */
    public long of(Player player) {
        return valuesOf(player).get(name);
    }

    public void set(Player player, long value) {
        ScriptValues.KEY.attach(player, valuesOf(player).with(name, value));
    }

    private static ScriptValues valuesOf(Player player) {
        final ScriptValues values = ScriptValues.KEY.get(player);
        return values == null ? ScriptValues.NONE : values;
    }
}

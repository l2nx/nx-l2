/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Player;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A number a script keeps for a character for good, outside the progress of a quest. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class CharacterValue {
    private final String name;

    /** @param name it is stored under, unique among all scripts */
    public static CharacterValue named(String name) {
        return new CharacterValue(name);
    }

    /** 0 for a character it was never set for. */
    public long of(Player player) {
        return player.getVariables().getLong(name, 0);
    }

    public void set(Player player, long value) {
        player.getVariables().set(name, value);
    }
}

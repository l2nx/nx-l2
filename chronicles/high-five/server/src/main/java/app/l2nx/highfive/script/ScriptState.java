/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.WorldObject;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * What a script remembers of an NPC or a player while they are in the world. It refers to other objects by handle: a
 * reference would keep a dismissed summon in memory.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ScriptState<T> {
    private final Class<T> type;
    private final Supplier<T> fresh;

    public static <T> ScriptState<T> of(Class<T> type, Supplier<T> fresh) {
        return new ScriptState<>(type, fresh);
    }

    /** Begins fresh with each respawn and each entry of the player. */
    public T of(WorldObject object) {
        return of(Lives.of(object));
    }

    /** For what is no object of the world, such as a reflection. */
    public T of(Life life) {
        return life.state(this, type, fresh);
    }
}

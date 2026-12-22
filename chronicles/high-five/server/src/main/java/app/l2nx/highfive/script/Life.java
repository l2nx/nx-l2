/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * One stay in the world (NPC: spawn to decay; player: enter to leave; reflection: until destroyed).
 * What scripts hang on it ends with it.
 */
@SingleWriter
public final class Life {
    static final ComponentKey<Life> KEY = ComponentKey.of(Life.class);

    private final Map<Object, Object> states = new IdentityHashMap<>(2);
    private final Set<Runnable> endings = new LinkedHashSet<>();
    private boolean over;

    Life() {}

    void end() {
        WorldPartition.assertOwner();
        over = true;
        states.clear();
        final List<Runnable> all = List.copyOf(endings);
        endings.clear();
        all.forEach(Runnable::run);
    }

    boolean isOver() {
        WorldPartition.assertOwner();
        return over;
    }

    /** @param ending must not throw; the same object leaves with {@link #forget} */
    void onEnd(Runnable ending) {
        WorldPartition.assertOwner();
        endings.add(ending);
    }

    void forget(Runnable ending) {
        WorldPartition.assertOwner();
        endings.remove(ending);
    }

    /** What the owner of the key keeps for this life. A life that is over keeps nothing: each call gets a new one. */
    <T> T state(Object key, Class<T> type, Supplier<? extends T> fresh) {
        WorldPartition.assertOwner();
        return over ? fresh.get() : type.cast(states.computeIfAbsent(key, _ -> fresh.get()));
    }
}

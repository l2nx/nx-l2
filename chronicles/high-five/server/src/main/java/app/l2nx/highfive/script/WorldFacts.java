/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.partition.WorldFact;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Tells the scripts what has happened, in the order in which they came to listen. */
@Component
class WorldFacts {
    // TODO: static bridge for the old scripts, which are no beans; delete with the last of them (#384).
    private static WorldFacts current;

    private final ScriptGuard guard;
    private final Map<Class<? extends WorldFact>, List<Listener>> listeners = new HashMap<>();

    private record Listener(String script, Consumer<WorldFact> handler) {}

    WorldFacts(ScriptGuard guard) {
        this.guard = guard;
        current = this;
    }

    static WorldFacts current() {
        return current;
    }

    <F extends WorldFact> void listen(String script, Class<F> type, Consumer<F> handler) {
        WorldPartition.assertOwner();
        listeners
                .computeIfAbsent(type, _ -> new ArrayList<>())
                .add(new Listener(script, fact -> handler.accept(type.cast(fact))));
    }

    @EventListener
    void tell(WorldFact fact) {
        WorldPartition.assertOwner();
        listeners
                .getOrDefault(fact.getClass(), List.of())
                .forEach(listener -> guard.run(
                        listener.script(),
                        "world fact",
                        () -> listener.handler().accept(fact)));
    }
}

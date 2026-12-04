/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.value;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;

/**
 * Characters with a value transaction in flight, at most one each; used only on the owning partition's loop. Work that
 * must not race a commit waits in {@link #whenIdle}.
 */
@Slf4j
public final class InFlightCharacters {
    private final Set<UUID> characters = new HashSet<>();
    private final Map<UUID, Queue<Runnable>> waiting = new HashMap<>();

    /** Refuses a second transaction of a character: it would check the same pre-commit state as the first one. */
    public boolean tryBegin(UUID characterId) {
        return characters.add(characterId);
    }

    /** Ends the transaction of the character and runs the waiting work in arrival order. */
    public void end(UUID characterId) {
        if (!characters.remove(characterId)) {
            throw new IllegalStateException("No transaction in flight for " + characterId);
        }
        final Queue<Runnable> work = waiting.remove(characterId);
        if (work != null) {
            work.forEach(task -> runIsolated(characterId, task));
        }
    }

    public Set<UUID> characters() {
        return Set.copyOf(characters);
    }

    public boolean isInFlight(UUID characterId) {
        return characters.contains(characterId);
    }

    // A failing task must not skip the ones after it (the logout save) nor escape into the outcome handler.
    private static void runIsolated(UUID characterId, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            log.error("Work waiting for the transaction of {} failed", characterId, e);
        }
    }

    public void whenIdle(UUID characterId, Runnable work) {
        if (!isInFlight(characterId)) {
            runIsolated(characterId, work);
            return;
        }
        waiting.computeIfAbsent(characterId, id -> new ArrayDeque<>()).add(work);
    }
}

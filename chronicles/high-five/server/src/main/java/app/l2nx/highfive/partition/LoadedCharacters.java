/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.highfive.entity.actor.Player;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

/**
 * Characters being read and characters in memory. A value transaction treats a built one as online and a loading one
 * as busy; offline-row writers wait until it is settled. Loop-confined.
 */
@Slf4j
public final class LoadedCharacters {
    private final Map<UUID, Player> players = new HashMap<>();
    private final Set<UUID> loading = new HashSet<>();
    private final Set<UUID> entered = new HashSet<>();
    private final Set<UUID> staying = new HashSet<>();
    // By instance: an old player's retried save must not hold back a newer player of the same character.
    private final Map<Player, UUID> saveRetried = new IdentityHashMap<>();
    private final Map<UUID, Queue<Runnable>> afterLoad = new HashMap<>();
    private final Map<UUID, Queue<Runnable>> afterSettle = new HashMap<>();
    private final Map<UUID, Queue<Runnable>> afterRelease = new HashMap<>();
    private final Queue<Runnable> afterAllLoads = new ArrayDeque<>();

    public boolean startLoading(UUID characterId) {
        return loading.add(characterId);
    }

    public boolean isLoading(UUID characterId) {
        return loading.contains(characterId);
    }

    public void loaded(UUID characterId, Player player) {
        players.put(characterId, player);
        entered.remove(characterId);
    }

    public void loadEnded(UUID characterId) {
        loading.remove(characterId);
        drain(characterId, afterLoad, loading::contains);
        settle(characterId);
        while (loading.isEmpty() && !afterAllLoads.isEmpty()) {
            runIsolated(characterId, afterAllLoads.poll());
        }
    }

    public void entered(UUID characterId, Player player) {
        if (players.get(characterId) == player) {
            entered.add(characterId);
            settle(characterId);
        }
    }

    /** Out of the world, but its last save is still to come: writers of its rows wait as before the world entry. */
    public void left(UUID characterId, Player player) {
        if (players.get(characterId) == player) {
            entered.remove(characterId);
        }
    }

    public void release(UUID characterId, Player player) {
        saveRetried.remove(player);
        if (players.remove(characterId, player)) {
            entered.remove(characterId);
            staying.remove(characterId);
            settle(characterId);
            drain(characterId, afterRelease, players::containsKey);
        }
    }

    /** The character has lost its connection in a fight and leaves the world by a timer. */
    public void markStaying(UUID characterId, Player player) {
        if (players.get(characterId) == player) {
            staying.add(characterId);
        }
    }

    public boolean isStaying(UUID characterId) {
        return staying.contains(characterId);
    }

    public void markSaveRetried(UUID characterId, Player player) {
        saveRetried.put(player, characterId);
    }

    public boolean isSaveRetried(Player player) {
        return saveRetried.containsKey(player);
    }

    /** A copy: a save of one of them releases it. */
    public Map<Player, UUID> saveRetried() {
        return new IdentityHashMap<>(saveRetried);
    }

    public Optional<Player> find(UUID characterId) {
        return Optional.ofNullable(players.get(characterId));
    }

    public boolean isBusy(UUID characterId) {
        return loading.contains(characterId) || (players.containsKey(characterId) && !entered.contains(characterId));
    }

    public Set<UUID> busy() {
        final Set<UUID> busy = new HashSet<>(loading);
        for (UUID characterId : players.keySet()) {
            if (!entered.contains(characterId)) {
                busy.add(characterId);
            }
        }
        return busy;
    }

    public void whenLoaded(UUID characterId, Runnable work) {
        if (!loading.contains(characterId)) {
            runIsolated(characterId, work);
            return;
        }
        afterLoad.computeIfAbsent(characterId, id -> new ArrayDeque<>()).add(work);
    }

    /** Runs the work once no character is loading: a load still reading builds its character after it. */
    public void whenNoneLoading(Runnable work) {
        if (loading.isEmpty()) {
            work.run();
            return;
        }
        afterAllLoads.add(work);
    }

    public void whenSettled(UUID characterId, Runnable work) {
        if (!isBusy(characterId)) {
            runIsolated(characterId, work);
            return;
        }
        afterSettle.computeIfAbsent(characterId, id -> new ArrayDeque<>()).add(work);
    }

    /** A selection waits here for a player whose logout save is still tried again: its memory is newer than its rows. */
    public void whenReleased(UUID characterId, Runnable work) {
        if (!players.containsKey(characterId)) {
            runIsolated(characterId, work);
            return;
        }
        afterRelease.computeIfAbsent(characterId, id -> new ArrayDeque<>()).add(work);
    }

    private void settle(UUID characterId) {
        if (!isBusy(characterId)) {
            drain(characterId, afterSettle, this::isBusy);
        }
    }

    // One task at a time: once a task makes the character wait again, the rest wait too, ahead of what it queued.
    private static void drain(UUID characterId, Map<UUID, Queue<Runnable>> queues, Predicate<UUID> waits) {
        final Queue<Runnable> waiting = queues.remove(characterId);
        while ((waiting != null) && !waiting.isEmpty()) {
            if (waits.test(characterId)) {
                final Queue<Runnable> later = queues.put(characterId, waiting);
                if (later != null) {
                    waiting.addAll(later);
                }
                return;
            }
            runIsolated(characterId, waiting.poll());
        }
    }

    private static void runIsolated(UUID characterId, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Work waiting for character {} failed", characterId, e);
        }
    }
}

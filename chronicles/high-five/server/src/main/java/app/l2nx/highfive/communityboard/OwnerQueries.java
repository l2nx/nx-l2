/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Queries of one owner run one after another, in the order they were asked. */
@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OwnerQueries {
    static final int MAX_WAITING = 5;
    private static final String NO_ANSWER = "The community board does not answer, please try again later.";

    // What waits behind the running query of an owner; an owner without one is absent.
    private final Map<UUID, Queue<Runnable>> waiting = new HashMap<>();
    private final BackgroundQueries queries;

    /**
     * The player is told when the query fails, or is dropped because {@link #MAX_WAITING} others wait.
     *
     * @param onResult on the world loop
     */
    <T> void run(Player player, UUID owner, Supplier<T> query, Consumer<T> onResult) {
        final Queue<Runnable> before = waiting.get(owner);
        if (before == null) {
            waiting.put(owner, new ArrayDeque<>());
            start(player, owner, query, onResult);
        } else if (before.size() < MAX_WAITING) {
            before.add(() -> start(player, owner, query, onResult));
        } else {
            player.sendMessage(NO_ANSWER);
        }
    }

    private <T> void start(Player player, UUID owner, Supplier<T> query, Consumer<T> onResult) {
        queries.run(
                query,
                WorldPartition::offer,
                result -> {
                    try {
                        onResult.accept(result);
                    } finally {
                        startNext(owner);
                    }
                },
                failure -> {
                    log.error("A community board query of {} failed", player, failure);
                    player.sendMessage(NO_ANSWER);
                    startNext(owner);
                });
    }

    private void startNext(UUID owner) {
        final Runnable next = waiting.get(owner).poll();
        if (next == null) {
            waiting.remove(owner);
        } else {
            next.run();
        }
    }
}

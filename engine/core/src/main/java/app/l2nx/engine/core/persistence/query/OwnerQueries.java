/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.query;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Queries of one owner run one after another, in the order they were asked, so one client never takes more than one of the
 * threads that everybody's queries share. Whoever asks goes on with its other commands meanwhile. One loop only: the one
 * the results go to.
 */
@Slf4j
@RequiredArgsConstructor
public class OwnerQueries {
    public static final int MAX_WAITING = 5;

    // What waits behind the running query of an owner; an owner without one is absent.
    private final Map<UUID, Queue<Runnable>> waiting = new HashMap<>();
    private final BackgroundQueries queries;

    /** @param onNoAnswer the query failed, or is dropped because {@link #MAX_WAITING} others wait */
    public <T> void run(UUID owner, Supplier<T> query, Executor resultLoop, Consumer<T> onResult, Runnable onNoAnswer) {
        final Queue<Runnable> before = waiting.get(owner);
        if (before == null) {
            waiting.put(owner, new ArrayDeque<>());
            start(owner, query, resultLoop, onResult, onNoAnswer);
        } else if (before.size() < MAX_WAITING) {
            before.add(() -> start(owner, query, resultLoop, onResult, onNoAnswer));
        } else {
            onNoAnswer.run();
        }
    }

    private <T> void start(
            UUID owner, Supplier<T> query, Executor resultLoop, Consumer<T> onResult, Runnable onNoAnswer) {
        queries.run(
                query,
                resultLoop,
                result -> {
                    try {
                        onResult.accept(result);
                    } finally {
                        startNext(owner);
                    }
                },
                failure -> {
                    log.error("A query of {} failed", owner, failure);
                    try {
                        onNoAnswer.run();
                    } finally {
                        startNext(owner);
                    }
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

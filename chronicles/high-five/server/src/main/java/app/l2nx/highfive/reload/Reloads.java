/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reload;

import app.l2nx.highfive.partition.BackgroundTasks;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * One reload at a time: the next one reads its files only after the last one is in place, so an older state of a file
 * never replaces a newer one.
 */
@Slf4j
@Component
public class Reloads {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static Reloads instance;

    private final Queue<Runnable> waiting = new ArrayDeque<>();
    private boolean busy;

    Reloads() {
        instance = this;
    }

    /** For callers that are no beans. */
    public static Reloads getInstance() {
        return instance;
    }

    /**
     * @param done called on the world loop once the new data is in place
     * @param refused called on the world loop with the reason; nothing has changed then
     */
    public <T> void request(String what, Reload<T> reload, Runnable done, Consumer<String> refused) {
        WorldPartition.assertOwner();
        waiting.add(() -> read(what, reload, done, refused));
        if (!busy) {
            next();
        }
    }

    private void next() {
        final Runnable reload = waiting.poll();
        busy = reload != null;
        if (busy) {
            reload.run();
        }
    }

    private <T> void read(String what, Reload<T> reload, Runnable done, Consumer<String> refused) {
        try {
            BackgroundTasks.execute(() -> {
                final T data;
                try {
                    data = reload.read();
                } catch (Throwable e) {
                    WorldPartition.offer(() -> finish(() -> refuse(what, e, refused)));
                    return;
                }
                WorldPartition.offer(() -> finish(() -> swap(what, reload, data, done, refused)));
            });
        } catch (RejectedExecutionException e) {
            busy = false;
            waiting.clear();
            log.debug("Not reloading {}: the server is stopping.", what);
        }
    }

    private void finish(Runnable end) {
        try {
            end.run();
        } finally {
            next();
        }
    }

    private static <T> void swap(String what, Reload<T> reload, T data, Runnable done, Consumer<String> refused) {
        try {
            reload.swap(data);
        } catch (RuntimeException e) {
            refuse(what, e, refused);
            return;
        }
        log.info("Reloaded {}.", what);
        done.run();
    }

    private static void refuse(String what, Throwable reason, Consumer<String> refused) {
        log.warn("Reload of {} refused, the old data stays.", what, reason);
        refused.accept(reason.getMessage() == null ? reason.toString() : reason.getMessage());
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.gslink;

import app.l2nx.network.exec.BlockingTaskExecutor;
import app.l2nx.network.exec.SerialExecutor;
import java.util.function.Consumer;

/**
 * The GS-link database lanes of one login server run. A stop waits until every task they accepted ran: a ban or an
 * access level a game server sent must not be lost.
 */
public final class DatabaseLanes {
    private final BlockingTaskExecutor executor;

    // Guarded by this.
    private int pending;

    public DatabaseLanes(BlockingTaskExecutor executor) {
        this.executor = executor;
    }

    SerialExecutor newLane(int maxPending, Consumer<Runnable> rejected) {
        return executor.newLane(maxPending, task -> {
            finished();
            rejected.accept(task);
        });
    }

    /** @return {@code false} when the lane refused the task */
    boolean execute(SerialExecutor lane, Runnable work) {
        synchronized (this) {
            pending++;
        }
        final boolean accepted = lane.execute(() -> {
            try {
                work.run();
            } finally {
                finished();
            }
        });
        if (!accepted) {
            finished();
        }
        return accepted;
    }

    private synchronized void finished() {
        if (--pending == 0) {
            notifyAll();
        }
    }

    /** Without a deadline, as the world's save on a game server: lost writes are worse than a long stop. */
    public synchronized void awaitIdle() {
        while (pending > 0) {
            try {
                wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}

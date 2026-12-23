/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.protocol.p267.P267Protocol;
import java.sql.Connection;
import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Plays one turn after another beside the test, until the server is killed. A turn ends when all of it is stored, so a save
 * that hangs is a wait without an end.
 */
@Slf4j
@RequiredArgsConstructor
abstract class TurnScenes {
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final String name;
    /** Of its own: the scenes run beside the test. */
    final Connection connection;

    private final Callable<P267Protocol> protocol;
    private final CompletableFuture<Void> ended = new CompletableFuture<>();
    /** What the scenes wait for at the moment, {@code null} for nothing; one that was given up stays. */
    private volatile Wait wait;

    private volatile boolean stopping;
    private long stoppedAt;
    private volatile int turns;

    /** @param since of {@link System#nanoTime} */
    private record Wait(String event, long since) {}

    abstract void turn() throws Exception;

    /** Those in the game at the moment. */
    abstract Collection<GameClient> players();

    void play() {
        Thread.ofVirtual().name(name).start(() -> {
            try {
                while (!stopping) {
                    turn();
                    turns++;
                }
                ended.complete(null);
            } catch (Throwable e) {
                ended.completeExceptionally(e);
            }
        });
    }

    int turns() {
        return turns;
    }

    void assertNotBroken() {
        if (ended.isCompletedExceptionally()) {
            throw new AssertionError("The " + name + " have come to an end", ended.exceptionNow());
        }
    }

    /** Right before the kill, which cuts off the turn under way: how that one fails says nothing. */
    void stop() {
        stoppedAt = System.nanoTime();
        stopping = true;
    }

    /** After the kill. */
    void awaitEnd() throws Exception {
        ended.exceptionally(_ -> null).get(ENTRY_TIMEOUT.multipliedBy(3).toSeconds(), TimeUnit.SECONDS);
        connection.close();
        log.info("{} whole turns of the {}", turns, name);
    }

    /** @param patience how long at most a turn may have waited for one thing when the server was killed */
    void assertNoHangingWait(Duration patience) {
        if (wait != null) {
            assertThat(Duration.ofNanos(stoppedAt - wait.since()))
                    .as(
                            "the wait for \"%s\" when the server was killed; %s",
                            wait.event(),
                            players().stream()
                                    .map(client -> client.account() + " " + client.whereabouts())
                                    .toList())
                    .isLessThan(patience);
        }
    }

    <T extends GameClient> T join(T client) throws Exception {
        await("the entry of " + client.account(), client.enter(protocol.call()));
        return client;
    }

    void await(String event, CompletableFuture<Void> happened) throws Exception {
        wait = new Wait(event, System.nanoTime());
        happened.get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        wait = null;
    }

    void await(String event, Callable<Boolean> happened) throws Exception {
        wait = new Wait(event, System.nanoTime());
        CrashRunTest.await(event, () -> {
            if (stopping) {
                throw new IllegalStateException("The scenes were stopped before " + event);
            }
            for (GameClient client : players()) {
                assertThat(client.stopped().isDone())
                        .as("%s was thrown out before %s", client.account(), event)
                        .isFalse();
            }
            return happened.call();
        });
        wait = null;
    }
}

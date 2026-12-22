/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.partition.WorldSystem;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * What the death of a monster brings: shares of experience, items on the ground, their vanishing. In order and so much
 * in one pass that a boss with a crowd around it does not hold up the world. What is due to whom is settled at the
 * death.
 */
@Component
// A slice that has let the player go would not take a share any more.
@Order(Ordered.HIGHEST_PRECEDENCE)
@SingleWriter
@Slf4j
public class Aftermath implements WorldSystem, PlayerLifecycle {
    static final Duration PASS_SHARE = Duration.ofMillis(5);

    // Static bridge for callers that are no beans, bound in the startup pass of the world loop.
    private static Aftermath current = new Aftermath(() -> 0);

    private final LongSupplier nanoClock;
    private final Queue<Change> waiting = new ArrayDeque<>();
    private long passTime;
    private long spentNanos;

    /** @param of who gets it before leaving the game, {@code null} for nobody */
    private record Change(Player of, Runnable work) {}

    @Autowired
    Aftermath(MeterRegistry registry) {
        this(registry.config().clock()::monotonicTime);
    }

    /** @param nanoClock measures the share of a pass; one that stands still lets everything happen at once */
    public Aftermath(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    /** @return the one before */
    public static Aftermath swap(Aftermath next) {
        WorldPartition.checkOwner();
        final Aftermath previous = current;
        current = next;
        return previous;
    }

    /** At once while the pass has time for it and nothing waits. */
    public static void add(Runnable work) {
        WorldPartition.assertOwner();
        current.addChange(new Change(null, work));
    }

    /** As {@link #add(Runnable)}, but never later than {@link #settle}. */
    public static void add(Player of, Runnable work) {
        WorldPartition.assertOwner();
        current.addChange(new Change(of, work));
    }

    /**
     * Gives the player what is due: whatever comes now may cost it, or make it the share of somebody else.
     *
     * @param player {@code null} for nobody
     */
    public static void settle(Player player) {
        WorldPartition.assertOwner();
        current.giveWhatIsDue(player);
    }

    @Override
    public void leaving(Player player) {
        WorldPartition.assertOwner();
        giveWhatIsDue(player);
    }

    @Override
    public void install(Loop loop) {
        WorldPartition.assertOwner();
        current = this;
    }

    /** A stopping server runs no more timers, and what was dropped is to be saved. */
    public void finish() {
        WorldPartition.assertOwner();
        while (!waiting.isEmpty()) {
            run(waiting.poll());
        }
    }

    private void addChange(Change change) {
        if (waiting.isEmpty()) {
            if (hasTime()) {
                run(change);
                return;
            }
            goOnInTheNextPass();
        }
        waiting.add(change);
    }

    private void giveWhatIsDue(Player player) {
        if ((player == null) || waiting.isEmpty()) {
            return;
        }
        final List<Change> own =
                waiting.stream().filter(change -> change.of() == player).toList();
        waiting.removeIf(change -> change.of() == player);
        own.forEach(this::run);
    }

    private void goOn() {
        try {
            while (!waiting.isEmpty() && hasTime()) {
                run(waiting.poll());
            }
        } finally {
            if (!waiting.isEmpty()) {
                goOnInTheNextPass();
            }
        }
    }

    private void goOnInTheNextPass() {
        WorldPartition.loop().schedule(this::goOn, 1, TimeUnit.MILLISECONDS);
    }

    private boolean hasTime() {
        final long now = WorldPartition.loop().gameNow();
        if (now != passTime) {
            passTime = now;
            spentNanos = 0;
        }
        return spentNanos < PASS_SHARE.toNanos();
    }

    private void run(Change change) {
        final long start = nanoClock.getAsLong();
        try {
            change.work().run();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Something a death brings failed, for {}", change.of(), e);
        } finally {
            spentNanos += nanoClock.getAsLong() - start;
        }
    }
}

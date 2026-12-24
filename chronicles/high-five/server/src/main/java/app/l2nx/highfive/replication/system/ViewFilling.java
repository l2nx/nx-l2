/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.network.channel.outbound.OutboundHandoff;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import lombok.extern.slf4j.Slf4j;

/**
 * Shows clients the characters around them that are too many for one moment, in turns and the nearest first. 2,500 who arrive in one
 * place are 6 million looks and 2.8 GB; a client that gets its 2,500 at once is over the limit of what may wait for it.
 */
@SingleWriter
@Slf4j
public final class ViewFilling {
    private static final int LEAST_IN_A_TURN = 25;
    private static final int LOOK_BYTES_AT_FIRST = 500;
    private static final int LOOK_NANOS_AT_FIRST = 2_500;

    private final double bytesPerInterval;
    private final long unsentLimit;
    private final long budgetNanos;
    private final LongSupplier nanoClock;
    // In the order of their turns.
    private final ReferenceLinkedOpenHashSet<Player> waiting = new ReferenceLinkedOpenHashSet<>();
    // As the last interval had it: it differs by protocol and by what the characters wear.
    private double bytesPerLook = LOOK_BYTES_AT_FIRST;
    private double nanosPerLook = LOOK_NANOS_AT_FIRST;
    private long restsUntil = Long.MIN_VALUE;
    private boolean wakeUpDue;

    /** @param nanoClock measures the budget of an interval */
    public ViewFilling(ViewProperties properties, Duration budget, LongSupplier nanoClock) {
        bytesPerInterval = properties.fillRate().toBytes() * ClientView.INTERVAL.toMillis() / 1_000.0;
        unsentLimit = properties.unsentLimit().toBytes();
        budgetNanos = budget.toNanos();
        this.nanoClock = nanoClock;
    }

    public void install(Loop world) {
        WorldPartition.assertOwner();
        world.addHook(PassPhase.REPLICATION, this::run);
    }

    public void add(Player viewer) {
        WorldPartition.assertOwner();
        waiting.add(viewer);
    }

    private void run(Loop world, long now) {
        if (waiting.isEmpty()) {
            return;
        }
        if (now >= restsUntil) {
            // Passes follow each other within a millisecond while a crowd fights.
            restsUntil = now + ClientView.INTERVAL.toMillis();
            fill(world);
        }
        if (!waiting.isEmpty() && !wakeUpDue) {
            wakeUpDue = true;
            world.schedule(() -> wakeUpDue = false, restsUntil - now, TimeUnit.MILLISECONDS);
        }
    }

    private void fill(Loop world) {
        final long start = nanoClock.getAsLong();
        final long budget = Math.min(budgetNanos, world.passNanosLeft());
        final int most = (int) Math.max(1, Math.min(bytesPerInterval / bytesPerLook, budget / nanosPerLook));
        final int turn = Math.clamp(most / waiting.size(), LEAST_IN_A_TURN, ClientView.MOST_AT_ONCE);
        final Map<WorldObject, List<Player>> shown = new Reference2ReferenceLinkedOpenHashMap<>();
        int looks = 0;
        int searches = 0;
        for (Player viewer : List.copyOf(waiting)) {
            // A search takes its time also when it finds nobody.
            if (looks >= most || (searches > 0 && nanoClock.getAsLong() - start >= budget)) {
                break;
            }
            waiting.remove(viewer);
            if (viewer.getPort().unsentBytes() > unsentLimit) {
                waiting.add(viewer);
                continue;
            }
            searches++;
            looks += take(viewer, turn, shown);
            if (viewer.clientView().isWaiting()) {
                waiting.add(viewer);
            }
        }
        final OutboundHandoff handoff = world.networkHandoff().outbound();
        final long before = handoff.sentBytes();
        shown.forEach(ViewFilling::show);
        final long sent = handoff.sentBytes() - before;
        final long spent = nanoClock.getAsLong() - start;
        if (sent > 0 && spent > 0) {
            bytesPerLook = (double) sent / looks;
            nanosPerLook = (double) spent / looks;
        }
    }

    /** Whoever is taken into a view has to be shown there, whatever fails for somebody else. */
    private static int take(Player viewer, int most, Map<WorldObject, List<Player>> shown) {
        int taken = 0;
        try {
            for (WorldObject next : viewer.clientView().takeNearest(most)) {
                shown.computeIfAbsent(next, _ -> new ArrayList<>()).add(viewer);
                taken++;
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem filling the view of {}", viewer, e);
        }
        return taken;
    }

    private static void show(WorldObject shown, List<Player> viewers) {
        try {
            ClientView.send(shown, viewers);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem showing {} to {} clients", shown, viewers.size(), e);
        }
    }
}

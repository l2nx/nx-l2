/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ChosenViewers;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.AppearanceSender;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import lombok.extern.slf4j.Slf4j;

/** Finds the players whom a crowd sees, and chooses again and again who of it sees them whole. */
@SingleWriter
@Slf4j
final class CrowdReplication {
    /** Where everybody stands, and who is in a crowd, is found out this often. */
    static final Duration ROUND = Duration.ofMillis(500);

    /** A crowd that forms at once makes thousands of choices due; nobody's HP may wait for them. */
    private static final long BUDGET_NANOS = Duration.ofMillis(2).toNanos();

    private static final long NO_WAKE_UP = Long.MAX_VALUE;

    private final int nearViewers;
    private final long refreshMillis;
    private final ReplicationMetrics metrics;
    private final LongSupplier nanoClock;
    private final AppearanceSender sender;
    private final CrowdGrid grid = new CrowdGrid();
    private final PriorityQueue<Shown> due = new PriorityQueue<>(Comparator.comparingLong(shown -> shown.dueAt));
    // Seen by a crowd, and not prepared for one yet.
    private final ReferenceOpenHashSet<Player> forming = new ReferenceOpenHashSet<>();
    private final ChosenViewers chosen = new ChosenViewers();
    private long wakeUpAt = NO_WAKE_UP;

    private static final class Shown {
        private final Player player;
        // Null until its first turn: each begins with a choice, and thousands pass the limit in one moment.
        private Crowd crowd;
        private long dueAt;

        private Shown(Player player, long dueAt) {
            this.player = player;
            this.dueAt = dueAt;
        }
    }

    /** @param nanoClock measures the budget of a pass */
    CrowdReplication(
            CrowdProperties properties, ReplicationMetrics metrics, LongSupplier nanoClock, AppearanceSender sender) {
        nearViewers = properties.nearViewers();
        refreshMillis = properties.nearRefresh().toMillis();
        this.metrics = metrics;
        this.nanoClock = nanoClock;
        this.sender = sender;
    }

    void install(Loop world) {
        WorldPartition.assertOwner();
        world.addHook(PassPhase.REPLICATION, this::choose);
        world.scheduleAtFixedRate(
                () -> look(world.gameNow()), ROUND.toMillis(), ROUND.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void look(long now) {
        for (Player player : World.getPlayers()) {
            if (player.viewerCount() > nearViewers && player.crowd() == null && forming.add(player)) {
                // Spread over the time between two choices. Until its first one everybody sees the player whole.
                due.add(new Shown(player, now + player.getObjectId() % refreshMillis));
            }
        }
        if (due.isEmpty()) {
            grid.clear();
        } else {
            grid.refill(World.getPlayers());
        }
        metrics.crowdPlayers(due.size() - forming.size());
    }

    /** From now on everybody gets every change, so nobody may stay behind. */
    private void end(Player player) {
        endOf(player);
        endOfSummon(player);
    }

    private void endOfSummon(Player player) {
        if (player.hasSummon() && player.getSummon().crowd() != null) {
            endOf(player.getSummon());
        }
    }

    private void endOf(Creature shown) {
        chosen.clear();
        shown.forEachViewer(chosen::add);
        catchUpChosen(shown, shown.crowd());
        shown.endCrowd();
    }

    private void choose(Loop world, long now) {
        if (now >= wakeUpAt) {
            wakeUpAt = NO_WAKE_UP;
        }
        final long start = nanoClock.getAsLong();
        final long budget = Math.min(BUDGET_NANOS, world.passNanosLeft());
        boolean served = false;
        while (!due.isEmpty() && due.peek().dueAt <= now && (nanoClock.getAsLong() - start < budget || !served)) {
            served = true;
            final Shown shown = due.poll();
            if (serve(shown, now)) {
                shown.dueAt = now + refreshMillis;
                due.add(shown);
            }
        }
        if (!due.isEmpty()) {
            // At least one millisecond: what did not fit waits for the next pass.
            final long next = Math.max(now + 1, due.peek().dueAt);
            if (next < wakeUpAt) {
                wakeUpAt = next;
                world.schedule(() -> {}, next - now, TimeUnit.MILLISECONDS);
            }
        }
    }

    /**
     * A failure costs this player one choice, not the others theirs.
     *
     * @return whether the player is still in a crowd; the end of one waits for its turn too, as a crowd that breaks up
     *     at once has as much to send as one that forms
     */
    private boolean serve(Shown shown, long now) {
        try {
            if (shown.crowd == null) {
                forming.remove(shown.player);
                if (shown.player.viewerCount() <= nearViewers) {
                    return false;
                }
                shown.crowd = shown.player.becomeCrowd();
            }
            if (shown.player.crowd() != shown.crowd) {
                // It has left the world, or only this place and is in another crowd by now.
                if (shown.player.crowd() == null) {
                    endOfSummon(shown.player);
                }
                return false;
            }
            if (shown.player.viewerCount() <= nearViewers) {
                end(shown.player);
                return false;
            }
            chosen.clear();
            WholeViewers.choose(shown.player, shown.crowd, grid, nearViewers, now, chosen);
            metrics.chosen(showWholeToChosen(shown.player, shown.crowd));
            final Summon summon = shown.player.getSummon();
            if (summon != null && summon.crowd() == null && summon.viewerCount() > 0) {
                summon.becomeCrowd();
            }
            if (summon != null && summon.crowd() != null) {
                final Crowd ofTheSummon = summon.crowd();
                chosen.removeIf(viewer -> !ofTheSummon.isSeenBy(viewer));
                final Consumer<Player> whoeverSeesIt = viewer -> {
                    if (ofTheSummon.isSeenBy(viewer)) {
                        chosen.add(viewer);
                    }
                };
                whoeverSeesIt.accept(shown.player);
                ofTheSummon.forEachVictimSince(now - AttackStanceTaskManager.COMBAT_TIME, whoeverSeesIt);
                showWholeToChosen(summon, ofTheSummon);
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem choosing who sees {} whole", shown.player, e);
        } finally {
            // It would hold on to players who have left.
            chosen.clear();
        }
        return true;
    }

    /** @return how many viewers this changed */
    private int showWholeToChosen(Creature shown, Crowd crowd) {
        final int changed = crowd.choose(chosen);
        catchUpChosen(shown, crowd);
        return changed;
    }

    private void catchUpChosen(Creature shown, Crowd crowd) {
        final List<Player> behind = new ArrayList<>();
        for (Player viewer : chosen) {
            if (crowd.isBehind(viewer)) {
                behind.add(viewer);
            }
        }
        if (!behind.isEmpty()) {
            sender.send(shown, behind);
            // Only now: whoever a failed send has not reached is asked again at the next choice.
            behind.forEach(crowd::catchUp);
        }
    }
}

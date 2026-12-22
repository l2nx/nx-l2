/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.time.Duration;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.concurrent.TimeUnit;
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
    private final LongSupplier nanoClock;
    private final CrowdGrid grid = new CrowdGrid();
    private final PriorityQueue<Shown> due = new PriorityQueue<>(Comparator.comparingLong(shown -> shown.dueAt));
    private final ReferenceLinkedOpenHashSet<Player> chosen = new ReferenceLinkedOpenHashSet<>();
    private long wakeUpAt = NO_WAKE_UP;

    private static final class Shown {
        private final Player player;
        private final Crowd crowd;
        private long dueAt;

        private Shown(Player player, long dueAt) {
            this.player = player;
            crowd = player.becomeCrowd();
            this.dueAt = dueAt;
        }
    }

    /** @param nanoClock measures the budget of a pass */
    CrowdReplication(CrowdProperties properties, LongSupplier nanoClock) {
        nearViewers = properties.nearViewers();
        refreshMillis = properties.nearRefresh().toMillis();
        this.nanoClock = nanoClock;
    }

    void install(Loop world) {
        WorldPartition.assertOwner();
        world.addHook(PassPhase.REPLICATION, this::choose);
        world.scheduleAtFixedRate(
                () -> look(world.gameNow()), ROUND.toMillis(), ROUND.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void look(long now) {
        for (Player player : World.getPlayers()) {
            final boolean crowded = player.viewerCount() > nearViewers;
            if (crowded && player.crowd() == null) {
                // Spread over the time between two choices. Until its first one everybody sees the player whole.
                due.add(new Shown(player, now + player.getObjectId() % refreshMillis));
            } else if (!crowded && player.crowd() != null) {
                end(player);
            }
            if (player.hasSummon()) {
                followOwner(player.getSummon(), player.crowd() != null);
            }
        }
        if (due.isEmpty()) {
            grid.clear();
        } else {
            grid.refill(World.getPlayers());
        }
    }

    private static void followOwner(Summon summon, boolean ownerInCrowd) {
        if (ownerInCrowd && summon.crowd() == null && summon.viewerCount() > 0) {
            summon.becomeCrowd();
        } else if (!ownerInCrowd && summon.crowd() != null) {
            end(summon);
        }
    }

    private static void end(Creature shown) {
        final Crowd crowd = shown.crowd();
        shown.forEachViewer(viewer -> catchUp(shown, crowd, viewer));
        shown.endCrowd();
    }

    private void choose(Loop world, long now) {
        if (now >= wakeUpAt) {
            wakeUpAt = NO_WAKE_UP;
        }
        final long start = nanoClock.getAsLong();
        while (!due.isEmpty() && due.peek().dueAt <= now && nanoClock.getAsLong() - start < BUDGET_NANOS) {
            final Shown shown = due.poll();
            // Else it has left the world, or its crowd is over.
            if (shown.player.crowd() == shown.crowd) {
                choose(shown, now);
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

    // A failure costs this player one choice, not the others theirs.
    private void choose(Shown shown, long now) {
        try {
            chosen.clear();
            WholeViewers.choose(shown.player, shown.crowd, grid, nearViewers, now, chosen);
            showWholeToChosen(shown.player, shown.crowd);
            if (shown.player.hasSummon() && shown.player.getSummon().crowd() != null) {
                final Summon summon = shown.player.getSummon();
                chosen.add(shown.player);
                chosen.removeIf(viewer -> !summon.crowd().isSeenBy(viewer));
                showWholeToChosen(summon, summon.crowd());
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("Problem choosing who sees {} whole", shown.player, e);
        }
    }

    private void showWholeToChosen(Creature shown, Crowd crowd) {
        crowd.choose(chosen);
        for (Player viewer : chosen) {
            catchUp(shown, crowd, viewer);
        }
    }

    private static void catchUp(Creature shown, Crowd crowd, Player viewer) {
        if (crowd.catchUp(viewer)) {
            shown.sendInfo(viewer);
        }
    }
}

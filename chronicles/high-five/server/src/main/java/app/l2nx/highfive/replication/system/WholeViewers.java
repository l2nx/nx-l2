/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import java.util.Set;
import java.util.function.Consumer;

/** Who sees one player whole although a crowd sees it: each reason of {@code client-view-crowd} is a line here. */
@SingleWriter
final class WholeViewers {
    private final Player shown;
    // Game time of the last attack.
    private final Reference2LongOpenHashMap<Player> attacked = new Reference2LongOpenHashMap<>();

    WholeViewers(Player shown) {
        this.shown = shown;
    }

    void attacked(Player victim, long now) {
        WorldPartition.assertOwner();
        attacked.put(victim, now);
    }

    /** Adds them to a set, as one may have several reasons. */
    void choose(CrowdGrid grid, int nearViewers, long now, Set<Player> into) {
        WorldPartition.assertOwner();
        grid.nearest(shown, nearViewers, this::isViewer, into);

        final Consumer<Player> atAnyDistance = player -> {
            if (isViewer(player)) {
                into.add(player);
            }
        };
        shown.getStatus().forEachStatusListener(selecting -> {
            if (selecting instanceof Player player) {
                atAnyDistance.accept(player);
            }
        });
        final Party party = shown.getParty();
        if (party != null) {
            party.getMembers().forEach(atAnyDistance);
        }
        attacked.values().removeIf(at -> now - at > AttackStanceTaskManager.COMBAT_TIME);
        attacked.keySet().forEach(atAnyDistance);
        grid.watchers().forEach(atAnyDistance);
    }

    private boolean isViewer(Player player) {
        return player.clientView().contains(shown);
    }
}

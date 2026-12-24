/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.util.Set;
import java.util.function.Consumer;

/** Who sees one player whole although a crowd sees it: each reason of {@code game/client-view/crowd} is a line here. */
final class WholeViewers {
    private WholeViewers() {}

    /** Adds them to a set, as one may have several reasons. */
    static void choose(Player shown, Crowd crowd, CrowdGrid grid, int nearViewers, long now, Set<Player> into) {
        grid.nearest(shown, nearViewers, crowd::isSeenBy, into);

        final Consumer<Player> atAnyDistance = player -> {
            if (crowd.isSeenBy(player)) {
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
            // Asked for every player of a crowd again and again: no copy of the members.
            for (int i = 0; i < party.getMemberCount(); i++) {
                atAnyDistance.accept(party.getMember(i));
            }
        }
        crowd.forEachVictimSince(now - AttackStanceTaskManager.COMBAT_TIME, atAnyDistance);
        grid.watchers().forEach(atAnyDistance);
    }
}

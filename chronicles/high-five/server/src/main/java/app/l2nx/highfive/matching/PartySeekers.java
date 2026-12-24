/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyJoined;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.function.Predicate;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Players without a party and a room who have the list of rooms open, so that the owner of a room finds them. */
@Component
@SingleWriter
public class PartySeekers implements PlayerLifecycle {
    private static final int PAGE = 64;

    // In the order they came, as the window lists them.
    private final ObjectLinkedOpenHashSet<Player> players = new ObjectLinkedOpenHashSet<>();

    public void add(Player player) {
        WorldPartition.assertOwner();
        players.add(player);
    }

    public void remove(Player player) {
        WorldPartition.assertOwner();
        players.remove(player);
    }

    public Page<Player> page(int number, Predicate<Player> wanted) {
        WorldPartition.assertOwner();
        return Page.of(
                players.stream()
                        .filter(player -> !HiddenGameMasters.isHidden(player))
                        .filter(wanted),
                number,
                PAGE);
    }

    /** The first invitation makes a party of both. */
    @EventListener
    void on(PartyJoined joined) {
        remove(joined.player());
        remove(joined.inviter());
    }

    @EventListener
    void on(OfflineTradeStarted started) {
        leaving(started.player());
    }

    @Override
    public void leaving(Player player) {
        WorldPartition.assertOwner();
        remove(player);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Nobody is in the game when such a siege ends, so each member of its clans is told when it enters, until the next start. */
@Component
@SingleWriter
public class MissedSiegeEnds implements PlayerLifecycle {
    private final Int2ObjectMap<List<MissedSiegeEnd>> byClan = new Int2ObjectLinkedOpenHashMap<>();
    // Who has read it, by handle: the next entry is silent.
    private final IntSet told = new IntOpenHashSet();

    @EventListener
    void on(MissedSiegeEnd end) {
        WorldPartition.assertOwner();
        for (int clanId : end.clanIds()) {
            byClan.computeIfAbsent(clanId, _ -> new ArrayList<>()).add(end);
        }
    }

    @Override
    public void entered(Player player) {
        WorldPartition.assertOwner();
        final List<MissedSiegeEnd> ends = byClan.get(player.getClanId());
        if ((ends == null) || !told.add(player.getObjectId())) {
            return;
        }
        for (MissedSiegeEnd end : ends) {
            player.tell(MessageShown.builder(MessageKey.THE_S1_SIEGE_HAS_FINISHED)
                    .residence(end.castleId())
                    .build());
            final Clan winner = ClanTable.getInstance().getClan(end.winnerClanId());
            player.tell(
                    winner == null
                            ? MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_ENDED_IN_A_DRAW)
                                    .residence(end.castleId())
                                    .build()
                            : MessageShown.builder(MessageKey.CLAN_S1_IS_VICTORIOUS_OVER_S2_S_CASTLE_SIEGE)
                                    .text(winner.getName())
                                    .residence(end.castleId())
                                    .build());
        }
    }
}

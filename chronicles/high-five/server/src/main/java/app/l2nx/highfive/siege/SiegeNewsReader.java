/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Each member of the clans is told once when it enters, until the next start. */
@Component
@SingleWriter
public class SiegeNewsReader implements PlayerLifecycle {
    private final Int2ObjectMap<List<SiegeNews>> byClan = new Int2ObjectLinkedOpenHashMap<>();
    // Who has read it, by handle: the next entry is silent.
    private final IntSet told = new IntOpenHashSet();

    @EventListener
    void on(SiegeNews news) {
        WorldPartition.assertOwner();
        for (int clanId : news.clanIds()) {
            byClan.computeIfAbsent(clanId, _ -> new ArrayList<>()).add(news);
        }
    }

    @Override
    public void entered(Player player) {
        WorldPartition.assertOwner();
        final List<SiegeNews> news = byClan.get(player.getClanId());
        if ((news != null) && told.add(player.getObjectId())) {
            news.forEach(one -> one.messages().forEach(player::tell));
        }
    }
}

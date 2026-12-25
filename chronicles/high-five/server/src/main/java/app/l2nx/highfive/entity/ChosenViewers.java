/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.util.BitSet;
import java.util.Iterator;
import java.util.function.Predicate;

/**
 * Viewers of one object, each once however often it is added. Filled anew for every choice of a crowd, hundreds at a time: a hash set
 * costs more than the search for them.
 */
@SingleWriter
public final class ChosenViewers implements Iterable<Player> {
    private final ReferenceArrayList<Player> players = new ReferenceArrayList<>();
    // Of the views of the same players.
    private final BitSet numbers = new BitSet();

    /** @param viewer has something in view, or its view has no number */
    public void add(Player viewer) {
        WorldPartition.assertOwner();
        final int number = viewer.clientView().number();
        if (!numbers.get(number)) {
            numbers.set(number);
            players.add(viewer);
        }
    }

    public void removeIf(Predicate<Player> refused) {
        WorldPartition.assertOwner();
        players.removeIf(viewer -> {
            final boolean goes = refused.test(viewer);
            if (goes) {
                numbers.clear(viewer.clientView().number());
            }
            return goes;
        });
    }

    public void clear() {
        WorldPartition.assertOwner();
        players.clear();
        numbers.clear();
    }

    @Override
    public Iterator<Player> iterator() {
        WorldPartition.assertOwner();
        return players.iterator();
    }

    /** To read only. */
    BitSet numbers() {
        return numbers;
    }
}

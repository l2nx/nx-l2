/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/** The players of the world by cells of 128 units, to find the nearest ones without the distances of all pairs. */
@SingleWriter
final class CrowdGrid {
    static final int CELL_SHIFT = 7;

    /** A client sees the regions next to its own, 31 cells at most; two more for whoever moved since the refill. */
    private static final int REACH = 33;

    /** The cells around a cell, the nearest first. */
    private static final Offset[] AROUND = IntStream.rangeClosed(-REACH, REACH)
            .boxed()
            .flatMap(x -> IntStream.rangeClosed(-REACH, REACH).mapToObj(y -> new Offset(x, y)))
            .sorted(Comparator.comparingInt(Offset::distanceSquared))
            .toArray(Offset[]::new);

    private final Long2ObjectOpenHashMap<ReferenceArrayList<Player>> cells = new Long2ObjectOpenHashMap<>();
    private final ReferenceArrayList<Player> watchers = new ReferenceArrayList<>();

    private record Offset(int x, int y) {
        private int distanceSquared() {
            return x * x + y * y;
        }
    }

    /** Without it the grid would hold on to players who have left the world. */
    void clear() {
        WorldPartition.assertOwner();
        cells.clear();
        watchers.clear();
    }

    void refill(Iterable<Player> players) {
        WorldPartition.assertOwner();
        clear();
        for (Player player : players) {
            if (player.isInOfflineMode()) {
                continue;
            }
            if (player.isGM() || Observers.isObserver(player)) {
                watchers.add(player);
            }
            cells.computeIfAbsent(
                            key(player.getX() >> CELL_SHIFT, player.getY() >> CELL_SHIFT),
                            cell -> new ReferenceArrayList<>())
                    .add(player);
        }
    }

    /** Those who see every player whole: game masters and observers. */
    List<Player> watchers() {
        WorldPartition.assertOwner();
        return watchers;
    }

    /** Adds up to {@code limit} accepted players, those in the nearest cells. */
    void nearest(Player to, int limit, Predicate<Player> accepted, Collection<Player> into) {
        WorldPartition.assertOwner();
        final int x = to.getX() >> CELL_SHIFT;
        final int y = to.getY() >> CELL_SHIFT;
        int left = limit;
        for (Offset offset : AROUND) {
            final ReferenceArrayList<Player> cell = cells.get(key(x + offset.x, y + offset.y));
            if (cell == null) {
                continue;
            }
            // Each begins elsewhere, or a crowd in one cell would all be shown to the same few.
            final int first = to.getObjectId() % cell.size();
            for (int i = 0; i < cell.size(); i++) {
                final Player player = cell.get((first + i) % cell.size());
                if (!accepted.test(player)) {
                    continue;
                }
                into.add(player);
                if (--left == 0) {
                    return;
                }
            }
        }
    }

    private static long key(int x, int y) {
        return ((long) x << Integer.SIZE) | (y & 0xFFFF_FFFFL);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ChosenViewers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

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

    private static final int SIDE_SHIFT = 8;
    private static final int SIDE = 1 << SIDE_SHIFT;

    /**
     * The cells of the whole world laid over one square: those next to each other lie next to each other here as well, which a hash map
     * scatters over the memory. Those {@link #SIDE} apart share a place, and nobody sees so far.
     */
    private final Cell[] cells = new Cell[SIDE * SIDE];

    private final ReferenceArrayList<Player> watchers = new ReferenceArrayList<>();

    @RequiredArgsConstructor
    private static final class Cell {
        private final int x;
        private final int y;
        // In the same place, or null.
        private final Cell next;
        private final ReferenceArrayList<Player> players = new ReferenceArrayList<>();
    }

    private record Offset(int x, int y) {
        private int distanceSquared() {
            return x * x + y * y;
        }
    }

    /** Without it the grid would hold on to players who have left the world. */
    void clear() {
        WorldPartition.assertOwner();
        Arrays.fill(cells, null);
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
            final int x = player.getX() >> CELL_SHIFT;
            final int y = player.getY() >> CELL_SHIFT;
            Cell cell = cellAt(x, y);
            if (cell == null) {
                cell = new Cell(x, y, cells[placeOf(x, y)]);
                cells[placeOf(x, y)] = cell;
            }
            cell.players.add(player);
        }
    }

    private static int placeOf(int x, int y) {
        return ((x & (SIDE - 1)) << SIDE_SHIFT) | (y & (SIDE - 1));
    }

    /** {@code null} when nobody stands there. */
    private Cell cellAt(int x, int y) {
        Cell cell = cells[placeOf(x, y)];
        while ((cell != null) && ((cell.x != x) || (cell.y != y))) {
            cell = cell.next;
        }
        return cell;
    }

    /** Those who see every player whole: game masters and observers. */
    List<Player> watchers() {
        WorldPartition.assertOwner();
        return watchers;
    }

    /** Adds up to {@code limit} accepted players, those in the nearest cells. */
    void nearest(Player to, int limit, Predicate<Player> accepted, ChosenViewers into) {
        WorldPartition.assertOwner();
        final int x = to.getX() >> CELL_SHIFT;
        final int y = to.getY() >> CELL_SHIFT;
        int left = limit;
        for (Offset offset : AROUND) {
            final Cell cell = cellAt(x + offset.x, y + offset.y);
            if (cell == null) {
                continue;
            }
            final ReferenceArrayList<Player> players = cell.players;
            // Each begins elsewhere, or a crowd in one cell would all be shown to the same few.
            final int first = to.getObjectId() % players.size();
            for (int i = 0; i < players.size(); i++) {
                final Player player = players.get((first + i) % players.size());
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
}

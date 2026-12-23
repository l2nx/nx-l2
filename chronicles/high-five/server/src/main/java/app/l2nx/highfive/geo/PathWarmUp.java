/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * Path searches before anybody plays. The first ones of a server take up to three times as long as the later ones, in the
 * middle of a pass: their code is not compiled yet, and each size of a search makes its memory at the first use.
 */
@Slf4j
public final class PathWarmUp {
    static final int SEARCHES = 300;

    /** Places without a way or without ground are passed over, on a few tiles all of them. */
    private static final int ATTEMPTS = 10 * SEARCHES;

    /** From a short way to the longest one, so that every size of a search has its turn. */
    private static final int LENGTHS = 16;

    /** Each next direction is far from those before it. */
    private static final double TURN = Math.PI * (3 - Math.sqrt(5));

    private PathWarmUp() {}

    /**
     * @param doors where walls are: the ways lead away from them, the same ones at every start
     * @return how many ways were searched
     */
    public static int run(Collection<Door> doors) {
        WorldPartition.assertOwner();
        if (!Geo.pathfinding() || doors.isEmpty()) {
            return 0;
        }

        final long start = ClockBridge.gameMillis();
        final List<Door> ordered =
                doors.stream().sorted(Comparator.comparingInt(Door::getId)).toList();
        int searches = 0;
        for (int attempt = 0; (attempt < ATTEMPTS) && (searches < SEARCHES); attempt++) {
            final Door door = ordered.get(attempt % ordered.size());
            final double length = (Geo.longestPath() * ((attempt % LENGTHS) + 1.0)) / LENGTHS;
            if (search(door, attempt * TURN, length, (attempt % 2) == 0)) {
                searches++;
            }
        }
        log.info("Warmed up the path search by {} ways in {} ms", searches, ClockBridge.gameMillis() - start);
        return searches;
    }

    /** All that an order to walk asks of the geodata, doors included. */
    private static boolean search(Door door, double angle, double length, boolean playable) {
        final int x = door.getX() + (int) (Math.cos(angle) * length);
        final int y = door.getY() + (int) (Math.sin(angle) * length);
        if (!Geo.covers(door.getX(), door.getY()) || !Geo.covers(x, y)) {
            return false;
        }

        final GeoPoint from = new GeoPoint(door.getX(), door.getY(), Geo.height(door.getX(), door.getY(), door.getZ()));
        final GeoPoint goal = new GeoPoint(x, y, Geo.height(x, y, door.getZ()));
        final Location reached =
                Geo.reachable(from.x(), from.y(), from.z(), goal.x(), goal.y(), goal.z(), door.getInstanceId());
        if ((reached.getX() == goal.x()) && (reached.getY() == goal.y())) {
            return false;
        }

        Geo.canSee(from.x(), from.y(), from.z(), goal.x(), goal.y(), goal.z(), door.getInstanceId());
        final GeoPath path = Geo.findPath(
                from.x(), from.y(), from.z(), goal.x(), goal.y(), goal.z(), door.getInstanceId(), playable);
        GeoPoint last = from;
        for (GeoPoint next : path.turns()) {
            Geo.obstructed(last, next, door.getInstanceId());
            last = next;
        }
        return true;
    }
}

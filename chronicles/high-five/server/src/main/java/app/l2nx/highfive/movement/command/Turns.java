/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.geo.GeoPoint;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The places a player led by the arrow keys has walked by, of reports that waited together and run as one: the straight
 * line to the last of them would go through the corner it has walked round.
 *
 * @param before the turns before this one, {@code null} for the first
 */
record Turns(GeoPoint last, @Nullable Turns before, int count) {
    /** Two seconds of steps, as long as the allowance of a walk; a client may send any number of them. */
    private static final int MOST = 20;

    /** @return {@code null} when there is no room for one more */
    static @Nullable Turns with(@Nullable Turns before, int x, int y, int z) {
        final int count = before == null ? 0 : before.count;
        return count == MOST ? null : new Turns(new GeoPoint(x, y, z), before, count + 1);
    }

    List<GeoPoint> inOrder() {
        final List<GeoPoint> places = new ArrayList<>(count);
        for (Turns turn = this; turn != null; turn = turn.before) {
            places.add(turn.last);
        }
        return places.reversed();
    }
}

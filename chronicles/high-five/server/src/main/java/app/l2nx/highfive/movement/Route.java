/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.engine.geo.GeoPoint;
import java.util.List;
import lombok.Builder;

/**
 * Where a creature walks when the straight way is blocked.
 *
 * @param turns the places it walks to one after another; of a {@link Kind#STRAIGHT} route the way the search found, if any
 * @param endsShort it ends before the target, so the client must be sent the place and not the target
 */
@Builder(toBuilder = true)
public record Route(Kind kind, List<GeoPoint> turns, boolean endsShort) {
    static final Route STAND = new Route(Kind.STAND, List.of(), true);
    static final Route WAIT = new Route(Kind.WAIT, List.of(), true);
    static final Route AS_FAR_AS_OPEN = new Route(Kind.AS_FAR_AS_OPEN, List.of(), true);

    public enum Kind {
        /** Nowhere: no reachable place is nearer. */
        STAND,
        /** On the straight line up to what blocks it. */
        AS_FAR_AS_OPEN,
        /** From turn to turn. */
        PATH,
        /** To the end, whatever is in the way. */
        STRAIGHT,
        /** Not known yet: the order has to be given again. */
        WAIT
    }

    static Route along(List<GeoPoint> turns, boolean endsShort) {
        return new Route(Kind.PATH, turns, endsShort);
    }

    static Route straight(List<GeoPoint> turns) {
        return new Route(Kind.STRAIGHT, turns, false);
    }
}

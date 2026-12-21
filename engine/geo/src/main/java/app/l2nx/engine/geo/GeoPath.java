/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo;

import java.util.List;

/**
 * @param turns turns of the walk, start excluded; empty when it leads nowhere nearer to the target than the start
 * @param complete whether it ends at the target; otherwise it ends at the reachable place nearest to it
 */
public record GeoPath(List<GeoPoint> turns, boolean complete) {
    public static final GeoPath NONE = new GeoPath(List.of(), false);

    public GeoPath {
        turns = List.copyOf(turns);
    }
}

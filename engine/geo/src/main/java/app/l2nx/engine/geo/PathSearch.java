/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo;

/**
 * Looks for ways over the terrain alone: doors and fences belong to the world and change with it. It keeps its memory from
 * search to search, so each thread has one of its own; the terrain may be edited meanwhile.
 */
public interface PathSearch {
    /**
     * The target's cell is the last turn even when it is the start's. Where the target cannot be reached, the walk leads to
     * the place nearest to it, by distance in all three axes and then by the shorter walk.
     *
     * @return the way from cell to cell, with a turn wherever it changes direction: {@link GeoEngine#straighten}
     */
    GeoPath findPath(int x, int y, int z, int targetX, int targetY, int targetZ);
}

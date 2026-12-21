/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo;

import java.util.List;

/**
 * World coordinates; instance 0 is the open world. Where {@link #covers} is false every direction is open and the ground
 * is at the height asked for. One user thread, the loop of its world.
 */
public interface GeoEngine {
    boolean covers(int x, int y);

    /** The height of the ground nearest to {@code z}. */
    int height(int x, int y, int z);

    /** Whether a creature sent here could leave again; always true without {@link #pathfinding()}. */
    boolean standable(int x, int y, int z);

    boolean canSee(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /** A straight walk, no path search. */
    boolean canMove(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /**
     * Where a straight walk gets: the target, or the last point before the terrain stops it. It is the start when an
     * obstacle is in the way or the walk ends on another layer.
     */
    GeoPoint reachable(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /**
     * Turns of the walk, start excluded, the target's cell last even when it is the start's. Empty: no path was found.
     * @param playable a player's path is straightened up to the settings' pass limit, any other gets one pass at most
     */
    List<GeoPoint> findPath(
            int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId, boolean playable);

    /** {@link #findPath} does not check this, its callers do. */
    boolean pathfinding();
}

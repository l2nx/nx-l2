/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo;

/**
 * World coordinates; instance 0 is the open world. Where {@link #covers} is false every direction is open and the ground
 * is at the height asked for. One user thread, the loop of its world.
 *
 * <p>Any numbers may be asked about. A place outside the world is never seen, stood on or walked to, nor is one more than
 * 16,384 away on either axis; the work of an answer does not depend on the heights.
 */
public interface GeoEngine {
    boolean covers(int x, int y);

    /** The height of the ground nearest to {@code z}. */
    int height(int x, int y, int z);

    /** Whether a creature sent here could leave again; without {@link #pathfinding()} only whether it is in the world. */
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
     * Where a straight swim gets: the target, or the last point before the terrain or an obstacle stops it. It goes over
     * whatever lies deeper and is held between the bottom and what is above it; how high the water stands it does not
     * know.
     */
    GeoPoint swim(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /**
     * One search. The target's cell is the last turn even when it is the start's. Where the target cannot be reached,
     * the walk leads to the place nearest to it, by distance in all three axes and then by the shorter walk.
     *
     * @param playable a player's path is straightened up to the settings' pass limit, any other gets one pass at most
     */
    GeoPath findPath(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId, boolean playable);

    /** Whether a closed door or a fence crosses the straight line; {@link #findPath} does not look for them. */
    boolean obstructed(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /** The largest distance on either axis {@link #findPath} searches over; beyond it the answer is {@link GeoPath#NONE}. */
    int longestPath();

    /** {@link #findPath} does not check this, its callers do. */
    boolean pathfinding();
}

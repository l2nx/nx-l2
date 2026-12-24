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

    /** The answer of {@link #groundAfterStep} where something bars the step. */
    int NO_WAY = Integer.MIN_VALUE;

    /** A straight walk between two places, no path search. */
    boolean canMove(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /**
     * Where a straight walk gets: the target, or the last point before the terrain stops it. It is the start when an
     * obstacle is in the way or the walk ends on another layer.
     */
    GeoPoint reachable(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /**
     * The ground at the end of a step on a straight way, {@link #NO_WAY} where something bars it. The step is asked about
     * from the exact place on the way: the whole numbers beside it lie on another line, which may lead past the other side
     * of a corner.
     *
     * @param z of the ground the step before ended on
     */
    int groundAfterStep(double x, double y, int z, double nextX, double nextY, int instanceId);

    /** A new one, for a thread that will search. */
    PathSearch pathSearch();

    /**
     * Where a straight swim gets: the target, or the last point before the terrain or an obstacle stops it. It goes over
     * whatever lies under water, up along it where that is higher than the target, and is held between the bottom and what
     * is above it. A step on a way is asked about from its exact place, see {@link #groundAfterStep}.
     *
     * @param surface how high the water stands
     */
    GeoPoint swim(double x, double y, int z, double targetX, double targetY, int targetZ, int surface, int instanceId);

    /**
     * Leaves out the turns a walk does not need. One before a closed door or a fence stays, so a way past it does not turn
     * into one through it.
     *
     * @param path as a {@link PathSearch} has found it from the start
     * @param playable a player's path is straightened up to the settings' pass limit, any other gets one pass at most
     */
    GeoPath straighten(GeoPath path, GeoPoint start, int instanceId, boolean playable);

    /** Whether a closed door or a fence crosses the straight line; a {@link PathSearch} does not look for them. */
    boolean obstructed(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    /** The largest distance on either axis a {@link PathSearch} searches over; beyond it the answer is {@link GeoPath#NONE}. */
    int longestPath();

    /** A {@link PathSearch} does not check this, its callers do. */
    boolean pathfinding();
}

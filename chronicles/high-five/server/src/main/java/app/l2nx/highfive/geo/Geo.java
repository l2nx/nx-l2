/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.interfaces.ILocational;

/**
 * A question asked for an object is asked in its instance.
 *
 * <p>TODO: the bridge for legacy callers that are not beans disappears once its last caller is handed the engine
 * (https://github.com/l2nx/nx-l2/issues/41).
 */
public final class Geo {
    /** A stair or a kerb is no edge, however short the way. */
    private static final int STEP = 32;

    // Not volatile: only the world loop binds and asks the engine.
    private static GeoEngine engine;
    private static Geodata geodata;
    private static PathSearch pathSearch;

    private Geo() {}

    /** {@code cells} must be the ones the engine answers from: the geodata editor changes them. */
    public static void bind(GeoEngine installed, Geodata cells) {
        engine = installed;
        geodata = cells;
        pathSearch = installed == null ? null : installed.pathSearch();
    }

    public static Geodata geodata() {
        return installed(geodata);
    }

    public static boolean covers(int x, int y) {
        return engine().covers(x, y);
    }

    public static int height(int x, int y, int z) {
        return engine().height(x, y, z);
    }

    public static boolean standable(int x, int y, int z) {
        return engine().standable(x, y, z);
    }

    public static boolean pathfinding() {
        return engine().pathfinding();
    }

    /** Doors and artefacts are always visible, objects of different instances never see each other. */
    public static boolean canSee(WorldObject from, WorldObject target) {
        if (target == null) {
            return false;
        }
        return target.isDoor()
                || target.isArtefact()
                || ((from.getInstanceId() == target.getInstanceId()) && canSee(from, (ILocational) target));
    }

    public static boolean canSee(WorldObject from, ILocational target) {
        return canSee(
                from.getX(),
                from.getY(),
                from.getZ(),
                target.getX(),
                target.getY(),
                target.getZ(),
                from.getInstanceId());
    }

    public static boolean canSee(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return engine().canSee(x, y, z, targetX, targetY, targetZ, instanceId);
    }

    public static boolean canMove(WorldObject from, ILocational target) {
        return canMove(from, target.getX(), target.getY(), target.getZ());
    }

    public static boolean canMove(WorldObject from, int targetX, int targetY, int targetZ) {
        return canMove(from.getX(), from.getY(), from.getZ(), targetX, targetY, targetZ, from.getInstanceId());
    }

    public static boolean canMove(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return engine().canMove(x, y, z, targetX, targetY, targetZ, instanceId);
    }

    /** @see GeoEngine#groundAfterStep */
    public static int groundAfterStep(double x, double y, int z, double nextX, double nextY, int instanceId) {
        return engine().groundAfterStep(x, y, z, nextX, nextY, instanceId);
    }

    public static Location reachable(WorldObject from, int targetX, int targetY, int targetZ) {
        return reachable(from.getX(), from.getY(), from.getZ(), targetX, targetY, targetZ, from.getInstanceId());
    }

    public static Location reachable(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        final GeoPoint reached = engine().reachable(x, y, z, targetX, targetY, targetZ, instanceId);
        return new Location(reached.x(), reached.y(), reached.z());
    }

    /**
     * Whether the straight way to a place beside leads over an edge: it ends farther up or down than it is long. The
     * terrain lets a walk step off a pier, but nobody is to be put down there.
     */
    public static boolean overAnEdge(int x, int y, int z, int targetX, int targetY, int instanceId) {
        final GeoPoint reached = engine().reachable(x, y, z, targetX, targetY, z, instanceId);
        final double way = Math.hypot((double) reached.x() - x, (double) reached.y() - y);
        return Math.abs(reached.z() - z) > Math.max(way, STEP);
    }

    public static GeoPath findPath(WorldObject from, ILocational target, boolean playable) {
        return findPath(
                from.getX(),
                from.getY(),
                from.getZ(),
                target.getX(),
                target.getY(),
                target.getZ(),
                from.getInstanceId(),
                playable);
    }

    /** For a thread that searches beside the loop; the loop has handed it something since the engine was bound. */
    public static PathSearch newPathSearch() {
        return engine().pathSearch();
    }

    /**
     * Straightens a way found beside the loop, from where a player stands by now and past the doors as they are now.
     *
     * @param found from cell to cell
     */
    public static GeoPath straighten(GeoPath found, GeoPoint from, int instanceId) {
        return engine().straighten(found, from, instanceId, true);
    }

    public static GeoPath findPath(
            int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId, boolean playable) {
        final GeoPath path = installed(pathSearch).findPath(x, y, z, targetX, targetY, targetZ);
        return engine().straighten(path, new GeoPoint(x, y, z), instanceId, playable);
    }

    /** @see GeoEngine#swim */
    public static GeoPoint swim(
            double x, double y, int z, double targetX, double targetY, int targetZ, int surface, int instanceId) {
        return engine().swim(x, y, z, targetX, targetY, targetZ, surface, instanceId);
    }

    /** Whether a closed door or a fence stands between two turns of a path. */
    public static boolean obstructed(GeoPoint from, GeoPoint to, int instanceId) {
        return engine().obstructed(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), instanceId);
    }

    /**
     * As {@link #obstructed(GeoPoint, GeoPoint, int)} for a summon, or a monster that attacks a door: see
     * {@link ClosedDoor#barsTheWay}.
     *
     * @param attacked the door not asked about, {@code null} for none
     */
    public static boolean obstructed(GeoPoint from, GeoPoint to, int instanceId, Door attacked) {
        return DoorsAndFences.blockMovement(from, to, instanceId, attacked);
    }

    /** Beyond this distance on either axis a path search is not even tried. */
    public static int longestPath() {
        return engine().longestPath();
    }

    private static GeoEngine engine() {
        return installed(engine);
    }

    private static <T> T installed(T bound) {
        if (bound == null) {
            throw new IllegalStateException("The geo engine is not installed on a running world");
        }
        return bound;
    }
}

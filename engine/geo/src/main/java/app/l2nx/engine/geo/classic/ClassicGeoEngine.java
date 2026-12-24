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
package app.l2nx.engine.geo.classic;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;

/**
 * @author -Nemesiss-, HorridoJoho, Mobius
 */
@Slf4j
public final class ClassicGeoEngine implements GeoEngine {
    private static final int ELEVATED_SEE_OVER_DISTANCE = 2;
    private static final int MAX_SEE_OVER_HEIGHT = 48;
    static final int HEIGHT_INCREASE_LIMIT = 40;
    private static final int SURFACE_TOLERANCE = 16;
    // A click moves a player up to 9,900 away, the longest leg of a walking route is under 7,500.
    private static final int LONGEST_LINE = 1_024 * Geodata.CELL_SIZE;
    // Of 160,000 ways on real tiles none took more than four.
    private static final int MOST_TURNS = 8;

    private final Geodata geodata;
    private final Obstacles obstacles;
    private final boolean pathfindingEnabled;
    private final ClassicGeoSettings settings;

    public ClassicGeoEngine(Geodata geodata, Obstacles obstacles, ClassicGeoSettings settings) {
        this.geodata = geodata;
        this.obstacles = obstacles;
        pathfindingEnabled = settings.pathfinding();
        this.settings = settings;
        if (pathfindingEnabled && !pathfinding()) {
            log.info("No geodata, pathfinding is off.");
        }
    }

    /**
     * The last cell of a walk.
     *
     * @param middle which part of the line leads to the middle of its way through that cell, where the walk ends there
     */
    @Builder(toBuilder = true)
    private record Cell(int geoX, int geoY, int z, double middle) {}

    @Override
    public boolean covers(int x, int y) {
        return geodata.covers(Geodata.toGeoX(x), Geodata.toGeoY(y));
    }

    @Override
    public int height(int x, int y, int z) {
        return geodata.nearestZ(Geodata.toGeoX(x), Geodata.toGeoY(y), z);
    }

    @Override
    public boolean standable(int x, int y, int z) {
        return Geodata.isInWorld(x, y, z) && !isEnclosed(Geodata.toGeoX(x), Geodata.toGeoY(y), z);
    }

    private boolean isEnclosed(int geoX, int geoY, int z) {
        return pathfindingEnabled && (geodata.openDirections(geoX, geoY, z) == 0);
    }

    @Override
    public boolean canSee(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        if (!isLine(x, y, z, targetX, targetY, targetZ)
                || obstacles.blockSight(x, y, z, targetX, targetY, targetZ, instanceId)) {
            return false;
        }

        final int geoX = Geodata.toGeoX(x);
        final int geoY = Geodata.toGeoY(y);
        final int targetGeoX = Geodata.toGeoX(targetX);
        final int targetGeoY = Geodata.toGeoY(targetY);
        final int fromZ = geodata.nearestZ(geoX, geoY, z);
        final int toZ = geodata.nearestZ(targetGeoX, targetGeoY, targetZ);
        if ((geoX == targetGeoX) && (geoY == targetGeoY)) {
            return !geodata.covers(geoX, geoY) || (fromZ == toZ);
        }

        return toZ > fromZ
                ? isLineClear(targetGeoX, targetGeoY, toZ, geoX, geoY, fromZ)
                : isLineClear(geoX, geoY, fromZ, targetGeoX, targetGeoY, toZ);
    }

    private boolean isLineClear(int geoX, int geoY, int z, int targetGeoX, int targetGeoY, int targetZ) {
        final GridLineIterator3D line = new GridLineIterator3D(geoX, geoY, z, targetGeoX, targetGeoY, targetZ);
        line.next();
        int previousX = line.x();
        int previousY = line.y();
        int previousZ = line.z();
        int cells = 0;
        while (line.next()) {
            final int currentX = line.x();
            final int currentY = line.y();
            if ((currentX == previousX) && (currentY == previousY)) {
                continue;
            }

            if (geodata.covers(currentX, currentY)) {
                final int lineZ = line.z();
                final int maxZ = (cells < ELEVATED_SEE_OVER_DISTANCE ? z : lineZ) + MAX_SEE_OVER_HEIGHT;
                final int directions = Direction.towards(previousX, previousY, currentX, currentY);
                final int currentZ = sightZ(previousX, previousY, previousZ, currentX, currentY, directions);
                if (currentZ > maxZ) {
                    return false;
                }

                if ((currentX != previousX)
                        && (currentY != previousY)
                        && !(isBesideLow(previousX, previousY, previousZ, previousX, currentY, lineZ, maxZ)
                                && isBesideLow(previousX, previousY, previousZ, currentX, previousY, lineZ, maxZ))) {
                    return false;
                }

                previousZ = currentZ;
            }

            previousX = currentX;
            previousY = currentY;
            cells++;
        }

        return true;
    }

    private boolean isBesideLow(int geoX, int geoY, int z, int besideX, int besideY, int lineZ, int maxZ) {
        final int directions = Direction.towards(geoX, geoY, besideX, besideY);
        final int besideZ = sightZ(geoX, geoY, z, besideX, besideY, directions);
        return (besideZ <= maxZ) && (besideZ <= geodata.nearestZ(besideX, besideY, lineZ));
    }

    // What the eye meets in the next cell: its ground, or the top of the wall when the way there is closed.
    private int sightZ(int geoX, int geoY, int z, int nextGeoX, int nextGeoY, int directions) {
        return geodata.canStep(geoX, geoY, z, directions)
                ? geodata.nearestZ(nextGeoX, nextGeoY, z)
                : geodata.nextHigherZ(nextGeoX, nextGeoY, z);
    }

    @Override
    public boolean canMove(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        if (!isLine(x, y, z, targetX, targetY, targetZ)) {
            return false;
        }

        final int geoX = Geodata.toGeoX(x);
        final int geoY = Geodata.toGeoY(y);
        final int fromZ = geodata.nearestZ(geoX, geoY, z);
        final int targetGeoX = Geodata.toGeoX(targetX);
        final int targetGeoY = Geodata.toGeoY(targetY);
        final int toZ = geodata.nearestZ(targetGeoX, targetGeoY, targetZ);
        if (obstacles.blockMovement(x, y, fromZ, targetX, targetY, toZ, instanceId)) {
            return false;
        }

        final Cell last = walk(x, y, fromZ, targetX, targetY, false);
        return (last.geoX() == targetGeoX) && (last.geoY() == targetGeoY) && isOnLayer(last, toZ);
    }

    @Override
    public GeoPoint reachable(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        if (!isLine(x, y, z, targetX, targetY, targetZ)) {
            return new GeoPoint(x, y, z);
        }

        final int geoX = Geodata.toGeoX(x);
        final int geoY = Geodata.toGeoY(y);
        final int fromZ = geodata.nearestZ(geoX, geoY, z);
        final int targetGeoX = Geodata.toGeoX(targetX);
        final int targetGeoY = Geodata.toGeoY(targetY);
        final int toZ = geodata.nearestZ(targetGeoX, targetGeoY, targetZ);
        if (obstacles.blockMovement(x, y, fromZ, targetX, targetY, toZ, instanceId)) {
            return new GeoPoint(x, y, fromZ);
        }

        final Cell last = walk(x, y, fromZ, targetX, targetY, true);
        if ((last.geoX() != targetGeoX) || (last.geoY() != targetGeoY)) {
            return endBefore(new GeoPoint(x, y, fromZ), new GeoPoint(targetX, targetY, toZ), last);
        }
        return isOnLayer(last, toZ) ? new GeoPoint(targetX, targetY, toZ) : new GeoPoint(x, y, fromZ);
    }

    /**
     * Where the walk ends when something bars it: on its line, for another one leads to the middle of the cell. In whole
     * numbers it is another line all the same, a little aside, and has to be free itself.
     */
    private GeoPoint endBefore(GeoPoint start, GeoPoint target, Cell barred) {
        GeoPoint goal = target;
        Cell last = barred;
        for (int turn = 0; turn < MOST_TURNS; turn++) {
            goal = GeoPoint.builder()
                    .x((int) Math.floor(start.x() + ((goal.x() - start.x()) * last.middle())))
                    .y((int) Math.floor(start.y() + ((goal.y() - start.y()) * last.middle())))
                    .z(last.z())
                    .build();
            last = walk(start.x(), start.y(), start.z(), goal.x(), goal.y(), true);
            if ((last.geoX() == Geodata.toGeoX(goal.x())) && (last.geoY() == Geodata.toGeoY(goal.y()))) {
                return goal.toBuilder().z(last.z()).build();
            }
        }
        return start;
    }

    @Override
    public int groundAfterStep(double x, double y, int z, double nextX, double nextY, int instanceId) {
        final int fromX = (int) Math.floor(x);
        final int fromY = (int) Math.floor(y);
        final int toX = (int) Math.floor(nextX);
        final int toY = (int) Math.floor(nextY);
        if (!isLine(fromX, fromY, z, toX, toY, z)) {
            return NO_WAY;
        }

        final int fromZ = height(fromX, fromY, z);
        final Cell last = walk(x, y, fromZ, nextX, nextY, false);
        return (last.geoX() != Geodata.toGeoX(toX))
                        || (last.geoY() != Geodata.toGeoY(toY))
                        || obstacles.blockMovement(fromX, fromY, fromZ, toX, toY, last.z(), instanceId)
                ? NO_WAY
                : last.z();
    }

    @Override
    public GeoPoint swim(
            double x, double y, int z, double targetX, double targetY, int targetZ, int surface, int instanceId) {
        final int fromX = (int) Math.floor(x);
        final int fromY = (int) Math.floor(y);
        int toX = (int) Math.floor(targetX);
        int toY = (int) Math.floor(targetY);
        if (!isLine(fromX, fromY, z, toX, toY, targetZ)
                || obstacles.blockMovement(fromX, fromY, z, toX, toY, targetZ, instanceId)) {
            return new GeoPoint(fromX, fromY, z);
        }

        final StraightSwim swim = new StraightSwim(geodata);
        if (swim.leads(x, y, z, targetX, targetY, targetZ, surface)) {
            return new GeoPoint(toX, toY, swim.z());
        }
        // As for a walk: the end lies on the line of the swim, and in whole numbers has to be free itself.
        for (int turn = 0; (turn < MOST_TURNS) && (swim.middle() > 0); turn++) {
            toX = (int) Math.floor(x + ((toX - x) * swim.middle()));
            toY = (int) Math.floor(y + ((toY - y) * swim.middle()));
            // No higher than it got: on a shorter line it would rise earlier, over a deck it is held under.
            if (swim.leads(x, y, z, toX, toY, swim.z(), surface)) {
                return new GeoPoint(toX, toY, swim.z());
            }
        }
        return new GeoPoint(fromX, fromY, swim.z());
    }

    // Reaching the cell on another layer, for example below a bridge, is not reaching the target.
    private boolean isOnLayer(Cell cell, int z) {
        return (cell.z() == z) || !geodata.covers(cell.geoX(), cell.geoY());
    }

    private Cell walk(double x, double y, int z, double targetX, double targetY, boolean stopBeforeEnclosed) {
        final LineCells line = new LineCells(x, y, targetX, targetY);
        int previousX = line.x();
        int previousY = line.y();
        int previousZ = z;
        double entered = 0;
        while (line.next()) {
            final int currentX = line.x();
            final int currentY = line.y();
            int currentZ = geodata.nearestZ(currentX, currentY, previousZ);
            if ((currentZ - previousZ) > HEIGHT_INCREASE_LIMIT) {
                // One cell can miss the layer its neighbours have; the walk goes on at the height it came from.
                if (!isHoleAt(currentX, currentY, previousZ)) {
                    break;
                }
                currentZ = previousZ;
            }

            if (geodata.covers(previousX, previousY)
                    && ((stopBeforeEnclosed && isEnclosed(currentX, currentY, currentZ))
                            || !geodata.canStep(
                                    previousX,
                                    previousY,
                                    previousZ,
                                    Direction.towards(previousX, previousY, currentX, currentY)))) {
                break;
            }

            previousX = currentX;
            previousY = currentY;
            previousZ = currentZ;
            entered = line.entered();
        }
        return new Cell(previousX, previousY, previousZ, (entered + line.entered()) / 2);
    }

    // On two opposite sides: one side alone is also the ground in front of a ledge.
    private boolean isHoleAt(int geoX, int geoY, int z) {
        return (isSurfaceAt(geoX + 1, geoY, z) && isSurfaceAt(geoX - 1, geoY, z))
                || (isSurfaceAt(geoX, geoY + 1, z) && isSurfaceAt(geoX, geoY - 1, z));
    }

    private boolean isSurfaceAt(int geoX, int geoY, int z) {
        return geodata.covers(geoX, geoY) && (Math.abs(geodata.nearestZ(geoX, geoY, z) - z) <= SURFACE_TOLERANCE);
    }

    @Override
    public PathSearch pathSearch() {
        return new PathFinder(geodata, settings);
    }

    @Override
    public GeoPath straighten(GeoPath path, GeoPoint start, int instanceId, boolean playable) {
        List<GeoPoint> turns = fromTheStart(path.turns(), start, instanceId);
        if ((turns.size() < 3) || (settings.maxPostfilterPasses() <= 0)) {
            return new GeoPath(turns, path.complete());
        }

        final int passes = playable ? settings.maxPostfilterPasses() : 1;
        for (int pass = 0; (pass < passes) && ((pass == 0) || (turns.size() > 2)); pass++) {
            final List<GeoPoint> straightened = withoutNeedlessTurns(turns, start, instanceId);
            if (straightened.size() == turns.size()) {
                break;
            }
            turns = straightened;
        }
        return new GeoPath(turns, path.complete());
    }

    /** The search goes from the middle of a cell, and the way there from the place itself may be barred. */
    private List<GeoPoint> fromTheStart(List<GeoPoint> turns, GeoPoint start, int instanceId) {
        if (turns.isEmpty()) {
            return turns;
        }
        final GeoPoint first = turns.getFirst();
        if (canMove(start.x(), start.y(), start.z(), first.x(), first.y(), first.z(), instanceId)) {
            return turns;
        }
        final int geoX = Geodata.toGeoX(start.x());
        final int geoY = Geodata.toGeoY(start.y());
        final List<GeoPoint> led = new ArrayList<>(turns.size() + 1);
        led.add(new GeoPoint(Geodata.toWorldX(geoX), Geodata.toWorldY(geoY), geodata.nearestZ(geoX, geoY, start.z())));
        led.addAll(turns);
        return led;
    }

    private List<GeoPoint> withoutNeedlessTurns(List<GeoPoint> turns, GeoPoint start, int instanceId) {
        final List<GeoPoint> needed = new ArrayList<>();
        GeoPoint from = start;
        for (int i = 0; i < (turns.size() - 1); i++) {
            final GeoPoint next = turns.get(i + 1);
            if (!canMove(from.x(), from.y(), from.z(), next.x(), next.y(), next.z(), instanceId)) {
                from = turns.get(i);
                needed.add(from);
            }
        }
        needed.add(turns.getLast());
        return needed;
    }

    // The numbers may come from a client as they are: what is refused here costs nothing further on.
    static boolean isLine(int x, int y, int z, int targetX, int targetY, int targetZ) {
        return Geodata.isInWorld(x, y, z)
                && Geodata.isInWorld(targetX, targetY, targetZ)
                && (Math.abs(targetX - x) <= LONGEST_LINE)
                && (Math.abs(targetY - y) <= LONGEST_LINE);
    }

    @Override
    public boolean obstructed(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return obstacles.blockMovement(x, y, z, targetX, targetY, targetZ, instanceId);
    }

    @Override
    public int longestPath() {
        return PathFinder.longestDistance(settings) * Geodata.CELL_SIZE;
    }

    @Override
    public boolean pathfinding() {
        return pathfindingEnabled && !geodata.isEmpty();
    }
}

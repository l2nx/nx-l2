/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static app.l2nx.engine.geo.classic.geodata.Geodata.NO_CEILING;
import static app.l2nx.engine.geo.classic.geodata.Geodata.NO_FLOOR;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;

/**
 * One swim, cell by cell. The open directions of the geodata belong to the ground, so afloat they say nothing about an
 * open sea and something about the walls of a flooded room.
 */
final class StraightSwim {
    /** What a creature climbs from one cell to the next, and how near to the ground it moves along it. */
    private static final int STEP = 40;

    /** A layer farther above is another part of the world, not the roof of this room. */
    private static final int HIGHEST_ROOM = 1_000;

    private final Geodata geodata;
    private final GeoPoint start;
    private int geoX;
    private int geoY;
    private int z;

    StraightSwim(Geodata geodata, GeoPoint start) {
        this.geodata = geodata;
        this.start = start;
        geoX = Geodata.toGeoX(start.x());
        geoY = Geodata.toGeoY(start.y());
        z = start.z();
        // A walk drawn straight over a curved beach ends below the ground; from there every cell around would be rock.
        if (geodata.covers(geoX, geoY) && (geodata.floorZ(geoX, geoY, z) == NO_FLOOR)) {
            z = geodata.ceilingZ(geoX, geoY, z);
        }
    }

    GeoPoint to(GeoPoint target) {
        final int firstX = geoX;
        final int firstY = geoY;
        final int lastX = Geodata.toGeoX(target.x());
        final int lastY = Geodata.toGeoY(target.y());
        final int cells = Math.max(Math.abs(lastX - firstX), Math.abs(lastY - firstY));
        final GridLineIterator2D line = new GridLineIterator2D(firstX, firstY, lastX, lastY);
        line.next();
        while (line.next()) {
            final int done = Math.max(Math.abs(line.x() - firstX), Math.abs(line.y() - firstY));
            riseOrDive(start.z() + (int) (((long) target.z() - start.z()) * done / cells));
            if (!goOn(line.x(), line.y(), target.z())) {
                return (geoX == firstX) && (geoY == firstY)
                        ? new GeoPoint(start.x(), start.y(), z)
                        : new GeoPoint(Geodata.toWorldX(geoX), Geodata.toWorldY(geoY), z);
            }
        }
        riseOrDive(target.z());
        return new GeoPoint(target.x(), target.y(), z);
    }

    /** Within its cell, up to what is above and down to the bottom. */
    private void riseOrDive(int wanted) {
        final int floor = geodata.floorZ(geoX, geoY, z);
        final int ceiling = geodata.ceilingZ(geoX, geoY, z);
        z = Math.max(floor, ceiling == NO_CEILING ? wanted : Math.min(wanted, ceiling - 1));
    }

    /**
     * Across a corner also by one of the cells beside it: along a slope the cells there lie as high as this one, and the side
     * that is closed for the slope alone looks like a fence.
     */
    private boolean goOn(int nextX, int nextY, int goal) {
        return step(nextX, nextY, goal)
                || ((nextX != geoX)
                        && (nextY != geoY)
                        && (goBy(nextX, geoY, nextX, nextY, goal) || goBy(geoX, nextY, nextX, nextY, goal)));
    }

    /** Either both steps or none. */
    private boolean goBy(int besideX, int besideY, int nextX, int nextY, int goal) {
        final int fromX = geoX;
        final int fromY = geoY;
        final int fromZ = z;
        if (step(besideX, besideY, goal) && step(nextX, nextY, goal)) {
            return true;
        }
        geoX = fromX;
        geoY = fromY;
        z = fromZ;
        return false;
    }

    private boolean step(int nextX, int nextY, int goal) {
        if (enter(nextX, nextY)) {
            return true;
        }
        // The bed rises faster than the straight way: up along it first, no higher than the goal.
        riseOrDive(Math.max(z, goal));
        return enter(nextX, nextY);
    }

    private boolean enter(int nextX, int nextY) {
        if (geodata.covers(nextX, nextY)) {
            final int floor = geodata.floorZ(geoX, geoY, z);
            final int nextFloor = floorAhead(nextX, nextY, floor);
            // Rock, a wall or a shore that is too high.
            if ((nextFloor == NO_FLOOR) || isWalled(floor, nextX, nextY, nextFloor)) {
                return false;
            }
            z = Math.max(z, nextFloor);
        }
        geoX = nextX;
        geoY = nextY;
        return true;
    }

    /** The floor of a pier just above is a roof; it is a step only for who walks up to it from the ground it touches. */
    private int floorAhead(int nextX, int nextY, int floor) {
        final int reach = touches(floor) ? Math.max(z, floor + STEP) : z;
        final int ahead = geodata.floorZ(nextX, nextY, reach);
        return ahead == NO_FLOOR ? geodata.floorZ(nextX, nextY, z + STEP) : ahead;
    }

    private boolean isWalled(int floor, int nextX, int nextY, int nextFloor) {
        final int onward = Direction.towards(geoX, geoY, nextX, nextY);
        final boolean closedHere = (floor != NO_FLOOR) && !geodata.canStep(geoX, geoY, floor, onward);
        final int back = Direction.towards(nextX, nextY, geoX, geoY);
        final boolean closedThere = !geodata.canStep(nextX, nextY, nextFloor, back);
        if (isSteep(floor, closedHere, nextFloor, closedThere)) {
            return false;
        }
        if (touches(floor) && closedHere) {
            return true;
        }
        if ((Math.max(z, nextFloor) - nextFloor <= STEP) && closedThere) {
            return true;
        }
        // Under a roof a closed side between two floors of one height is the wall of a room, not the edge of a slope.
        return (closedHere || closedThere)
                && (geodata.ceilingZ(geoX, geoY, z) <= (z + HIGHEST_ROOM))
                && (Math.abs((long) nextFloor - floor) <= STEP);
    }

    /** A side closed from the lower cell alone keeps a walker from climbing, and nobody from swimming. */
    private static boolean isSteep(int floor, boolean closedHere, int nextFloor, boolean closedThere) {
        if ((floor == NO_FLOOR) || (closedHere == closedThere)) {
            return false;
        }
        return closedHere ? (floor < nextFloor) : (nextFloor < floor);
    }

    private boolean touches(int floor) {
        return (floor != NO_FLOOR) && ((z - floor) <= STEP);
    }
}

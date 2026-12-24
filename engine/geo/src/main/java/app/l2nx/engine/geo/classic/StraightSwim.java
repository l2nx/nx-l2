/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static app.l2nx.engine.geo.classic.geodata.Geodata.NO_CEILING;
import static app.l2nx.engine.geo.classic.geodata.Geodata.NO_FLOOR;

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
    private int geoX;
    private int geoY;
    private int z;
    private double middle;

    StraightSwim(Geodata geodata) {
        this.geodata = geodata;
    }

    /** @return whether it gets there; else {@link #middle} and {@link #z} tell where it ends */
    boolean leads(double x, double y, int fromZ, double targetX, double targetY, int targetZ, int surface) {
        final LineCells line = new LineCells(x, y, targetX, targetY);
        geoX = line.x();
        geoY = line.y();
        z = fromZ;
        // A walk drawn straight over a curved beach ends below the ground; from there every cell around would be rock.
        if (geodata.covers(geoX, geoY) && (geodata.floorZ(geoX, geoY, z) == NO_FLOOR)) {
            z = geodata.ceilingZ(geoX, geoY, z);
        }

        double entered = 0;
        while (line.next()) {
            riseOrDive(fromZ + (int) (((double) targetZ - fromZ) * line.entered()));
            if (!enter(line.x(), line.y()) && !riseAndEnter(targetZ, surface, line.x(), line.y())) {
                // Where it has not left its first cell it stays.
                middle = entered == 0 ? 0 : (entered + line.entered()) / 2;
                return false;
            }
            entered = line.entered();
        }
        riseOrDive(targetZ);
        return true;
    }

    /** Which part of the line leads to the middle of its way through the last cell. */
    double middle() {
        return middle;
    }

    int z() {
        return z;
    }

    /** Within its cell, up to what is above and down to the bottom. */
    private void riseOrDive(int wanted) {
        final int floor = geodata.floorZ(geoX, geoY, z);
        final int ceiling = geodata.ceilingZ(geoX, geoY, z);
        z = Math.max(floor, ceiling == NO_CEILING ? wanted : Math.min(wanted, ceiling - 1));
    }

    /** Up first where the bed or a closed side bars the straight way, as high as the water stands or the roof lets it. */
    private boolean riseAndEnter(int goal, int surface, int nextX, int nextY) {
        final int before = z;
        riseOrDive(Math.max(before, surface));
        if (enter(nextX, nextY)) {
            return true;
        }
        riseOrDive(Math.max(before, goal));
        return false;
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

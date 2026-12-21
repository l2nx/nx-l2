/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic.geodata;

/** The ways out of a cell as a bit set, in the bit order of the {@code .l2j} format. North is towards smaller y. */
public final class Direction {
    public static final int EAST = 0b0001;
    public static final int WEST = 0b0010;
    public static final int SOUTH = 0b0100;
    public static final int NORTH = 0b1000;
    public static final int ALL = EAST | WEST | SOUTH | NORTH;

    private Direction() {}

    /** The way from a cell to a neighbour: one direction, or two for a diagonal one. */
    public static int towards(int geoX, int geoY, int nextGeoX, int nextGeoY) {
        return pick(nextGeoX - geoX, WEST, EAST) | pick(nextGeoY - geoY, NORTH, SOUTH);
    }

    private static int pick(int step, int negative, int positive) {
        if (step == 0) {
            return 0;
        }
        return step < 0 ? negative : positive;
    }
}

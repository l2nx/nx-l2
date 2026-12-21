/*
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
package app.l2nx.highfive.util;

import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExServerPrimitive;
import java.awt.Color;

/**
 * @author HorridoJoho, Mobius
 */
public class GeoUtils {
    /**
     * Gets the color to use for a direction arrow based on whether the direction is valid.
     * @param x The x coordinate of the cell.
     * @param y The y coordinate of the cell.
     * @param z The z coordinate of the cell.
     * @param nswe The direction to check.
     * @return Green if the direction is valid, red otherwise.
     */
    private static Color getDirectionColor(int x, int y, int z, int nswe) {
        if ((Geo.geodata().openDirections(x, y, z) & nswe) != 0) {
            return Color.GREEN;
        }

        return Color.RED;
    }

    /**
     * Draws a debug grid around the player.
     * @param player The player to send the debug grid to.
     */
    public static void debugGrid(Player player) {
        final int geoRadius = 20;
        final int blocksPerPacket = 40;

        int iBlock = blocksPerPacket;
        int iPacket = 0;

        ExServerPrimitive exsp = null;
        final int playerGx = Geodata.toGeoX(player.getX());
        final int playerGy = Geodata.toGeoY(player.getY());
        for (int dx = -geoRadius; dx <= geoRadius; ++dx) {
            for (int dy = -geoRadius; dy <= geoRadius; ++dy) {
                if (iBlock >= blocksPerPacket) {
                    iBlock = 0;
                    if (exsp != null) {
                        ++iPacket;
                        player.sendPacket(exsp);
                    }

                    exsp = new ExServerPrimitive("DebugGrid_" + iPacket, player.getX(), player.getY(), -16000);
                }

                if (exsp == null) {
                    throw new IllegalStateException();
                }

                final int gx = playerGx + dx;
                final int gy = playerGy + dy;

                final int x = Geodata.toWorldX(gx);
                final int y = Geodata.toWorldY(gy);
                final int z = Geo.geodata().nearestZ(gx, gy, player.getZ());

                // north arrow
                Color col = getDirectionColor(gx, gy, z, Direction.NORTH);
                exsp.addLine(col, x - 1, y - 7, z, x + 1, y - 7, z);
                exsp.addLine(col, x - 2, y - 6, z, x + 2, y - 6, z);
                exsp.addLine(col, x - 3, y - 5, z, x + 3, y - 5, z);
                exsp.addLine(col, x - 4, y - 4, z, x + 4, y - 4, z);

                // east arrow
                col = getDirectionColor(gx, gy, z, Direction.EAST);
                exsp.addLine(col, x + 7, y - 1, z, x + 7, y + 1, z);
                exsp.addLine(col, x + 6, y - 2, z, x + 6, y + 2, z);
                exsp.addLine(col, x + 5, y - 3, z, x + 5, y + 3, z);
                exsp.addLine(col, x + 4, y - 4, z, x + 4, y + 4, z);

                // south arrow
                col = getDirectionColor(gx, gy, z, Direction.SOUTH);
                exsp.addLine(col, x - 1, y + 7, z, x + 1, y + 7, z);
                exsp.addLine(col, x - 2, y + 6, z, x + 2, y + 6, z);
                exsp.addLine(col, x - 3, y + 5, z, x + 3, y + 5, z);
                exsp.addLine(col, x - 4, y + 4, z, x + 4, y + 4, z);

                col = getDirectionColor(gx, gy, z, Direction.WEST);
                exsp.addLine(col, x - 7, y - 1, z, x - 7, y + 1, z);
                exsp.addLine(col, x - 6, y - 2, z, x - 6, y + 2, z);
                exsp.addLine(col, x - 5, y - 3, z, x - 5, y + 3, z);
                exsp.addLine(col, x - 4, y - 4, z, x - 4, y + 4, z);

                ++iBlock;
            }
        }

        player.sendPacket(exsp);
    }

    /**
     * Hides the debug grid around the player.
     * @param player The player to hide the debug grid from.
     */
    public static void hideDebugGrid(Player player) {
        final int geoRadius = 20;
        final int blocksPerPacket = 40;

        int iBlock = blocksPerPacket;
        int iPacket = 0;

        ExServerPrimitive exsp = null;
        final int playerGx = Geodata.toGeoX(player.getX());
        final int playerGy = Geodata.toGeoY(player.getY());
        for (int dx = -geoRadius; dx <= geoRadius; ++dx) {
            for (int dy = -geoRadius; dy <= geoRadius; ++dy) {
                if (iBlock >= blocksPerPacket) {
                    iBlock = 0;
                    if (exsp != null) {
                        ++iPacket;
                        player.sendPacket(exsp);
                    }

                    exsp = new ExServerPrimitive("DebugGrid_" + iPacket, player.getX(), player.getY(), -16000);
                }

                if (exsp == null) {
                    throw new IllegalStateException();
                }

                final int gx = playerGx + dx;
                final int gy = playerGy + dy;

                final int x = Geodata.toWorldX(gx);
                final int y = Geodata.toWorldY(gy);

                // Nothing.
                exsp.addLine(Color.BLACK, x, y, -16000, x, y, -16000);
                ++iBlock;
            }
        }

        player.sendPacket(exsp);
    }
}

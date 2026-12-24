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

import app.l2nx.engine.geo.classic.geodata.Geodata;

/**
 * The cells a straight line between two places goes through, in their order (grid traversal of Amanatides and Woo). So a
 * part of a line, walked step by step, goes through a part of its cells and no other. Through a corner it goes slantwise.
 */
final class LineCells {
    private static final double NEVER = Double.POSITIVE_INFINITY;
    /** Of the line. The last bits decide on which side of a corner it passes, and in a part of the line they are others. */
    private static final double THROUGH_A_CORNER = 1e-9;

    private static final double HALF_A_CELL = Geodata.CELL_SIZE / 2.0;

    private final double fromX;
    private final double fromY;
    // How much of the line one unit along each axis is.
    private final double perUnitX;
    private final double perUnitY;
    private final int lastX;
    private final int lastY;
    private final int stepX;
    private final int stepY;

    private int x;
    private int y;
    // Which part of the line ends at the next side to the east or west, and to the north or south.
    private double acrossX;
    private double acrossY;
    private double entered;

    LineCells(double fromX, double fromY, double toX, double toY) {
        this.fromX = fromX;
        this.fromY = fromY;
        x = Geodata.toGeoX((int) Math.floor(fromX));
        y = Geodata.toGeoY((int) Math.floor(fromY));
        lastX = Geodata.toGeoX((int) Math.floor(toX));
        lastY = Geodata.toGeoY((int) Math.floor(toY));
        stepX = Integer.compare(lastX, x);
        stepY = Integer.compare(lastY, y);
        perUnitX = stepX == 0 ? 0 : 1 / (toX - fromX);
        perUnitY = stepY == 0 ? 0 : 1 / (toY - fromY);
        lookAcrossX();
        lookAcrossY();
    }

    /** Goes on to the next cell. */
    boolean next() {
        if ((x == lastX) && (y == lastY)) {
            return false;
        }

        final boolean goesX = acrossX <= (acrossY + THROUGH_A_CORNER);
        final boolean goesY = acrossY <= (acrossX + THROUGH_A_CORNER);
        entered = Math.min(acrossX, acrossY);
        if (goesX) {
            x += stepX;
            lookAcrossX();
        }
        if (goesY) {
            y += stepY;
            lookAcrossY();
        }
        return true;
    }

    private void lookAcrossX() {
        acrossX = x == lastX ? NEVER : (Geodata.toWorldX(x) + (stepX * HALF_A_CELL) - fromX) * perUnitX;
    }

    private void lookAcrossY() {
        acrossY = y == lastY ? NEVER : (Geodata.toWorldY(y) + (stepY * HALF_A_CELL) - fromY) * perUnitY;
    }

    int x() {
        return x;
    }

    int y() {
        return y;
    }

    /** Which part of the line lies before this cell, from 0 to 1. */
    double entered() {
        return entered;
    }
}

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
package app.l2nx.engine.geo.classic;

/**
 * An iterator that steps through points on a straight line using Bresenham's line-drawing algorithm.
 * <p>
 * Bresenham's algorithm calculates which grid points should be part of a straight line between two points.
 * </p>
 * @author Mobius
 */
class GridLineIterator2D {
    private int currentX;
    private int currentY;

    private final int targetX;
    private final int targetY;

    private final int stepX;
    private final int stepY;

    private final int deltaX;
    private final int deltaY;

    private final boolean steep;

    private int accumulatedError;

    private boolean hasStarted;

    GridLineIterator2D(int startX, int startY, int endX, int endY) {
        currentX = startX;
        currentY = startY;

        targetX = endX;
        targetY = endY;

        deltaX = Math.abs(endX - startX);
        deltaY = Math.abs(endY - startY);

        stepX = Integer.compare(endX, startX);
        stepY = Integer.compare(endY, startY);

        steep = deltaY > deltaX;

        accumulatedError = (steep ? deltaY : deltaX) / 2;

        hasStarted = false;
    }

    /** The first call stays on the start point. */
    boolean next() {
        if (!hasStarted) {
            hasStarted = true;
            return true;
        }

        if ((currentX == targetX) && (currentY == targetY)) {
            return false;
        }

        if (steep) {
            currentY += stepY;
            accumulatedError -= deltaX;
            if (accumulatedError < 0) {
                currentX += stepX;
                accumulatedError += deltaY;
            }
        } else {
            currentX += stepX;
            accumulatedError -= deltaY;
            if (accumulatedError < 0) {
                currentY += stepY;
                accumulatedError += deltaX;
            }
        }

        return true;
    }

    int x() {
        return currentX;
    }

    int y() {
        return currentY;
    }

    @Override
    public String toString() {
        return "[" + currentX + ", " + currentY + "]";
    }
}

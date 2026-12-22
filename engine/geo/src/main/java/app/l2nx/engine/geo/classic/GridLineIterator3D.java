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
class GridLineIterator3D {
    private int currentX;
    private int currentY;
    private int currentZ;

    private final int targetX;
    private final int targetY;
    private final int targetZ;

    private final int deltaX;
    private final int deltaY;
    private final int deltaZ;

    private final int stepX;
    private final int stepY;
    private final int stepZ;

    private int accumulatedErrorXY;
    private int accumulatedErrorXZ;

    private boolean hasStarted;

    GridLineIterator3D(int startX, int startY, int startZ, int endX, int endY, int endZ) {
        currentX = startX;
        currentY = startY;
        currentZ = startZ;

        targetX = endX;
        targetY = endY;
        targetZ = endZ;

        deltaX = Math.abs(endX - startX);
        deltaY = Math.abs(endY - startY);
        deltaZ = Math.abs(endZ - startZ);

        stepX = startX < endX ? 1 : -1;
        stepY = startY < endY ? 1 : -1;
        stepZ = startZ < endZ ? 1 : -1;

        if ((deltaX >= deltaY) && (deltaX >= deltaZ)) {
            accumulatedErrorXY = accumulatedErrorXZ = deltaX / 2;
        } else if ((deltaY >= deltaX) && (deltaY >= deltaZ)) {
            accumulatedErrorXY = accumulatedErrorXZ = deltaY / 2;
        } else {
            accumulatedErrorXY = accumulatedErrorXZ = deltaZ / 2;
        }

        hasStarted = false;
    }

    /** The first call stays on the start point. No more calls than cells on the way, however far the heights are apart. */
    boolean next() {
        if (!hasStarted) {
            hasStarted = true;
            return true;
        }

        if ((currentX == targetX) && (currentY == targetY) && (currentZ == targetZ)) {
            return false;
        }

        if ((deltaX >= deltaY) && (deltaX >= deltaZ)) {
            currentX += stepX;

            accumulatedErrorXY += deltaY;
            if (accumulatedErrorXY >= deltaX) {
                currentY += stepY;
                accumulatedErrorXY -= deltaX;
            }

            accumulatedErrorXZ += deltaZ;
            if (accumulatedErrorXZ >= deltaX) {
                currentZ += stepZ;
                accumulatedErrorXZ -= deltaX;
            }
        } else if ((deltaY >= deltaX) && (deltaY >= deltaZ)) {
            currentY += stepY;

            accumulatedErrorXY += deltaX;
            if (accumulatedErrorXY >= deltaY) {
                currentX += stepX;
                accumulatedErrorXY -= deltaY;
            }

            accumulatedErrorXZ += deltaZ;
            if (accumulatedErrorXZ >= deltaY) {
                currentZ += stepZ;
                accumulatedErrorXZ -= deltaY;
            }
        } else {
            // Straight to the next cell: on a steep line the cells between two heights are few, the heights are not.
            final int steps = stepsToNextCell();
            currentZ += stepZ * steps;

            accumulatedErrorXY += deltaX * steps;
            if (accumulatedErrorXY >= deltaZ) {
                currentX += stepX;
                accumulatedErrorXY -= deltaZ;
            }

            accumulatedErrorXZ += deltaY * steps;
            if (accumulatedErrorXZ >= deltaZ) {
                currentY += stepY;
                accumulatedErrorXZ -= deltaZ;
            }
        }

        return true;
    }

    private int stepsToNextCell() {
        int steps = Math.abs(targetZ - currentZ);
        if (deltaX > 0) {
            steps = Math.min(steps, Math.ceilDiv(deltaZ - accumulatedErrorXY, deltaX));
        }
        if (deltaY > 0) {
            steps = Math.min(steps, Math.ceilDiv(deltaZ - accumulatedErrorXZ, deltaY));
        }
        return steps;
    }

    int x() {
        return currentX;
    }

    int y() {
        return currentY;
    }

    int z() {
        return currentZ;
    }

    @Override
    public String toString() {
        return "[" + currentX + ", " + currentY + ", " + currentZ + "]";
    }
}

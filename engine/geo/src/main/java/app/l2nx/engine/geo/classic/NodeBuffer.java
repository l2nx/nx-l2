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

import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Data-oriented A* pathfinder.<br>
 * Cell state is held in parallel primitive arrays indexed by {@code cellIdx = (aY * mapSize) + aX}.<br>
 * @author Mobius
 */
final class NodeBuffer {
    private static final int MAX_ITERATIONS = 7000;
    private static final int COST_SCALE = 1000;
    private static final int Z_TOLERANCE = 64;
    private static final int Z_STEP_LIMIT = 16;

    private static final byte FLAG_TOUCHED = 0x1;
    private static final byte FLAG_OPEN = 0x2;
    private static final byte FLAG_CLOSED = 0x4;
    private static final byte FLAG_NEAR_WALL = 0x8;
    private static final byte FLAG_FAR_FROM_WALL = 0x10;

    private final Geodata geodata;
    private final int mapSize;

    private final int wLow;
    private final int wMedium;
    private final int wHigh;
    private final int wDiagonal;
    private final int hStraight;
    private final int hDiagonalExcess;

    private final int[] parent;
    private final int[] gCost;
    private final int[] hCost;
    private final int[] fCost;
    private final byte[] flags;
    private final byte[] nswe;
    private final short[] z;

    private final int[] touched;
    private int touchedCount;

    private final int[] heap;
    private final int[] heapPos;
    private int heapSize;

    private int baseX;
    private int baseY;
    private int targetX;
    private int targetY;
    private int targetZ;

    NodeBuffer(int size, Geodata geodata, ClassicGeoSettings settings) {
        this.geodata = geodata;
        mapSize = size;
        final int capacity = size * size;
        parent = new int[capacity];
        gCost = new int[capacity];
        hCost = new int[capacity];
        fCost = new int[capacity];
        flags = new byte[capacity];
        nswe = new byte[capacity];
        z = new short[capacity];
        touched = new int[capacity];
        heap = new int[capacity];
        heapPos = new int[capacity];

        wLow = (int) (settings.lowWeight() * COST_SCALE);
        wMedium = (int) (settings.mediumWeight() * COST_SCALE);
        wHigh = (int) (settings.highWeight() * COST_SCALE);
        wDiagonal = (int) (settings.diagonalWeight() * COST_SCALE);
        // No step is cheaper, whatever the weights are, or the way found would not be the cheapest one.
        final int straight = Math.min(wLow, Math.min(wMedium, wHigh));
        final int diagonal = Math.min(wDiagonal, Math.min(wMedium, wHigh));
        hStraight = Math.min(straight, diagonal);
        hDiagonalExcess = Math.min(diagonal, 2 * straight) - hStraight;
    }

    /** {@code x}, {@code y}, {@code tx} and {@code ty} are geo cells, {@code z} and {@code tz} world heights. */
    GeoPath findPath(int x, int y, int z, int tx, int ty, int tz) {
        reset();

        baseX = x + ((tx - x - mapSize) / 2);
        baseY = y + ((ty - y - mapSize) / 2);
        targetX = tx;
        targetY = ty;
        targetZ = tz;

        final int startIdx = cellIdx(x, y);
        if (startIdx < 0) {
            return GeoPath.NONE;
        }

        touch(startIdx, x, y, z);
        gCost[startIdx] = 0;
        fCost[startIdx] = hCost[startIdx];
        heapPush(startIdx);

        int nearestIdx = startIdx;
        long nearestDistance = Long.MAX_VALUE;
        for (int count = 0; (count < MAX_ITERATIONS) && (heapSize > 0); count++) {
            final int currIdx = heapPoll();
            flags[currIdx] &= ~FLAG_OPEN;
            flags[currIdx] |= FLAG_CLOSED;

            final int currX = idxToX(currIdx);
            final int currY = idxToY(currIdx);
            final int currZ = this.z[currIdx];

            if ((currX == targetX) && (currY == targetY) && (Math.abs(currZ - targetZ) < Z_TOLERANCE)) {
                return new GeoPath(constructPath(currIdx), true);
            }

            final long distance = distanceToTarget(currX, currY, currZ);
            if ((distance < nearestDistance)
                    || ((distance == nearestDistance) && (gCost[currIdx] < gCost[nearestIdx]))) {
                nearestIdx = currIdx;
                nearestDistance = distance;
            }

            expandNeighbors(currIdx, currX, currY, currZ);
        }

        return nearestIdx == startIdx ? GeoPath.NONE : new GeoPath(constructPath(nearestIdx), false);
    }

    /** Squared, in world units, so a floor above or below the target counts as far as it is. */
    private long distanceToTarget(int x, int y, int z) {
        final long dx = Geodata.toWorldX(x) - Geodata.toWorldX(targetX);
        final long dy = Geodata.toWorldY(y) - Geodata.toWorldY(targetY);
        final long dz = z - targetZ;
        return (dx * dx) + (dy * dy) + (dz * dz);
    }

    private void reset() {
        for (int i = 0; i < touchedCount; i++) {
            flags[touched[i]] = 0;
        }

        touchedCount = 0;
        heapSize = 0;
    }

    private int cellIdx(int gx, int gy) {
        final int aX = gx - baseX;
        if ((aX < 0) || (aX >= mapSize)) {
            return -1;
        }

        final int aY = gy - baseY;
        if ((aY < 0) || (aY >= mapSize)) {
            return -1;
        }

        return (aY * mapSize) + aX;
    }

    private int idxToX(int idx) {
        return baseX + (idx % mapSize);
    }

    private int idxToY(int idx) {
        return baseY + (idx / mapSize);
    }

    /** The first {@code refZ} to reach a cell decides its layer for the whole search. */
    private void touch(int idx, int gx, int gy, int refZ) {
        if ((flags[idx] & FLAG_TOUCHED) != 0) {
            return;
        }

        nswe[idx] = (byte) geodata.openDirections(gx, gy, refZ);
        z[idx] = (short) geodata.nearestZ(gx, gy, refZ);
        flags[idx] = FLAG_TOUCHED;
        parent[idx] = -1;
        gCost[idx] = Integer.MAX_VALUE;
        hCost[idx] = computeH(gx, gy);
        fCost[idx] = Integer.MAX_VALUE;
        heapPos[idx] = -1;

        touched[touchedCount++] = idx;
    }

    /** Ignores Z: height is priced by the step weights, which keeps the heuristic consistent. */
    private int computeH(int gx, int gy) {
        final int dx = Math.abs(gx - targetX);
        final int dy = Math.abs(gy - targetY);
        final int maxD = Math.max(dx, dy);
        final int minD = Math.min(dx, dy);
        return (maxD * hStraight) + (minD * hDiagonalExcess);
    }

    private void expandNeighbors(int currIdx, int x, int y, int z) {
        final byte nswe = this.nswe[currIdx];
        if (nswe == 0) {
            return;
        }

        if ((nswe & Direction.EAST) != 0) {
            considerNeighbor(currIdx, x + 1, y, z, false);
        }

        if ((nswe & Direction.SOUTH) != 0) {
            considerNeighbor(currIdx, x, y + 1, z, false);
        }

        if ((nswe & Direction.WEST) != 0) {
            considerNeighbor(currIdx, x - 1, y, z, false);
        }

        if ((nswe & Direction.NORTH) != 0) {
            considerNeighbor(currIdx, x, y - 1, z, false);
        }

        considerAcross(currIdx, x, y, z, Direction.EAST, Direction.SOUTH);
        considerAcross(currIdx, x, y, z, Direction.WEST, Direction.SOUTH);
        considerAcross(currIdx, x, y, z, Direction.EAST, Direction.NORTH);
        considerAcross(currIdx, x, y, z, Direction.WEST, Direction.NORTH);
    }

    /** As a walk asks later ({@link Geodata#canStep}): a step across a corner needs both cells beside it. */
    private void considerAcross(int currIdx, int x, int y, int z, int alongX, int alongY) {
        final int directions = alongX | alongY;
        final int nx = alongX == Direction.EAST ? x + 1 : x - 1;
        final int ny = alongY == Direction.SOUTH ? y + 1 : y - 1;
        if (((nswe[currIdx] & directions) == directions) && letsBy(nx, y, z, alongY) && letsBy(x, ny, z, alongX)) {
            considerNeighbor(currIdx, nx, ny, z, true);
        }
    }

    /** From memory where it is about the same floor: nobody fits between two floors less than two such steps apart. */
    private boolean letsBy(int gx, int gy, int z, int direction) {
        final int idx = cellIdx(gx, gy);
        final boolean known =
                (idx >= 0) && ((flags[idx] & FLAG_TOUCHED) != 0) && (Math.abs(this.z[idx] - z) <= Z_STEP_LIMIT);
        return ((known ? nswe[idx] : geodata.openDirections(gx, gy, z)) & direction) != 0;
    }

    private void considerNeighbor(int parentIdx, int nx, int ny, int parentZ, boolean diagonal) {
        final int idx = cellIdx(nx, ny);
        if (idx < 0) {
            return;
        }

        touch(idx, nx, ny, parentZ);

        if ((flags[idx] & FLAG_CLOSED) != 0) {
            return;
        }

        final int neighborZ = z[idx];
        if ((neighborZ - parentZ) > ClassicGeoEngine.HEIGHT_INCREASE_LIMIT) {
            return;
        }
        final int stepZ = Math.abs(neighborZ - parentZ);
        // The cell may have been reached first from another floor.
        if (diagonal && (stepZ > Z_STEP_LIMIT) && (geodata.nearestZ(nx, ny, parentZ) != neighborZ)) {
            return;
        }

        final int weight;
        if ((nswe[idx] != Direction.ALL) || (stepZ > Z_STEP_LIMIT)) {
            weight = wHigh;
        } else if (isNearWall(idx, nx, ny)) {
            weight = wMedium;
        } else {
            weight = diagonal ? wDiagonal : wLow;
        }

        final int newGCost = gCost[parentIdx] + weight;
        final boolean inOpen = (flags[idx] & FLAG_OPEN) != 0;
        if (inOpen && (newGCost >= gCost[idx])) {
            return;
        }

        parent[idx] = parentIdx;
        gCost[idx] = newGCost;
        fCost[idx] = newGCost + hCost[idx];
        if (inOpen) {
            heapSiftUp(heapPos[idx]);
        } else {
            heapPush(idx);
        }
    }

    /** Asked once a search: up to eight cells lead to this one. */
    private boolean isNearWall(int idx, int gx, int gy) {
        if ((flags[idx] & (FLAG_NEAR_WALL | FLAG_FAR_FROM_WALL)) == 0) {
            final int refZ = z[idx];
            final boolean near = isHighWeight(gx + 1, gy, refZ)
                    || isHighWeight(gx - 1, gy, refZ)
                    || isHighWeight(gx, gy + 1, refZ)
                    || isHighWeight(gx, gy - 1, refZ);
            flags[idx] |= near ? FLAG_NEAR_WALL : FLAG_FAR_FROM_WALL;
        }
        return (flags[idx] & FLAG_NEAR_WALL) != 0;
    }

    private boolean isHighWeight(int gx, int gy, int refZ) {
        final int idx = cellIdx(gx, gy);
        if (idx < 0) {
            return true;
        }

        touch(idx, gx, gy, refZ);
        return (nswe[idx] != Direction.ALL) || (Math.abs(z[idx] - refZ) > Z_STEP_LIMIT);
    }

    private void heapPush(int idx) {
        final int pos = heapSize++;
        heap[pos] = idx;
        heapPos[idx] = pos;
        flags[idx] |= FLAG_OPEN;
        heapSiftUp(pos);
    }

    private int heapPoll() {
        final int root = heap[0];
        heapPos[root] = -1;
        final int lastPos = --heapSize;
        if (lastPos > 0) {
            final int moved = heap[lastPos];
            heap[0] = moved;
            heapPos[moved] = 0;
            heapSiftDown(0);
        }

        return root;
    }

    private void heapSiftUp(int startPos) {
        int pos = startPos;
        final int idx = heap[pos];
        final int fCost = this.fCost[idx];
        final int hCost = this.hCost[idx];
        while (pos > 0) {
            final int parentPos = (pos - 1) >>> 1;
            final int parentIdx = heap[parentPos];
            final int parentF = this.fCost[parentIdx];
            if ((fCost > parentF) || ((fCost == parentF) && (hCost >= this.hCost[parentIdx]))) {
                break;
            }

            heap[pos] = parentIdx;
            heapPos[parentIdx] = pos;
            pos = parentPos;
        }

        heap[pos] = idx;
        heapPos[idx] = pos;
    }

    private void heapSiftDown(int startPos) {
        int pos = startPos;
        final int idx = heap[pos];
        final int fCost = this.fCost[idx];
        final int hCost = this.hCost[idx];
        final int half = heapSize >>> 1;
        while (pos < half) {
            int childPos = (pos << 1) + 1;
            int childIdx = heap[childPos];
            int childF = this.fCost[childIdx];
            final int rightPos = childPos + 1;
            if (rightPos < heapSize) {
                final int rightIdx = heap[rightPos];
                final int rightF = this.fCost[rightIdx];
                if ((rightF < childF) || ((rightF == childF) && (this.hCost[rightIdx] < this.hCost[childIdx]))) {
                    childPos = rightPos;
                    childIdx = rightIdx;
                    childF = rightF;
                }
            }

            if ((fCost < childF) || ((fCost == childF) && (hCost <= this.hCost[childIdx]))) {
                break;
            }

            heap[pos] = childIdx;
            heapPos[childIdx] = pos;
            pos = childPos;
        }

        heap[pos] = idx;
        heapPos[idx] = pos;
    }

    private List<GeoPoint> constructPath(int endIdx) {
        if (parent[endIdx] == -1) {
            return List.of(waypoint(endIdx));
        }

        final List<GeoPoint> reversed = new ArrayList<>();
        int prevDirX = Integer.MIN_VALUE;
        int prevDirY = Integer.MIN_VALUE;
        int curr = endIdx;

        while (this.parent[curr] != -1) {
            final int parent = this.parent[curr];
            final int currX = idxToX(curr);
            final int currY = idxToY(curr);
            final int parentX = idxToX(parent);
            final int parentY = idxToY(parent);

            final int dirX = currX - parentX;
            final int dirY = currY - parentY;

            if ((dirX != prevDirX) || (dirY != prevDirY)) {
                prevDirX = dirX;
                prevDirY = dirY;
                reversed.add(waypoint(curr));
            }

            curr = parent;
        }

        Collections.reverse(reversed);
        return reversed;
    }

    private GeoPoint waypoint(int idx) {
        return new GeoPoint(Geodata.toWorldX(idxToX(idx)), Geodata.toWorldY(idxToY(idx)), z[idx]);
    }
}

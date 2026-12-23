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
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.engine.geo.classic.geodata.Geodata;

/**
 * @author Mobius
 */
final class PathFinder implements PathSearch {
    private static final int SEARCH_MARGIN = 64;

    private final Geodata geodata;
    private final ClassicGeoSettings settings;
    private final int[] bufferSizes;
    private final NodeBuffer[] buffers;

    PathFinder(Geodata geodata, ClassicGeoSettings settings) {
        this.geodata = geodata;
        this.settings = settings;
        bufferSizes = settings.pathBufferSizes().stream()
                .mapToInt(Integer::intValue)
                .sorted()
                .toArray();
        buffers = new NodeBuffer[bufferSizes.length];
    }

    @Override
    public GeoPath findPath(int x, int y, int z, int targetX, int targetY, int targetZ) {
        if (!ClassicGeoEngine.isLine(x, y, z, targetX, targetY, targetZ)) {
            return GeoPath.NONE;
        }

        final int geoX = Geodata.toGeoX(x);
        final int geoY = Geodata.toGeoY(y);
        final int targetGeoX = Geodata.toGeoX(targetX);
        final int targetGeoY = Geodata.toGeoY(targetY);
        if (!geodata.covers(geoX, geoY) || !geodata.covers(targetGeoX, targetGeoY)) {
            return GeoPath.NONE;
        }

        final int distance = Math.max(Math.abs(geoX - targetGeoX), Math.abs(geoY - targetGeoY));
        final NodeBuffer buffer = buffer(SEARCH_MARGIN + (2 * distance));
        if (buffer == null) {
            return GeoPath.NONE;
        }

        return buffer.findPath(
                geoX,
                geoY,
                geodata.nearestZ(geoX, geoY, z),
                targetGeoX,
                targetGeoY,
                geodata.nearestZ(targetGeoX, targetGeoY, targetZ));
    }

    /** In cells: no buffer holds a longer way. */
    static int longestDistance(ClassicGeoSettings settings) {
        return settings.pathBufferSizes().stream()
                .mapToInt(size -> (size - SEARCH_MARGIN) / 2)
                .max()
                .orElse(0);
    }

    private NodeBuffer buffer(int size) {
        for (int i = 0; i < bufferSizes.length; i++) {
            if (bufferSizes[i] >= size) {
                if (buffers[i] == null) {
                    buffers[i] = new NodeBuffer(bufferSizes[i], geodata, settings);
                }
                return buffers[i];
            }
        }
        return null;
    }
}

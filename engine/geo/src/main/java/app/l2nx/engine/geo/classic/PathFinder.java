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
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Mobius
 */
final class PathFinder {
    private static final int SEARCH_MARGIN = 64;

    private final Geodata geodata;
    private final ClassicGeoEngine engine;
    private final ClassicGeoSettings settings;
    private final int[] bufferSizes;
    private final NodeBuffer[] buffers;

    PathFinder(Geodata geodata, ClassicGeoEngine engine, ClassicGeoSettings settings) {
        this.geodata = geodata;
        this.engine = engine;
        this.settings = settings;
        bufferSizes = settings.pathBufferSizes().stream()
                .mapToInt(Integer::intValue)
                .sorted()
                .toArray();
        buffers = new NodeBuffer[bufferSizes.length];
    }

    GeoPath findPath(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId, boolean playable) {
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

        final GeoPath path = buffer.findPath(
                geoX,
                geoY,
                geodata.nearestZ(geoX, geoY, z),
                targetGeoX,
                targetGeoY,
                geodata.nearestZ(targetGeoX, targetGeoY, targetZ));
        if ((path.turns().size() < 3) || (settings.maxPostfilterPasses() <= 0)) {
            return path;
        }
        return new GeoPath(straighten(path.turns(), new GeoPoint(x, y, z), instanceId, playable), path.complete());
    }

    private List<GeoPoint> straighten(List<GeoPoint> found, GeoPoint start, int instanceId, boolean playable) {
        List<GeoPoint> path = found;
        boolean changed;
        int pass = 0;
        do {
            pass++;
            changed = false;
            GeoPoint from = start;
            final List<GeoPoint> straightened = new ArrayList<>();
            for (int i = 0; i < (path.size() - 1); i++) {
                final GeoPoint next = path.get(i + 1);
                if (engine.canMove(from.x(), from.y(), from.z(), next.x(), next.y(), next.z(), instanceId)) {
                    changed = true;
                } else {
                    from = path.get(i);
                    straightened.add(from);
                }
            }

            straightened.add(path.getLast());
            path = straightened;
        } while (playable && changed && (path.size() > 2) && (pass < settings.maxPostfilterPasses()));

        return path;
    }

    /** In cells: no buffer holds a longer way. */
    int longestDistance() {
        return bufferSizes.length == 0 ? 0 : (bufferSizes[bufferSizes.length - 1] - SEARCH_MARGIN) / 2;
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

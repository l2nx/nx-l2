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
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.entity.actor.Door;

public final class DoorsAndFences implements Obstacles {
    @Override
    public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return isBlocked(x, y, z, targetX, targetY, targetZ, instanceId, true);
    }

    @Override
    public boolean blockMovement(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return isBlocked(x, y, z, targetX, targetY, targetZ, instanceId, false);
    }

    /** @param attacked the door not asked about, {@code null} for none */
    static boolean blockMovement(GeoPoint from, GeoPoint to, int instanceId, Door attacked) {
        return DoorData.getInstance().anyDoorBarsTheWay(from, to, instanceId, attacked)
                || FenceData.getInstance()
                        .checkIfFenceBetween(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), instanceId);
    }

    // A door hides what is behind it only when the line crosses two of its faces, but stops a walk at the first one.
    private static boolean isBlocked(
            int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId, boolean doubleFaceCheck) {
        return DoorData.getInstance()
                        .checkIfDoorsBetween(x, y, z, targetX, targetY, targetZ, instanceId, doubleFaceCheck)
                || FenceData.getInstance().checkIfFenceBetween(x, y, z, targetX, targetY, targetZ, instanceId);
    }
}

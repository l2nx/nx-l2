/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.Obstacles;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;

public final class DoorsAndFences implements Obstacles {
    @Override
    public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return isBlocked(x, y, z, targetX, targetY, targetZ, instanceId, true);
    }

    @Override
    public boolean blockMovement(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return isBlocked(x, y, z, targetX, targetY, targetZ, instanceId, false);
    }

    // A door hides what is behind it only when the line crosses two of its faces, but stops a walk at the first one.
    private static boolean isBlocked(
            int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId, boolean doubleFaceCheck) {
        return DoorData.getInstance()
                        .checkIfDoorsBetween(x, y, z, targetX, targetY, targetZ, instanceId, doubleFaceCheck)
                || FenceData.getInstance().checkIfFenceBetween(x, y, z, targetX, targetY, targetZ, instanceId);
    }
}

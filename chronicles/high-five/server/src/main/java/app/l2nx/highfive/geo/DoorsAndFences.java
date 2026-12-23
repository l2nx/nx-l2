/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.entity.actor.instance.Door;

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

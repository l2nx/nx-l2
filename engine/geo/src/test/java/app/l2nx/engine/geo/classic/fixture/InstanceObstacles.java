/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic.fixture;

import app.l2nx.engine.geo.Obstacles;
import lombok.Builder;

/** One obstacle across the whole world, standing in a single instance, for sight or for movement. */
@Builder(toBuilder = true)
public record InstanceObstacles(int sightInstance, int movementInstance) implements Obstacles {
    public static final InstanceObstacles NONE = new InstanceObstacles(-1, -1);

    @Override
    public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return instanceId == sightInstance;
    }

    @Override
    public boolean blockMovement(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
        return instanceId == movementInstance;
    }
}

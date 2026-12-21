/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo;

/**
 * Doors and fences, answered by the chronicle as they are live game state. Only those of the given instance count, 0
 * being the open world.
 */
public interface Obstacles {
    boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);

    boolean blockMovement(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId);
}

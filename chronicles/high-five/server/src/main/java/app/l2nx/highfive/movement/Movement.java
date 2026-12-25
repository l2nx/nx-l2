/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.movement.system.MovementSystems;

/**
 * TODO: the bridge for legacy callers that are not beans disappears once its last caller is handed the movement
 * systems of its partition.
 */
public final class Movement {
    // Not volatile: the world installs the systems before its loop runs, and the loop's start publishes them.
    private static MovementSystems systems;
    private static PathSearches searches;

    private Movement() {}

    public static void bind(MovementSystems installed) {
        systems = installed;
    }

    /** @return those installed before */
    public static PathSearches swapSearches(PathSearches next) {
        final PathSearches previous = searches;
        searches = next;
        return previous;
    }

    static PathSearches searches() {
        return installed(searches);
    }

    static MovementSystems swap(MovementSystems next) {
        final MovementSystems previous = systems;
        systems = next;
        return previous;
    }

    public static void register(Creature creature) {
        installed(systems).registerMovingObject(creature);
    }

    private static <T> T installed(T bound) {
        if (bound == null) {
            throw new IllegalStateException("The movement systems are not installed on a running world");
        }
        return bound;
    }
}

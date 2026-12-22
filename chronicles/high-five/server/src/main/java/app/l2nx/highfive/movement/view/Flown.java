/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import lombok.Builder;

/** A creature is thrown, rushes or jumps to a place. It is there at once, the client draws the flight. */
@Builder(toBuilder = true)
public record Flown(int handle, int x, int y, int z, int fromX, int fromY, int fromZ, FlyType way)
        implements MovementEvent {
    /** Before the creature is moved. */
    public static Flown of(Creature creature, ILocational destination, FlyType way) {
        return builder()
                .handle(creature.getObjectId())
                .x(destination.getX())
                .y(destination.getY())
                .z(destination.getZ())
                .fromX(creature.getX())
                .fromY(creature.getY())
                .fromZ(creature.getZ())
                .way(way)
                .build();
    }
}

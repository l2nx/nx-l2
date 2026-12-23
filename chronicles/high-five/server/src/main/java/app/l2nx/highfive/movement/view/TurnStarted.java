/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/**
 * Somebody turns on the spot until {@link TurnEnded}.
 *
 * @param heading at which the turn begins
 * @param side 1 or -1
 * @param speed 0 for that of the keys
 */
@Builder(toBuilder = true)
public record TurnStarted(int handle, int heading, int side, int speed) implements ViewEvent, CrowdEvent {
    public static TurnStarted of(Creature creature, int heading, int side) {
        return builder()
                .handle(creature.getObjectId())
                .heading(heading)
                .side(side)
                .build();
    }

    @Override
    public Kind crowdKind() {
        return Kind.TURN;
    }
}

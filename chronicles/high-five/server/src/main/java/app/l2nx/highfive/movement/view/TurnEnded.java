/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.replication.CrowdEvent;

/** @param speed 0 for that of the keys */
public record TurnEnded(int handle, int heading, int speed) implements ViewEvent, CrowdEvent {
    public static TurnEnded of(Creature creature) {
        return new TurnEnded(creature.getObjectId(), creature.getHeading(), 0);
    }

    @Override
    public Kind crowdKind() {
        return Kind.END;
    }
}

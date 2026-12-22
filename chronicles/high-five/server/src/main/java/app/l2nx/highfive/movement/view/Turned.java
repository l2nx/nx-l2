/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/** To another heading at once, without a step. */
@Builder(toBuilder = true)
public record Turned(int handle, int heading) implements ViewEvent, CrowdEvent {
    public static Turned of(Creature creature) {
        return new Turned(creature.getObjectId(), creature.getHeading());
    }

    @Override
    public Kind crowdKind() {
        return Kind.TURN;
    }
}

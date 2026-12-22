/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.movement.Posture;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

@Builder(toBuilder = true)
public record PostureChanged(int handle, Posture posture, PlaceView place) implements ViewEvent, CrowdEvent {
    public static PostureChanged of(Creature creature, Posture posture) {
        return new PostureChanged(creature.getObjectId(), posture, new ObjectPlace(creature));
    }

    @Override
    public Kind crowdKind() {
        return Kind.LIFE;
    }
}

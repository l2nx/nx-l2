/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/**
 * For the player and those who see it.
 *
 * @param place of the player
 */
@Builder(toBuilder = true)
public record TargetCleared(int handle, PlaceView place) implements ViewEvent, CrowdEvent {
    public static TargetCleared of(WorldObject object) {
        return new TargetCleared(object.getObjectId(), new ObjectPlace(object));
    }

    @Override
    public Kind crowdKind() {
        return Kind.TARGET;
    }
}

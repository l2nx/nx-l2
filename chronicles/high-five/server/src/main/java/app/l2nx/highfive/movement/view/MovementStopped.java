/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

@Builder(toBuilder = true)
public record MovementStopped(int handle, PlaceView place) implements ViewEvent {
    public static MovementStopped of(WorldObject object) {
        return new MovementStopped(object.getObjectId(), new ObjectPlace(object));
    }
}

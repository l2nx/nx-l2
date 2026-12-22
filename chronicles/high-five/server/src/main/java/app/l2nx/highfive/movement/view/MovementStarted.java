/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/** Tells no speed: the client moves the object at the speed it was last shown. */
@Builder(toBuilder = true)
public record MovementStarted(int handle, PlaceView place, Destination destination) implements ViewEvent {
    public static MovementStarted of(Creature creature) {
        return builder()
                .handle(creature.getObjectId())
                .place(new ObjectPlace(creature))
                .destination(Destination.Point.builder()
                        .x(creature.getXdestination())
                        .y(creature.getYdestination())
                        .z(creature.getZdestination())
                        .build())
                .build();
    }

    public static MovementStarted toward(Creature creature, WorldObject target, int distance) {
        return builder()
                .handle(creature.getObjectId())
                .place(new ObjectPlace(creature))
                .destination(Destination.Target.builder()
                        .handle(target.getObjectId())
                        .distance(distance)
                        .place(new ObjectPlace(target))
                        .build())
                .build();
    }
}

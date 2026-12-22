/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.world.view.PlaceView;

/** Tells no speed: the client moves the object at the speed it was last shown. */
public record MovementStarted(int handle, PlaceView place, Destination destination) implements ViewEvent {
    public static MovementStarted of(Creature creature) {
        return new MovementStarted(
                creature.getObjectId(),
                new ObjectPlace(creature),
                new Destination.Point(
                        creature.getXdestination(), creature.getYdestination(), creature.getZdestination()));
    }

    public static MovementStarted toward(Creature creature, WorldObject target, int distance) {
        return new MovementStarted(
                creature.getObjectId(),
                new ObjectPlace(creature),
                new Destination.Target(target.getObjectId(), distance, new ObjectPlace(target)));
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.world.view.PlaceView;

/** Goes once the place is a component, which then is the view itself. */
public record ObjectPlace(WorldObject object) implements PlaceView {
    @Override
    public int x() {
        return object.getX();
    }

    @Override
    public int y() {
        return object.getY();
    }

    @Override
    public int z() {
        return object.getZ();
    }

    @Override
    public int heading() {
        return object.getHeading();
    }

    @Override
    public Integer vehicle() {
        final Vehicle vehicle = object instanceof Player player ? Vehicle.of(player) : null;
        return vehicle == null ? null : vehicle.getObjectId();
    }
}

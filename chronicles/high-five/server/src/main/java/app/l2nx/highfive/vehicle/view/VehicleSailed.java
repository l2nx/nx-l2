/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.view.MovementEvent;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/** A vehicle sails straight to the next point of its way. */
@Builder(toBuilder = true)
public record VehicleSailed(
        int handle, VehicleKind kind, PlaceView place, int x, int y, int z, int speed, int rotationSpeed)
        implements MovementEvent {
    /** Of one that is under way. */
    public static VehicleSailed of(Vehicle vehicle) {
        final GeoPoint goal = vehicle.voyage().destination();
        return VehicleSailed.builder()
                .handle(vehicle.getObjectId())
                .kind(vehicle.kind())
                .place(new ObjectPlace(vehicle))
                .x(goal.x())
                .y(goal.y())
                .z(goal.z())
                .speed((int) vehicle.speed())
                .rotationSpeed(vehicle.rotationSpeed())
                .build();
    }
}

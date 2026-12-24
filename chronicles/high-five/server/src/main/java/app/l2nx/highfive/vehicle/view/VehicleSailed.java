/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/** A vehicle sails straight to the next point of its way. */
@Builder(toBuilder = true)
public record VehicleSailed(
        int handle, VehicleKind kind, PlaceView place, int x, int y, int z, int speed, int rotationSpeed)
        implements VehicleEvent {
    public static VehicleSailed of(Vehicle vehicle) {
        return VehicleSailed.builder()
                .handle(vehicle.getObjectId())
                .kind(vehicle.isBoat() ? VehicleKind.BOAT : VehicleKind.AIRSHIP)
                .place(new ObjectPlace(vehicle))
                .x(vehicle.getXdestination())
                .y(vehicle.getYdestination())
                .z(vehicle.getZdestination())
                .speed((int) vehicle.getStat().getMoveSpeed())
                .rotationSpeed((int) vehicle.getStat().getRotationSpeed())
                .build();
    }
}

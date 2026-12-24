/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.world.view.PlaceView;

public record VehicleStopped(int handle, VehicleKind kind, PlaceView place) implements VehicleEvent {
    public static VehicleStopped of(Vehicle vehicle) {
        return new VehicleStopped(
                vehicle.getObjectId(),
                vehicle.isBoat() ? VehicleKind.BOAT : VehicleKind.AIRSHIP,
                new ObjectPlace(vehicle));
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.view.MovementEvent;
import app.l2nx.highfive.vehicle.VehicleKind;
import lombok.Builder;

/** The place is one on the deck, from the middle of the vehicle. */
@Builder(toBuilder = true)
public record PassengerBoarded(int handle, int vehicleHandle, VehicleKind kind, int x, int y, int z)
        implements MovementEvent {
    public static PassengerBoarded of(Player passenger, Vehicle vehicle) {
        final Location deck = Vehicle.deckOf(passenger);
        return PassengerBoarded.builder()
                .handle(passenger.getObjectId())
                .vehicleHandle(vehicle.getObjectId())
                .kind(vehicle.kind())
                .x(deck.getX())
                .y(deck.getY())
                .z(deck.getZ())
                .build();
    }
}

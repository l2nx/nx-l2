/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.view.MovementEvent;
import lombok.Builder;

/** The place is one on the deck, from the middle of the vehicle. */
@Builder(toBuilder = true)
public record PassengerStopped(int handle, int vehicleHandle, int x, int y, int z, int heading)
        implements MovementEvent {
    public static PassengerStopped of(Player passenger, int vehicleHandle) {
        final Location deck = Vehicle.deckOf(passenger);
        return PassengerStopped.builder()
                .handle(passenger.getObjectId())
                .vehicleHandle(vehicleHandle)
                .x(deck.getX())
                .y(deck.getY())
                .z(deck.getZ())
                .heading(passenger.getHeading())
                .build();
    }
}

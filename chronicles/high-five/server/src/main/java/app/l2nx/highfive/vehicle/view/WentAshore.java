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

/** A passenger, or a player its client takes for one, is on foot again beside the vehicle. */
@Builder(toBuilder = true)
public record WentAshore(int handle, int vehicleHandle, VehicleKind kind, int x, int y, int z)
        implements MovementEvent {
    public static WentAshore of(Player player, Vehicle vehicle, Location ashore) {
        return WentAshore.builder()
                .handle(player.getObjectId())
                .vehicleHandle(vehicle.getObjectId())
                .kind(vehicle.kind())
                .x(ashore.getX())
                .y(ashore.getY())
                .z(ashore.getZ())
                .build();
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.movement.view.MovementEvent;
import app.l2nx.highfive.vehicle.VehicleKind;
import lombok.Builder;

/** Both places are on the deck, from the middle of the vehicle; who walks there from the pier is not on board yet. */
@Builder(toBuilder = true)
public record PassengerWalked(
        int handle,
        int vehicleHandle,
        VehicleKind kind,
        int x,
        int y,
        int z,
        int originX,
        int originY,
        int originZ,
        int heading)
        implements MovementEvent {}

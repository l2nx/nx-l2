/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.vehicle.VehicleKind;
import lombok.Builder;

/** A passenger, or a player its client takes for one, is on foot again beside the vehicle. */
@Builder(toBuilder = true)
public record WentAshore(int handle, int vehicleHandle, VehicleKind kind, int x, int y, int z)
        implements VehicleEvent {}

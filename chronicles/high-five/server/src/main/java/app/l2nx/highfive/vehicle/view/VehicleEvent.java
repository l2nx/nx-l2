/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.replication.view.CrowdViewEvent;

/** Says where a vehicle, or a passenger on its deck, is or goes. */
public interface VehicleEvent extends CrowdViewEvent {
    @Override
    default Kind crowdKind() {
        return Kind.MOVEMENT;
    }
}

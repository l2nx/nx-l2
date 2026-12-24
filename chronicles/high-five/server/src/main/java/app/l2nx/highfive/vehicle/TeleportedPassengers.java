/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.world.movement.TeleportStarted;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Whoever is teleported away is on board no more, or the vehicle would fetch them back. */
@Component
class TeleportedPassengers {
    @EventListener
    void on(TeleportStarted teleport) {
        if (!(teleport.creature() instanceof Player player)) {
            return;
        }
        final Vehicle vehicle = Vehicle.of(player);
        // One that teleports takes its passengers along.
        if ((vehicle != null) && !vehicle.isTeleporting()) {
            Passengers.takeOff(player);
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.movement.view.Flown;
import app.l2nx.highfive.replication.Replication;

/** Movements without a way: thrown, rushing, jumping. */
public final class Flights {
    private static final ComponentKey<InFlight> IN_FLIGHT = ComponentKey.of(InFlight.class);

    private Flights() {}

    private record InFlight() {}

    /** Before the creature is moved. The next position its client reports is that of the flight, not of a cheat. */
    public static void show(Creature creature, ILocational destination, FlyType way) {
        if (creature instanceof Player player) {
            IN_FLIGHT.attach(player, new InFlight());
        }
        Replication.emit(creature, Flown.of(creature, destination, way));
    }

    /** Whether the client is still on its way to where a skill has put the player. */
    public static boolean isInFlight(Player player) {
        return IN_FLIGHT.get(player) != null;
    }

    public static void land(Player player) {
        IN_FLIGHT.detach(player);
    }
}

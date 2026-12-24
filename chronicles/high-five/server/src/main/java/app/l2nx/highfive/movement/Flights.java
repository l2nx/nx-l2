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
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;

/** Movements without a way: thrown, rushing, jumping. */
public final class Flights {
    private static final ComponentKey<InFlight> IN_FLIGHT = ComponentKey.of(InFlight.class);
    private static final int UNTIL_LANDED_MILLIS = 100;

    private Flights() {}

    /** @param landing {@code null} until the client reports its first place */
    private record InFlight(@Nullable ScheduledFuture<?> landing) {}

    /** Before the creature is moved. The next position its client reports is that of the flight, not of a cheat. */
    public static void show(Creature creature, ILocational destination, FlyType way) {
        if (creature instanceof Player player) {
            final InFlight before = IN_FLIGHT.get(player);
            if ((before != null) && (before.landing() != null)) {
                before.landing().cancel(false);
            }
            IN_FLIGHT.attach(player, new InFlight(null));
        }
        Replication.emit(creature, Flown.of(creature, destination, way));
    }

    /** Whether the client is still on its way to where a skill has put the player. */
    public static boolean isInFlight(Player player) {
        return IN_FLIGHT.get(player) != null;
    }

    /** The client has reported a place in the flight: it lands soon. */
    public static void landSoon(Player player) {
        if (IN_FLIGHT.require(player).landing() == null) {
            IN_FLIGHT.attach(
                    player,
                    new InFlight(WorldPartition.loop()
                            .schedule(() -> IN_FLIGHT.detach(player), UNTIL_LANDED_MILLIS, TimeUnit.MILLISECONDS)));
        }
    }
}

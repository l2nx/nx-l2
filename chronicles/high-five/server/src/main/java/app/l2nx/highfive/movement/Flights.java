/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.movement.view.Flown;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;

/** Movements without a way: thrown, rushing, jumping. */
public final class Flights {
    private static final ComponentKey<InFlight> IN_FLIGHT = ComponentKey.of(InFlight.class);
    private static final int UNTIL_LANDED_MILLIS = 100;
    private static final int FARTHEST_THROW = 1_400;
    private static final int SHORTEST_THROW = 5;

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

    /**
     * Away from {@code by}, as far as the ground lets it; one who stands in the same place stays.
     *
     * @param reach how far beyond its own place it lands, before the height difference and the distance limits
     */
    public static void throwUp(Creature by, Creature thrown, int reach) {
        final double dx = by.getX() - thrown.getX();
        final double dy = by.getY() - thrown.getY();
        final double distance = Math.sqrt((dx * dx) + (dy * dy));
        if (distance < 1) {
            return;
        }

        // The height difference is added after the cap, so a throw can be longer than FARTHEST_THROW.
        final int way = Math.max(
                SHORTEST_THROW, Math.min((int) distance + reach, FARTHEST_THROW) + Math.abs(by.getZ() - thrown.getZ()));
        final Location landing = Geo.reachable(
                thrown,
                by.getX() - (int) (way * (dx / distance)),
                by.getY() - (int) (way * (dy / distance)),
                thrown.getZ());
        show(thrown, landing, FlyType.THROW_UP);
        thrown.setXYZ(landing);
        Replication.emit(thrown, PositionCorrected.of(thrown));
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

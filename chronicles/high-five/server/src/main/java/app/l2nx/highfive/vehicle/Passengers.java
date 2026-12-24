/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.view.PassengerBoarded;
import app.l2nx.highfive.vehicle.view.WentAshore;
import java.util.function.Consumer;

/** Who sails along, what it pays, and how it gets off. */
public final class Passengers {
    private Passengers() {}

    /** Takes the player on an airship, wherever it stands. */
    public static void board(Vehicle airship, Player player) {
        WorldPartition.assertOwner();
        if (Vehicle.isAboard(player) || airship.waitsForPassengers()) {
            return;
        }

        airship.setOnDeck(player, new Location(0, 0, 0));
        Replication.emit(player, PassengerBoarded.of(player, airship));
        player.setXYZ(airship.getX(), airship.getY(), airship.getZ());
        player.revalidateZone(true);
        player.stopMove(null);
    }

    /**
     * Before the boat leaves: it does not until everybody without a ticket is on the pier. Who rode the last time and is
     * still on board pays again.
     *
     * @param itemId the ticket, 0 for a free ride
     */
    public static void takeFares(Vehicle boat, int itemId, int count, Location pier) {
        WorldPartition.assertOwner();
        boat.setWaitsForPassengers(true);
        for (Player player : boat.getPassengers()) {
            if (!boat.isWith(player)) {
                // It boarded and walked off without telling, and would be taken along by whoever sees it next.
                takeOff(player);
            } else if ((itemId > 0) && !ItemTransfers.take(ItemProcessType.FEE, player, itemId, count, boat)) {
                player.tell(MessageKey.YOU_DO_NOT_POSSESS_THE_CORRECT_TICKET_TO_BOARD_THE_BOAT);
                inTurn(boat, player, stowaway -> stowaway.teleToLocation(pier, true));
            }
        }
        afterAll(boat, () -> {});
    }

    /**
     * Whoever walks away from a waiting vehicle is on board no more, or it would be fetched back from wherever it is.
     *
     * @return whether the player has left
     */
    public static boolean leaveBehind(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = Vehicle.of(player);
        if (vehicle.isMoving() || vehicle.isNear(player.getX(), player.getY(), player.getZ())) {
            return false;
        }

        takeOff(player);
        return true;
    }

    /** @param then when the last one has gone */
    public static void putAllAshore(Vehicle vehicle, Runnable then) {
        WorldPartition.assertOwner();
        eachInTurn(vehicle, Passengers::putAshore);
        afterAll(vehicle, then);
    }

    public static void putAshore(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = Vehicle.of(player);
        final Location ashore = vehicle.getOustLoc();
        takeOff(player);
        if (!player.isOnline()) {
            player.setXYZInvisible(ashore.getX(), ashore.getY(), ashore.getZ()); // no client to teleport
            return;
        }
        if (vehicle.isAirShip()) {
            Replication.emit(player, WentAshore.of(player, vehicle, ashore));
        }
        player.teleToLocation(ashore.getX(), ashore.getY(), ashore.getZ());
    }

    /**
     * A whole clan does not fit into one pass: those who do have their turn at once, the others one after another. Until
     * then they are on board like everybody else, and whoever dies or leaves the game has its turn before that. The ship
     * lies still until {@link #afterAll}.
     */
    static void eachInTurn(Vehicle vehicle, Consumer<Player> piece) {
        vehicle.setWaitsForPassengers(true);
        vehicle.getPassengers().forEach(player -> inTurn(vehicle, player, piece));
    }

    private static void inTurn(Vehicle vehicle, Player player, Consumer<Player> piece) {
        MassWork.run(Kind.CROWD, player, () -> {
            if (vehicle.carries(player)) {
                piece.accept(player);
            }
        });
    }

    static void afterAll(Vehicle vehicle, Runnable then) {
        MassWork.run(Kind.CROWD, () -> {
            vehicle.setWaitsForPassengers(false);
            then.run();
        });
    }

    /** Takes the player off without a word to anybody. */
    public static void takeOff(Player player) {
        WorldPartition.assertOwner();
        Helms.leave(player);
        Vehicle.of(player).takeOff(player);
    }
}

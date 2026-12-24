/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.view.PassengerBoarded;
import app.l2nx.highfive.vehicle.view.WentAshore;

/** Who sails along, what it pays, and how it gets off. */
public final class Passengers {
    private static final int FARE_RADIUS = 1_000;

    private Passengers() {}

    /** Takes the player on an airship, wherever it stands. */
    public static void board(Vehicle airship, Player player) {
        WorldPartition.assertOwner();
        if (airship.carries(player) || ((player.getVehicle() != null) && (player.getVehicle() != airship))) {
            return;
        }

        airship.addPassenger(player);
        player.setVehicle(airship);
        player.setInVehiclePosition(new Location(0, 0, 0));
        Replication.emit(player, PassengerBoarded.of(player, airship));
        player.setXYZ(airship.getX(), airship.getY(), airship.getZ());
        player.revalidateZone(true);
        player.stopMove(null);
    }

    /**
     * Before the boat leaves. Whoever has no ticket is put on the pier.
     *
     * @param itemId the ticket, 0 for a free ride
     */
    public static void takeFares(Vehicle boat, int itemId, int count, Location pier) {
        WorldPartition.assertOwner();
        // The passengers of the last ride: who is still on board pays again.
        boat.getPassengers().forEach(boat::removePassenger);
        World.forEachVisibleObjectInRange(boat, Player.class, FARE_RADIUS, player -> {
            if (player.getVehicle() == boat) {
                if ((itemId > 0) && !ItemTransfers.take(ItemProcessType.FEE, player, itemId, count, boat)) {
                    player.tell(MessageKey.YOU_DO_NOT_POSSESS_THE_CORRECT_TICKET_TO_BOARD_THE_BOAT);
                    player.teleToLocation(pier, true);
                    return;
                }

                boat.addPassenger(player);
            }
        });
        // Who boarded and walked off without telling would be taken along by whoever sees it next.
        for (Player player : World.getPlayers()) {
            if ((player.getVehicle() == boat) && !boat.carries(player)) {
                forget(player);
            }
        }
    }

    /**
     * Whoever walks away from a waiting vehicle is on board no more, or it would be fetched back from wherever it is.
     *
     * @return whether the player has left
     */
    public static boolean leaveBehind(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = player.getVehicle();
        if (vehicle.isMoving() || vehicle.isNear(player.getX(), player.getY(), player.getZ())) {
            return false;
        }

        forget(player);
        return true;
    }

    public static void putAllAshore(Vehicle vehicle) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> aboard = ScratchBuffers.snapshot(vehicle.getPassengers())) {
            aboard.forEach(Passengers::putAshore);
        }
    }

    public static void putAshore(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = player.getVehicle();
        forget(player);

        final Location ashore = vehicle.getOustLoc();
        if (!player.isOnline()) {
            player.setXYZInvisible(ashore.getX(), ashore.getY(), ashore.getZ()); // no client to teleport
            return;
        }
        if (vehicle.isAirShip()) {
            Replication.emit(player, WentAshore.of(player, vehicle, ashore));
        }
        player.teleToLocation(ashore.getX(), ashore.getY(), ashore.getZ());
    }

    /** Takes the player off without a word to anybody. */
    static void forget(Player player) {
        player.setVehicle(null);
        player.setInVehiclePosition(null);
    }
}

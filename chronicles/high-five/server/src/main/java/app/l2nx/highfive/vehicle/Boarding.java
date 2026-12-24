/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.movement.WaysOnBoard;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.view.WentAshore;
import java.util.concurrent.TimeUnit;

/** How one gets on a boat: on foot, and on board is whose client says so. */
public final class Boarding {
    /** What a client may be late with its word that it is on board. */
    private static final int LATE_MILLIS = 2_000;

    private Boarding() {}

    /** Whether the player may be on deck: it rides, or it is next to the boat while the boat waits. */
    public static boolean admits(Vehicle boat, Player player) {
        WorldPartition.assertOwner();
        if (player.isTeleporting() || !boat.isWith(player)) {
            return false;
        }
        if (boat.isMoving()) {
            return boat.carries(player);
        }
        return !boat.waitsForPassengers()
                && !player.isJailed()
                && !player.isAlikeDead()
                && !player.isCastingNow()
                && !player.isInOlympiadMode()
                && !player.isInsideZone(ZoneId.SIEGE);
    }

    /**
     * The player walks from the pier to the deck, and its client will say when it is there. One that the side of the boat
     * stops says nothing any more, not even where it is, until it is told that it is ashore.
     *
     * @param units the way
     */
    public static void expect(Vehicle boat, Player player, double units) {
        WorldPartition.assertOwner();
        // Another way it was on would gain it that way and this one in the same time.
        Vehicle.endWalkOnDeck(player);
        final long walk = (long) ((units * 1_000) / player.getStat().getMoveSpeed());
        final long wait = walk + LATE_MILLIS;
        WaysOnBoard.begin(player, boat, units, wait);
        WorldPartition.loop().schedule(() -> leaveAshore(boat, player), wait, TimeUnit.MILLISECONDS);
    }

    private static void leaveAshore(Vehicle boat, Player player) {
        if (WaysOnBoard.endInVain(player, LATE_MILLIS) && player.isOnline()) {
            Replication.emit(
                    player, WentAshore.of(player, boat, new Location(player.getX(), player.getY(), player.getZ())));
        }
    }

    public static void takeOnBoard(Vehicle boat, Player player, Location deck) {
        WorldPartition.assertOwner();
        WaysOnBoard.end(player);
        boat.setOnDeck(player, deck);
    }
}

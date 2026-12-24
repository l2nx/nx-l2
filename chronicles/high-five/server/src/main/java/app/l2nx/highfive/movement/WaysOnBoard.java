/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.partition.WorldPartition;

/** Who is on its way from the pier to the deck of a boat, and how far one of them can have come that has missed it. */
public final class WaysOnBoard {
    private WaysOnBoard() {}

    /** @param millis how long its client may take to say that it is there */
    public static void begin(Player player, Vehicle boat, double units, long millis) {
        WorldPartition.assertOwner();
        final long now = WorldPartition.loop().gameNow();
        WayOnBoard.KEY.attach(
                player,
                WayOnBoard.builder()
                        .boatHandle(boat.getObjectId())
                        .x(player.getX())
                        .y(player.getY())
                        .units(units)
                        .sinceGameMillis(now)
                        .untilGameMillis(now + millis)
                        .build());
    }

    public static void end(Player player) {
        WorldPartition.assertOwner();
        WayOnBoard.KEY.detach(player);
    }

    /**
     * Whether the time of a player is over and its client has not been told yet that it is ashore.
     *
     * @param millis how long the client may take after that to say where it is
     */
    public static boolean endInVain(Player player, long millis) {
        WorldPartition.assertOwner();
        final WayOnBoard way = WayOnBoard.KEY.get(player);
        final long now = WorldPartition.loop().gameNow();
        if ((way == null) || way.told() || (now < way.untilGameMillis())) {
            return false;
        }
        WayOnBoard.KEY.attach(
                player, way.toBuilder().untilGameMillis(now + millis).told(true).build());
        return true;
    }

    /**
     * The client of a player that has not got on board says for the first time where the side of the boat has stopped it,
     * often in the water below: by its next click, or once it has been told that it is ashore. The server has left the player
     * on the pier meanwhile. Either ends the boarding.
     *
     * @return how far from the pier that can be, never more than it can have walked since; 0 when the player was not on its
     *     way to a boat, has walked elsewhere since, or the place is not by the boat
     */
    public static double unitsToMissedDeck(Player player, int x, int y, int z) {
        WorldPartition.assertOwner();
        final WayOnBoard way = WayOnBoard.KEY.get(player);
        if (way == null) {
            return 0;
        }
        WayOnBoard.KEY.detach(player);
        final long now = WorldPartition.loop().gameNow();
        final boolean late = now > way.untilGameMillis();
        final boolean stayed = (player.getX() == way.x()) && (player.getY() == way.y());
        return !late && stayed && (World.findObject(way.boatHandle()) instanceof Vehicle boat) && boat.isNear(x, y, z)
                ? Math.min(
                        way.units(),
                        ((now - way.sinceGameMillis()) * player.getStat().getMoveSpeed()) / 1_000)
                : 0;
    }
}

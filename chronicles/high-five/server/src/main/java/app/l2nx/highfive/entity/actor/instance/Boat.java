/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.BoatAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleShown;
import app.l2nx.highfive.vehicle.view.VehicleStopped;
import app.l2nx.highfive.vehicle.view.WentAshore;
import java.util.concurrent.TimeUnit;

/**
 * @author Maktakien, DS
 */
@SingleWriter
public class Boat extends Vehicle {
    /** What a client may be late with its word that it is on board. */
    private static final int LATE_BOARDING_MILLIS = 2_000;

    public Boat(CreatureTemplate template) {
        super(template);
        setInstanceType(InstanceType.Boat);
        setAI(new BoatAI(this));
    }

    @Override
    public boolean isBoat() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return 0;
    }

    @Override
    public boolean moveToNextRoutePoint() {
        WorldPartition.assertOwner();
        final boolean result = super.moveToNextRoutePoint();
        if (result) {
            Replication.emit(this, VehicleSailed.of(this));
        }

        return result;
    }

    /** Whether the player may be on deck: it rides, or it is next to the boat while the boat waits. */
    public boolean admits(Player player) {
        WorldPartition.assertOwner();
        if (player.isTeleporting() || !isWith(player)) {
            return false;
        }
        if (isMoving()) {
            return getPassengers().contains(player);
        }
        return !player.isJailed()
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
    public void expect(Player player, double units) {
        WorldPartition.assertOwner();
        // Another way it was on would gain it that way and this one in the same time.
        endWalkOnDeck(player);
        final long walk = (long) ((units * 1_000) / player.getStat().getMoveSpeed());
        final long wait = walk + LATE_BOARDING_MILLIS;
        Boarding.KEY.attach(
                player,
                new Boarding(
                        getObjectId(),
                        player.getX(),
                        player.getY(),
                        units,
                        WorldPartition.loop().gameNow(),
                        WorldPartition.loop().gameNow() + wait,
                        false));
        WorldPartition.loop().schedule(() -> leaveAshore(player), wait, TimeUnit.MILLISECONDS);
    }

    private void leaveAshore(Player player) {
        final Boarding boarding = Boarding.KEY.get(player);
        final long now = WorldPartition.loop().gameNow();
        if ((boarding == null) || boarding.told() || (now < boarding.untilGameMillis())) {
            return;
        }
        Boarding.KEY.attach(
                player,
                new Boarding(
                        getObjectId(),
                        boarding.x(),
                        boarding.y(),
                        boarding.units(),
                        boarding.sinceGameMillis(),
                        now + LATE_BOARDING_MILLIS,
                        true));
        if (player.isOnline()) {
            Replication.emit(
                    player,
                    WentAshore.builder()
                            .handle(player.getObjectId())
                            .vehicleHandle(getObjectId())
                            .kind(VehicleKind.BOAT)
                            .x(player.getX())
                            .y(player.getY())
                            .z(player.getZ())
                            .build());
        }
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
        final Boarding boarding = Boarding.KEY.get(player);
        if (boarding == null) {
            return 0;
        }
        Boarding.KEY.detach(player);
        final long now = WorldPartition.loop().gameNow();
        final boolean late = now > boarding.untilGameMillis();
        final boolean stayed = (player.getX() == boarding.x()) && (player.getY() == boarding.y());
        final Boat boat = BoatManager.getInstance().getBoat(boarding.boatHandle());
        return !late && stayed && (boat != null) && boat.isNear(x, y, z)
                ? Math.min(
                        boarding.units(),
                        ((now - boarding.sinceGameMillis()) * player.getStat().getMoveSpeed()) / 1_000)
                : 0;
    }

    public void takeOnBoard(Player player, Location deck) {
        WorldPartition.assertOwner();
        Boarding.KEY.detach(player);
        player.setInVehiclePosition(deck);
        player.setVehicle(this);
    }

    @Override
    public void oustPlayer(Player player) {
        WorldPartition.assertOwner();
        super.oustPlayer(player);

        final Location loc = getOustLoc();
        if (player.isOnline()) {
            player.teleToLocation(loc.getX(), loc.getY(), loc.getZ());
        } else {
            player.setXYZInvisible(loc.getX(), loc.getY(), loc.getZ()); // offline player: no client to teleport
        }
    }

    @Override
    public void stopMove(Location loc) {
        WorldPartition.assertOwner();
        super.stopMove(loc);

        Replication.emit(this, VehicleStopped.of(this));
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        player.tell(VehicleShown.of(this));
    }
}

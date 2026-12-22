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
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleDeparture;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleStarted;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * @author Maktakien, DS
 */
@SingleWriter
public class Boat extends Vehicle {
    private static final int BOARDING_RANGE = 1_000;

    // No data says how large a boat is; far more than any deck.
    private static final int DECK_REACH = 1_000;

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
            broadcastPacket(new VehicleDeparture(this));
        }

        return result;
    }

    /** @return whether a place relative to the boat, as clients report it, can be one on its deck */
    public static boolean isOnDeck(int x, int y, int z) {
        return (Math.abs((long) x) <= DECK_REACH)
                && (Math.abs((long) y) <= DECK_REACH)
                && (Math.abs((long) z) <= DECK_REACH);
    }

    /** Whether the player may be on deck: it rides already, or it stands next to the boat while the boat waits. */
    public boolean admits(Player player) {
        WorldPartition.assertOwner();
        return getPassengers().contains(player)
                || (!isMoving()
                        && !player.isJailed()
                        && !player.isAlikeDead()
                        && !player.isCastingNow()
                        && !player.isInOlympiadMode()
                        && !player.isInsideZone(ZoneId.SIEGE)
                        && (player.getInstanceId() == getInstanceId())
                        && player.isInsideRadius3D(this, BOARDING_RANGE));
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

        broadcastPacket(new VehicleStarted(this, 0));
        broadcastPacket(new VehicleInfo(this));
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        player.sendPacket(new VehicleInfo(this));
    }
}

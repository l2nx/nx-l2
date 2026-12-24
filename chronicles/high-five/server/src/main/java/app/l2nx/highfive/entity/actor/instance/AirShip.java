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
import app.l2nx.highfive.ai.AirShipAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.view.PassengerBoarded;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleShown;
import app.l2nx.highfive.vehicle.view.VehicleStopped;
import app.l2nx.highfive.vehicle.view.WentAshore;

/**
 * Flying airships. Very similar to Maktakien boats (see Boat) but these do fly :P
 * @author DrHouse, DS
 */
@SingleWriter
public class AirShip extends Vehicle {
    public AirShip(CreatureTemplate template) {
        super(template);
        setInstanceType(InstanceType.AirShip);
        setAI(new AirShipAI(this));
    }

    @Override
    public boolean isAirShip() {
        WorldPartition.assertOwner();
        return true;
    }

    public boolean isOwner(Player player) {
        WorldPartition.assertOwner();
        return false;
    }

    public int getOwnerId() {
        WorldPartition.assertOwner();
        return 0;
    }

    public boolean isCaptain(Player player) {
        WorldPartition.assertOwner();
        return false;
    }

    public int getCaptainId() {
        WorldPartition.assertOwner();
        return 0;
    }

    public int getHelmObjectId() {
        WorldPartition.assertOwner();
        return 0;
    }

    public int getHelmItemId() {
        WorldPartition.assertOwner();
        return 0;
    }

    public boolean setCaptain(Player player) {
        WorldPartition.assertOwner();
        return false;
    }

    public int getFuel() {
        WorldPartition.assertOwner();
        return 0;
    }

    public void setFuel(int f) {
        WorldPartition.assertOwner();
    }

    public int getMaxFuel() {
        WorldPartition.assertOwner();
        return 0;
    }

    public void setMaxFuel(int mf) {
        WorldPartition.assertOwner();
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

    @Override
    public boolean addPassenger(Player player) {
        WorldPartition.assertOwner();
        if (!super.addPassenger(player)) {
            return false;
        }

        player.setVehicle(this);
        player.setInVehiclePosition(new Location(0, 0, 0));
        Replication.emit(player, PassengerBoarded.of(player, this));
        player.setXYZ(getX(), getY(), getZ());
        player.revalidateZone(true);
        player.stopMove(null);
        return true;
    }

    @Override
    public void oustPlayer(Player player) {
        WorldPartition.assertOwner();
        super.oustPlayer(player);

        final Location loc = getOustLoc();
        if (player.isOnline()) {
            Replication.emit(
                    player,
                    WentAshore.builder()
                            .handle(player.getObjectId())
                            .vehicleHandle(getObjectId())
                            .kind(VehicleKind.AIRSHIP)
                            .x(loc.getX())
                            .y(loc.getY())
                            .z(loc.getZ())
                            .build());
            player.teleToLocation(loc.getX(), loc.getY(), loc.getZ());
        } else {
            player.setXYZInvisible(loc.getX(), loc.getY(), loc.getZ());
        }
    }

    @Override
    public boolean deleteMe() {
        WorldPartition.assertOwner();
        if (!super.deleteMe()) {
            return false;
        }

        AirShipManager.getInstance().removeAirShip(this);
        return true;
    }

    @Override
    public void stopMove(Location loc) {
        WorldPartition.assertOwner();
        super.stopMove(loc);

        Replication.emit(this, VehicleStopped.of(this));
    }

    @Override
    public void updateAbnormalEffect() {
        WorldPartition.assertOwner();
        Replication.emit(this, VehicleShown.of(this));
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        if (isVisibleFor(player)) {
            player.tell(VehicleShown.of(this));
        }
    }
}

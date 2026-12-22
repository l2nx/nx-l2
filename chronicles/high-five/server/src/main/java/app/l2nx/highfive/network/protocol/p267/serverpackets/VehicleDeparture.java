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
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author Maktakien
 */
public class VehicleDeparture extends ServerPacket implements CrowdEvent {
    private final int objId;
    private final int x;
    private final int y;
    private final int z;
    private final int moveSpeed;
    private final int rotationSpeed;

    public VehicleDeparture(Boat boat) {
        objId = boat.getObjectId();
        x = boat.getXdestination();
        y = boat.getYdestination();
        z = boat.getZdestination();
        moveSpeed = (int) boat.getMoveSpeed();
        rotationSpeed = (int) boat.getStat().getRotationSpeed();
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.VEHICLE_DEPARTURE.writeId(this, buffer);
        buffer.writeInt(objId);
        buffer.writeInt(moveSpeed);
        buffer.writeInt(rotationSpeed);
        buffer.writeInt(x);
        buffer.writeInt(y);
        buffer.writeInt(z);
    }

    @Override
    public Kind crowdKind() {
        return Kind.MOVEMENT;
    }
}

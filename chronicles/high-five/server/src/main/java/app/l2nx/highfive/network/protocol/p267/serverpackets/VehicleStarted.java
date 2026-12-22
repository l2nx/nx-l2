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

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author Kerberos
 */
public class VehicleStarted extends ServerPacket implements CrowdEvent {
    private final int objectId;
    private final int state;

    /**
     * @param boat
     * @param state
     */
    public VehicleStarted(Creature boat, int state) {
        objectId = boat.getObjectId();
        this.state = state;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.VEHICLE_START.writeId(this, buffer);
        buffer.writeInt(objectId);
        buffer.writeInt(state);
    }

    @Override
    public Kind crowdKind() {
        return Kind.MOVEMENT;
    }
}

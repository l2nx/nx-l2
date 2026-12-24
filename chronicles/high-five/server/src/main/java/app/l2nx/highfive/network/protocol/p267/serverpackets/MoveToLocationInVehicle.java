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

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.vehicle.view.PassengerWalked;
import app.l2nx.network.codec.PacketWriter;

public class MoveToLocationInVehicle extends ServerPacket {
    private final PassengerWalked event;

    public MoveToLocationInVehicle(PassengerWalked event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.MOVE_TO_LOCATION_IN_VEHICLE.writeId(this, buffer);
        buffer.writeInt(event.handle());
        buffer.writeInt(event.vehicleHandle());
        buffer.writeInt(event.x());
        buffer.writeInt(event.y());
        buffer.writeInt(event.z());
        buffer.writeInt(event.originX());
        buffer.writeInt(event.originY());
        buffer.writeInt(event.originZ());
    }
}

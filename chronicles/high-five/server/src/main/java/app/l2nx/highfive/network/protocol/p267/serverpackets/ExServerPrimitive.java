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

import app.l2nx.highfive.admin.view.DrawingShown;
import app.l2nx.highfive.admin.view.DrawingShown.Line;
import app.l2nx.highfive.admin.view.DrawingShown.Point;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * A packet used to draw points and lines on client.<br/>
 * <b>Note:</b> Names in points and lines are bugged they will appear even when not looking at them.
 * @author NosBit
 */
public class ExServerPrimitive extends ServerPacket {
    private final DrawingShown event;

    public ExServerPrimitive(DrawingShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SERVER_PRIMITIVE.writeId(this, buffer);
        buffer.writeString(event.name());
        buffer.writeInt(event.x());
        buffer.writeInt(event.y());
        buffer.writeInt(event.z());
        buffer.writeInt(65535); // Has to do something with display range and angle.
        buffer.writeInt(65535); // Has to do something with display range and angle.
        buffer.writeInt(event.points().size() + event.lines().size());
        for (Point point : event.points()) {
            buffer.writeByte(1); // It is the type in this case Point.
            buffer.writeString(point.text());
            writeColor(point.color(), buffer);
            buffer.writeInt(point.text() != null); // The text has the color too.
            buffer.writeInt(point.x());
            buffer.writeInt(point.y());
            buffer.writeInt(point.z());
        }
        for (Line line : event.lines()) {
            buffer.writeByte(2); // It is the type in this case Line.
            buffer.writeString(null);
            writeColor(line.color(), buffer);
            buffer.writeInt(false);
            buffer.writeInt(line.fromX());
            buffer.writeInt(line.fromY());
            buffer.writeInt(line.fromZ());
            buffer.writeInt(line.toX());
            buffer.writeInt(line.toY());
            buffer.writeInt(line.toZ());
        }
    }

    private static void writeColor(int color, PacketWriter buffer) {
        buffer.writeInt((color >> 16) & 0xFF);
        buffer.writeInt((color >> 8) & 0xFF);
        buffer.writeInt(color & 0xFF);
    }
}

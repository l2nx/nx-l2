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
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.network.codec.PacketWriter;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * This class is made to create packets with any format
 * @author Maktakien
 */
public class AdminForgePacket extends ServerPacket implements CrowdEvent {
    private final List<Part> parts = new ArrayList<>();

    private static class Part {
        public byte b;
        public String str;

        public Part(byte bb, String string) {
            b = bb;
            str = string;
        }
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        for (Part p : parts) {
            generate(p.b, p.str, buffer);
        }
    }

    /**
     * @param type
     * @param value
     * @param buffer
     * @return
     */
    public boolean generate(byte type, String value, PacketWriter buffer) {
        if ((type == 'C') || (type == 'c')) {
            buffer.writeByte(Integer.decode(value));
            return true;
        } else if ((type == 'D') || (type == 'd')) {
            buffer.writeInt(Integer.decode(value));
            return true;
        } else if ((type == 'H') || (type == 'h')) {
            buffer.writeShort(Integer.decode(value));
            return true;
        } else if ((type == 'F') || (type == 'f')) {
            buffer.writeDouble(Double.parseDouble(value));
            return true;
        } else if ((type == 'S') || (type == 's')) {
            buffer.writeString(value);
            return true;
        } else if ((type == 'B') || (type == 'b') || (type == 'X') || (type == 'x')) {
            buffer.writeBytes(new BigInteger(value).toByteArray());
            return true;
        } else if ((type == 'Q') || (type == 'q')) {
            buffer.writeLong(Long.decode(value));
            return true;
        }

        return false;
    }

    public void addPart(byte b, String string) {
        parts.add(new Part(b, string));
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}

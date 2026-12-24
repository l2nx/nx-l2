/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.character.view.StartingClassesShown;
import app.l2nx.highfive.character.view.StartingClassesShown.StartingClass;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

public class NewCharacterSuccess extends ServerPacket {
    private final StartingClassesShown event;

    public NewCharacterSuccess(StartingClassesShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.NEW_CHARACTER_SUCCESS.writeId(this, buffer);
        buffer.writeInt(event.classes().size());
        for (StartingClass start : event.classes()) {
            buffer.writeInt(start.race().ordinal());
            buffer.writeInt(start.classId());
            writeStat(start.strength(), buffer);
            writeStat(start.dexterity(), buffer);
            writeStat(start.constitution(), buffer);
            writeStat(start.intelligence(), buffer);
            writeStat(start.wit(), buffer);
            writeStat(start.mentality(), buffer);
        }
    }

    private static void writeStat(int value, PacketWriter buffer) {
        buffer.writeInt(0x46);
        buffer.writeInt(value);
        buffer.writeInt(0x0A);
    }
}

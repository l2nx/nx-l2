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

import app.l2nx.highfive.minigame.view.ColiseumRecordShown;
import app.l2nx.highfive.minigame.view.ColiseumRecordShown.Fighter;
import app.l2nx.highfive.minigame.view.ColiseumRecordShown.Side;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

public class ExPVPMatchRecord extends ServerPacket {
    private final ColiseumRecordShown event;

    public ExPVPMatchRecord(ColiseumRecordShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_PVP_MATCH_RECORD.writeId(this, buffer);
        buffer.writeInt(event.phase().ordinal()); // 0 - start, 1 - update, 2 - finish
        buffer.writeInt(event.winner());
        buffer.writeInt(event.winner() == 0 ? 0 : 3 - event.winner()); // The one that lost
        buffer.writeInt(event.blue().kills());
        buffer.writeInt(event.red().kills());
        write(event.blue(), buffer);
        write(event.red(), buffer);
    }

    private static void write(Side side, PacketWriter buffer) {
        buffer.writeInt(side.fighters().size());
        for (Fighter fighter : side.fighters()) {
            buffer.writeString(fighter.name());
            buffer.writeInt(fighter.kills());
            buffer.writeInt(fighter.deaths());
        }
    }
}

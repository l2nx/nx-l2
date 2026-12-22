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

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class SpawnItem extends ServerPacket {
    private final GroundItemShown item;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.SPAWN_ITEM.writeId(this, buffer);
        writeItem(item, buffer);
        buffer.writeInt(0); // c2
        buffer.writeInt(0); // freya unk
    }

    static void writeItem(GroundItemShown item, PacketWriter buffer) {
        buffer.writeInt(item.handle());
        buffer.writeInt(item.displayId());
        buffer.writeInt(item.place().x());
        buffer.writeInt(item.place().y());
        buffer.writeInt(item.place().z());
        buffer.writeInt(item.count() != null);
        buffer.writeLong(item.count() == null ? 1 : item.count());
    }
}

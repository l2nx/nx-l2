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

import app.l2nx.highfive.minigame.view.MonsterRaceShown;
import app.l2nx.highfive.minigame.view.MonsterRaceShown.Runner;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

public class MonRaceInfo extends ServerPacket {
    /** Of the way, each with a speed of its own. */
    private static final int PARTS = 20;

    private final MonsterRaceShown event;

    public MonRaceInfo(MonsterRaceShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.MON_RACE_INFO.writeId(this, buffer);
        switch (event.phase()) {
            case PREPARED -> writeCodes(-1, 0, buffer);
            case STARTED -> writeCodes(0, 15_322, buffer);
            case OVER -> writeCodes(13_765, -1, buffer);
        }
        buffer.writeInt(event.runners().size());
        for (Runner runner : event.runners()) {
            buffer.writeInt(runner.handle());
            buffer.writeInt(runner.npcTemplateId() + 1000000);
            buffer.writeInt(MonsterRaceShown.START_X);
            buffer.writeInt(runner.lane());
            buffer.writeInt(MonsterRaceShown.Z);
            buffer.writeInt(MonsterRaceShown.END_X);
            buffer.writeInt(runner.lane());
            buffer.writeInt(MonsterRaceShown.Z);
            buffer.writeDouble(runner.height());
            buffer.writeDouble(runner.radius());
            buffer.writeInt(120); // ?? unknown
            for (int part = 0; part < PARTS; part++) {
                buffer.writeByte(runner.speeds().isEmpty() ? 0 : runner.speeds().get(part));
            }

            buffer.writeInt(0);
            buffer.writeInt(0); // CT2.3 special effect
        }
    }

    private static void writeCodes(int first, int second, PacketWriter buffer) {
        buffer.writeInt(first);
        buffer.writeInt(second);
    }
}

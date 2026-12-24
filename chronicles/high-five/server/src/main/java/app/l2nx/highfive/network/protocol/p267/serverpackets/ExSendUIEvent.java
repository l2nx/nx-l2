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

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

public class ExSendUIEvent extends ServerPacket {
    private static final int NO_STRING = -1;

    private final TimerShown event;

    public ExSendUIEvent(TimerShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SEND_UI_EVENT.writeId(this, buffer);
        buffer.writeInt(event.handle());
        // There are 2 = pause and 3 = resume too: only a count down can be paused, and resuming hides the clock.
        buffer.writeInt(event.gone());
        buffer.writeInt(0);
        buffer.writeInt(0);
        buffer.writeString(event.countsUp() ? "1" : "0");
        buffer.writeString(String.valueOf(event.from() / 60));
        buffer.writeString(String.valueOf(event.from() % 60));
        buffer.writeString(String.valueOf(event.to() / 60));
        buffer.writeString(String.valueOf(event.to() % 60));
        switch (event.line()) {
            case null -> writeText(buffer, null);
            case NpcLine.Text(String text) -> writeText(buffer, text);
            case NpcLine.Localized(NpcStringId string, List<String> parameters) -> {
                buffer.writeInt(string.getId());
                parameters.forEach(buffer::writeString);
            }
        }
    }

    private static void writeText(PacketWriter buffer, String text) {
        buffer.writeInt(NO_STRING);
        buffer.writeString(text);
    }
}

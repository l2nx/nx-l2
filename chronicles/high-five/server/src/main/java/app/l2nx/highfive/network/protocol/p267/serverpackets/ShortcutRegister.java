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
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import app.l2nx.network.codec.PacketWriter;

public class ShortcutRegister extends ServerPacket {
    private final ShownShortcut shortcut;

    public ShortcutRegister(ShortcutShown event) {
        shortcut = event.shortcut();
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.SHORT_CUT_REGISTER.writeId(this, buffer);
        buffer.writeInt(shortcut.type().ordinal());
        buffer.writeInt(shortcut.position()); // C4 Client
        switch (shortcut.type()) {
            case ITEM: {
                buffer.writeInt(shortcut.id());
                buffer.writeInt(shortcut.ofSummon() ? ShownShortcut.OF_SUMMON : ShownShortcut.OF_PLAYER);
                buffer.writeInt(shortcut.reuseGroup() == null ? -1 : shortcut.reuseGroup());
                buffer.writeInt(0); // unknown
                buffer.writeInt(0); // unknown
                buffer.writeInt(0); // item augment id
                break;
            }
            case SKILL: {
                buffer.writeInt(shortcut.id());
                buffer.writeInt(shortcut.level());
                buffer.writeByte(0); // C5
                buffer.writeInt(shortcut.ofSummon() ? ShownShortcut.OF_SUMMON : ShownShortcut.OF_PLAYER);
                break;
            }
            case ACTION:
            case MACRO:
            case RECIPE:
            case BOOKMARK: {
                buffer.writeInt(shortcut.id());
                buffer.writeInt(shortcut.ofSummon() ? ShownShortcut.OF_SUMMON : ShownShortcut.OF_PLAYER);
            }
        }
    }
}

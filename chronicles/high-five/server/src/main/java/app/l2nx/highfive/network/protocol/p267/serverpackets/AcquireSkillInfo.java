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
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillToLearnShown.RequiredItem;
import app.l2nx.network.codec.PacketWriter;

public class AcquireSkillInfo extends ServerPacket {
    private static final int REQUIRED_ITEM = 99;
    private static final int ITEM_TAIL = 50;

    private final SkillToLearnShown event;

    public AcquireSkillInfo(SkillToLearnShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.ACQUIRE_SKILL_INFO.writeId(this, buffer);
        buffer.writeInt(event.skillId());
        buffer.writeInt(event.level());
        buffer.writeInt(event.points());
        buffer.writeInt(event.kind().number());
        buffer.writeInt(event.items().size());
        for (RequiredItem item : event.items()) {
            buffer.writeInt(REQUIRED_ITEM);
            buffer.writeInt(item.itemTemplateId());
            buffer.writeLong(item.count());
            buffer.writeInt(ITEM_TAIL);
        }
    }
}

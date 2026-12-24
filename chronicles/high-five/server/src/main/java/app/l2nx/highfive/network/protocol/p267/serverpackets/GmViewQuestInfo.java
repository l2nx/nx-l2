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
import app.l2nx.highfive.quest.view.QuestLogShown.Entry;
import app.l2nx.highfive.quest.view.QuestsInspected;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author Tempy
 */
public class GmViewQuestInfo extends ServerPacket {
    private final QuestsInspected event;

    public GmViewQuestInfo(QuestsInspected event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.GM_VIEW_QUEST_INFO.writeId(this, buffer);
        buffer.writeString(event.playerName());
        if (event.quests().isEmpty()) {
            buffer.writeByte(0);
            buffer.writeShort(0);
            buffer.writeShort(0);
            return;
        }
        buffer.writeShort(event.quests().size());
        for (Entry quest : event.quests()) {
            buffer.writeInt(quest.questId());
            buffer.writeInt(quest.step());
        }
    }
}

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
import app.l2nx.highfive.quest.view.QuestKillsShown;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

/**
 * @author UnAfraid
 */
@RequiredArgsConstructor
public class ExQuestNpcLogList extends ServerPacket {
    private static final int NPC_ID_OFFSET = 1_000_000;

    private final QuestKillsShown event;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_QUEST_NPC_LOG_LIST.writeId(this, buffer);
        buffer.writeInt(event.questId());
        buffer.writeByte(event.kills().size());
        for (QuestKillsShown.Kills kind : event.kills()) {
            buffer.writeInt(kind.npcId() + NPC_ID_OFFSET);
            buffer.writeByte(0);
            buffer.writeInt(kind.count());
        }
    }
}

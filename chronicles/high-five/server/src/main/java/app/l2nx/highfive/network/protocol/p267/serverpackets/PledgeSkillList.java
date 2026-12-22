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
import app.l2nx.highfive.skill.view.ClanSkillsShown;
import app.l2nx.highfive.skill.view.ClanSkillsShown.ClanSkill;
import app.l2nx.highfive.skill.view.ClanSkillsShown.SquadSkill;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author -Wooden-
 */
public class PledgeSkillList extends ServerPacket {
    private final ClanSkillsShown event;

    public PledgeSkillList(ClanSkillsShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.PLEDGE_SKILL_LIST.writeId(this, buffer);
        buffer.writeInt(event.skills().size());
        buffer.writeInt(event.squadSkills().size());
        for (ClanSkill skill : event.skills()) {
            buffer.writeInt(skill.id());
            buffer.writeInt(skill.level());
        }

        for (SquadSkill skill : event.squadSkills()) {
            buffer.writeInt(skill.subunit());
            buffer.writeInt(skill.id());
            buffer.writeInt(skill.level());
        }
    }
}

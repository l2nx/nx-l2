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
import app.l2nx.highfive.olympiad.view.HeroesShown;
import app.l2nx.highfive.olympiad.view.HeroesShown.HeroView;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author -Wooden-, KenM, godson
 */
public class ExHeroList extends ServerPacket {
    private final HeroesShown event;

    public ExHeroList(HeroesShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_HERO_LIST.writeId(this, buffer);
        buffer.writeInt(event.heroes().size());
        for (HeroView hero : event.heroes()) {
            buffer.writeString(hero.name());
            buffer.writeInt(hero.classId());
            buffer.writeString(hero.clan());
            buffer.writeInt(hero.clanCrest());
            buffer.writeString(hero.alliance());
            buffer.writeInt(hero.allianceCrest());
            buffer.writeInt(hero.times());
        }
    }
}

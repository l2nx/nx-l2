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

import app.l2nx.highfive.duel.view.OpponentShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author KenM
 */
public class ExDuelUpdateUserInfo extends ServerPacket {
    private final OpponentShown event;

    public ExDuelUpdateUserInfo(OpponentShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        final VitalsView vitals = event.vitals();
        ServerPackets.EX_DUEL_UPDATE_USER_INFO.writeId(this, buffer);
        buffer.writeString(event.name());
        buffer.writeInt(event.handle());
        buffer.writeInt(event.classId());
        buffer.writeInt(event.level());
        buffer.writeInt((int) vitals.hp());
        buffer.writeInt(vitals.maxHp());
        buffer.writeInt((int) vitals.mp());
        buffer.writeInt(vitals.maxMp());
        buffer.writeInt((int) vitals.cp());
        buffer.writeInt(vitals.maxCp());
    }
}

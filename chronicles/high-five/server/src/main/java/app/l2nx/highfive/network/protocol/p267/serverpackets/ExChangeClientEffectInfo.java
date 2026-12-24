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

import app.l2nx.highfive.message.view.FreyaHallShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author UnAfraid
 */
public class ExChangeClientEffectInfo extends ServerPacket {
    private static final int STATE_OF_A_ZONE = 0;
    private static final int WHOLE = 1;
    private static final int DESTROYED = 2;

    private final boolean destroyed;

    public ExChangeClientEffectInfo(FreyaHallShown event) {
        destroyed = event.destroyed();
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_CHANGE_CLIENT_EFFECT_INFO.writeId(this, buffer);
        buffer.writeInt(STATE_OF_A_ZONE);
        buffer.writeInt(0);
        buffer.writeInt(destroyed ? DESTROYED : WHOLE);
    }
}

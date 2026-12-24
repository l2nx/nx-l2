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
import app.l2nx.network.codec.PacketWriter;
import app.l2nx.protocol.game.p267.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p267.serverpackets.SystemMessageParam;
import lombok.RequiredArgsConstructor;

/**
 * @author kombat
 */
@RequiredArgsConstructor
public class ConfirmDlg extends ServerPacket {
    private final SSystemMsg text;
    /** In milliseconds, zero for a window that stays. */
    private final int time;

    private final int requesterId;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.CONFIRM_DLG.writeId(this, buffer);
        buffer.writeInt(text.messageId());
        buffer.writeInt(text.params().size());
        for (SystemMessageParam param : text.params()) {
            buffer.writeInt(param.type());
            param.writeValue(buffer.buffer());
        }

        buffer.writeInt(time);
        buffer.writeInt(requesterId);
    }
}

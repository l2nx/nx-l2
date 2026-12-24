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

import app.l2nx.highfive.manor.view.CropBuyersShown;
import app.l2nx.highfive.manor.view.CropBuyersShown.Row;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author l3x
 */
public class ExShowProcureCropDetail extends ServerPacket {
    private final CropBuyersShown event;

    public ExShowProcureCropDetail(CropBuyersShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SHOW_PROCURE_CROP_DETAIL.writeId(this, buffer);
        buffer.writeInt(event.cropId());
        buffer.writeInt(event.rows().size());
        for (Row row : event.rows()) {
            buffer.writeInt(row.castleId());
            buffer.writeLong(row.left());
            buffer.writeLong(row.price());
            buffer.writeByte(row.reward());
        }
    }
}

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

import app.l2nx.highfive.manor.view.CropPlanShown;
import app.l2nx.highfive.manor.view.CropPlanShown.Purchase;
import app.l2nx.highfive.manor.view.CropPlanShown.Row;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author l3x
 */
public class ExShowCropSetting extends ServerPacket {
    private final CropPlanShown event;

    public ExShowCropSetting(CropPlanShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SHOW_CROP_SETTING.writeId(this, buffer);
        buffer.writeInt(event.castleId());
        buffer.writeInt(event.rows().size());
        for (Row row : event.rows()) {
            buffer.writeInt(row.cropId());
            ExShowSeedInfo.writeTraits(buffer, row.traits());
            buffer.writeInt(row.limit());
            buffer.writeInt(0); // ???
            buffer.writeInt(row.minPrice());
            buffer.writeInt(row.maxPrice());
            writePurchase(buffer, row.current());
            writePurchase(buffer, row.next());
        }
    }

    private static void writePurchase(PacketWriter buffer, Purchase purchase) {
        buffer.writeLong(purchase == null ? 0 : purchase.count());
        buffer.writeLong(purchase == null ? 0 : purchase.price());
        buffer.writeByte(purchase == null ? 0 : purchase.reward());
    }
}

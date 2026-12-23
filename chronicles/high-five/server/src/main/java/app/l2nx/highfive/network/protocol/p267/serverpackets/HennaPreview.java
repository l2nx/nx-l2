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

import app.l2nx.highfive.henna.view.HennaPreviewShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown.BaseStats;
import app.l2nx.highfive.henna.view.HennaPrice;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/** Of a henna to draw, or of one to erase. */
public class HennaPreview extends ServerPacket {
    private final HennaPreviewShown preview;

    public HennaPreview(HennaPreviewShown preview) {
        this.preview = preview;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        (preview.erased() ? ServerPackets.HENNA_UNEQUIP_INFO : ServerPackets.HENNA_ITEM_INFO).writeId(this, buffer);
        final HennaPrice price = preview.price();
        buffer.writeInt(price.hennaId());
        buffer.writeInt(price.dyeTemplateId());
        buffer.writeLong(price.dyes());
        buffer.writeLong(price.fee());
        buffer.writeInt(price.allowed());
        buffer.writeLong(preview.adena());
        final BaseStats now = preview.now();
        final BaseStats then = preview.then();
        writeStat(buffer, now.intel(), then.intel());
        writeStat(buffer, now.str(), then.str());
        writeStat(buffer, now.con(), then.con());
        writeStat(buffer, now.men(), then.men());
        writeStat(buffer, now.dex(), then.dex());
        writeStat(buffer, now.wit(), then.wit());
    }

    private static void writeStat(PacketWriter buffer, int now, int then) {
        buffer.writeInt(now);
        buffer.writeByte(then);
    }
}

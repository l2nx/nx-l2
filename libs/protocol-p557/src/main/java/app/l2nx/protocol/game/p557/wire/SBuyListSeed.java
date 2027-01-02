/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** An item has the layout it has in every other list of this client. */
public record SBuyListSeed(long adena, int castleId, List<Product> products) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xE9);
        out.writeLongLE(adena);
        out.writeZero(4);
        out.writeIntLE(castleId);
        out.writeShortLE(products.size());
        for (Product product : products) {
            ItemList.write(out, product.item());
            out.writeLongLE(product.price());
        }
    }

    public record Product(Item item, long price) {}
}

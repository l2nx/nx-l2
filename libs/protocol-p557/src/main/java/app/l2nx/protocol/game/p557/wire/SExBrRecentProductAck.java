/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** What the player bought in the item mall before. The layout is that of High Five, no real client confirms it. */
public record SExBrRecentProductAck(List<Product> products) implements WirePacket {
    // No mark; the first and the last day, the days of the week and the hours of the sale; what is in stock, and at
    // most.
    private static final int ALWAYS_ON_SALE = 3 * Integer.BYTES + 5 * Byte.BYTES + 2 * Integer.BYTES;

    public SExBrRecentProductAck {
        products = List.copyOf(products);
    }

    public record Product(int id, int category, int price) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0E0);
        out.writeIntLE(products.size());
        for (Product product : products) {
            out.writeIntLE(product.id());
            out.writeShortLE(product.category());
            out.writeIntLE(product.price());
            out.writeZero(ALWAYS_ON_SALE);
        }
    }
}

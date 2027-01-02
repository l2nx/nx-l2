/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The home page of the item mall. No real client confirms it. */
public record SExBrProductListAck(long adena, List<Product> products) implements WirePacket {
    private static final int HOME = 0;

    public SExBrProductListAck {
        products = List.copyOf(products);
    }

    /**
     * Always on sale, for everybody, and never out of stock.
     *
     * @param mark one of the constants
     */
    @Builder(toBuilder = true)
    public record Product(int id, int category, int price, int mark, BrItem item) {
        public static final int NO_MARK = 0;
        public static final int EVENT = 1;
        public static final int BEST = 4;

        private static final int PAID_WITH_POINTS = 0;
        private static final int SALE_STARTS_IN_1980 = 315_558_000;
        private static final int SALE_ENDS_IN_2037 = 2_127_452_400;
        private static final int EVERY_DAY = 0x7F;
        private static final int UNLIMITED = -1;

        private void write(ByteBuf out) {
            out.writeIntLE(id);
            out.writeByte(category);
            out.writeByte(PAID_WITH_POINTS);
            out.writeIntLE(price);
            out.writeByte(mark);
            // A place among the recommended.
            out.writeZero(4);
            out.writeIntLE(SALE_STARTS_IN_1980);
            out.writeIntLE(SALE_ENDS_IN_2037);
            out.writeByte(EVERY_DAY);
            // From 00:00 to 23:59.
            out.writeZero(2);
            out.writeByte(23);
            out.writeByte(59);
            out.writeIntLE(UNLIMITED);
            out.writeIntLE(UNLIMITED);
            // A discount, the levels and the birthdays it is for, and how often an account may buy it.
            out.writeZero(3 + 2 * 4 + 2 * 4);
            out.writeByte(1);
            item.write(out);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0DA);
        out.writeLongLE(adena);
        // Coins of heroes.
        out.writeZero(8);
        out.writeByte(HOME);
        out.writeIntLE(products.size());
        products.forEach(product -> product.write(out));
    }
}

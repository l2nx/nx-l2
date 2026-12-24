/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/**
 * A product of the item mall that is always on sale and never runs out.
 *
 * @param mark 1 for an event, 2 for the best, 3 for both
 */
public record BrProduct(int id, int category, int price, int mark) {
    // The first and the last day, the days of the week and the hours of the sale; what is in stock, and at most.
    private static final int SALE_AND_STOCK = 2 * Integer.BYTES + 5 * Byte.BYTES + 2 * Integer.BYTES;

    void write(ByteBuf out) {
        out.writeIntLE(id);
        out.writeShortLE(category);
        out.writeIntLE(price);
        out.writeIntLE(mark);
        out.writeZero(SALE_AND_STOCK);
    }
}

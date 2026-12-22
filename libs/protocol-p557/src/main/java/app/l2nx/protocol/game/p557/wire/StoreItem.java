/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * An item in a window of a private store.
 *
 * @param price of one piece
 * @param referencePrice the client shows how far the price is from it
 */
@Builder(toBuilder = true)
public record StoreItem(Item item, long price, long referencePrice) {
    void write(ByteBuf out) {
        ItemList.write(out, item);
        out.writeLongLE(price);
        out.writeLongLE(referencePrice);
    }
}

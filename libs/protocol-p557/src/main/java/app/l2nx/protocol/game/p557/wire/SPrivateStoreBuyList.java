/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** What a customer can sell to a store: every row of the store, in its order. */
@Builder(toBuilder = true)
public record SPrivateStoreBuyList(int ownerId, long adena, List<Row> rows) implements WirePacket {
    public SPrivateStoreBuyList {
        rows = List.copyOf(rows);
    }

    /**
     * @param item of the customer, its count is what they can sell
     * @param wanted how many the store asks for
     */
    @Builder(toBuilder = true)
    public record Row(Item item, long price, long referencePrice, long wanted) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xBE);
        out.writeIntLE(ownerId);
        out.writeLongLE(adena);
        out.writeIntLE(0);
        out.writeIntLE(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            final Row row = rows.get(i);
            ItemList.write(out, row.item());
            out.writeIntLE(i + 1);
            out.writeLongLE(row.price());
            out.writeLongLE(row.referencePrice());
            out.writeLongLE(row.wanted());
        }
    }
}

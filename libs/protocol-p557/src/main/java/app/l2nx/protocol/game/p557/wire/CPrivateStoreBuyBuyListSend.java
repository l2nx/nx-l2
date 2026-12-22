/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** Sells to a store. */
@Builder(toBuilder = true)
public record CPrivateStoreBuyBuyListSend(int ownerId, List<Row> rows) implements WirePacket {
    public static final int OPCODE = 0x9F;

    private static final int FEWEST_BYTES = 46;

    public CPrivateStoreBuyBuyListSend {
        rows = List.copyOf(rows);
    }

    /** @param price of one piece */
    @Builder(toBuilder = true)
    public record Row(int objectId, int itemId, long count, long price) {}

    public static CPrivateStoreBuyBuyListSend decode(ByteBuf body) {
        return Bodies.parse(
                "CPrivateStoreBuyBuyListSend",
                body,
                in -> new CPrivateStoreBuyBuyListSend(
                        in.readIntLE(), StoreRows.read(in, FEWEST_BYTES, CPrivateStoreBuyBuyListSend::row)));
    }

    private static Row row(ByteBuf in) {
        final Row.RowBuilder row = Row.builder().objectId(in.readIntLE()).itemId(in.readIntLE());
        // Two and, after the price, four numbers of unknown meaning.
        in.skipBytes(2 * Short.BYTES);
        row.count(in.readLongLE()).price(in.readLongLE());
        in.skipBytes(4 * Integer.BYTES);
        StoreRows.skipSoulCrystals(in);
        return row.build();
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(ownerId);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.objectId());
            out.writeIntLE(row.itemId());
            out.writeZero(2 * Short.BYTES);
            out.writeLongLE(row.count());
            out.writeLongLE(row.price());
            out.writeZero(4 * Integer.BYTES);
            out.writeZero(2);
        }
    }
}

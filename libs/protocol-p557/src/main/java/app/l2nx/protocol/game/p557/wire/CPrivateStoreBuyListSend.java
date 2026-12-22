/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** Buys from a store. */
@Builder(toBuilder = true)
public record CPrivateStoreBuyListSend(int ownerId, List<Row> rows) implements WirePacket {
    public static final int OPCODE = 0x83;

    private static final int FEWEST_BYTES = 20;

    public CPrivateStoreBuyListSend {
        rows = List.copyOf(rows);
    }

    /** @param price of one piece */
    @Builder(toBuilder = true)
    public record Row(int objectId, long count, long price) {}

    public static CPrivateStoreBuyListSend decode(ByteBuf body) {
        return Bodies.parse(
                "CPrivateStoreBuyListSend",
                body,
                in -> new CPrivateStoreBuyListSend(
                        in.readIntLE(), StoreRows.read(in, FEWEST_BYTES, CPrivateStoreBuyListSend::row)));
    }

    private static Row row(ByteBuf in) {
        return new Row(in.readIntLE(), in.readLongLE(), in.readLongLE());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(ownerId);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.objectId());
            out.writeLongLE(row.count());
            out.writeLongLE(row.price());
        }
    }
}

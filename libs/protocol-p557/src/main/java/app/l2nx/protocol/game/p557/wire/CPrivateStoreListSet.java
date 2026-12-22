/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The owner has filled the list of what is on sale. */
@Builder(toBuilder = true)
public record CPrivateStoreListSet(boolean soldAsAWhole, List<Row> rows) implements WirePacket {
    public static final int OPCODE = 0x31;

    private static final int MAX_TEXT = 512;
    private static final int FEWEST_BYTES = 22;

    public CPrivateStoreListSet {
        rows = List.copyOf(rows);
    }

    /** @param price of one piece */
    @Builder(toBuilder = true)
    public record Row(int objectId, long count, long price) {}

    public static CPrivateStoreListSet decode(ByteBuf body) {
        return Bodies.parse(
                "CPrivateStoreListSet",
                body,
                in -> new CPrivateStoreListSet(
                        in.readIntLE() == 1, StoreRows.read(in, FEWEST_BYTES, CPrivateStoreListSet::row)));
    }

    private static Row row(ByteBuf in) {
        final Row row = new Row(in.readIntLE(), in.readLongLE(), in.readLongLE());
        // A text of unknown meaning.
        Wire.readString(in, MAX_TEXT);
        return row;
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(soldAsAWhole ? 1 : 0);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.objectId());
            out.writeLongLE(row.count());
            out.writeLongLE(row.price());
            Wire.writeString(out, null);
        }
    }
}

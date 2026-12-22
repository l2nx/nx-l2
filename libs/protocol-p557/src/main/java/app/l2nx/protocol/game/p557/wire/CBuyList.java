/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** A purchase from an NPC. */
@Builder(toBuilder = true)
public record CBuyList(int listId, List<Row> rows) implements WirePacket {
    public static final int OPCODE = 0x40;

    private static final int BYTES = 12;

    public CBuyList {
        rows = List.copyOf(rows);
    }

    @Builder(toBuilder = true)
    public record Row(int itemId, long count) {}

    public static CBuyList decode(ByteBuf body) {
        return Bodies.parse(
                "CBuyList",
                body,
                in -> new CBuyList(
                        in.readIntLE(), StoreRows.read(in, BYTES, row -> new Row(row.readIntLE(), row.readLongLE()))));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(listId);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.itemId());
            out.writeLongLE(row.count());
        }
    }
}

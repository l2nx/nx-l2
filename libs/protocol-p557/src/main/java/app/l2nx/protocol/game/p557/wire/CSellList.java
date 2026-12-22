/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** A sale to an NPC. */
@Builder(toBuilder = true)
public record CSellList(int listId, List<Row> rows) implements WirePacket {
    public static final int OPCODE = 0x37;

    private static final int BYTES = 16;

    public CSellList {
        rows = List.copyOf(rows);
    }

    @Builder(toBuilder = true)
    public record Row(int objectId, int itemId, long count) {}

    public static CSellList decode(ByteBuf body) {
        return Bodies.parse(
                "CSellList", body, in -> new CSellList(in.readIntLE(), StoreRows.read(in, BYTES, CSellList::row)));
    }

    private static Row row(ByteBuf in) {
        return Row.builder()
                .objectId(in.readIntLE())
                .itemId(in.readIntLE())
                .count(in.readLongLE())
                .build();
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(listId);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.objectId());
            out.writeIntLE(row.itemId());
            out.writeLongLE(row.count());
        }
    }
}

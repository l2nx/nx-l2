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

/** The owner has filled the list of what the store buys. */
public record CPrivateStoreBuyListSet(List<Row> rows) implements WirePacket {
    public static final int OPCODE = 0x9A;

    private static final int MAX_TEXT = 512;
    private static final int FEWEST_BYTES = 65;

    public CPrivateStoreBuyListSet {
        rows = List.copyOf(rows);
    }

    /** @param price of one piece */
    @Builder(toBuilder = true)
    public record Row(int itemId, int enchantLevel, long count, long price) {}

    public static CPrivateStoreBuyListSet decode(ByteBuf body) {
        return Bodies.parse(
                "CPrivateStoreBuyListSet",
                body,
                in -> new CPrivateStoreBuyListSet(StoreRows.read(in, FEWEST_BYTES, CPrivateStoreBuyListSet::row)));
    }

    private static Row row(ByteBuf in) {
        final Row.RowBuilder row = Row.builder().itemId(in.readIntLE()).enchantLevel(in.readUnsignedShortLE());
        in.skipBytes(Short.BYTES);
        row.count(in.readLongLE()).price(in.readLongLE());
        // The augmentation, the attributes and the look of the item.
        in.skipBytes((3 * Integer.BYTES) + (8 * Short.BYTES) + Integer.BYTES);
        StoreRows.skipSoulCrystals(in);
        // Five bytes and a text of unknown meaning.
        in.skipBytes(5);
        Wire.readString(in, MAX_TEXT);
        return row.build();
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.itemId());
            out.writeShortLE(row.enchantLevel());
            out.writeZero(Short.BYTES);
            out.writeLongLE(row.count());
            out.writeLongLE(row.price());
            out.writeZero((3 * Integer.BYTES) + (8 * Short.BYTES) + Integer.BYTES);
            out.writeZero(2 + 5);
            Wire.writeString(out, null);
        }
    }
}

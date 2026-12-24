/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** What a merchant lets the player try on. */
@Builder(toBuilder = true)
public record SBuyPreviewList(long adena, int listId, List<Row> rows) implements WirePacket {
    private static final int UNKNOWN = 0x13C0;

    public SBuyPreviewList {
        rows = List.copyOf(rows);
    }

    /**
     * @param type2 of the item, as in the lists of items
     * @param bodyPart mask of the slots it takes
     */
    @Builder(toBuilder = true)
    public record Row(int itemId, int type2, int bodyPart, long price) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xF5);
        out.writeIntLE(UNKNOWN);
        out.writeLongLE(adena);
        out.writeIntLE(listId);
        out.writeShortLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.itemId());
            out.writeShortLE(row.type2());
            out.writeShortLE(row.bodyPart());
            out.writeLongLE(row.price());
        }
    }
}

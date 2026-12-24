/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExPremiumItemList(List<Row> rows) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x087);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.number());
            out.writeIntLE(row.ownerId());
            out.writeIntLE(row.itemTemplateId());
            out.writeLongLE(row.count());
            out.writeIntLE(0);
            Wire.writeString(out, row.sender());
        }
    }

    @Builder(toBuilder = true)
    public record Row(int number, int ownerId, int itemTemplateId, long count, String sender) {}
}

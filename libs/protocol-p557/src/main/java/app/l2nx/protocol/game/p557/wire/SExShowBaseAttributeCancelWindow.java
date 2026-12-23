/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** The items an attribute can be taken off. No frame of it was recorded. */
public record SExShowBaseAttributeCancelWindow(List<Row> rows) implements WirePacket {
    public SExShowBaseAttributeCancelWindow {
        rows = List.copyOf(rows);
    }

    public record Row(int objectId, long price) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x75);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.objectId());
            out.writeLongLE(row.price());
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExShowProcureCropDetail(int cropId, List<Row> rows) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x079);
        out.writeIntLE(cropId);
        out.writeIntLE(rows.size());
        rows.forEach(row -> row.write(out));
    }

    @Builder(toBuilder = true)
    public record Row(int castleId, long left, long price, int reward) {
        private void write(ByteBuf out) {
            out.writeIntLE(castleId);
            out.writeLongLE(left);
            out.writeLongLE(price);
            out.writeByte(reward);
        }
    }
}

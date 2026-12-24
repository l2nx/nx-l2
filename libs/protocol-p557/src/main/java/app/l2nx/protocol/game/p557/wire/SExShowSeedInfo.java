/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** @param readOnly without the button that leads to the deal */
public record SExShowSeedInfo(boolean readOnly, int castleId, List<Row> rows) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x023);
        out.writeByte(readOnly ? 1 : 0);
        out.writeIntLE(castleId);
        out.writeIntLE(0);
        out.writeIntLE(rows.size());
        rows.forEach(row -> row.write(out));
    }

    @Builder(toBuilder = true)
    public record Row(int seedId, long left, long planned, long price, SeedTraits traits) {
        private void write(ByteBuf out) {
            out.writeIntLE(seedId);
            out.writeLongLE(left);
            out.writeLongLE(planned);
            out.writeLongLE(price);
            traits.write(out);
        }
    }
}

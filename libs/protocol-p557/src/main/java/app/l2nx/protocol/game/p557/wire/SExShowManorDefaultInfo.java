/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** @param readOnly without the button that leads to the deal */
public record SExShowManorDefaultInfo(boolean readOnly, List<Row> rows) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x025);
        out.writeByte(readOnly ? 1 : 0);
        out.writeIntLE(rows.size());
        rows.forEach(row -> row.write(out));
    }

    @Builder(toBuilder = true)
    public record Row(int cropId, int seedPrice, int cropPrice, SeedTraits traits) {
        private void write(ByteBuf out) {
            out.writeIntLE(cropId);
            out.writeIntLE(traits.level());
            out.writeIntLE(seedPrice);
            out.writeIntLE(cropPrice);
            traits.writeRewards(out);
        }
    }
}

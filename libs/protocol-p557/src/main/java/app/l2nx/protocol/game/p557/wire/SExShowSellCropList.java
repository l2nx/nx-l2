/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExShowSellCropList(int castleId, List<Row> rows) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x02C);
        out.writeIntLE(castleId);
        out.writeIntLE(rows.size());
        rows.forEach(row -> row.write(out));
    }

    /** @param castleId whose manor buys the crop, -1 for none */
    @Builder(toBuilder = true)
    public record Row(
            int objectId, int cropId, SeedTraits traits, int castleId, long left, long price, int reward, long held) {
        private void write(ByteBuf out) {
            out.writeIntLE(objectId);
            out.writeIntLE(cropId);
            traits.write(out);
            out.writeIntLE(castleId);
            out.writeLongLE(left);
            out.writeLongLE(price);
            out.writeByte(reward);
            out.writeLongLE(held);
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExShowCropSetting(int castleId, List<Row> rows) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x02B);
        out.writeIntLE(castleId);
        out.writeIntLE(rows.size());
        rows.forEach(row -> row.write(out));
    }

    @Builder(toBuilder = true)
    public record Row(
            int cropId,
            SeedTraits traits,
            int limit,
            int minPrice,
            int maxPrice,
            long currentCount,
            long currentPrice,
            int currentReward,
            long nextCount,
            long nextPrice,
            int nextReward) {
        private void write(ByteBuf out) {
            out.writeIntLE(cropId);
            traits.write(out);
            out.writeIntLE(limit);
            out.writeIntLE(0);
            out.writeIntLE(minPrice);
            out.writeIntLE(maxPrice);
            out.writeLongLE(currentCount);
            out.writeLongLE(currentPrice);
            out.writeByte(currentReward);
            out.writeLongLE(nextCount);
            out.writeLongLE(nextPrice);
            out.writeByte(nextReward);
        }
    }
}

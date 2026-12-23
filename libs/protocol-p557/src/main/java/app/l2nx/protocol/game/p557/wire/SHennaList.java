/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The hennas a player can draw, or those it can have erased. No frame of it was recorded. */
public record SHennaList(boolean drawn, long adena, List<Row> rows) implements WirePacket {
    private static final int SLOTS = 3;

    public SHennaList {
        rows = List.copyOf(rows);
    }

    /** @param allowed not read for a drawn one */
    @Builder(toBuilder = true)
    public record Row(int hennaId, int dyeTemplateId, long dyes, long fee, boolean allowed) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(drawn ? 0xE6 : 0xEE);
        out.writeLongLE(adena);
        out.writeIntLE(drawn ? 0 : SLOTS);
        out.writeIntLE(rows.size());
        for (Row row : rows) {
            out.writeIntLE(row.hennaId());
            out.writeIntLE(row.dyeTemplateId());
            out.writeLongLE(row.dyes());
            out.writeLongLE(row.fee());
            out.writeIntLE(!drawn && row.allowed() ? 1 : 0);
            out.writeIntLE(0);
        }
    }
}

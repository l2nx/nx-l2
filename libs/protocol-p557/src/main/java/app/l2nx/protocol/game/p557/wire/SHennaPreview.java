/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** One henna before it is drawn or erased. No frame of it was recorded. */
@Builder(toBuilder = true)
public record SHennaPreview(
        boolean erased,
        int hennaId,
        int dyeTemplateId,
        long dyes,
        long fee,
        boolean allowed,
        long adena,
        Stat intel,
        Stat str,
        Stat con,
        Stat men,
        Stat dex,
        Stat wit)
        implements WirePacket {
    public record Stat(int now, int then) {
        private void write(ByteBuf out) {
            out.writeIntLE(now);
            out.writeShortLE(then);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(erased ? 0xE7 : 0xE4);
        out.writeIntLE(hennaId);
        out.writeIntLE(dyeTemplateId);
        out.writeLongLE(dyes);
        out.writeLongLE(fee);
        out.writeIntLE(allowed ? 1 : 0);
        out.writeLongLE(adena);
        intel.write(out);
        str.write(out);
        con.write(out);
        men.write(out);
        dex.write(out);
        wit.write(out);
        // Two stats of later chronicles, and a number of unknown meaning.
        out.writeZero(2 * (Integer.BYTES + Short.BYTES) + Integer.BYTES);
    }
}

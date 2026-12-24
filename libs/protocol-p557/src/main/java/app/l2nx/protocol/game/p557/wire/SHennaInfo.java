/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * The hennas of the character and what they add to its base stats.
 *
 * @param dyes the ids of the hennas
 */
@Builder(toBuilder = true)
public record SHennaInfo(int intel, int str, int con, int men, int dex, int wit, List<Integer> dyes)
        implements WirePacket {
    private static final int SLOTS = 3;

    public SHennaInfo {
        dyes = List.copyOf(dyes);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xE5);
        writeStats(out);
    }

    void writeStats(ByteBuf out) {
        out.writeShortLE(intel);
        out.writeShortLE(str);
        out.writeShortLE(con);
        out.writeShortLE(men);
        out.writeShortLE(dex);
        out.writeShortLE(wit);
        // Two stats of later chronicles.
        out.writeZero(2 * Short.BYTES);
        out.writeIntLE(SLOTS);
        out.writeIntLE(dyes.size());
        for (int dye : dyes) {
            out.writeIntLE(dye);
            // The class of the character may wear it.
            out.writeIntLE(1);
        }
        // The henna of a fourth slot: its id, the time left, whether it is worn.
        out.writeZero(3 * Integer.BYTES);
    }
}

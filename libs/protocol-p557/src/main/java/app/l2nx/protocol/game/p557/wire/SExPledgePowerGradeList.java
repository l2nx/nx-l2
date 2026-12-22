/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SExPledgePowerGradeList(int first, int last) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x03D);
        out.writeIntLE((last - first) + 1);
        for (int rank = first; rank <= last; rank++) {
            out.writeIntLE(rank);
            out.writeIntLE(0);
        }
    }
}

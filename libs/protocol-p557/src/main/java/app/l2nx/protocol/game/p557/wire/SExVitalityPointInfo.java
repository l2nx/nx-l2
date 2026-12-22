/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SExVitalityPointInfo(int points) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0A1);
        out.writeIntLE(points);
        // Vitality of another kind that High Five does not have.
        out.writeZero(3 * 4);
    }
}

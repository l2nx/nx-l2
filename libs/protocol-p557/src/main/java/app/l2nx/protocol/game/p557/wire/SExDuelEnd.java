/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The windows of the opponents go. */
public record SExDuelEnd(boolean party) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x050);
        out.writeIntLE(party ? 1 : 0);
    }
}

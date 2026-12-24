/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Answers a new second password. */
public record SEx2ndPasswordAck(boolean accepted) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x10A);
        out.writeByte(0);
        out.writeIntLE(accepted ? 0 : 1);
        out.writeIntLE(0);
    }
}

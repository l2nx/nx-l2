/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/**
 * @param result 0 for the right password, 1 for a wrong one, 2 for a ban
 * @param attempts wrong ones in a row
 */
public record SEx2ndPasswordVerify(int result, int attempts) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x109);
        out.writeIntLE(result);
        out.writeIntLE(attempts);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** An attribute is off. No frame of it was recorded. */
public record SExBaseAttributeCancelResult(int objectId, int attribute) implements WirePacket {
    private static final int SUCCESS = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x76);
        out.writeIntLE(SUCCESS);
        out.writeIntLE(objectId);
        out.writeIntLE(attribute);
    }
}

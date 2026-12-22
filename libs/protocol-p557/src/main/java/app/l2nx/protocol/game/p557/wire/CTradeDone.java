/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param confirmed {@code false}: the player cancels the exchange */
public record CTradeDone(boolean confirmed) implements WirePacket {
    public static final int OPCODE = 0x1C;

    public static CTradeDone decode(ByteBuf body) {
        return Bodies.parse("CTradeDone", body, in -> new CTradeDone(in.readIntLE() == 1));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(confirmed ? 1 : 0);
    }
}

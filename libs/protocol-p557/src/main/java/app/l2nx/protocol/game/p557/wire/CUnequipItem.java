/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/**
 * No real client confirms which of two widths it sends, so both are read.
 *
 * @param bodyPart the mask of the part of the body, as in an item list
 */
public record CUnequipItem(long bodyPart) implements WirePacket {
    public static final int OPCODE = 0x16;

    public static CUnequipItem decode(ByteBuf body) {
        return Bodies.parse(
                "CUnequipItem",
                body,
                in -> new CUnequipItem(in.readableBytes() < Long.BYTES ? in.readIntLE() : in.readLongLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeLongLE(bodyPart);
    }
}

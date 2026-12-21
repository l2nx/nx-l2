/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;

/** @param name as sent, bounded only by the frame, like the one of {@link CCharacterCreate} */
public record CExCheckCharName(String name) implements WirePacket {
    public static final int EX_OPCODE = 0xAC;

    public CExCheckCharName {
        Objects.requireNonNull(name, "name");
    }

    public static CExCheckCharName decode(ByteBuf body) {
        return new CExCheckCharName(Bodies.parse("CExCheckCharName", body, Wire::readString));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        Wire.writeString(out, name);
    }
}

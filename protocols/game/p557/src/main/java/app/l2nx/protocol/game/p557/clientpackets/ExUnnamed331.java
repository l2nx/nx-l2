/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record ExUnnamed331(int unknown1) implements GameClientPacket {
    public static ExUnnamed331 decode(ByteBuf body) {
        return Bodies.parse("ExUnnamed331", body, in -> new ExUnnamed331(in.readUnsignedByte()));
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_UNNAMED_331.write(out);
        out.writeByte(unknown1);
    }
}

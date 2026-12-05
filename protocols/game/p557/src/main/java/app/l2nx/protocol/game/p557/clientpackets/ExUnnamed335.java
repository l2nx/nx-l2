/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record ExUnnamed335(int unknown1) implements GameClientPacket {
    public static ExUnnamed335 decode(ByteBuf body) {
        return Bodies.parse("ExUnnamed335", body, in -> new ExUnnamed335(in.readUnsignedByte()));
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_UNNAMED_335.write(out);
        out.writeByte(unknown1);
    }
}

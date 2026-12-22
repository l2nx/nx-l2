/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CExViewPledgeWarlist(int unknown, int tab) implements WirePacket {
    public static final int EX_OPCODE = 0x17;

    public static CExViewPledgeWarlist decode(ByteBuf body) {
        return Bodies.parse(
                "CExViewPledgeWarlist", body, in -> new CExViewPledgeWarlist(in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(unknown);
        out.writeIntLE(tab);
    }
}

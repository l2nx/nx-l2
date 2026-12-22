/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** The leader proposes another way of sharing loot. */
public record CExPartyLootingModify(int distribution) implements WirePacket {
    public static final int EX_OPCODE = 0x78;

    public static CExPartyLootingModify decode(ByteBuf body) {
        return Bodies.parse("CExPartyLootingModify", body, in -> new CExPartyLootingModify(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(distribution);
    }
}

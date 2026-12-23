/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/**
 * The leader makes another member the leader.
 *
 * @param name chooses the member. The client writes the object id of the player behind it; the id is not read as a choice.
 */
public record CExHandOverPartyMaster(String name) implements WirePacket {
    public static final int EX_OPCODE = 0x0C;

    public static CExHandOverPartyMaster decode(ByteBuf body) {
        return Bodies.parse("CExHandOverPartyMaster", body, in -> new CExHandOverPartyMaster(Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        Wire.writeString(out, name);
    }
}

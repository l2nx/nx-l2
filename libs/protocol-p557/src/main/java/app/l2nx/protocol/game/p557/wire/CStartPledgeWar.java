/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CStartPledgeWar(String clanName) implements WirePacket {
    public static final int OPCODE = 0x03;

    public static CStartPledgeWar decode(ByteBuf body) {
        return Bodies.parse("CStartPledgeWar", body, in -> new CStartPledgeWar(Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, clanName);
    }
}

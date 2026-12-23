/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record COustAllianceMemberPledge(String clanName) implements WirePacket {
    public static final int OPCODE = 0x8F;

    public static COustAllianceMemberPledge decode(ByteBuf body) {
        return Bodies.parse(
                "COustAllianceMemberPledge", body, in -> new COustAllianceMemberPledge(Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, clanName);
    }
}

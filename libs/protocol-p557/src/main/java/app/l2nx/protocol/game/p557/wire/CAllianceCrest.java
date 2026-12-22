/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CAllianceCrest(int serverId, int crestId, int allianceId, int clanId) implements WirePacket {
    public static final int OPCODE = 0x92;

    public static CAllianceCrest decode(ByteBuf body) {
        return Bodies.parse(
                "CAllianceCrest",
                body,
                in -> new CAllianceCrest(in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(serverId);
        out.writeIntLE(crestId);
        out.writeIntLE(allianceId);
        out.writeIntLE(clanId);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** Sent in clear. The bytes the client sends after the version carry nothing the server reads. */
public record ProtocolVersion(int version) implements GameClientPacket {
    public static ProtocolVersion decode(ByteBuf body) {
        return Bodies.parse("ProtocolVersion", body, in -> new ProtocolVersion(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.PROTOCOL_VERSION.opcode());
        out.writeIntLE(version);
    }
}

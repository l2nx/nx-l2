/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** The answer to the server's ping: its token echoed. Bytes after the token are padding of a protection layer. */
public record NetPing(int token) implements GameClientPacket {
    public static NetPing decode(ByteBuf body) {
        return Bodies.parse("NetPing", body, in -> new NetPing(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.NET_PING.opcode());
        out.writeIntLE(token);
    }
}
